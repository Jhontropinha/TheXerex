package br.thexerex;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.*;
import software.bernie.geckolib.GeckoLib;

@Mod(TheXerex.ID)
public final class TheXerex {
    public static final String ID = "thexerex";
    static ResourceLocation id(String path) { return new ResourceLocation(ID, path); }

    private static final DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES =
            DeferredRegister.create(ForgeRegistries.FEATURES, ID);
    static { FEATURES.register("ruins", Ruins::new); }
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    private static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, ID);
    static final RegistryObject<SimpleParticleType> ASH = PARTICLES.register("ash", () -> new SimpleParticleType(false));
    static final RegistryObject<SimpleParticleType> EMBER = PARTICLES.register("ember", () -> new SimpleParticleType(false));
    static final RegistryObject<EntityType<Visitor>> GATO = visitor("el_gato", 0.72f, 1.75f);
    static final RegistryObject<EntityType<Visitor>> XEREX = visitor("xerex", 0.64f, 1.95f);
    static final RegistryObject<EntityType<Visitor>> CRAUDE = visitor("craude", 1.04f, 1f);
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(id("whisper"), () -> "7", "7"::equals, "7"::equals);

    // Keep the original registrations first for worlds created with V1.0.0.
    static {
        for (Cue cue : Cue.values()) {
            if (cue.audio && cue.ordinal() <= Cue.SCARE.ordinal()) recording(cue.key());
        }
    }
    static final RegistryObject<SoundEvent> VOICE = recording("el_gato");
    static final RegistryObject<SoundEvent> POSITIONAL = recording("el_gato_3d");
    static final RegistryObject<SoundEvent> CAVE = recording("el_gato_cave");

    static {
        for (Cue cue : Cue.values()) if (cue.audio && cue.ordinal() > Cue.SCARE.ordinal()) recording(cue.key());
    }
    static final RegistryObject<SoundEvent> CAT_SHOCK = recording("cat_shock");
    static final RegistryObject<SoundEvent> CRAUDE_SHOCK = recording("craude_shock");
    static final RegistryObject<SoundEvent> RIFT = recording("rift");
    static final java.util.List<RegistryObject<SoundEvent>> CLIPS = java.util.Arrays.stream(VoiceTrack.LINES)
            .map(l -> recording("clip_" + l.key())).toList();

    static {
        for (int i=0;i<4;i++) recording("case_"+Ruins.NAMES[i]);
        recording("case_paper");
        recording("case_lock");
    }

    static RegistryObject<SoundEvent> recording(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id(name)));
    }

    private static RegistryObject<EntityType<Visitor>> visitor(String name, float width, float height) {
        return TYPES.register(name, () -> EntityType.Builder.<Visitor>of(Visitor::new, MobCategory.CREATURE)
                .sized(width, height).noSave().clientTrackingRange(6).build(id(name).toString()));
    }

    public TheXerex() {
        GeckoLib.initialize();
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        Investigation.ITEMS.register(bus);
        Origins.register();
        FEATURES.register(bus);
        TYPES.register(bus);
        SOUNDS.register(bus);
        PARTICLES.register(bus);
        bus.addListener(this::attributes);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Settings.COMMON);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, Settings.CLIENT);
        CHANNEL.messageBuilder(Cue.Signal.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((s, b) -> b.writeEnum(s.cue()).writeBlockPos(s.at()).writeByte(s.phase()))
                .decoder(b -> new Cue.Signal(b.readEnum(Cue.class), b.readBlockPos(), b.readUnsignedByte()))
                .consumerMainThread((s, ctx) -> ClientEffects.receive(s)).add();
        CHANNEL.messageBuilder(Recording.Start.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((s, b) -> {
                    b.writeLong(s.tick());
                    b.writeBlockPos(s.at());
                    b.writeInt(s.actor());
                    b.writeBoolean(s.cave());
                    b.writeByte(s.clip());
                    b.writeInt(s.craude());
                })
                .decoder(b -> new Recording.Start(b.readLong(), b.readBlockPos(), b.readInt(), b.readBoolean(), b.readByte(), b.readInt()))
                .consumerMainThread((s, ctx) -> VoicePlayer.queue(s)).add();
        CHANNEL.messageBuilder(Recording.Stop.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((s,b) -> b.writeLong(s.tick()))
                .decoder(b -> new Recording.Stop(b.readLong()))
                .consumerMainThread((s, ctx) -> VoicePlayer.cancel(s.tick())).add();
        CHANNEL.messageBuilder(Party.Pulse.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((s,b)->{ b.writeLong(s.time()).writeInt(s.listener()); b.writeEnum(s.cue()).writeBlockPos(s.at())
                        .writeByte(s.phase()).writeBoolean(s.privateOnly()); })
                .decoder(b->new Party.Pulse(b.readLong(),b.readInt(),b.readEnum(Cue.class),b.readBlockPos(),b.readUnsignedByte(),b.readBoolean()))
                .consumerMainThread((s,c)->ClientEffects.schedule(s)).add();
        Investigation.network();
        Origins.network();
        MinecraftForge.EVENT_BUS.register(new Origins());
        MinecraftForge.EVENT_BUS.register(new Investigation());
        MinecraftForge.EVENT_BUS.register(new Haunting());
    }

    private void attributes(EntityAttributeCreationEvent e) {
        for (var type : java.util.List.of(GATO, XEREX, CRAUDE)) {
            e.put(type.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 24)
                    .add(Attributes.MOVEMENT_SPEED, .28).add(Attributes.FOLLOW_RANGE, 42)
                    .add(Attributes.ATTACK_DAMAGE, 3).build());
        }
    }
}
