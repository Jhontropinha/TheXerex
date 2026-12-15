package br.thexerex;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

enum Cue {
    CAT(1), QUESTION(2), STEPS(2,true), KNOCK(2,true), BREATH(2,true), SILHOUETTE(2),
    WINDOW(2), DRONE(2,true), CRAUDE(3,true), SIGN(3), WATCHER(3), MINE(3),
    GLIMPSE(3), SILENCE(3), SCREAM(3,true), STORAGE(3), DISCONNECT(4), DISTORT(4,true),
    FLICKER(4), HUNT(5,true), SCARE(5,true),
    ROOF(3), HOME(1), GROVE(2), TRAIL(2), CROSS(2), CAVERN(2,true), SHADOW(3), DOOR(3),
    STORM(3,true), BLACKOUT(4,true), LULL(2), MOON(4), TRIAD(5), VIGIL(3), EMPTY(3),
    VANISH(4), WHISPER(2), SEARCH(2), SHOCK(4);

    final int day;
    final boolean audio;
    Cue(int day) { this(day, false); }
    Cue(int day, boolean audio) { this.day = day; this.audio = audio; }
    String key() { return name().toLowerCase(Locale.ROOT); }

    boolean appearance() {
        return switch (this) {
            case CAT, QUESTION, MINE, WATCHER, SILHOUETTE, WINDOW, HUNT, ROOF, HOME, GROVE, DOOR, TRIAD, VIGIL, SEARCH -> true;
            default -> false;
        };
    }

    record Signal(Cue cue, BlockPos at, int phase) {}

    void send(ServerPlayer p, BlockPos at, int phase) {
        if (Settings.enabled(this)) {
            TheXerex.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Signal(this, at, phase));
        }
    }
}
