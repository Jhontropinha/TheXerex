package br.thexerex;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;

// Eight coarse route samples per player. Replace cold cells, never retain references to players or worlds.
final class Memory {
    static void visit(CompoundTag t, BlockPos pos, String dimension, boolean shelter, boolean mining, boolean night) {
        if (!dimension.equals(t.getString("region"))) {
            t.remove("places");
            t.putString("region",dimension);
        }
        var cells = t.getList("places",Tag.TAG_COMPOUND);
        CompoundTag found = null;
        int cold = 0;
        for (int i=0; i<cells.size(); i++) {
            var c = cells.getCompound(i);
            if (BlockPos.of(c.getLong("pos")).closerThan(pos,6)) found = c;
            if (c.getInt("hits") < cells.getCompound(cold).getInt("hits")) cold = i;
        }
        if (found == null) {
            if (cells.size() >= 8) cells.remove(cold);
            found = new CompoundTag();
            found.putLong("pos",pos.asLong());
            cells.add(found);
        }
        found.putInt("hits",Math.min(30,found.getInt("hits")+1));
        found.putBoolean("house",shelter && !mining);
        found.putBoolean("mine",mining || found.getBoolean("mine"));
        int visits = t.getInt("samples")+1;
        if (visits%30==0) for (Tag cell : cells) {
            var c = (CompoundTag)cell;
            c.putInt("hits",c.getInt("hits")/2);
        }
        t.putInt("samples",visits%30);
        t.put("places",cells);
        t.putInt("nights", Math.min(20,Math.max(-20,t.getInt("nights")+(night ? 1 : -1))));
    }

    static BlockPos familiar(CompoundTag t, BlockPos pos, boolean mining) {
        var cells = t.getList("places",Tag.TAG_COMPOUND);
        BlockPos best = null;
        int score = 2;
        for (Tag cell : cells) {
            var c = (CompoundTag) cell;
            var target = BlockPos.of(c.getLong("pos"));
            int weight = c.getInt("hits") + (c.getBoolean(mining ? "mine" : "house") ? 1 : 0);
            if (weight>score && !target.closerThan(pos,4) && target.closerThan(pos,21)) {
                score = weight;
                best = target;
            }
        }
        return best;
    }

    static void tick(ServerPlayer p, CompoundTag t, boolean mining) {
        if (!Settings.ADAPT.get()) { t.remove("places"); return; }
        if (p.tickCount%100!=0) return;
        boolean shelter = !p.level().canSeeSky(p.blockPosition()) && p.level().getMaxLocalRawBrightness(p.blockPosition())>6;
        visit(t,p.blockPosition(),p.level().dimension().location().toString(),shelter,mining,p.level().isNight());
        for (var key : new String[]{"combat","flight"}) t.putInt(key,Math.max(0,t.getInt(key)-1));
        t.putBoolean("company",p.serverLevel().players().stream().anyMatch(o -> o!=p && !o.isSpectator() && p.distanceToSqr(o)<576));
    }

    static double pressure(CompoundTag t, boolean night) {
        if (!Settings.ADAPT.get()) return 0;
        return .006*(night ? 1:-1)*t.getInt("nights") + .011*(t.getInt("flight")-t.getInt("combat"))
                - (t.getBoolean("company") ? .12 : 0) + (t.getInt("mine")>0 ? .09 : 0);
    }
}
