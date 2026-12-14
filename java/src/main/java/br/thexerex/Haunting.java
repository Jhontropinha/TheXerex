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
        if (recording || (!p.isSleeping() && Recording.update(p, tag, day, mined > 0))) return;
        int wait = tag.contains("wait") ? tag.getInt("wait") - 1 : 25 + p.getRandom().nextInt(45);
        if (day > tag.getInt("chapter") && day > 1) wait = Math.min(wait, 12);
        tag.putInt("wait", wait);
        if (wait > 0 || p.isSleeping()) return;

        boolean alone = level.players().stream().noneMatch(other -> other != p && !other.isSpectator()
                && p.distanceToSqr(other) < 48 * 48);
        Cue cue = choose(p, tag, day, dark, alone, mined > 0);
        boolean appeared = false;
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
        tag.putInt("wait", cooldown);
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
            if (Settings.enabled(beat)) return beat;
        }
        var choices = new ArrayList<Cue>();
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
        choices.removeIf(c -> c.day > day || !Settings.enabled(c) || (frequency == 0 && c.appearance()) ||
                (day > 1 && c.key().equals(tag.getString("previous"))));
        return choices.isEmpty() ? null : choices.get(p.getRandom().nextInt(choices.size()));
    }

    private boolean manifest(ServerPlayer p, CompoundTag tag, int day, Cue cue) {
        Vec3 look = p.getLookAngle().multiply(1,0,1).normalize();
        BlockPos behind = BlockPos.containing(p.position().subtract(look.scale(2)));
        switch (cue) {
            case KNOCK, WINDOW -> {
                for (BlockPos at : BlockPos.spiralAround(p.blockPosition(), 7, net.minecraft.core.Direction.EAST,
                        net.minecraft.core.Direction.SOUTH)) {
                    if (!p.level().hasChunkAt(at)) continue;
                    Block block = p.level().getBlockState(at.above()).getBlock();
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
            case QUESTION, CAT, MINE, WATCHER, SILHOUETTE, HUNT -> {
                if (Visitor.appear(p, day, cue, null)) return true;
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
                int line = tag.getInt("line");
                cue.send(p, behind, Math.min(3, line));
                tag.putInt("line", line < 3 ? line + 1 : 1 + p.getRandom().nextInt(3));
            }
            default -> cue.send(p, behind, day);
        }
        return false;
    }
}
