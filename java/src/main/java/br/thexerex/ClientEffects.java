package br.thexerex;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import static br.thexerex.Cue.*;

@Mod.EventBusSubscriber(modid = TheXerex.ID, value = Dist.CLIENT)
public final class ClientEffects {
    private static int silence, distortion, flicker, scare, glimpse, sign, disconnect;
    private static BlockPos signAt;
    private static int echo, knocks, moon, shade, shock;
    private static net.minecraft.client.multiplayer.ClientLevel scene;
    private static final String[] FACES = {"face","cat_shock","craude_shock"};

    private static Party.Pulse pending;
    private static long scheduled,lastPulse;
    private static Visitor phantom;
    private static int linger;

    @SubscribeEvent
    public static void drawn(RenderPlayerEvent.Post event) {
        if (event.getEntity() instanceof net.minecraft.client.player.AbstractClientPlayer p) DoubleRenderer.remember(p);
    }

    static void schedule(Party.Pulse pulse) {
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null || mc.player.getId()!=pulse.listener() || !mc.player.isAlive()) return;
        if (scene!=mc.level) { resetEffects(); scene=mc.level; }
        if (pulse.time()<=lastPulse || !Recording.timely(scene.getGameTime(),pulse.time())) return;
        lastPulse=pulse.time();
        var info=mc.player.connection.getPlayerInfo(mc.player.getUUID());
        scheduled=lastPulse-(info==null?0:Recording.latencyTicks(info.getLatency()));
        pending=pulse;
    }

    private static void perform(Party.Pulse pulse) {
        var p=Minecraft.getInstance().player;
        if (p==null || p.isSpectator() || p.getId()!=pulse.listener() || VoicePlayer.playing()
                || pulse.privateOnly() && !Settings.PHANTOMS.get() || pulse.cue()==SCARE && !Settings.PARTY_JUMPS.get()) return;
        if (pulse.cue()==SHADOW && pulse.privateOnly()) {
            if (!Settings.DISTORT.get() || Settings.ATMOSPHERE.get()==0) return;
            var spot=p.position().add(Vec3.directionFromRotation(0,p.getYRot()+23).scale(5));
            if (!scene.hasChunkAt(BlockPos.containing(spot))) return;
            phantom=(pulse.phase()==2?TheXerex.CRAUDE:TheXerex.XEREX).get().create(scene);
            if (phantom==null) return;
            phantom.moveTo(spot.x,spot.y,spot.z,p.getYRot()+180,0);
            phantom.yBodyRot=phantom.yBodyRotO=phantom.yHeadRot=phantom.yHeadRotO=p.getYRot()+180;
            linger=34;
        } else receive(new Signal(pulse.cue(),pulse.at(),pulse.phase()));
    }

    // Render only. The apparition never enters the entity list, collision or interaction lookup.
    @SubscribeEvent
    public static void apparition(RenderLevelStageEvent event) {
        if (phantom==null || event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc=Minecraft.getInstance();
        if (mc.level!=scene) return;
        var pos=phantom.position().subtract(event.getCamera().getPosition());
        var buffers=mc.renderBuffers().bufferSource();
        mc.getEntityRenderDispatcher().render(phantom,pos.x,pos.y,pos.z,phantom.getYRot(),event.getPartialTick(),
                event.getPoseStack(),buffers,mc.getEntityRenderDispatcher().getPackedLightCoords(phantom,event.getPartialTick()));
        buffers.endBatch();
    }

    private static void play(String sound, BlockPos pos, float pitch) {
        var mc = Minecraft.getInstance();
        var registered = ForgeRegistries.SOUND_EVENTS.getValue(TheXerex.id(sound));
        float volume = (float)(Settings.VOLUME.get()*Settings.ATMOSPHERE.get());
        if (registered!=null && mc.player!=null && volume>0) mc.getSoundManager().play(
                new SimpleSoundInstance(registered,SoundSource.HOSTILE,volume,pitch,mc.player.getRandom(),pos));
    }

    static void dim() {
        if (Settings.LIGHT.get() && Settings.ATMOSPHERE.get()>0) flicker=38;
    }

    static void receive(Signal signal) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (scene!=mc.level) { resetEffects(); scene=mc.level; }
        Cue cue = signal.cue();
        if (cue==SCARE && signal.phase()>=24) {
            if (!Settings.ORIGIN_JUMPS.get() || signal.phase()==25 && !Settings.PARTY_JUMPS.get()) return;
            signal=new Signal(cue,signal.at(),0);
        } else if (cue==SCARE && signal.phase()>=12) {
            if (!Settings.STORY_JUMPS.get()) return;
            signal=new Signal(cue,signal.at(),signal.phase()-12);
        }
        if (VoicePlayer.playing() && (cue.audio || cue == SILENCE || cue == DISCONNECT || cue==SHOCK || cue==CROSS || cue==TRAIL)) return;
        if ((cue == SCARE || cue == GLIMPSE || cue == SHOCK) && !Settings.JUMPS.get()) return;
        if (cue == CAVERN || cue == BLACKOUT || cue == STORM) {
            play(cue.key(), signal.at(),1);
        } else if (cue != SCARE && cue.audio && Settings.VOLUME.get() > 0) {
            var sound = ForgeRegistries.SOUND_EVENTS.getValue(TheXerex.id(cue.key()));
            var pos = signal.at();
            if (sound != null) mc.getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.HOSTILE,
                    Settings.VOLUME.get().floatValue(), .93f + mc.player.getRandom().nextFloat()*.14f,
                    mc.player.getRandom(), pos));
        }
        switch (cue) {
            case CRAUDE -> mc.player.sendSystemMessage(Component.translatable("thexerex.craude." + signal.phase()));
            case STORAGE -> mc.player.displayClientMessage(Component.translatable("thexerex.storage"), true);
            case SCARE, SHOCK -> {
                shock=signal.phase()%3;
                play(shock==0 ? "scare" : FACES[shock],signal.at(),.94f+mc.player.getRandom().nextFloat()*.12f);
                if (signal.phase()<3) scare=14;
                else if (signal.phase()<6) glimpse=10;
            }
            case TRAIL -> echo=90;
            case CROSS -> knocks=64;
            case SHADOW -> { if (Settings.DISTORT.get()) shade=signal.phase()==1?45:27; }
            case MOON -> { if (Settings.LIGHT.get() && Settings.ATMOSPHERE.get()>0) moon=420; }
            case VANISH -> play("rift",signal.at(),.93f);
            case BLACKOUT -> { if (Settings.LIGHT.get()) flicker=51; }
            case GLIMPSE -> { shock=0; glimpse=10; }
            case DISTORT -> { if (Settings.DISTORT.get()) distortion = 85; }
            case FLICKER -> { if (Settings.LIGHT.get()) flicker = 51; }
            case DISCONNECT -> disconnect = 45;
            case SIGN -> {
                sign = 290;
                signAt = signal.at();
            }
            case SILENCE -> {
                silence = 100;
                mc.getSoundManager().stop(null, SoundSource.AMBIENT);
                mc.getSoundManager().stop(null, SoundSource.MUSIC);
            }
            default -> {}
        }
    }

    @SubscribeEvent
    public static void quiet(PlaySoundEvent event) {
        if (silence > 0 && !(event.getOriginalSound() instanceof VoicePlayer)
                && event.getOriginalSound().getSource() != SoundSource.MASTER) event.setSound(null);
    }

    @SubscribeEvent
    public static void leave(ClientPlayerNetworkEvent.LoggingOut event) { reset(); }

    static void reset() {
        OriginScreen.stopAmbience();
        VoicePlayer.reset();
        resetEffects();
    }

    private static void resetEffects() {
        scene = null;
        phantom=null;
        pending=null;
        lastPulse=Long.MIN_VALUE;
        echo = knocks = moon = shade = shock = 0;
        silence = distortion = flicker = scare = glimpse = sign = disconnect = 0;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || Minecraft.getInstance().isPaused()) return;
        var mc = Minecraft.getInstance();
        if (mc.player==null || !mc.player.isAlive() || scene!=null && mc.level!=scene) OriginScreen.stopAmbience();
        while (ClientModels.FILE.consumeClick()) {
            if (mc.player!=null && mc.screen==null)
                TheXerex.CHANNEL.sendToServer(new Investigation.Request(Investigation.ARCHIVE,BlockPos.ZERO,""));
        }
        while (ClientModels.MENU.consumeClick()) {
            if (mc.player != null && mc.screen == null) mc.setScreen(new HorrorScreen(null));
        }
        if (scene!=null && (mc.level!=scene || mc.player==null || !mc.player.isAlive())) resetEffects();
        if (pending!=null && scene.getGameTime()>=scheduled) {
            if (Recording.timely(scene.getGameTime(),pending.time())) perform(pending);
            pending=null;
        }
        if (phantom!=null) {
            phantom.tickCount++;
            if (--linger<=0) phantom=null;
        }
        if (moon>0) moon--;
        if (shade>0) shade--;
        if (VoicePlayer.playing()) echo=knocks=0;
        if (echo>0 && --echo%23==0 && mc.player!=null) {
            Vec3 back=Vec3.directionFromRotation(0,mc.player.getYRot()).scale(-2);
            play("steps",BlockPos.containing(mc.player.position().add(back)),.88f+echo*.002f);
        }
        if (knocks>0 && --knocks%28==0 && mc.player!=null) {
            Vec3 side=Vec3.directionFromRotation(0,mc.player.getYRot()+(knocks==28 ? 90 : -90)).scale(4);
            play("knock",BlockPos.containing(mc.player.position().add(side)),.8f+knocks*.006f);
        }
        if (silence > 0) silence--;
        if (distortion > 0) distortion--;
        if (flicker > 0) flicker--;
        if (scare > 0) scare--;
        if (glimpse > 0) glimpse--;
        if (disconnect > 0) disconnect--;
        if (sign > 0) sign--;
    }

    @SubscribeEvent
    public static void tilt(ViewportEvent.ComputeCameraAngles e) {
        if (distortion > 0) e.setRoll(e.getRoll() + (float)Math.sin(distortion * .21) * distortion / 18);
    }

    @SubscribeEvent
    public static void overlay(RenderGuiEvent.Post event) {
        if (flicker + distortion + disconnect + scare + glimpse + shade == 0 && !VoicePlayer.playing()) return;
        var g = event.getGuiGraphics();
        var mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        float accent = VoicePlayer.accent();
        if (accent > 0 && Settings.EFFECTS.get() && Settings.DISTORT.get()) {
            int edge = (int)(accent * w * .06);
            g.fill(0,0,edge,h,0x590e0306);
            g.fill(w-edge,0,w,h,0x590e0306);
        }
        var line = VoicePlayer.caption();
        if (line != null) {
            var text = Component.translatable("thexerex.voice." + line.key());
            var rows = mc.font.split(text, Math.max(40, w-24));
            int y = h - 62 - rows.size()*10;
            for (var row : rows) {
                int width = mc.font.width(row)/2;
                g.fill(w/2-width-4,y-1,w/2+width+4,y+9,0xd20e090d);
                g.drawCenteredString(mc.font, row, w/2,y,line.gato() ? 0xffcea4 : 0xe0e5ef);
                y += 10;
            }
        }
        if (flicker > 0) {
            double wave = Math.sin(flicker * .18);
            int alpha = (int)(wave*wave * (Settings.INTENSE.get() ? 195 : 95));
            g.fill(0,0,w,h,alpha << 24);
            if (Settings.FLASH.get() && flicker == 24) g.fill(0,0,w,h,0x45ffceb0);
        }
        if (distortion > 0) {
            for (int y = distortion % 5; y < h; y += 5) g.fill(0,y,w,y+1,0x46260010);
            g.fill(0,h*distortion/85,w,h*distortion/85+4,0x452b999f);
        }
        if (disconnect > 0) {
            g.fill(0,0,w,h,0xeb140f11);
            g.drawCenteredString(mc.font, Component.translatable("thexerex.lost"), w/2,h/2-14,0xffffff);
            g.drawCenteredString(mc.font, Component.translatable("thexerex.reason"), w/2,h/2+4,0xc38b7c);
        }
        if (shade>0 && Settings.ATMOSPHERE.get()>0) {
            int x=(w+h/2)*shade/45-h/2;
            RenderSystem.enableBlend();
            g.setColor(1,1,1,Settings.ATMOSPHERE.get().floatValue()*.64f);
            g.blit(TheXerex.id("textures/gui/shadow.png"),x,h/5,h/2,h,0,0,256,256,256,256);
            g.setColor(1,1,1,1);
            RenderSystem.disableBlend();
        }
        if (Settings.JUMPS.get() && (scare > 0 || glimpse > 0)) {
            int size = scare > 0 ? h * (44 - scare) / 28 : h / 2;
            if (scare > 0) g.fill(0,0,w,h,0xff080609);
            RenderSystem.enableBlend();
            g.blit(TheXerex.id("textures/gui/"+FACES[shock]+".png"), scare > 0 ? (w-size)/2 : w-size*2/3,
                    (h-size)/2, size,size,0,0,256,256,256,256);
            RenderSystem.disableBlend();
        }
    }

    @SubscribeEvent
    public static void sky(RenderLevelStageEvent e) {
        if (moon<=0 || !Settings.LIGHT.get() || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_SKY) return;
        var mc=Minecraft.getInstance();
        if (mc.level==null || !mc.level.isNight()) return;
        double angle=mc.level.getSunAngle(e.getPartialTick());
        var stack=e.getPoseStack();
        stack.pushPose();
        stack.translate(64*Math.sin(angle),-64*Math.cos(angle),0);
        stack.mulPose(e.getCamera().rotation());
        var buffers=mc.renderBuffers().bufferSource();
        var type=net.minecraft.client.renderer.RenderType.entityTranslucent(TheXerex.id("textures/gui/moon.png"));
        var v=buffers.getBuffer(type);
        int alpha=(int)(Math.min(1,Math.min(moon,420-moon)/30.)*255*Settings.ATMOSPHERE.get());
        for (int i=0;i<4;i++) {
            int u=i==1 || i==2 ? 1:0, y=i<2 ? 1:0;
            v.vertex(stack.last().pose(),(u*2-1)*13,(1-y*2)*13,0).color(255,255,255,alpha)
                    .uv(u,y).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                    .normal(stack.last().normal(),0,0,1).endVertex();
        }
        buffers.endBatch(type);
        stack.popPose();
    }

    // A world-space inscription. No fake block updates or changes to collision.
    @SubscribeEvent
    public static void sign(RenderLevelStageEvent e) {
        if (sign <= 0 || e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Vec3 pos = Vec3.atCenterOf(signAt).subtract(e.getCamera().getPosition());
        if (pos.lengthSqr() > 400) return;
        var mc = Minecraft.getInstance();
        var stack = e.getPoseStack();
        stack.pushPose();
        stack.translate(pos.x,pos.y+.55,pos.z);
        stack.mulPose(e.getCamera().rotation());
        var buffers = mc.renderBuffers().bufferSource();
        stack.pushPose();
        stack.translate(-.05,-1.05,-.04);
        stack.scale(.1f,1.05f,.08f);
        mc.getBlockRenderer().renderSingleBlock(Blocks.DARK_OAK_PLANKS.defaultBlockState(), stack, buffers,
                0x00a000a0, OverlayTexture.NO_OVERLAY);
        stack.popPose();
        stack.pushPose();
        stack.translate(-.85,-.27,-.06);
        stack.scale(1.7f,.54f,.12f);
        mc.getBlockRenderer().renderSingleBlock(Blocks.SPRUCE_PLANKS.defaultBlockState(), stack, buffers,
                0x00a000a0, OverlayTexture.NO_OVERLAY);
        stack.popPose();
        buffers.endBatch();
        stack.translate(0,.068,0);
        stack.scale(-.014f,-.014f,.014f);
        var text = Component.translatable("thexerex.sign");
        mc.font.drawInBatch(text, -mc.font.width(text)*.5f, 0, 0xfffecfa9, false,
                stack.last().pose(),buffers,Font.DisplayMode.SEE_THROUGH,0x660e0a0b,LightTexture.FULL_BRIGHT);
        buffers.endBatch();
        stack.popPose();
    }
}
