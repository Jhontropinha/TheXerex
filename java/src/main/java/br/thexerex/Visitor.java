package br.thexerex;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;
import static br.thexerex.Cue.*;

public final class Visitor extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(Visitor.class, EntityDataSerializers.INT);
    private static final RawAnimation WATCH = RawAnimation.begin().thenLoop("watch");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
    private static final RawAnimation CHASE = RawAnimation.begin().thenLoop("chase");
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private static final int[] HEIGHTS = {0, -1, 1, -2, 2, -3, 3};
    private BlockPos lastGoal;
    private int repathAt;
    private UUID witness;
    private long performingUntil;
    private Cue encounter;
    private int lifespan, gaze, pursueUntil, nextAttack, nextLine, hidingUntil;
    private boolean startled, triedScare;

    public Visitor(EntityType<? extends Visitor> type, Level level) {
        super(type, level);
        getNavigation().setCanFloat(true);
        setSilent(true);
    }

    @Override public boolean isIgnoringBlockTriggers() { return true; }
    @Override public boolean canTrample(net.minecraft.world.level.block.state.BlockState state, BlockPos pos, float distance) {
        return false;
    }
    @Override protected void registerGoals() { goalSelector.addGoal(0, new FloatGoal(this)); }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STAGE, 1);
    }
    int day() { return entityData.get(STAGE); }
    boolean xerex() { return getType() == TheXerex.XEREX.get(); }

    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    static boolean appear(ServerPlayer p, int day, Cue cue, BlockPos window) {
        return spawn(p, day, cue, window, false) != null;
    }

    static Visitor speaker(ServerPlayer p, int day) {
        return spawn(p, day, CAT, null, true);
    }

    boolean canSpeak() {
        return !xerex() && level().getGameTime() >= performingUntil;
    }

    void performUntil(long tick) {
        performingUntil = tick;
        lifespan = Math.max(lifespan, tickCount + (int)(tick - level().getGameTime()));
    }

    private static Visitor spawn(ServerPlayer p, int day, Cue cue, BlockPos window, boolean recording) {
        ServerLevel level = p.serverLevel();
        double frequency = Settings.FREQUENCY.get();
        if (frequency == 0 || p.getRandom().nextDouble() >= Math.min(1, frequency)) return null;
        if (!level.getEntitiesOfClass(Visitor.class, p.getBoundingBox().inflate(48),
                v -> p.getUUID().equals(v.witness)).isEmpty()) return null;
        boolean cat = cue == CAT || cue == QUESTION || cue == WINDOW && day < 3;
        Visitor v = (cat ? TheXerex.GATO : TheXerex.XEREX).get().create(level);
        if (v == null) return null;
        v.witness = p.getUUID();
        v.encounter = cue;
        v.entityData.set(STAGE, day);
        v.lifespan = switch (cue) {
            case WINDOW -> 140;
            case SILHOUETTE -> 85;
            case HUNT -> 1100;
            default -> day < 3 ? 900 : 420 + v.random.nextInt(400);
        };
        for (int i = 0; i < (window == null ? 22 : 1); i++) {
            double distance = cue == SILHOUETTE ? 15 + v.random.nextInt(9) : 4 + v.random.nextInt(day < 3 ? 5 : 10);
            Vec3 direction = Vec3.directionFromRotation(0, p.getYRot() + (i < 8 ? v.random.nextInt(88)-44 : v.random.nextInt(360)));
            if (cue == MINE || day >= 4 && i < 4) direction = direction.reverse();
            BlockPos spot = window != null ? window : BlockPos.containing(p.position().add(direction.scale(distance)));
            if (!level.hasChunkAt(spot) || !level.getWorldBorder().isWithinBounds(spot)) continue;
            if (cue == SILHOUETTE && i < 16 && !nearTree(level, spot)) continue;
            for (int dy : HEIGHTS) {
                BlockPos feet = spot.above(dy);
                if (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
                        || !level.getFluidState(feet).isEmpty()) continue;
                v.moveTo(feet.getX()+.5, feet.getY(), feet.getZ()+.5, p.getYRot()+180, 0);
                if (!level.noCollision(v) || v.distanceToSqr(p) < 4 || window == null && !p.hasLineOfSight(v)) continue;
                if (!level.addFreshEntity(v)) return null;
                if (!recording && (cue == QUESTION || cue == CAT && day <= 2)) v.speak(p);
                if (cue == HUNT) HUNT.send(p, feet, day);
                return v;
            }
        }
        return null;
    }

    private static boolean nearTree(Level level, BlockPos pos) {
        for (var b : BlockPos.betweenClosed(pos.offset(-2,1,-2), pos.offset(2,1,2))) {
            if (level.hasChunkAt(b) && level.getBlockState(b).is(BlockTags.LOGS)) return true;
        }
        return false;
    }

    private void speak(ServerPlayer p) {
        if (day() == 2 && !Settings.enabled(QUESTION)) return;
        int line = day() == 1 ? random.nextInt(3) : day() == 2 ? 3 : day() == 3 ? 4 + random.nextInt(2) : 6;
        p.sendSystemMessage(Component.translatable("thexerex.cat." + line));
        nextLine = tickCount + 80;
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (xerex() || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p && p.getUUID().equals(witness) && tickCount >= nextLine) {
            speak(p);
            if (day() >= 3) startled = true;
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource damage, float amount) {
        if (damage.getEntity() instanceof Player p && p.getUUID().equals(witness)) startled = true;
        return super.hurt(damage, amount);
    }

    private void vanish() {
        ((ServerLevel)level()).sendParticles(TheXerex.ASH.get(), getX(), getY()+1, getZ(), 10, .24,.55,.24,.025);
        discard();
    }

    @Override protected void customServerAiStep() {
        if (tickCount % 5 != 0) return;
        if (witness == null || !(level().getPlayerByUUID(witness) instanceof ServerPlayer p)
                || !p.isAlive() || p.isSpectator() || tickCount > lifespan || distanceToSqr(p) > 2500) {
            vanish();
            return;
        }
        getLookControl().setLookAt(p, 45, 40);
        boolean facing = p.getLookAngle().dot(getEyePosition().subtract(p.getEyePosition()).normalize()) > .93;
        boolean visible = (facing || distanceToSqr(p) < 5) && hasLineOfSight(p);
        boolean watched = facing && visible;
        gaze = watched ? gaze + 5 : 0;
        if (encounter == WINDOW || encounter == SILHOUETTE) {
            if (level().getGameTime() >= performingUntil && (gaze >= 20 || distanceToSqr(p) < 9)) vanish();
            return;
        }
        boolean hostile = day() >= 4 && !p.isCreative() && level().getDifficulty() != Difficulty.PEACEFUL;
        if (!hostile && (startled || day() >= 3 && gaze >= 35 && level().getGameTime() >= performingUntil)) {
            vanish();
            return;
        }
        if (tickCount % 10 != 0) return;
        double dist = distanceToSqr(p);
        if (tickCount < hidingUntil && !startled) return;
        if (hostile && tickCount > 65 && pursueUntil <= tickCount && tickCount % 40 == 0) {
            int darkness = Progress.data(p).getInt("dark");
            double chance = .12 + Math.min(day()-4, 6)*.045 + darkness*.002
                    + (level().isNight() ? .12 : 0) + (p.isSprinting() ? .15 : 0);
            if (startled || encounter == HUNT || random.nextDouble() < chance * Settings.INTENSITY.get()) {
                pursueUntil = tickCount + 80 + random.nextInt(200);
                startled = false;
            } else if (xerex() && gaze >= 50) {
                vanish();
                return;
            }
        }
        if (!hostile) pursueUntil = 0;
        boolean chasing = tickCount < pursueUntil;
        setAggressive(chasing);
        setSprinting(chasing || day() <= 2 && dist > 100);
        if (chasing) {
            if (dist < 5 && visible && tickCount >= nextAttack) {
                nextAttack = tickCount + 34;
                p.hurt(damageSources().mobAttack(this), (float)((xerex() ? 4 : 3) * Settings.DIFFICULTY.get()));
                if (!triedScare && day() >= 5 && random.nextDouble() < Settings.SCARES.get()) {
                    SCARE.send(p, blockPosition(), day());
                }
                triedScare = true;
                if (random.nextBoolean()) pursueUntil = tickCount;
            } else {
                navigate(p, 1.02 + .21 * Settings.DIFFICULTY.get());
            }
        } else if (day() >= 3 && watched && dist < 144 && random.nextInt(7) == 0 && hideFrom(p)) {
            hidingUntil = tickCount + 50;
        } else if ((day() <= 2 && dist > 12) || (day() >= 3 && !watched && dist > 18)) {
            navigate(p, isSprinting() ? 1.2 : .63);
        } else {
            getNavigation().stop();
        }
    }

    private boolean hideFrom(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        for (int i = 0; i < 6; i++) {
            var target = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(this, 7, 3, eye);
            if (target == null) continue;
            var ray = new net.minecraft.world.level.ClipContext(eye, target.add(0, getEyeHeight(), 0),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, this);
            if (level().clip(ray).getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                    && getNavigation().moveTo(target.x, target.y, target.z, 1.15)) return true;
        }
        return false;
    }

    private void navigate(ServerPlayer p, double speed) {
        var nav = getNavigation();
        if (!nav.isDone() && tickCount < repathAt && lastGoal != null && lastGoal.closerThan(p.blockPosition(), 2)) return;
        lastGoal = p.blockPosition();
        repathAt = tickCount + (isAggressive() ? 20 : 40);
        if (nav.moveTo(p, speed) && nav.getPath() != null && nav.getPath().canReach()) return;
        // Seek a flank when the route to the player's exact block is obstructed.
        Vec3 flank = p.position().add(Vec3.directionFromRotation(0, p.getYRot() + (random.nextBoolean() ? 90 : -90)).scale(3));
        nav.moveTo(flank.x, flank.y, flank.z, speed);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, 4, state ->
                state.setAndContinue(isAggressive() ? CHASE : isSprinting() ? RUN : state.isMoving() ? WALK : WATCH)));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
