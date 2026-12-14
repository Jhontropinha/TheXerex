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

    static void receive(Signal signal) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        Cue cue = signal.cue();
        if (VoicePlayer.playing() && (cue.audio || cue == SILENCE || cue == DISCONNECT)) return;
        if ((cue == SCARE || cue == GLIMPSE) && !Settings.JUMPS.get()) return;
        if (cue.audio && Settings.VOLUME.get() > 0) {
            var sound = ForgeRegistries.SOUND_EVENTS.getValue(TheXerex.id(cue.key()));
            var pos = cue == SCARE ? mc.player.blockPosition() : signal.at();
            if (sound != null) mc.getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.HOSTILE,
                    Settings.VOLUME.get().floatValue(), .93f + mc.player.getRandom().nextFloat()*.14f,
                    mc.player.getRandom(), pos));
        }
        switch (cue) {
            case CRAUDE -> mc.player.sendSystemMessage(Component.translatable("thexerex.craude." + signal.phase()));
            case STORAGE -> mc.player.displayClientMessage(Component.translatable("thexerex.storage"), true);
            case SCARE -> scare = 14;
            case GLIMPSE -> glimpse = 10;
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
        VoicePlayer.reset();
        silence = distortion = flicker = scare = glimpse = sign = disconnect = 0;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || Minecraft.getInstance().isPaused()) return;
        var mc = Minecraft.getInstance();
        while (ClientModels.MENU.consumeClick()) {
            if (mc.player != null && mc.screen == null) mc.setScreen(new HorrorScreen(null));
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
        if (flicker + distortion + disconnect + scare + glimpse == 0 && !VoicePlayer.playing()) return;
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
        if (scare > 0 || glimpse > 0) {
            int size = scare > 0 ? h * (44 - scare) / 28 : h / 2;
            if (scare > 0) g.fill(0,0,w,h,0xff080609);
            RenderSystem.enableBlend();
            g.blit(TheXerex.id("textures/gui/face.png"), scare > 0 ? (w-size)/2 : w-size*2/3,
                    (h-size)/2, size,size,0,0,256,256,256,256);
            RenderSystem.disableBlend();
        }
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
