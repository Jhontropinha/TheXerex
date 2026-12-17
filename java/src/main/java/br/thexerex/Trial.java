package br.thexerex;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import static br.thexerex.Origins.*;
import static br.thexerex.OriginRules.*;

// Only two consenting operators can share a circuit. Neither vote survives departure.
final class Trial {
    private static boolean present(ServerPlayer p,BlockPos o) {
        var s=Party.session(p);
        return Party.available(p) && !p.getPersistentData().contains(Recording.ACTIVE) &&
                s.getLong("sceneEnd")<=now(p) && p.getBlockY()>o.getY() && p.getBlockY()<o.getY()+9 &&
                Math.abs(p.getBlockX()-o.getX())<7 && Math.abs(p.getBlockZ()-o.getZ())<7 &&
                Ruins.identify(p.level(),o)==4 && ready(Party.day(p),pages(p),choices(p));
    }

    private static void begin(ServerPlayer p,BlockPos o,int partner,long deadline) {
        var s=Party.session(p);
        s.remove("invite");
        var run=new CompoundTag();
        run.putLong("at",o.asLong());
        run.putLong("deadline",deadline);
        run.putInt("partner",partner);
        run.putInt("power",4);
        s.put("trial",run);
        record(p,17);
        record(p,19);
        message(p,"ready");
        echo(p,5,-1,o);
    }

    static void start(ServerPlayer p,BlockPos o,boolean pair) {
        if (!present(p,o) || occupied(p)) { message(p,"busy"); return; }
        ServerPlayer peer=null;
        var s=Party.session(p);
        if (pair) {
            for (var q:Party.near(p,12)) {
                var t=Party.session(q);
                if (t.getLong("invite")>now(p) && t.getLong("room")==o.asLong() &&
                        !occupied(q) && present(q,o)) { peer=q; break; }
            }
            if (peer==null) {
                s.putLong("invite",now(p)+1200);
                s.putLong("room",o.asLong());
                message(p,"waiting");
                return;
            }
        }
        long deadline=now(p)+Math.round(3000/Math.max(.5,Settings.TRIAL.get()));
        begin(p,o,peer==null?-1:peer.getId(),deadline);
        if (peer!=null) begin(peer,o,p.getId(),deadline);
        var team=peer==null?List.of(p):List.of(p,peer);
        if (Settings.TRIAL.get()>0 && Settings.LATE.get()>0) {
            // Clear previous, non-performing visitors to give the encounter its own space.
            for (var q:team) for (var v:Visitor.near(q)) v.discard();
            var x=Visitor.origins(p,Cue.WATCHER,o.offset(0,1,-4),-1);
            if (x!=null) {
                x.link(team);
                for (var q:team) record(q,18);
            }
            Visitor.origins(p,Cue.CRAUDE,o.offset(-4,1,0),-1);
            Visitor.origins(p,Cue.CAT,o.offset(4,1,0),-1);
        }
    }

    private static CompoundTag run(ServerPlayer p) { return Party.session(p).getCompound("trial"); }
    private static ServerPlayer partner(ServerPlayer p,CompoundTag r) {
        int id=r.getInt("partner");
        if (id<0 || !(p.level().getEntity(id) instanceof ServerPlayer q)) return null;
        var t=run(q);
        return t.getInt("partner")==p.getId() && t.getLong("deadline")==r.getLong("deadline")
                && t.getLong("at")==r.getLong("at") ? q:null;
    }

    private static boolean valid(ServerPlayer p,BlockPos o) {
        var r=run(p);
        if (now(p)>=r.getLong("deadline") || r.getLong("at")!=o.asLong() || !present(p,o)) return false;
        if (r.getInt("partner")<0) return true;
        var q=partner(p,r);
        return q!=null && present(q,o);
    }
    static boolean atCore(ServerPlayer p,BlockPos o) { return run(p).getInt("step")==3 && valid(p,o); }
    static void stop(ServerPlayer p) {
        var q=partner(p,run(p));
        if (q!=null) fail(q);
        fail(p);
    }
    private static void fail(ServerPlayer p) {
        Party.session(p).remove("trial");
        Party.session(p).remove("ticket");
        for (var v:Visitor.near(p)) if (v.finalActor()) v.discard();
        message(p,"fail");
    }

    // The spare charge can buy a single quiet passage across the gallery.
    static boolean divert(CompoundTag r,long now) {
        int power=r.getInt("power");
        if (power<=3-r.getInt("step")) return false;
        r.putInt("power",power-1);
        r.putLong("divert",now+180);
        return true;
    }
    static void decoy(ServerPlayer p,BlockPos o) {
        if (!valid(p,o) || !divert(run(p),now(p))) return;
        var q=partner(p,run(p));
        if (q!=null) {
            divert(run(q),now(p));
            echo(q,1,-1,o);
            message(q,"divert");
        }
        echo(p,1,-1,o);
        message(p,"divert");
    }

