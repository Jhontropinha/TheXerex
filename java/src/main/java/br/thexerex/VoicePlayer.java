package br.thexerex;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;

@Mod.EventBusSubscriber(modid = TheXerex.ID, value = Dist.CLIENT)
public final class VoicePlayer extends AbstractTickableSoundInstance {
    private static VoicePlayer current;
    private final Recording.Start signal;
    private final ClientLevel world;
    private final long playAt;
    private static long lastStart = Long.MIN_VALUE;
    private volatile int channel;
    private boolean started;
    private int ms;
    private VoiceTrack.Line line;

    private VoicePlayer(Recording.Start signal, ClientLevel level, boolean spatial) {
        super((signal.clip() >= 0 ? TheXerex.CLIPS.get(signal.clip()) : !spatial ? TheXerex.VOICE : signal.cave() ? TheXerex.CAVE : TheXerex.POSITIONAL).get(),
                SoundSource.VOICE, RandomSource.create());
        this.signal = signal;
        world = level;
        var mc = Minecraft.getInstance();
        var info = mc.player.connection.getPlayerInfo(mc.player.getUUID());
        playAt = signal.tick() - (info == null ? 0 : Recording.latencyTicks(info.getLatency()));
        relative = !spatial;
        attenuation = spatial ? Attenuation.LINEAR : Attenuation.NONE;
        if (spatial) position(Vec3.atCenterOf(signal.at()));
        tick();
    }

    static void queue(Recording.Start signal) {
        var mc = Minecraft.getInstance();
        if (signal.clip() < -1 || signal.clip() >= VoiceTrack.LINES.length || signal.clip() >= 0 && !Settings.LISTEN.get()) return;
        if (mc.player == null || !mc.player.isAlive() || signal.tick() <= lastStart) return;
        var level = mc.level;
        if (level == null || current != null || !Settings.VOICE.get()) return;
        if (!Recording.timely(level.getGameTime(), signal.tick())) return;
        OriginScreen.stopAmbience();
        lastStart = signal.tick();
        current = new VoicePlayer(signal, level, Settings.SPATIAL.get());
    }

    static boolean playing() { return current != null; }

    static void cancel(long tick) {
        if (current != null && current.signal.tick() == tick) clear();
    }

    static void reset() {
        clear();
        lastStart = Long.MIN_VALUE;
    }

    static void clear() {
        if (current == null) return;
        current.stop();
        if (current.started) Minecraft.getInstance().getSoundManager().stop(current);
        current = null;
    }

    @SubscribeEvent
    public static void update(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || current == null) return;
        var mc = Minecraft.getInstance();
        if (mc.level != current.world || mc.player == null || !mc.player.isAlive() || mc.player.isSpectator() || !Settings.VOICE.get() || current.signal.clip() >= 0 && !Settings.LISTEN.get()) {
            clear();
            return;
        }
        if (mc.isPaused()) return;
        if (current.started) {
            if (!mc.getSoundManager().isActive(current)) clear();
        } else if (mc.level.getGameTime() >= current.playAt) {
            current.started = true;
            mc.getSoundManager().play(current);
        }
    }

    @SubscribeEvent
    public static void source(PlaySoundSourceEvent event) {
        if (event.getSound() instanceof VoicePlayer voice) voice.channel = event.getChannel().source;
    }

    // Static Vorbis buffer: AL_SAMPLE_OFFSET is absolute, including after pause/resume.
    @SubscribeEvent
    public static void sample(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || current == null) return;
        if (Minecraft.getInstance().isPaused()) return;
        int source = current.channel;
        if (source == 0 || !AL10.alIsSource(source)) return;
        int sample = AL10.alGetSourcei(source, AL11.AL_SAMPLE_OFFSET);
        if (sample < 0 || sample >= Recording.SAMPLES) return;
        int ms = (int)(sample * 1000L / 44100);
        if (current.signal.clip() >= 0) {
            var clip=VoiceTrack.LINES[current.signal.clip()];
            ms=Math.min(clip.to()-1,ms+clip.from());
        }
        if (ms < current.ms) return;
        current.ms = ms;
        current.line = VoiceTrack.at(current.ms);
    }

    private void position(Vec3 pos) {
        x = pos.x;
        y = pos.y;
        z = pos.z;
    }

    @Override public void tick() {
        volume = (float)(Settings.VOLUME.get() * Settings.VOICE_VOLUME.get());
        if (!relative && signal.actor() >= 0 && world.getEntity(signal.actor()) instanceof Visitor v) {
            position(v.getEyePosition());
        }
    }

    static VoiceTrack.Line caption() {
        return current != null && Settings.CAPTIONS.get() ? current.line : null;
    }

    static float mouth(Visitor entity) {
        if (current == null || current.line == null || !current.line.gato()
                || entity.getId() != current.signal.actor() || !Settings.SYNC.get()) return 0;
        return VoiceTrack.energy(current.ms);
    }

    static void answer(Visitor v, software.bernie.geckolib.cache.object.GeoBone head) {
        if (current == null || !Settings.SYNC.get() || current.line == null || v.getId() != current.signal.craude()) return;
        float power = VoiceTrack.energy(current.ms);
        float tilt = current.line.gato() ? -.25f * accent() : .34f*power;
        head.setRotX(head.getRotX() + (v.lost() ? -tilt : tilt));
        head.setRotZ(head.getRotZ() + power*(v.lost() ? .23f : .06f));
    }

    static float accent() {
        if (current == null || current.line == null || current.line.peak() == 0) return 0;
        return Math.max(0, 1 - Math.abs(current.ms - current.line.peak()) / 180f);
    }

    static void animate(Visitor v, software.bernie.geckolib.cache.object.GeoBone head,
                        software.bernie.geckolib.cache.object.GeoBone jaw) {
        if (!v.xerex()) {
            float open = mouth(v);
            jaw.setScaleX(v.day() < 5 ? 1 + 2.8f * open : 1);
            jaw.setScaleY(v.day() < 5 ? 1 + 1.35f * open : 1);
            jaw.setPosY(v.day() >= 5 ? -2.4f * open : 0);
            jaw.setRotX(v.day() >= 5 ? -.38f * open : 0);
        }
        if (current == null || !Settings.SYNC.get() || current.line == null) return;
        if (v.getId() == current.signal.actor()) {
            head.setRotX(head.getRotX() - mouth(v) * .22f - accent() * .31f);
            if (!current.line.gato()) head.setRotY(head.getRotY() + VoiceTrack.energy(current.ms) * .24f);
        } else if (v.xerex() && v.blockPosition().closerThan(current.signal.at(), 40)) {
            head.setRotX(head.getRotX() + accent() * .62f);
        }
    }
}
