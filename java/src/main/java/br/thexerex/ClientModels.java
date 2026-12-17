package br.thexerex;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@Mod.EventBusSubscriber(modid = TheXerex.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModels {
    static final net.minecraft.client.KeyMapping MENU = new net.minecraft.client.KeyMapping(
            "thexerex.menu.open", org.lwjgl.glfw.GLFW.GLFW_KEY_X, "key.categories.misc");

    static final net.minecraft.client.KeyMapping FILE = new net.minecraft.client.KeyMapping(
            "thexerex.case.file", org.lwjgl.glfw.GLFW.GLFW_KEY_J, "key.categories.misc");

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) { event.register(MENU); event.register(FILE); }

    @SubscribeEvent
    public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(
                net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory(HorrorScreen::new));
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TheXerex.CRAUDE.get(), Renderer::new);
        event.registerEntityRenderer(TheXerex.GATO.get(), Renderer::new);
        event.registerEntityRenderer(TheXerex.XEREX.get(), Renderer::new);
    }

    private static final class Renderer extends GeoEntityRenderer<Visitor> {
        private final EntityRendererProvider.Context context;
        private DoubleRenderer slim,regular;
        Renderer(EntityRendererProvider.Context ctx) {
            super(ctx, new Model());
            context=ctx;
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
        @Override public void render(Visitor v,float yaw,float delta,com.mojang.blaze3d.vertex.PoseStack pose,
                                     net.minecraft.client.renderer.MultiBufferSource buffers,int light) {
            if (v.copyId()<0) { super.render(v,yaw,delta,pose,buffers,light); return; }
            var skin=DoubleRenderer.look(v);
            boolean small=skin!=null && skin.slim();
            if (small && slim==null) slim=new DoubleRenderer(context,true);
            if (!small && regular==null) regular=new DoubleRenderer(context,false);
            (small?slim:regular).render(v,yaw,delta,pose,buffers,light);
        }
    }

    private static final class Model extends DefaultedEntityGeoModel<Visitor> {
        Model() { super(TheXerex.id("visitor"), true); }
        @Override public void setCustomAnimations(Visitor v, long id,
                software.bernie.geckolib.core.animation.AnimationState<Visitor> state) {
            super.setCustomAnimations(v, id, state);
            var head = getBone("head").orElse(null);
            if (v.craude()) {
                if (head != null) VoicePlayer.answer(v, head);
                return;
            }
            var jaw = getBone("jaw").orElse(null);
            if (head != null && jaw != null) VoicePlayer.animate(v, head, jaw);
        }

        private String variant(Visitor v) {
            if (v.origins()) return "origins";
            if (v.craude()) return v.lost() ? "craude_lost" : "craude";
            if (v.xerex()) return v.day() == 2 ? "shadow" : "xerex";
            return v.day() >= 5 ? "hollow" : v.day() == 4 ? "cracked" : "gato";
        }
        @Override public ResourceLocation getTextureResource(Visitor v) {
            return TheXerex.id("textures/entity/" + variant(v) + ".png");
        }
        @Override public ResourceLocation getModelResource(Visitor v) {
            return TheXerex.id("geo/" + (v.xerex() && !v.origins() ? "xerex" : variant(v)) + ".geo.json");
        }
        @Override public ResourceLocation getAnimationResource(Visitor v) {
            return TheXerex.id("animations/" + (v.origins() ? "origins" : v.craude() ? "craude" : v.xerex() ? "xerex" : "gato") + ".animation.json");
        }
    }

    @SubscribeEvent
    public static void particles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(TheXerex.EMBER.get(), sprites -> (type, level, x,y,z,dx,dy,dz) ->
                new Ash(level, x,y,z,dx,dy,dz,sprites));
        event.registerSpriteSet(TheXerex.ASH.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                new Ash(level, x,y,z,dx,dy,dz,sprites));
    }

    private static final class Ash extends TextureSheetParticle {
        Ash(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level,x,y,z);
            pickSprite(sprites);
            xd = dx;
            yd = dy + .035;
            zd = dz;
            lifetime = 19 + random.nextInt(16);
            quadSize = .055f;
        }
        @Override public void tick() {
            super.tick();
            alpha = 1f - age / (float) lifetime;
            roll += .06f;
        }
        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    }
}
