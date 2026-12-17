package br.thexerex;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.network.PacketDistributor;
import static br.thexerex.Cue.*;

final class Party {
    // Never retain player references or infer identities from names. A scene uses live entity IDs only.
    static final String SESSION="thexerex:scene";
    record Pulse(long time,int listener,Cue cue,BlockPos at,int phase,boolean privateOnly) {}

    static void clear(Player p) {
        p.getPersistentData().remove(SESSION);
        p.getPersistentData().remove(Recording.ACTIVE);
        if (p instanceof ServerPlayer sp) session(sp).putLong("joined",p.level().getGameTime());
    }

    static CompoundTag session(Player p) {
        var root=p.getPersistentData();
        if (!root.contains(SESSION,10)) root.put(SESSION,new CompoundTag());
        return root.getCompound(SESSION);
    }

    static int day(Player p) { return 1+(int)(Progress.data(p).getDouble("lived")/24000); }

    static boolean available(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isSleeping() && !(p instanceof FakePlayer);
    }

    static List<ServerPlayer> near(ServerPlayer p,int radius) {
        var nearby=new ArrayList<ServerPlayer>();
        p.serverLevel().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(ServerPlayer.class),
                p.getBoundingBox().inflate(radius),q->q!=p && available(q) && p.distanceToSqr(q)<=radius*radius,nearby,15);
        return nearby;
    }

    static void pulse(ServerPlayer p,Cue cue,BlockPos at,int phase,boolean secret) {
        if (!Settings.enabled(cue) || p.getPersistentData().contains(Recording.ACTIVE)) return;
        long time=p.level().getGameTime()+(Settings.CHORUS.get()?10:0);
        TheXerex.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Pulse(time,p.getId(),cue,at,phase,secret));
    }

    static void warn(ServerPlayer p,String key) {
        if (Settings.enabled(CRAUDE)) p.sendSystemMessage(Component.translatable("thexerex.party."+key));
    }

    static boolean tick(ServerPlayer p,int day) {
        var s=session(p);
        long now=p.level().getGameTime();
        if (now<s.getLong("check") || Settings.PRESSURE.get()==0 || !Settings.GROUP.get() && !Settings.PRIVATE.get()) return false;
        s.putLong("check",now+80+Math.floorMod(p.getId(),5)*20);
        var peers=near(p,28);
        boolean split=s.getBoolean("together") && peers.isEmpty();
        s.putBoolean("together",!peers.isEmpty());
        if (split && Settings.PRIVATE.get() && now>=s.getLong("split") && p.getRandom().nextFloat()<.44) {
            s.putLong("split",now+2400);
            pulse(p,STEPS,p.blockPosition().relative(p.getDirection().getOpposite(),3),0,true);
            if (day>=3) warn(p,"split");
            return true;
        }
        if (peers.isEmpty() || now<s.getLong("next") || now<s.getLong("busy")) return false;
        // The first due participant reserves a single rotating window for everyone within earshot.
        if (!s.contains("next")) { s.putLong("next",now+600+p.getRandom().nextInt(800)); return false; }
        int stage=day;
        var party=new ArrayList<ServerPlayer>();
        party.add(p);
        for (var q:peers) {
            if (q.getPersistentData().contains(Recording.ACTIVE) || Origins.occupied(q) || now<session(q).getLong("busy")) return false;
            stage=Math.min(stage,day(q));
            if (party.size()<16) party.add(q);
        }
        if (stage<2) return false;
        var rng=p.getRandom();
        long until=now+Math.max(900,(int)((1800+rng.nextInt(2000))/Settings.PRESSURE.get()));
        for (var q:party) {
            session(q).putLong("next",until+rng.nextInt(220));
            session(q).putLong("busy",now+860);
            Progress.data(q).putInt("wait",Math.max(15,Progress.data(q).getInt("wait")));
        }
        if (Settings.PRIVATE.get() && (!Settings.GROUP.get() || rng.nextFloat()<.26)) {
            var listener=party.get(rng.nextInt(party.size()));
            if (stage>=3 && rng.nextBoolean()) pulse(listener,SHADOW,listener.blockPosition(),Settings.COMPANION.get() && rng.nextBoolean()?2:3,true);
            else if (stage>=4 && rng.nextFloat()<Settings.SCARES.get()) pulse(listener,SCARE,listener.blockPosition(),5,true);
            else if (!Settings.enabled(WHISPER) || !Recording.fragment(listener,stage,false))
                pulse(listener,TRAIL,listener.blockPosition(),0,true);
            return true;
        }
        var other=party.get(1+rng.nextInt(party.size()-1));
        var level=p.serverLevel();
        boolean indoor=!level.canSeeSky(p.blockPosition());
        boolean splitView=!p.hasLineOfSight(other) || p.distanceToSqr(other)>196;
        boolean familiar=Settings.ADAPT.get() && party.stream().filter(q->
                Memory.familiar(Progress.data(q),p.blockPosition(),false)!=null).limit(2).count()==2;
        var origin=Ruins.center(p.blockPosition(),p.getBlockY()-1);
        boolean site=indoor && Ruins.identify(level,origin)>=0;
        BlockPos middle=BlockPos.containing(p.position().lerp(other.position(),.5));
        if (stage>=5 && Settings.enabled(TRIAD) && rng.nextDouble()<.016*Settings.RARE.get() && party.stream().allMatch(q->now>=session(q).getLong("rare"))) {
            for (var q:party) session(q).putLong("rare",now+72000);
            for (var c:List.of(CAT,CRAUDE,WATCHER)) Visitor.group(party,stage,c,null,null);
            for (var q:party) pulse(q,BLACKOUT,middle,0,false);
            return true;
        }
        if (stage>=3 && Settings.IMITATE.get() && rng.nextDouble()<Settings.COPIES.get()*(splitView?.54:.28)
                && Visitor.group(party,stage,WATCHER,null,other)!=null) {
            if (rng.nextBoolean()) Visitor.group(party,stage,CRAUDE,null,null);
            if (Settings.PRIVATE.get()) warn(p,"copy");
            return true;
        }
        Cue beat=level.isThundering() && stage>=3 ? STORM : indoor && p.getY()<level.getSeaLevel() && stage>=3
                ? CAVERN : indoor ? CROSS : STEPS;
        int roll=rng.nextInt(6);
        boolean shock=stage>=4 && rng.nextDouble()<Settings.SCARES.get();
        if (roll==0 && stage>=4 && Settings.enabled(VANISH)) {
            for (var q:party) for (var v:Visitor.near(q)) v.discard();
            beat=VANISH;
        } else if (roll==1 || site || familiar) {
            var friend=Visitor.group(party,stage,CRAUDE,null,null);
            if (friend!=null) for (var q:party) {
                warn(q,"gather");
                if (shock && friend.lost()) pulse(q,SCARE,friend.blockPosition(),5,false);
            }
            if (friend!=null && shock && friend.lost()) return true;
        } else if (roll==2) {
            var cat=Visitor.group(party,stage,CAT,middle,null);
            if (cat!=null && shock) {
                for (var q:party) pulse(q,SCARE,cat.blockPosition(),4,false);
                return true;
            }
        } else if (roll>=4 && stage>=3) {
            Cue cue=stage>=5 && Settings.CHASE.get() && Settings.PURSUIT.get()>0 && splitView ? HUNT : WATCHER;
            if (Visitor.group(party,stage,cue,null,null)!=null && cue==HUNT) beat=HUNT;
        }
        for (var q:party) pulse(q,beat,middle,stage,false);
        return true;
    }
}
