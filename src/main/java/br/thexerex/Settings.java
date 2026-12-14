package br.thexerex;

import java.util.EnumMap;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.*;

final class Settings {
    private static final Builder server = new Builder();
    static final DoubleValue INTENSITY = server.defineInRange("intensity", 1., .1, 3.);
    static final DoubleValue FREQUENCY = server.defineInRange("appearanceFrequency", 1., 0., 4.);
    static final DoubleValue SCARES = server.defineInRange("scareChance", .32, 0., 1.);
    static final DoubleValue DIFFICULTY = server.defineInRange("difficulty", 1., .25, 2.);
    static final DoubleValue SPEED = server.defineInRange("daySpeed", 1., .1, 20.);
    private static final EnumMap<Cue, BooleanValue> events = new EnumMap<>(Cue.class);
    static {
        server.push("events");
        for (Cue cue : Cue.values()) events.put(cue, server.define(cue.key(), true));
        server.pop();
    }
    static boolean enabled(Cue cue) { return events.get(cue).get(); }
    static final ForgeConfigSpec COMMON = server.build();

    private static final Builder client = new Builder();
    static final DoubleValue VOLUME = client.defineInRange("volume", .75, 0., 1.);
    static final BooleanValue JUMPS = client.define("jumpscares", true);
    static final BooleanValue DISTORT = client.define("distortions", true);
    static final BooleanValue LIGHT = client.define("lightingEffects", true);
    static final BooleanValue FLASH = client.define("flashes", false);
    static final BooleanValue INTENSE = client.define("intenseLighting", false);
    static final ForgeConfigSpec CLIENT = client.build();
}