    static boolean advance(CompoundTag r,int contact) {
        int step=r.getInt("step");
        if (step>=3 || contact<0 || contact>2) return false;
        int power=r.getInt("power")-(contact==step?1:2);
        r.putInt("power",power);
        if (contact==step) r.putInt("step",step+1);
        return power>=3-r.getInt("step");
    }

    static void contact(ServerPlayer p,BlockPos o,int contact) {
        if (!valid(p,o)) { message(p,"locked"); return; }
        var r=run(p);
        if (r.getInt("step")==3) {
            Investigation.door(p.level(),o.offset(0,1,3),Blocks.IRON_DOOR);
            return;
        }
        if (!advance(r,contact)) { stop(p); return; }
        var q=partner(p,r);
        if (q!=null) {
            run(q).putInt("step",r.getInt("step"));
            run(q).putInt("power",r.getInt("power"));
            echo(q,4,-1,p.blockPosition());
        }
        echo(p,4,-1,p.blockPosition());
        if (r.getInt("step")==3) Investigation.door(p.level(),o.offset(0,1,3),Blocks.IRON_DOOR);
        if (contact<2) message(p,contact==0?"cat":"warn");
    }

    static boolean agrees(CompoundTag r,long time,int ending) {
        return r.getLong("voteUntil")>time && r.getInt("vote")==ending;
    }
    static void confirm(ServerPlayer p,BlockPos o,int ending) {
        if (!atCore(p,o) || !allowed(pages(p),choices(p),ending)
                || !o.offset(0,1,5).closerToCenterThan(p.position(),6)) return;
        var r=run(p);
        var q=partner(p,r);
        if (q!=null) {
            r.putInt("vote",ending);
            r.putLong("voteUntil",now(p)+600);
            if (!agrees(run(q),now(p),ending) || !allowed(pages(q),choices(q),ending)
                    || !atCore(q,o) || !o.offset(0,1,5).closerToCenterThan(q.position(),6)) {
                message(p,"vote");
                return;
            }
        }
        // Commit both histories on the server thread before emitting effects.
        finish(p,ending);
        if (q!=null) finish(q,ending);
        for (var v:Visitor.near(p)) if (v.finalActor()) v.discard();
        if (q!=null) for (var v:Visitor.near(q)) if (v.finalActor()) v.discard();
        if (Settings.LATE.get()>0) {
            Visitor.origins(p,Cue.CRAUDE,o.offset(-1,1,4),ending+1);
            Visitor.origins(p,Cue.CAT,o.offset(1,1,4),ending+1);
            if (ending!=0) Visitor.origins(p,Cue.WATCHER,o.offset(0,1,2),ending+1);
        }
    }

    private static void finish(ServerPlayer p,int ending) {
        var s=Party.session(p);
        s.remove("trial");
        s.remove("ticket");
        var data=Progress.data(p);
        data.putInt(LAST,ending+1);
        data.putInt(HISTORY,OriginRules.log(data.getInt(HISTORY),ending,choices(p)));
        data.putInt("wait",240);
        record(p,20+ending);
        s.putLong("sceneEnd",now(p)+260);
        s.putInt("beat",0);
        s.remove("echo");
        echo(p,6+ending,-1,p.blockPosition());
        message(p,"out"+ending+"a");
    }

    static boolean tick(ServerPlayer p) {
        var s=Party.session(p);
        if (s.contains("trial")) {
            var r=run(p);
            var o=BlockPos.of(r.getLong("at"));
            if (!valid(p,o)) { stop(p); return true; }
            var label=text("contact"+r.getInt("step")).copy().append("   ").append(text("charge"))
                    .append(" "+r.getInt("power")+"   ").append(text("time"))
                    .append(" "+((r.getLong("deadline")-now(p)+19)/20)+" s");
            p.displayClientMessage(label,true);
            return true;
        }
        if (!s.contains("sceneEnd")) return false;
        int last=Progress.data(p).getInt(LAST)-1;
        long left=s.getLong("sceneEnd")-now(p);
        if (left<=0) { s.remove("sceneEnd"); message(p,"replay"); return false; }
        if (left<=90 && s.getInt("beat")==1) {
            s.putInt("beat",2);
            book(p,20+last);
        } else if (left<=180 && s.getInt("beat")==0) {
            s.putInt("beat",1);
            message(p,"out"+last+"b");
            echo(p,new int[]{3,4,2,0}[last],-1,p.blockPosition());
        }
        return true;
    }
}
