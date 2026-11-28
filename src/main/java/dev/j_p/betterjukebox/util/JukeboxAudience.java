package dev.j_p.betterjukebox.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.JukeboxSongPlayer;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps track of which players are close enough to hear a jukebox. When a player
 * enters range, the song-start event is sent to that player only.
 */
public final class JukeboxAudience {
    private static final double HEARING_RANGE_SQR = 64.0 * 64.0;

    private final Set<UUID> listeners = new HashSet<>();

    public void sync(Level level, BlockPos pos, JukeboxSongPlayer songPlayer) {
        if (!(level instanceof ServerLevel serverLevel) || !songPlayer.isPlaying() || songPlayer.getSong() == null) {
            this.listeners.clear();
            return;
        }

        JukeboxSong song = songPlayer.getSong();
        Set<UUID> current = new HashSet<>();
        for (ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > HEARING_RANGE_SQR) {
                continue;
            }

            current.add(player.getUUID());
            if (!this.listeners.contains(player.getUUID())) {
                sendSongStart(serverLevel, player, pos, song);
            }
        }

        this.listeners.retainAll(current);
        this.listeners.addAll(current);
    }

    /**
     * Called immediately after a song-start event was broadcast, so the players who
     * just heard it are not sent a second start packet on the next tick.
     */
    public void mark(Level level, BlockPos pos) {
        this.listeners.clear();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        for (ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= HEARING_RANGE_SQR) {
                this.listeners.add(player.getUUID());
            }
        }
    }

    public void clear() {
        this.listeners.clear();
    }

    private static void sendSongStart(ServerLevel level, ServerPlayer player, BlockPos pos, JukeboxSong song) {
        int songId = level.registryAccess().lookupOrThrow(Registries.JUKEBOX_SONG).getId(song);
        if (songId >= 0) {
            player.connection.send(new ClientboundLevelEventPacket(1010, pos, songId, false));
        }
    }
}
