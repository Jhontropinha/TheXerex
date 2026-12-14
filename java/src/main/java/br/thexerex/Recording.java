package br.thexerex;

import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

final class Recording {
    static final String ACTIVE = "thexerex:recording";
    static final int SAMPLES = 2_750_976;
    static final int TICKS = (SAMPLES + 2204) / 2205;
    // First high-energy onset after the long break, measured at 33.95 s.
    static final int REVEAL = 679;
    record Stop(long tick) {}
    record Start(long tick, BlockPos at, int actor, boolean cave) {}

    static int latencyTicks(int roundTripMs) {
        return Math.min(15, Math.max(0, (roundTripMs + 50) / 100));
    }

    static boolean timely(long now, long scheduled) {
        return scheduled >= now - 12 && scheduled <= now + 80;
    }

    static int interval(int a, int b, double rate, double roll) {
        int low = Math.min(a, b) * 60, high = Math.max(a, b) * 60;
        return low + (int)Math.round((high - low) * Math.pow(roll, rate));
    }

    private static void reset(CompoundTag data, ServerPlayer p) {
        data.putInt("voiceWait", interval(Settings.MIN_MINUTES.get(), Settings.MAX_MINUTES.get(),
                Settings.RATE.get(), p.getRandom().nextDouble()));
        data.putInt("voiceAge", 0);
    }

    // Only the countdown survives a reload. The active performance belongs to this connection.
    static boolean active(ServerPlayer p) {
        var root = p.getPersistentData();
        if (!root.contains(ACTIVE)) return false;
        var active = root.getCompound(ACTIVE);
        long elapsed = p.level().getGameTime() - active.getLong("start");
        if (!Settings.RECORDING.get()) {
            TheXerex.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Stop(active.getLong("start")));
        }
        if (elapsed >= TICKS || !Settings.RECORDING.get()) {
            root.remove(ACTIVE);
            return false;
        }
        if (elapsed >= REVEAL && active.getBoolean("reveal") && Settings.enabled(Cue.WATCHER)) {
            active.putBoolean("reveal", false);
            Visitor.appear(p, active.getInt("day"), Cue.WATCHER, null);
        }
        return true;
    }

    static boolean ready(CompoundTag data, int min, int max) {
        return data.getInt("voiceAge") >= 60 * Math.min(min, max)
                && (data.getInt("voiceWait") <= 30 || data.getInt("voiceAge") >= 60 * Math.max(min, max));
    }

    static boolean update(ServerPlayer p, CompoundTag data, int day, boolean mining) {
        if (day < 2 || !Settings.RECORDING.get()) return false;
        if (!data.contains("voiceWait")) reset(data, p);
        int remaining = data.getInt("voiceWait") - 1;
        data.putInt("voiceWait", remaining);
        data.putInt("voiceAge", data.getInt("voiceAge") + 1);
        int min = Settings.MIN_MINUTES.get(), max = Settings.MAX_MINUTES.get();
        if (!ready(data, min, max)) return false;

        var level = p.serverLevel();
        var nearby = level.getEntitiesOfClass(Visitor.class, p.getBoundingBox().inflate(20), Visitor::isAlive);
        boolean covered = !level.canSeeSky(p.blockPosition());
        boolean cave = covered && p.getY() < level.getSeaLevel();
        boolean alone = level.players().stream().noneMatch(q -> q != p && !q.isSpectator() && p.distanceToSqr(q) < 1024);
        boolean tense = !nearby.isEmpty() || (mining && cave) || (alone && covered) || level.isNight()
                || level.getBiome(p.blockPosition()).is(BiomeTags.IS_FOREST) || "silence".equals(data.getString("previous"));
        if (remaining > 0 && data.getInt("voiceAge") < 60 * Math.max(min, max)
                && (!tense || p.getRandom().nextInt(10) != 0)) return false;

        long start = level.getGameTime() + 30;
        Visitor actor = nearby.stream().filter(Visitor::canSpeak)
                .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (nearby.isEmpty() && Settings.enabled(Cue.CAT) && p.getRandom().nextBoolean()) {
            actor = Visitor.speaker(p, day);
        }
        if (actor != null) actor.performUntil(start + TICKS);
        Vec3 behind = Vec3.directionFromRotation(0, p.getYRot()).scale(3 + p.getRandom().nextInt(4));
        BlockPos at = actor != null ? actor.blockPosition() : BlockPos.containing(p.getEyePosition().subtract(behind));
        Start signal = new Start(start, at, actor == null ? -1 : actor.getId(), cave);
        begin(p, day, signal, day >= 3 && p.getRandom().nextBoolean());
        for (ServerPlayer other : level.players()) {
            if (other == p || !other.isAlive() || other.isSpectator() || other.isSleeping()
                    || p.distanceToSqr(other) > 144 || other.getPersistentData().contains(ACTIVE)) continue;
            var tag = Progress.data(other);
            if (tag.getDouble("lived") >= 24000 && ready(tag, min, max)) begin(other, day, signal, false);
        }
        return true;
    }

    private static void begin(ServerPlayer player, int day, Start signal, boolean reveal) {
        CompoundTag state = new CompoundTag();
        state.putLong("start", signal.tick());
        state.putInt("day", day);
        state.putBoolean("reveal", reveal);
        player.getPersistentData().put(ACTIVE, state);
        reset(Progress.data(player), player);
        TheXerex.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), signal);
    }
}
