package br.thexerex;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

final class Progress {
    static CompoundTag data(Player player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG, 10)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!persisted.contains(TheXerex.ID, 10)) persisted.put(TheXerex.ID, new CompoundTag());
        return persisted.getCompound(TheXerex.ID);
    }

    // Called once per online second. Count skipped nights but never time spent offline.
    static int advance(CompoundTag tag, long clock, double speed, boolean dark, boolean exploring) {
        long elapsed = tag.contains("clock") ? clock - tag.getLong("clock") : 20;
        tag.putLong("clock", clock);
        double lived = tag.getDouble("lived") + speed * Math.max(20, Math.min(elapsed, 24000));
        tag.putDouble("lived", lived);
        tag.putInt("dark", Math.max(0, Math.min(120, tag.getInt("dark") + (dark ? 1 : -3))));
        tag.putInt("roam", Math.max(0, Math.min(60, tag.getInt("roam") + (exploring ? 2 : -1))));
        return 1 + (int)(lived / 24000);
    }

    static int rareDelay(double rate,double roll) {
        return rate <= 0 ? Integer.MAX_VALUE : Math.max(1200,(int)((4500+roll*9000)/rate));
    }

    static int cooldown(int day, int darkness, int visits, double intensity, double noise) {
        double seconds = 182 / Math.min(5., Math.sqrt(day)) - Math.min(40, day * 3)
                - darkness * .13 + Math.min(30, visits * 5);
        return Math.max(12, (int)(seconds * (.6 + noise * .9) / intensity));
    }
}
