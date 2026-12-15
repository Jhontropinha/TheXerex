package br.thexerex;

import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.gametest.*;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder(TheXerex.ID)
@PrefixGameTestTemplate(false)
public class HauntingTests {
    @GameTest(template = "room")
    public static void fiveDays(GameTestHelper h) {
        CompoundTag t = new CompoundTag();
        for (int tick = 20; tick <= 96020; tick += 20) {
            int day = Progress.advance(t, tick, 1, true, false);
            h.assertTrue(day == 1 + tick / 24000, "day boundary " + tick);
        }
        h.assertTrue(t.getInt("dark") == 120, "darkness cap");
        h.assertTrue(Progress.cooldown(5,120,0,1,.5) < Progress.cooldown(1,0,0,1,.5), "tension");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void persistence(GameTestHelper h) {
        var player = h.makeMockSurvivalPlayer();
        var t = Progress.data(player);
        Progress.advance(t, 13000, 2, false, true);
        Progress.advance(t, 24000, 2, false, true);
        CompoundTag saved = player.saveWithoutId(new CompoundTag());
        var copy = h.makeMockSurvivalPlayer();
        h.assertTrue(Progress.data(copy).isEmpty(), "data isolation");
        copy.load(saved);
        var restored = Progress.data(copy);
        h.assertTrue(restored.getDouble("lived") == 22040, "saved time after sleep");
        restored.remove("clock");
        Progress.advance(restored, 200000, 1, false, false);
        h.assertTrue(restored.getDouble("lived") == 22060, "offline time");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void visitors(GameTestHelper h) {
        Visitor craude = h.spawn(TheXerex.CRAUDE.get(), 3,1,4);
        h.assertTrue(craude.craude() && !craude.xerex() && !craude.canSpeak(), "Craude mistaken for El Gato");
        Visitor cat = h.spawn(TheXerex.GATO.get(), 2,1,3);
        Visitor shadow = h.spawn(TheXerex.XEREX.get(), 4,1,3);
        h.assertTrue(!cat.xerex() && shadow.xerex(), "wrong registry type");
        h.assertTrue(cat.getAttributeValue(Attributes.MAX_HEALTH) == 24, "missing attributes");
        for (Cue c : Cue.values()) {
            if (c.audio) h.assertTrue(ForgeRegistries.SOUND_EVENTS.containsKey(TheXerex.id(c.key())), c.key());
        }
        h.runAfterDelay(15, () -> {
            h.assertTrue(cat.isRemoved() && shadow.isRemoved() && craude.isRemoved(), "orphan cleanup");
            h.succeed();
        });
    }

    @GameTest(template = "room")
    public static void recordingIntervals(GameTestHelper h) {
        var random = new java.util.Random(28);
        var delays = new java.util.HashSet<Integer>();
        for (int i = 0; i < 10000; i++) {
            double roll = random.nextDouble();
            int wait = Recording.interval(10, 25, 1, roll);
            delays.add(wait);
            h.assertTrue(wait >= 600 && wait <= 1500, "wait outside limits");
            h.assertTrue(wait == Recording.interval(25, 10, 1, roll), "inverted interval");
            h.assertTrue(wait >= Recording.interval(10, 25, 2, roll), "frequency");
        }
        h.assertTrue(delays.size() > 850, "no variation");
        var first = new CompoundTag();
        first.putInt("voiceAge", 599);
        first.putInt("voiceWait", 0);
        h.assertTrue(!Recording.ready(first, 10, 25), "shared cue too early");
        first.putInt("voiceAge", 600);
        h.assertTrue(Recording.ready(first, 10, 25), "lower bound");
        h.assertTrue(!Recording.ready(new CompoundTag(), 10, 25), "new player inherited an event");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void networkClock(GameTestHelper h) {
        h.assertTrue(Recording.latencyTicks(0) == 0 && Recording.latencyTicks(-10) == 0, "invalid ping");
        h.assertTrue(Recording.latencyTicks(400) == 4 && Recording.latencyTicks(4000) == 15, "ping cap");
        h.assertTrue(Recording.timely(1012, 1000) && !Recording.timely(1013, 1000), "late start");
        h.assertTrue(Recording.timely(970, 1000) && !Recording.timely(0, 1000), "wrong clock");
        var player = h.makeMockSurvivalPlayer();
        Progress.data(player).putInt("voiceAge", 730);
        Progress.data(player).putInt("voiceWait", 93);
        var copy = h.makeMockSurvivalPlayer();
        copy.load(player.saveWithoutId(new CompoundTag()));
        var data = Progress.data(copy);
        h.assertTrue(!Recording.ready(data, 10, 25) && data.getInt("voiceWait") == 93, "reconnect");
        h.assertTrue(Recording.ready(data, 5, 12), "changed upper bound");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void recordingTimeline(GameTestHelper h) {
        int end = 0;
        for (var line : VoiceTrack.LINES) {
            h.assertTrue(line.from() >= end && line.to() > line.from(), "overlapping lines");
            if (line.gato()) {
                h.assertTrue(VoiceTrack.at(line.peak()) == line, "peak outside line");
                h.assertTrue(VoiceTrack.energy(line.peak()) > .35f, "peak in silence");
            }
            end = line.to();
        }
        h.assertTrue(end < Recording.TICKS * 50 && VoiceTrack.at(30000) == null, "pause");
        h.assertTrue(VoiceTrack.at(Recording.REVEAL * 50).key().equals("virus"), "reveal");
        h.assertTrue(Recording.TICKS == 1248, "duration");
        h.assertTrue(TheXerex.VOICE.isPresent() && TheXerex.POSITIONAL.isPresent()
                && TheXerex.CAVE.isPresent(), "missing sound");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void boundedMemory(GameTestHelper h) {
        var t = new CompoundTag();
        var pos = new net.minecraft.core.BlockPos(10,65,12);
        for (int i=0;i<1200;i++) Memory.visit(t,pos.east(i*8),"overworld",false,true,true);
        h.assertTrue(t.getList("places",10).size()==8 && t.getInt("nights")==20,"unbounded memory");
        for (int i=0;i<9;i++) Memory.visit(t,pos,"overworld",true,false,true);
        h.assertTrue(pos.equals(Memory.familiar(t.copy(),pos.north(9),false)), "familiar site lost");
        h.assertTrue(Memory.familiar(t,pos,false)==null, "ambush too close");
        Memory.visit(t,pos,"nether",false,false,false);
        h.assertTrue(t.getList("places",10).size()==1, "cross-dimensional ambush");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void rareEvents(GameTestHelper h) {
        h.assertTrue(Progress.rareDelay(1,0)==4500 && Progress.rareDelay(1,1)==13500, "rare bounds");
        h.assertTrue(Progress.rareDelay(4,0)>=1200 && Progress.rareDelay(0,.5)==Integer.MAX_VALUE,"rare floor");
        h.assertTrue(Cue.TRIAD.day==5 && Cue.VIGIL.day>=3 && Cue.MOON.day>=4, "premature encounter");
        h.assertTrue(Settings.events.size()==Cue.values().length && !Settings.FLASH.getDefault()
                && !Settings.INTENSE.getDefault(), "accessibility");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void isolatedSpeech(GameTestHelper h) {
        h.assertTrue(TheXerex.CLIPS.size()==18 && Recording.length(-1)==1248,"full performance");
        for(int i=0;i<VoiceTrack.LINES.length;i++) {
            var line=VoiceTrack.LINES[i];
            h.assertTrue(TheXerex.CLIPS.get(i).getId().equals(TheXerex.id("clip_"+line.key())),line.key());
            int spare=Recording.length(i)*50-(line.to()-line.from());
            h.assertTrue(spare>=0 && spare<50,"incorrect clip end");
        }
        h.succeed();
    }
}
