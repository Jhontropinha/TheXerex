package br.thexerex;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import static br.thexerex.Investigation.*;

final class Relay {
    // Notes are read-only. Keys, devices, doors and advancement flags can never be sent.
    static final int NOTES=496 | (15<<17);
    static int note(int personal,int page) {
        return page>=0 && page<ENTRIES ? personal & NOTES & (1<<page) : 0;
    }
    static int notes(ServerPlayer p) { return Progress.data(p).getInt("shared028") & NOTES; }
    static int evidence(ServerPlayer p) { return bits(p)|(Settings.SHARE.get()?notes(p):0); }

    static void share(ServerPlayer p,int page,long now) {
        int mask=note(bits(p),page);
        var s=Party.session(p);
        if (mask==0 || !Settings.SHARE.get() || now<s.getLong("offer")) return;
        s.putLong("offer",now+60);
        boolean sent=false;
        for (var q:Party.near(p,12)) {
            if (Party.session(q).getLong("listen")<=now || ((notes(q)|bits(q))&mask)!=0) continue;
            Progress.data(q).putInt("shared028",notes(q)|mask);
            q.displayClientMessage(text("received").copy().append(text("title."+page)),true);
            sent=true;
        }
        p.displayClientMessage(text(sent?"sent":"noReader"),true);
    }

    static void arm(ServerPlayer p,BlockPos o,int side) {
        if (!Settings.RELAY.get()) return;
        long now=p.level().getGameTime();
        var s=Party.session(p);
        if (now<s.getLong("lamp")) return;
        s.putLong("lamp",now+20);
        if (!has(bits(p),10) || !has(evidence(p),side<0?4:5)) {
            p.displayClientMessage(text(side<0?"westLock":"eastLock"),true);
            return;
        }
        if (s.getLong("lab")!=o.asLong()) { s.remove("west"); s.remove("east"); }
        s.putLong("lab",o.asLong());
        s.putLong(side<0?"west":"east",now+1800);
        p.sendSystemMessage(text(side<0?"west":"east"));
        Party.pulse(p,Cue.KNOCK,o.offset(side*5,1,0),0,false);
    }

    static int active(CompoundTag s,long lab,long now,int proof) {
        if (!has(proof,10) || s.getLong("lab")!=lab) return 0;
        return (s.getLong("west")>now && has(proof,4)?1:0) | (s.getLong("east")>now && has(proof,5)?2:0);
    }

    static List<ServerPlayer> team(ServerPlayer p,BlockPos o) {
        if (!Settings.RELAY.get() || !p.level().getBlockState(o.offset(-5,1,0)).is(Blocks.REDSTONE_LAMP)
                || !p.level().getBlockState(o.offset(5,1,0)).is(Blocks.REDSTONE_LAMP)) return List.of();
        var members=Party.near(p,16);
        members.add(0,p);
        int sides=0,proof=0;
        var linked=new ArrayList<ServerPlayer>();
        for (var q:members) {
            if (!o.above().closerToCenterThan(q.position(),9)) continue;
            int b=evidence(q);
            int switches=active(Party.session(q),o.asLong(),p.level().getGameTime(),b);
            if (switches==0) continue;
            linked.add(q);
            sides|=switches;
            proof|=b;
        }
        return sides==3 && ready(proof,3) && linked.contains(p) ? linked : List.of();
    }

    static boolean open(ServerPlayer p,BlockPos o) {
        var team=team(p,o);
        if (team.isEmpty()) return false;
        door(p.level(),o.offset(0,1,3),Blocks.IRON_DOOR);
        boolean event=false;
        int stage=5;
        for (var q:team) {
            var s=Party.session(q);
            s.remove("west"); s.remove("east");
            stage=Math.min(stage,Party.day(q));
            if (!has(bits(q),16)) event=true;
            award(q,1<<16,q==p?16:NO_SCREEN,-1,o);
            q.sendSystemMessage(text("linked"));
        }
        if (event && Settings.GROUP.get() && Settings.STORY_FEAR.get()>0 && Settings.PRESSURE.get()>0) {
            for (var q:team) Party.pulse(q,Cue.CROSS,o.above(),0,false);
            if (stage>=3) Visitor.group(team,stage,Cue.WATCHER,o.offset(0,1,-5),null);
        }
        return true;
    }
}
