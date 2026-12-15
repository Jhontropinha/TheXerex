package br.thexerex;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.common.util.FakePlayer;
import static br.thexerex.Cue.*;

public final class Haunting {
    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent event) {
        event.getEntity().getPersistentData().remove(Recording.ACTIVE);
        Progress.data(event.getEntity()).remove("clock");
    }

    @SubscribeEvent
    public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        event.getEntity().getPersistentData().remove(Recording.ACTIVE);
    }

    @SubscribeEvent
    public void changeWorld(PlayerEvent.PlayerChangedDimensionEvent event) {
        event.getEntity().getPersistentData().remove(Recording.ACTIVE);
    }

    @SubscribeEvent
    public void died(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) p.getPersistentData().remove(Recording.ACTIVE);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void mine(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p && !(p instanceof FakePlayer)
                && e.getState().is(BlockTags.MINEABLE_WITH_PICKAXE)) {
            Progress.data(p).putInt("mine", 18);
        }
    }

    @SubscribeEvent
    public void combat(net.minecraftforge.event.entity.living.LivingHurtEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && Settings.ADAPT.get()) {
            var data = Progress.data(p);
            data.putInt("combat",Math.min(20,data.getInt("combat")+3));
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)
                || p instanceof FakePlayer || !p.isAlive() || p.isSpectator()) return;
        boolean recording = Recording.active(p);
        if (p.tickCount % 20 != 0) return;
        var level = p.serverLevel();
        var tag = Progress.data(p);
        BlockPos here = p.blockPosition();
        boolean dark = level.getMaxLocalRawBrightness(here) < 6;
        boolean moving = tag.contains("last") && !here.closerThan(BlockPos.of(tag.getLong("last")), 3);
        tag.putLong("last", here.asLong());
        int day = Progress.advance(tag, level.getServer().overworld().getDayTime(), Settings.SPEED.get(), dark, moving);
        int mined = Math.max(0, tag.getInt("mine") - 1);
        tag.putInt("mine", mined);
        Memory.tick(p,tag,mined>0);
        if (!p.isSleeping() && !recording) {
            if (tag.getInt("fragmentWait")>0) tag.putInt("fragmentWait",tag.getInt("fragmentWait")-1);
            if (Settings.RARE.get()>0) {
                if (!tag.contains("rareWait")) tag.putInt("rareWait",Progress.rareDelay(Settings.RARE.get(),p.getRandom().nextDouble()));
                if (tag.getInt("rareWait")>0) tag.putInt("rareWait",tag.getInt("rareWait")-1);
            }
        }
        if (recording || (!p.isSleeping() && Recording.update(p, tag, day, mined > 0))) return;
        if (!p.isSleeping()) Investigation.tick(p,tag);
        int wait = tag.contains("wait") ? tag.getInt("wait") - 1 : 25 + p.getRandom().nextInt(45);
        if (day > tag.getInt("chapter") && day > 1) wait = Math.min(wait, 12);
        tag.putInt("wait", wait);
        if (wait > 0 || p.isSleeping()) return;

        boolean alone = level.players().stream().noneMatch(other -> other != p && !other.isSpectator()
                && p.distanceToSqr(other) < 48 * 48);
        Cue cue = choose(p, tag, day, dark, alone, mined > 0);
        boolean appeared = false;
        if (day>1 && tag.getInt("chapter")<day && Settings.TENSION.get()>0 && Settings.enabled(SHADOW))
            SHADOW.send(p,here,1);
        if (cue != null) {
            appeared = manifest(p, tag, day, cue);
            tag.putString("previous", cue.key());
        }
        int visits = Math.max(0, tag.getInt("visits") + (appeared ? 1 : -1));
        tag.putInt("visits", Math.min(6, visits));
        tag.putInt("chapter", day);
        int cooldown = Progress.cooldown(day, tag.getInt("dark"), visits, Settings.INTENSITY.get(),
                p.getRandom().nextDouble());
        if (day == 1 && Settings.FREQUENCY.get() > 1) cooldown /= Settings.FREQUENCY.get();
        if (cue==LULL) cooldown += 120 + p.getRandom().nextInt(180);
        double mood = .93 + Math.floorMod(level.getSeed(),15)*.01;
        tag.putInt("wait", Math.max(12,(int)(cooldown*mood)));
    }

    private Cue choose(ServerPlayer p, CompoundTag tag, int day, boolean dark, boolean alone, boolean mining) {
        boolean night = p.serverLevel().isNight();
        boolean first = tag.getInt("chapter") < day;
        if (first && day <= 5) {
            Cue beat = switch (day) {
                case 1, 4 -> CAT;
                case 2 -> QUESTION;
                case 3 -> CRAUDE;
                default -> HUNT;
            };
            if (Settings.enabled(beat) && (beat!=HUNT || Settings.PURSUIT.get()>0)) return beat;
        }
        var choices = new ArrayList<Cue>();
        var rng = p.getRandom();
        boolean covered = !p.level().canSeeSky(p.blockPosition());
        if (day>=3 && Settings.RARE.get()>0 && tag.getInt("rareWait")==0) {
            var rare = new ArrayList<>(List.of(VIGIL,EMPTY,VANISH,TRIAD));
            if (night && !covered && p.level().dimensionType().hasSkyLight()) rare.add(MOON);
            var cast = Visitor.near(p);
            rare.removeIf(c -> day<c.day || !Settings.enabled(c) || c.key().equals(tag.getString("lastRare"))
                    || c.appearance() && (!Settings.COMPANION.get() || Settings.FREQUENCY.get()==0)
                    || c==TRIAD && (!Settings.enabled(CAT) || !Settings.enabled(WATCHER))
                    || c==VANISH && cast.isEmpty()
                    || c==EMPTY && (!cast.isEmpty() || !Settings.CLIPS.get() || !Settings.RECORDING.get() || tag.getInt("fragmentWait")>0));
            if (!rare.isEmpty()) {
                var chosen=rare.get(rng.nextInt(rare.size()));
                tag.putInt("rareWait",Progress.rareDelay(Settings.RARE.get(),rng.nextDouble()));
                tag.putString("lastRare",chosen.key());
                return chosen;
            }
        }
        if (rng.nextDouble()<Math.min(1,Settings.TENSION.get()*.65)) {
            if (covered) choices.addAll(List.of(HOME,DOOR,CROSS));
            else choices.addAll(List.of(ROOF,GROVE));
            if (p.level().isThundering()) choices.addAll(List.of(STORM,STORM,STORM));
            if (mining || covered && p.getY()<62) choices.addAll(List.of(CAVERN,CAVERN));
            if (tag.getInt("roam")>8) choices.addAll(List.of(TRAIL,TRAIL));
            if (Settings.CLIPS.get() && Settings.RECORDING.get() && tag.getInt("fragmentWait")==0)
                choices.addAll(List.of(WHISPER, WHISPER));
            if (Settings.COMPANION.get()) choices.add(SEARCH);
            choices.addAll(List.of(SHADOW,BLACKOUT,LULL));
            if (rng.nextDouble() < Settings.SCARES.get()*Settings.INTENSITY.get() && Settings.enabled(SCARE)) choices.add(SHOCK);
            if ("lull".equals(tag.getString("previous"))) choices.addAll(List.of(WATCHER,SHADOW,HOME));
        }
        choices.add(CAT);
        if (day == 2) choices.add(QUESTION);
        if (night) choices.addAll(List.of(STEPS, DRONE, SILHOUETTE, SCREAM));
        long hour = p.level().getDayTime() % 24000;
        if (hour >= 17500 && hour < 23000) choices.addAll(List.of(KNOCK, KNOCK));
        if (dark || alone) choices.addAll(List.of(BREATH, SILENCE, GLIMPSE, WATCHER));
        if (!p.level().canSeeSky(p.blockPosition())) choices.addAll(List.of(WINDOW, CAT, FLICKER));
        if (mining) for (int i = 0; i < 12; i++) choices.add(MINE);
        if (day >= 3) choices.addAll(List.of(WATCHER, SIGN, CRAUDE, STORAGE, STEPS,
                DISTORT, DISCONNECT, FLICKER, DRONE, HUNT, HUNT));
        if (tag.getInt("roam") > 25) choices.addAll(List.of(SILHOUETTE, WATCHER, HUNT));
        if (tag.getInt("visits") >= 2) choices.addAll(List.of(BREATH, DRONE, CRAUDE));
        // Above 1x give encounters more weight without accelerating unrelated cues.
        double frequency = Settings.FREQUENCY.get();
        for (Cue c : List.copyOf(choices)) {
            if (c.appearance()) {
                for (double extra = frequency - 1; extra > 0; extra--)
                    if (p.getRandom().nextDouble() < extra) choices.add(c);
            }
        }
        choices.removeIf(c -> (c==HOME && !Settings.COMPANION.get()) || c==HUNT && Settings.PURSUIT.get()==0 || c.day > day || !Settings.enabled(c) || (frequency == 0 && c.appearance()) ||
                (day > 1 && c.key().equals(tag.getString("previous"))));
        return choices.isEmpty() ? null : choices.get(p.getRandom().nextInt(choices.size()));
    }

    private boolean manifest(ServerPlayer p, CompoundTag tag, int day, Cue cue) {
        Vec3 look = p.getLookAngle().multiply(1,0,1).normalize();
        BlockPos behind = BlockPos.containing(p.position().subtract(look.scale(2)));
        switch (cue) {
            case WHISPER, EMPTY -> Recording.fragment(p,day,cue==EMPTY);
            case VIGIL, HOME -> { return Visitor.companion(p,day,cue)!=null; }
            case SEARCH, TRIAD -> {
                if (cue==TRIAD) for (var actor : Visitor.near(p)) actor.discard();
                boolean cat = Settings.enabled(CAT) && Visitor.appear(p,day,SEARCH,null);
                var friend = Visitor.companion(p,day,CRAUDE);
                if (cue==TRIAD && Settings.enabled(WATCHER)) Visitor.appear(p,day,TRIAD,null);
                return cat || friend!=null;
            }
            case VANISH -> {
                for (var actor : Visitor.near(p)) actor.discard();
                cue.send(p,behind,0);
            }
            case LULL -> { }
            case SHOCK -> {
                var cast=Visitor.near(p);
                var actor=cast.stream().min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
                int type=actor==null ? (tag.getInt("mine")>0 ? 0 : 1) : actor.craude()?2:actor.xerex()?0:1;
                int variant=day<5 || tag.getInt("flight")>4 ? 3 : actor==null || p.distanceToSqr(actor)>81 ? 6 : 0;
                cue.send(p,actor==null ? behind : actor.blockPosition(),type+variant);
            }
            case KNOCK, WINDOW, DOOR -> {
                for (BlockPos at : BlockPos.spiralAround(p.blockPosition(), 7, net.minecraft.core.Direction.EAST,
                        net.minecraft.core.Direction.SOUTH)) {
                    if (!p.level().hasChunkAt(at)) continue;
                    Block block = p.level().getBlockState(at.above()).getBlock();
                    if (cue == DOOR && block instanceof DoorBlock) {
                        var dir = net.minecraft.core.Direction.getNearest(at.getX()-p.getX(),0,at.getZ()-p.getZ());
                        return Visitor.appear(p,day,cue,at.relative(dir));
                    }
                    if (cue == KNOCK && block instanceof DoorBlock) {
                        cue.send(p, at, day);
                        return false;
                    }
                    if (cue == WINDOW && (block instanceof GlassBlock || block instanceof StainedGlassPaneBlock
                            || block == Blocks.GLASS_PANE)) {
                        return Visitor.appear(p, day, cue, at.relative(net.minecraft.core.Direction.getNearest(
                                at.getX()-p.getX(), 0, at.getZ()-p.getZ())));
                    }
                }
                STEPS.send(p, behind, day);
            }
            case QUESTION, CAT, MINE, WATCHER, SILHOUETTE, HUNT, ROOF, GROVE -> {
                if (Visitor.appear(p, day, cue, null)) {
                    if (cue==QUESTION && p.getRandom().nextBoolean()) Visitor.companion(p,day,CRAUDE);
                    return true;
                }
                if (cue==GROVE || cue==ROOF) return false;
                if (day > 1) BREATH.send(p, behind, day);
            }
            case SIGN -> {
                for (int i = 3; i >= 1; i--) {
                    BlockPos spot = BlockPos.containing(p.position().add(look.scale(i)));
                    if (p.level().hasChunkAt(spot) && p.level().isEmptyBlock(spot.above())) {
                        cue.send(p, spot, day);
                        break;
                    }
                }
            }
            case SCREAM -> cue.send(p, BlockPos.containing(p.position().subtract(look.scale(11))), day);
            case CRAUDE -> {
                if (p.getRandom().nextBoolean()) Visitor.companion(p,day,CRAUDE);
                int line = tag.getInt("line");
                cue.send(p, behind, Math.min(3, line));
                tag.putInt("line", line < 3 ? line + 1 : 1 + p.getRandom().nextInt(3));
            }
            default -> cue.send(p, behind, day);
        }
        return false;
    }
}
