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
        Visitor cat = h.spawn(TheXerex.GATO.get(), 2,1,3);
        Visitor shadow = h.spawn(TheXerex.XEREX.get(), 4,1,3);
        h.assertTrue(!cat.xerex() && shadow.xerex(), "wrong registry type");
        h.assertTrue(cat.getAttributeValue(Attributes.MAX_HEALTH) == 24, "missing attributes");
        for (Cue c : Cue.values()) {
            if (c.audio) h.assertTrue(ForgeRegistries.SOUND_EVENTS.containsKey(TheXerex.id(c.key())), c.key());
        }
        h.runAfterDelay(15, () -> {
            h.assertTrue(cat.isRemoved() && shadow.isRemoved(), "orphan cleanup");
            h.succeed();
        });
    }
}
