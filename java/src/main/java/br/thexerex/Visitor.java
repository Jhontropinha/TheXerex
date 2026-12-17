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
    private static final EntityDataAccessor<Boolean> ORIGIN=SynchedEntityData.defineId(Visitor.class,EntityDataSerializers.BOOLEAN);
    private boolean memory;
    private int outcome;
    boolean origins() { return entityData.get(ORIGIN); }
    boolean finalActor() { return memory && outcome!=0; }

    static Visitor origins(ServerPlayer p,Cue role,BlockPos spot,int outcome) {
        if (Settings.LATE.get()==0 || !Settings.enabled(role) || role==CRAUDE && !Settings.COMPANION.get()) return null;
        int day=Party.day(p);
        var v=spawn(p,day,role,spot,true);
        if (v==null && spot!=null) v=spawn(p,day,role,null,true);
        if (v==null) return null;
        v.memory=true;
        v.outcome=outcome;
        v.lifespan=outcome<0?6100:outcome>0?240:420;
        if (v.xerex()) {
            v.entityData.set(ORIGIN,true);
            Origins.record(p,18);
        }
        return v;
    }
    void link(java.util.List<ServerPlayer> team) {
        if (team.size()>1 && Settings.GROUP.get() && Settings.PRESSURE.get()>0) {
            audience=team.stream().mapToInt(Player::getId).toArray();
            focus=ownerId;
        }
    }
    // The first clean frames leak through the corrupted track when a signal is saved.
    private boolean playback(ServerPlayer p,Visitor friend,Visitor cat,Visitor x) {
        if (outcome<0 && !Party.session(p).contains("trial")) { discard(); return true; }
        if (xerex()) {
            if (outcome>0) {
                if (outcome==4 && tickCount>=80) vanish();
                else if (outcome==3 && distanceToSqr(p)>5) navigate(p,.65);
                else getNavigation().stop();
                return true;
            }
            if (outcome<0 && (tickCount%160<35 ||
                    Party.session(p).getCompound("trial").getLong("divert")>Origins.now(p))) {
                getNavigation().stop();
                setAggressive(false);
                setSprinting(false);
                return true;
            }
            return false;
        }
        int choice=Origins.choices(p);
        boolean saved=outcome==1 || outcome==4 || outcome<=0 && (choice&(craude()?1:4))!=0;
        if (craude()) {
            entityData.set(LOST,Settings.CORRUPT.get() && !saved && (outcome==3 || (choice&2)!=0 || tickCount%120>90));
            act(lost()?11:outcome==4?3:outcome==1?6:outcome==2?4:x!=null?8:cat==null?5:7);
            if (cat!=null && tickCount%120<65) getLookControl().setLookAt(cat,50,45);
        } else {
            entityData.set(STAGE,saved && (outcome>0 || tickCount%120<65)?1:outcome==2?4:Math.max(5,Party.day(p)));
            if (friend!=null && tickCount%100<60) getLookControl().setLookAt(friend,50,45);
            if (outcome==3 && tickCount%80==0) hideFrom(p);
        }
        return true;
    }

    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(Visitor.class, EntityDataSerializers.INT);
    private static final RawAnimation WATCH = RawAnimation.begin().thenLoop("watch");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
    private static final RawAnimation CHASE = RawAnimation.begin().thenLoop("chase");
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private static final int[] HEIGHTS = {0, -1, 1, -2, 2, -3, 3};
    private BlockPos lastGoal;
    private int repathAt;
    private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(Visitor.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LOST = SynchedEntityData.defineId(Visitor.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation[] ACTS = java.util.Arrays.stream(new String[]{
            "idle","walk","run","hop","watch","curious","greet","gato","fear","reply","vanish","corrupt"
    }).map(name -> name.equals("vanish") ? RawAnimation.begin().thenPlayAndHold(name) :
            RawAnimation.begin().thenLoop(name)).toArray(RawAnimation[]::new);
    private int greeting, vanishAt, resumeAt;
    private int friendId=-1, catId=-1, xId=-1;
    private Visitor actor(int id) { return id>=0 && level().getEntity(id) instanceof Visitor v && v.isAlive() ? v : null; }
    private boolean warned, story;
    static void story(ServerPlayer p,int day,Cue cue,BlockPos spot) {
        Visitor actor=spawn(p,day,cue,spot,true);
        if (actor!=null) {
            actor.story=true;
            actor.greeting=actor.craude()?60:0;
            actor.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,p.getEyePosition());
        }
    }
    private static final EntityDataAccessor<Integer> COPY = SynchedEntityData.defineId(Visitor.class, EntityDataSerializers.INT);
    private int[] audience;
    private int focus, ownerId;
    private UUID witness;

    static Visitor group(java.util.List<ServerPlayer> players,int stage,Cue cue,BlockPos spot,ServerPlayer model) {
        if (!Settings.enabled(cue) || cue==CRAUDE && !Settings.COMPANION.get()) return null;
        var host=players.get(0);
        var v=spawn(host,stage,cue,spot,true);
        if (v==null && spot!=null) v=spawn(host,stage,cue,null,true);
        if (v!=null) {
            v.audience=players.stream().mapToInt(Player::getId).toArray();
            v.focus=host.getId();
            if (model!=null) {
                v.entityData.set(COPY,model.getId());
                v.setCustomName(model.getName().copy());
                v.setCustomNameVisible(true);
            }
        }
        return v;
    }

    int copyId() { return entityData.get(COPY); }

    // Render equipment on the client only. The mob never owns, drops or uses anyone's items.
    @Override public net.minecraft.world.item.ItemStack getItemBySlot(EquipmentSlot slot) {
        if (level().isClientSide && copyId()>=0 && level().getEntity(copyId()) instanceof Player source)
            return source.getItemBySlot(slot);
        return super.getItemBySlot(slot);
    }

    private boolean participant(Player p) {
        if (p.getId()==ownerId && p.getUUID().equals(witness)) return true;
        if (audience!=null) for (int id:audience) if (id==p.getId()) return member(id)!=null;
        return false;
    }

    private ServerPlayer member(int id) {
        if (level().getEntity(id) instanceof ServerPlayer p && Party.available(p) && distanceToSqr(p)<=2500
                && Party.session(p).getLong("joined")<=level().getGameTime()-tickCount) return p;
        return null;
    }

    private ServerPlayer chooseTarget(ServerPlayer host) {
        ServerPlayer target=member(focus);
        if (target!=null && tickCount%40!=0) return target;
        double best=Double.NEGATIVE_INFINITY;
        for (int id:audience) {
            var q=member(id);
            if (q==null || id==copyId() || q.getPersistentData().contains(Recording.ACTIVE)) continue;
            double score=(q.isCreative()?-30:0)-Math.sqrt(distanceToSqr(q))*.15+random.nextDouble()*3;
            if (Settings.ADAPT.get()) {
                score+=(q.isSprinting()?3:0)+(Progress.data(q).getBoolean("company")?0:5)
                        +(!hasLineOfSight(q)?2:0)+Memory.pressure(Progress.data(q),level().isNight())*4;
                if (id==focus && isAggressive()) score-=2;
            }
            if (score>best) { target=q; best=score; }
        }
        if (target==null) target=host;
        if (target.getId()!=focus) { gaze=0; focus=target.getId(); repathAt=0; }
        return target;
    }

    private void mimic(ServerPlayer p) {
        var source=member(copyId());
        if (source==null || !Settings.IMITATE.get() || Settings.COPIES.get()==0) { vanish(); return; }
        if (tickCount>340 || startled || gaze>=40 || tickCount>40 && distanceToSqr(p)<6) {
            boolean disappear=random.nextFloat()<.31;
            entityData.set(COPY,-1);
            setCustomName(null);
            setCustomNameVisible(false);
            getNavigation().stop();
            gaze=0;
            if (!disappear && day()>=9 && Settings.LATE.get()>0 && Settings.ORIGIN_RATE.get()>0 && random.nextFloat()<.33) {
                entityData.set(ORIGIN,true);
                Origins.record(p,18);
            }
            if (day()>=4 && random.nextDouble()<Settings.SCARES.get()) for (int id:audience) {
                var q=member(id);
                if (q!=null) Party.pulse(q,SCARE,blockPosition(),origins()?25:disappear?3:0,false);
            }
            if (disappear) vanish();
            else { startled=true; resumeAt=tickCount+24; }
            return;
        }
        boolean sprint=source.isSprinting() && distanceToSqr(p)>64;
        setSprinting(sprint);
        if (tickCount%80<15) {
            getLookControl().setLookAt(source,95,60);
            getNavigation().stop();
        } else if (tickCount%140==45 && level().hasChunkAt(source.blockPosition())) {
            Vec3 opposite=position().subtract(Vec3.directionFromRotation(0,source.getYRot()).scale(4));
            if (level().hasChunkAt(BlockPos.containing(opposite)))
                getNavigation().moveTo(opposite.x,opposite.y,opposite.z,.87);
        } else if (tickCount%140<45 || tickCount%140>85) {
            if (distanceToSqr(p)>15 && gaze==0) navigate(p,sprint?1.19:.68);
            else getNavigation().stop();
        }
    }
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
        entityData.define(ORIGIN,false);
        entityData.define(COPY,-1);
        entityData.define(POSE, 0);
        entityData.define(LOST, false);
    }
    int day() { return entityData.get(STAGE); }
    boolean craude() { return getType() == TheXerex.CRAUDE.get(); }
    boolean lost() { return entityData.get(LOST); }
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

    static java.util.List<Visitor> near(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(Visitor.class,p.getBoundingBox().inflate(52),
                v -> v.isAlive() && p.getUUID().equals(v.witness));
    }

    static Visitor companion(ServerPlayer p,int day,Cue cue) {
        if (!Settings.COMPANION.get()) return null;
        return spawn(p,day,cue,null,false);
    }

    boolean canSpeak() {
        return !xerex() && !craude() && level().getGameTime() >= performingUntil;
    }

    void performUntil(long tick) {
        performingUntil = tick;
        lifespan = Math.max(lifespan, tickCount + (int)(tick - level().getGameTime()) + 20);
    }

    private static Visitor spawn(ServerPlayer p, int day, Cue cue, BlockPos window, boolean recording) {
        ServerLevel level = p.serverLevel();
        double frequency = Settings.FREQUENCY.get();
        if (frequency == 0 || p.getRandom().nextDouble() >= Math.min(1, frequency)) return null;
        boolean friend = cue == CRAUDE || cue == HOME || cue == VIGIL;
        boolean cat = cue == CAT || cue == GROVE || cue == SEARCH || cue == QUESTION || cue == WINDOW && day < 3;
        var type = (friend ? TheXerex.CRAUDE : cat ? TheXerex.GATO : TheXerex.XEREX).get();
        var local=level.getEntitiesOfClass(Visitor.class,p.getBoundingBox().inflate(52),Visitor::isAlive);
        if (local.size()>=Settings.LIMIT.get() || local.stream().anyMatch(v->p.getUUID().equals(v.witness) && v.getType()==type)) return null;
        Visitor v = type.create(level);
        if (v == null) return null;
        v.witness = p.getUUID();
        v.ownerId = p.getId();
        v.encounter = cue;
        v.entityData.set(STAGE, day);
        v.entityData.set(LOST,friend && day >= 4 && Settings.CORRUPT.get() && v.random.nextDouble() < (day == 4 ? .27 : .56));
        if (cue == SEARCH || cue == TRIAD) v.greeting=80;
        v.lifespan = switch (cue) {
            case WINDOW -> 140;
            case SILHOUETTE -> 85;
            case HUNT -> 1100;
            case VIGIL -> 1500;
            case ROOF -> 340;
            default -> day < 3 ? 900 : 420 + v.random.nextInt(400);
        };
        var memory = Progress.data(p);
        BlockPos familiar = Settings.ADAPT.get() && !cat && !friend && cue != ROOF
                && level.dimension().location().toString().equals(memory.getString("region"))
                ? Memory.familiar(memory,p.blockPosition(),cue==MINE) : null;
        for (int i = 0; i < (window == null ? 18 : 1); i++) {
            double distance = cue == SILHOUETTE ? 15 + v.random.nextInt(9) : 4 + v.random.nextInt(day < 3 ? 5 : 10);
            if (friend) distance = 2.8+v.random.nextDouble()*3;
            Vec3 direction = Vec3.directionFromRotation(0, p.getYRot() + (i < 8 ? v.random.nextInt(88)-44 : v.random.nextInt(360)));
            if (cue == MINE || day >= 4 && i < 4) direction = direction.reverse();
            BlockPos spot = window != null ? window : BlockPos.containing(p.position().add(direction.scale(distance)));
            if (i == 0 && familiar != null && window == null) spot = familiar;
            if (!level.hasChunkAt(spot) || !level.getWorldBorder().isWithinBounds(spot)) continue;
            if (cue == ROOF) {
                if (!level.dimensionType().hasSkyLight()) continue;
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,spot.getX(),spot.getZ());
                if (y < p.getY()+3 || y > p.getY()+14) continue;
                spot = new BlockPos(spot.getX(),y,spot.getZ());
                if (!roof(level,spot.below())) continue;
            }
            if ((cue == GROVE || cue == SILHOUETTE && i < 12) && !nearTree(level, spot)) continue;
            for (int dy : HEIGHTS) {
                BlockPos feet = spot.above(dy);
                if (cue == ROOF && dy != 0 || cue == HOME && level.canSeeSky(feet)) continue;
                if (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
                        || !level.getFluidState(feet).isEmpty()) continue;
                v.moveTo(feet.getX()+.5, feet.getY(), feet.getZ()+.5, p.getYRot()+180, 0);
                if (!level.noCollision(v) || v.distanceToSqr(p) < 4 || window == null && cue != ROOF && (cat || friend || i > 2) && !p.hasLineOfSight(v)) continue;
                if (!level.addFreshEntity(v)) return null;
                if (!recording && (cue == QUESTION || cue == CAT && day <= 2)) v.speak(p);
                if (!recording && cue == HUNT) HUNT.send(p, feet, day);
                return v;
            }
        }
        return null;
    }

    static boolean roof(Level level,BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.is(BlockTags.PLANKS) || state.is(BlockTags.SLABS) || state.is(BlockTags.STAIRS)
                || state.is(net.minecraft.world.level.block.Blocks.STONE_BRICKS)
                || state.is(net.minecraft.world.level.block.Blocks.BRICKS) || state.is(net.minecraft.world.level.block.Blocks.COBBLESTONE);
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
        if (player instanceof ServerPlayer p && participant(p) && tickCount >= nextLine) {
            if (memory) {
                nextLine=tickCount+70;
                Origins.message(p,outcome>0?"out"+(outcome-1)+"b":craude()?"warn":"cat");
                return InteractionResult.SUCCESS;
            }
            if (Investigation.testimony(p,craude())) {
                greeting=tickCount+40;
                nextLine=tickCount+90;
                return InteractionResult.SUCCESS;
            }
            if (craude()) {
                greeting=tickCount+40;
                nextLine=tickCount+90;
                p.sendSystemMessage(Component.translatable("thexerex.note."+random.nextInt(3)));
                return InteractionResult.SUCCESS;
            }
            speak(p);
            if (day() >= 3) startled = true;
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource damage, float amount) {
        if (damage.getEntity() instanceof Player p && participant(p)) startled = true;
        return super.hurt(damage, amount);
    }

    private void vanish() {
        ((ServerLevel)level()).sendParticles(TheXerex.ASH.get(), getX(), getY()+1, getZ(), 10, .24,.55,.24,.025);
        discard();
    }

    private void act(int pose) { entityData.set(POSE,pose); }

    private void companionAI(ServerPlayer p, Visitor cat, Visitor x) {
        if (!Settings.COMPANION.get()) { discard(); return; }
        if (!Settings.CORRUPT.get()) entityData.set(LOST,false);
        if (vanishAt>0) {
            if (tickCount>=vanishAt) vanish();
            return;
        }
        boolean fear = x!=null && distanceToSqr(x)<225;
        if (tickCount >= lifespan-18 && level().getGameTime() >= performingUntil || fear && warned && distanceToSqr(x)<20 && tickCount>greeting) {
            act(10);
            vanishAt = tickCount+15;
            return;
        }
        if (lost() && tickCount%15==0) ((ServerLevel)level()).sendParticles(TheXerex.EMBER.get(),
                getX(),getY()+.7,getZ(),2,.2,.12,.2,.01);
        if (fear || encounter==VIGIL || p.getPersistentData().contains(Recording.ACTIVE) || distanceToSqr(p)<=10)
            getNavigation().stop();
        if (fear) {
            if (!warned) {
                if (!lost() && x.copyId()>=0 && audience!=null) {
                    for (int id:audience) { var q=member(id); if (q!=null) Party.warn(q,"copy"); }
                } else if (!lost()) p.sendSystemMessage(Component.translatable("thexerex.note.3"));
                warned = true;
                greeting = tickCount+45;
            }
            getLookControl().setLookAt(x,60,45);
            act(lost() ? 11 : 8);
            return;
        }
        if (cat != null) getLookControl().setLookAt(cat,50,45);
        var line = Recording.line(p);
        if (line != null) { act(lost() ? 11 : line.gato() ? 7 : 9); return; }
        if (encounter == VIGIL || p.getPersistentData().contains(Recording.ACTIVE)) { act(4); return; }
        if (tickCount<greeting) { act(6); return; }
        if (lost() && tickCount%90<40) {
            act(11);
            if (tickCount%90==5) hideFrom(p);
            return;
        }
        double dist = distanceToSqr(p);
        if (dist>10 && tickCount%160<125) {
            boolean run = dist>68;
            navigate(p,run ? 1.16 : .64);
            act(run ? 2 : 1);
        } else if (tickCount%140<15) {
            if (onGround() && tickCount%140==5) getJumpControl().jump();
            act(3);
        } else act(cat!=null ? 7 : tickCount%100 < 40 ? 5 : 0);
    }

    @Override protected void customServerAiStep() {
        if (tickCount % 5 != 0) return;
        if (witness == null || !(level().getEntity(ownerId) instanceof ServerPlayer host)
                || !host.isAlive() || host.isSpectator() || tickCount > lifespan || distanceToSqr(host)>2500
                || audience!=null && (!Settings.GROUP.get() || Settings.PRESSURE.get()==0 || member(ownerId)==null)) {
            vanish();
            return;
        }
        var p=audience==null || craude() ? host : chooseTarget(host);
        getLookControl().setLookAt(p, 45, 40);
        Visitor cat=actor(catId), friend=actor(friendId), x=actor(xId);
        if (tickCount%20==0) for (Visitor other : near(host)) {
            if (other==this) continue;
            if (other.craude()) friend=other;
            else if (other.xerex()) x=other;
            else cat=other;
        }
        friendId=friend==null?-1:friend.getId();
        catId=cat==null?-1:cat.getId();
        xId=x==null?-1:x.getId();
        if (memory && playback(p,friend,cat,x)) return;
        if (craude()) { companionAI(p,cat,x); return; }
        if (copyId()<0 && friend!=null && (!xerex() || !isAggressive()) && (xerex() || tickCount%160<80 || p.getPersistentData().contains(Recording.ACTIVE))) {
            getLookControl().setLookAt(friend,55,35);
            if (encounter==SEARCH && tickCount<110 && distanceToSqr(friend)>6 && tickCount%20==0) getNavigation().moveTo(friend,.67);
        } else if (xerex() && cat!=null && !isAggressive()) getLookControl().setLookAt(cat,55,40);
        if (p.getPersistentData().contains(Recording.ACTIVE) || encounter==SEARCH && tickCount<110) {
            if (encounter!=SEARCH || tickCount>=110) getNavigation().stop();
            setAggressive(false);
            setSprinting(false);
            return;
        }
        boolean facing = p.getLookAngle().dot(getEyePosition().subtract(p.getEyePosition()).normalize()) > .93;
        boolean visible = (facing || distanceToSqr(p) < 5) && hasLineOfSight(p);
        boolean watched = facing && visible;
        gaze = watched ? gaze + 5 : 0;
        if (copyId()>=0) { mimic(p); return; }
        if (encounter == WINDOW || encounter == SILHOUETTE || encounter == ROOF || encounter == DOOR || encounter == GROVE) {
            if (level().getGameTime() >= performingUntil && (gaze >= 20 || distanceToSqr(p) < 9)) vanish();
            return;
        }
        boolean hostile = (audience==null || Settings.CHASE.get() && Party.day(p)>=4) && (!story || Settings.STORY_FEAR.get()>0) && Settings.PURSUIT.get()>0 && day() >= 4 && !p.isCreative() && level().getDifficulty() != Difficulty.PEACEFUL;
        if (!hostile && (startled || day() >= 3 && gaze >= 35 && level().getGameTime() >= performingUntil)) {
            vanish();
            return;
        }
        if (tickCount % 10 != 0) return;
        double dist = distanceToSqr(p);
        if (tickCount < hidingUntil && !startled) return;
        if (!origins() && xerex() && watched && dist > 7 && (gaze < 45 || encounter != HUNT)) {
            getNavigation().stop();
            if (gaze>80 && random.nextBoolean()) vanish();
            return;
        }
        if (tickCount<resumeAt) return;
        if (xerex() && !watched && !isAggressive() && dist>30 && dist<196 && tickCount%80==0
                && random.nextFloat()<.28f && hideFrom(p)) {
            hidingUntil=tickCount+60;
            return;
        }
        if (hostile && tickCount > 65 && pursueUntil <= tickCount && tickCount % 40 == 0) {
            int darkness = Progress.data(p).getInt("dark");
            double chance = .12 + Math.min(day()-4, 6)*.045 + darkness*.002
                    + (level().isNight() ? .12 : 0) + (p.isSprinting() ? .15 : 0);
            chance += Memory.pressure(Progress.data(p),level().isNight());
            if (origins()) chance*=Settings.LATE.get()*(outcome<0?Settings.TRIAL.get()*2:1.25);
            if (story) chance *= Settings.STORY_FEAR.get();
            if (random.nextDouble() < Settings.PURSUIT.get() * (startled || encounter == HUNT ? 1 : chance * Settings.INTENSITY.get())) {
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
        if (chasing && dist>16 && tickCount%40==0 && random.nextFloat()<.22f) {
            resumeAt=tickCount+60+random.nextInt(80);
            pursueUntil=resumeAt+120;
            setAggressive(false);
            getNavigation().stop();
            return;
        }
        if (chasing) {
            if (p.isSprinting() && Settings.ADAPT.get() && tickCount%20==0) {
                var tag=Progress.data(p);
                tag.putInt("flight",Math.min(20,tag.getInt("flight")+2));
            }
            if (dist < 5 && visible && tickCount >= nextAttack) {
                nextAttack = tickCount + 34;
                p.hurt(damageSources().mobAttack(this), (float)((xerex() ? 4 : 3) * Settings.DIFFICULTY.get()));
                if (!triedScare && day() >= 5 && random.nextDouble() < Settings.SCARES.get()) {
                    if (origins()) SCARE.send(p,blockPosition(),audience==null?24:25);
                    else if (audience!=null) Party.pulse(p,SCARE,blockPosition(),xerex()?0:1,false);
                    else SCARE.send(p, blockPosition(), (story?12:0) + (xerex()?0:1) + (watched ? 0 : 3));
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
                state.setAndContinue(craude() ? ACTS[entityData.get(POSE)] : isAggressive() ? CHASE : isSprinting() ? RUN : state.isMoving() ? WALK : WATCH)));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
