package dev.j_p.betterjukebox.command;

import dev.j_p.betterjukebox.util.DiscLengthDatabase;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.JukeboxSong;

import java.util.Comparator;
import java.util.Locale;

/**
 * Server-side verification command for the timing file.
 */
public final class JukeboxCommand {
    private JukeboxCommand() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("betterjukebox")
                        .then(Commands.literal("lengths")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(context -> printLengths(context.getSource())))));
    }

    private static int printLengths(CommandSourceStack source) {
        var entries = source.registryAccess().lookupOrThrow(Registries.JUKEBOX_SONG).listElements()
                .sorted(Comparator.comparing(entry -> entry.key().identifier().toString()))
                .toList();

        source.sendSuccess(() -> Component.literal("Jukebox disc lengths (effective / declared):"), false);
        for (var entry : entries) {
            JukeboxSong song = entry.value();
            int effective = DiscLengthDatabase.lengthTicks(entry.key().identifier(), song.lengthInTicks());
            String line = String.format(
                    Locale.ROOT,
                    "%s: %.2fs (%d ticks) / declared %.2fs",
                    entry.key().identifier(),
                    effective / 20.0,
                    effective,
                    song.lengthInSeconds());
            source.sendSuccess(() -> Component.literal(line), false);
        }

        source.sendSuccess(
                () -> Component.literal("Timing file: config/better_jukebox/disc_lengths.json"),
                false);
        return entries.size();
    }
}
