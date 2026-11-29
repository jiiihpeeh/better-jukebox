package dev.j_p.betterjukebox.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.j_p.betterjukebox.BetterJukebox;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Writes every registered jukebox song and its declared length to a JSON file when the
 * server starts, and reads that file back so the playlists switch on the stored timings.
 * Jukebox songs are a datapack registry, so they only exist after boot.
 *
 * <p>Edit {@code length_seconds} to shorten a track. Values longer than the song's own
 * declared length are clamped, because vanilla stops the song at that point.</p>
 */
public final class DiscLengthDatabase {
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private static Map<Identifier, Integer> lengths = Map.of();

    private DiscLengthDatabase() {
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(DiscLengthDatabase::reloadAndWrite);
    }

    /**
     * Effective length in ticks for a song id, falling back to the song's declared length.
     */
    public static int lengthTicks(Identifier songId, int declaredTicks) {
        return lengths.getOrDefault(songId, declaredTicks);
    }

    /**
     * Effective song length in ticks: the value from the timings file, or the song's own
     * declared length when the file has no usable entry.
     */
    public static int lengthTicks(ItemStack stack) {
        Optional<Holder<JukeboxSong>> holder = JukeboxSong.fromStack(stack);
        if (holder.isEmpty()) {
            return 0;
        }

        int declared = holder.get().value().lengthInTicks();
        return holder.get().unwrapKey()
                .map(key -> lengthTicks(key.identifier(), declared))
                .orElse(declared);
    }

    private static void reloadAndWrite(MinecraftServer server) {
        Path path = FabricLoader.getInstance().getConfigDir()
                .resolve(BetterJukebox.MOD_ID)
                .resolve("disc_lengths.json");
        Map<Identifier, Float> saved = readSaved(path);
        Map<Identifier, Float> measured = readBundled();
        Map<Identifier, List<String>> itemsBySong = itemsBySong();

        Map<Identifier, Integer> effective = new HashMap<>();
        JsonObject root = new JsonObject();
        server.registryAccess().lookupOrThrow(Registries.JUKEBOX_SONG).listElements()
                .sorted(Comparator.comparing(entry -> entry.key().identifier().toString()))
                .forEach(entry -> {
                    JukeboxSong song = entry.value();
                    Identifier songId = entry.key().identifier();

                    float declared = song.lengthInSeconds();
                    int declaredTicks = Math.max(1, Mth.ceil(declared * 20.0F));
                    float builtIn = measured.getOrDefault(songId, declared);
                    Float edited = saved.get(songId);
                    // A saved value that differs from the declared length is a real edit
                    // (or a previous measurement). Values equal to the declared length are
                    // old generated defaults, so upgrade them to the built-in measurements.
                    // Built-in measurements are also a ceiling, so a config generated with
                    // an older, longer measurement can pick up a shorter one.
                    float seconds;
                    if (edited != null && Math.abs(edited - declared) > 0.01F) {
                        seconds = measured.containsKey(songId) ? Math.min(edited, builtIn) : edited;
                    } else {
                        seconds = builtIn;
                    }
                    if (seconds <= 0.0F) {
                        seconds = declared;
                    }

                    int ticks = Math.max(1, Mth.ceil(seconds * 20.0F));
                    // Vanilla stops the song at declared + 20 ticks. Switch one tick earlier
                    // at the latest, so a measured length just over the declared value is not
                    // cut short and the playlist still advances before vanilla stops it.
                    int maxTicks = declaredTicks + 19;
                    if (ticks > maxTicks) {
                        BetterJukebox.LOGGER.warn(
                                "Disc length for {} is {}s but playback stops at {}s; using {}s",
                                songId, seconds, maxTicks / 20.0F, maxTicks / 20.0F);
                        ticks = maxTicks;
                    }

                    seconds = ticks / 20.0F;
                    effective.put(songId, ticks);

                    JsonObject json = new JsonObject();
                    json.addProperty("length_seconds", seconds);
                    json.addProperty("length_ticks", ticks);
                    json.addProperty("comparator_output", song.comparatorOutput());
                    json.addProperty("sound_event", song.soundEvent().unwrapKey()
                            .map(key -> key.identifier().toString())
                            .orElse(""));
                    json.addProperty("description", song.description().getString());

                    JsonArray items = new JsonArray();
                    itemsBySong.getOrDefault(songId, List.of()).forEach(items::add);
                    json.add("items", items);

                    root.add(songId.toString(), json);
                });

        lengths = Map.copyOf(effective);
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(root));
            BetterJukebox.LOGGER.info("Loaded {} jukebox song timings from {}", root.size(), path);
        } catch (IOException exception) {
            BetterJukebox.LOGGER.warn("Could not write jukebox song timings to {}", path, exception);
        }
    }

    private static Map<Identifier, Float> readBundled() {
        try (InputStream stream = DiscLengthDatabase.class.getResourceAsStream("/assets/better_jukebox/measured_lengths.json")) {
            if (stream == null) {
                return Map.of();
            }

            JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            Map<Identifier, Float> result = new HashMap<>();
            for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                Identifier songId = Identifier.tryParse(entry.getKey());
                if (songId == null || !entry.getValue().isJsonPrimitive()) {
                    continue;
                }

                float seconds = entry.getValue().getAsFloat();
                if (seconds > 0.0F) {
                    result.put(songId, seconds);
                }
            }
            return result;
        } catch (Exception exception) {
            BetterJukebox.LOGGER.warn("Could not read the built-in measured disc lengths", exception);
            return Map.of();
        }
    }

    private static Map<Identifier, Float> readSaved(Path path) {
        if (!Files.exists(path)) {
            return Map.of();
        }

        try {
            JsonElement element = JsonParser.parseString(Files.readString(path));
            if (!element.isJsonObject()) {
                return Map.of();
            }

            Map<Identifier, Float> result = new HashMap<>();
            for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                Identifier songId = Identifier.tryParse(entry.getKey());
                if (songId == null || !entry.getValue().isJsonObject()) {
                    continue;
                }

                JsonObject json = entry.getValue().getAsJsonObject();
                if (json.has("length_seconds")) {
                    float seconds = json.get("length_seconds").getAsFloat();
                    if (seconds > 0.0F) {
                        result.put(songId, seconds);
                    }
                }
            }
            return result;
        } catch (Exception exception) {
            BetterJukebox.LOGGER.warn("Could not read jukebox song timings from {}", path, exception);
            return Map.of();
        }
    }

    private static Map<Identifier, List<String>> itemsBySong() {
        Map<Identifier, List<String>> result = new HashMap<>();

        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = item.getDefaultInstance();
            JukeboxSong.fromStack(stack)
                    .flatMap(holder -> holder.unwrapKey().map(key -> key.identifier()))
                    .ifPresent(songId -> result
                            .computeIfAbsent(songId, ignored -> new ArrayList<>())
                            .add(BuiltInRegistries.ITEM.getKey(item).toString()));
        }

        result.values().forEach(list -> list.sort(String::compareTo));
        return result;
    }
}
