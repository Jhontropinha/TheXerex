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
    static final BooleanValue RECORDING = server.define("memeEnabled", true);
    static final IntValue MIN_MINUTES = server.defineInRange("memeMinMinutes", 10, 1, 240);
    static final IntValue MAX_MINUTES = server.defineInRange("memeMaxMinutes", 25, 1, 240);
    static final DoubleValue RATE = server.comment("Higher values favor shorter waits within the configured range.")
            .defineInRange("memeFrequency", 1., .1, 5.);
    static final BooleanValue ADAPT = server.define("adaptiveAI", true);
    static final BooleanValue COMPANION = server.define("companion", true);
    static final BooleanValue CORRUPT = server.define("corruption", true);
    static final BooleanValue CLIPS = server.define("clips", true);
    static final DoubleValue RARE = server.defineInRange("rareRate", 1., 0., 4.);
    static final DoubleValue TENSION = server.defineInRange("tension", 1., 0., 3.);
    static final DoubleValue PURSUIT = server.defineInRange("pursuit", 1., 0., 3.);
    static final DoubleValue STRUCTURES = server.defineInRange("structures",1.,0.,2.);
    static final DoubleValue STORY_RATE = server.defineInRange("storyRate",1.,0.,2.);
    static final DoubleValue STORY_FEAR = server.defineInRange("storyFear",1.,0.,2.);
    static final BooleanValue GROUP = server.define("groupEvents",true);
    static final BooleanValue PRIVATE = server.define("privateEvents",true);
    static final BooleanValue IMITATE = server.define("imitate",true);
    static final DoubleValue COPIES = server.defineInRange("copyRate",1.,0.,4.);
    static final DoubleValue PRESSURE = server.defineInRange("groupIntensity",1.,0.,3.);
    static final BooleanValue CHASE = server.define("groupChase",true);
    static final IntValue LIMIT = server.defineInRange("visitorLimit",6,1,24);
    static final BooleanValue SHARE = server.define("sharing",true);
    static final BooleanValue RELAY = server.define("relay",true);
    static final BooleanValue CHORUS = server.define("chorus",true);
    static final DoubleValue LATE=server.defineInRange("finalePower",1.,0.,3.);
    static final DoubleValue ORIGIN_RATE=server.defineInRange("originRate",1.,0.,3.);
    static final DoubleValue TRIAL=server.defineInRange("trialPressure",1.,0.,2.);
    static final DoubleValue AFTER=server.defineInRange("afterRate",1.,0.,2.);
    static final EnumMap<Cue, BooleanValue> events = new EnumMap<>(Cue.class);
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
    static final BooleanValue VOICE = client.define("memeEnabled", true);
    static final DoubleValue VOICE_VOLUME = client.defineInRange("memeVolume", 1., 0., 1.);
    static final BooleanValue SPATIAL = client.define("memeSpatial", true);
    static final BooleanValue SYNC = client.define("memeEntitySync", true);
    static final BooleanValue CAPTIONS = client.define("memeSubtitles", true);
    static final BooleanValue EFFECTS = client.define("memeVisualEffects", true);
    static final BooleanValue LISTEN = client.define("listenClips", true);
    static final DoubleValue ATMOSPHERE = client.defineInRange("atmosphere", .75, 0., 1.);
    static final DoubleValue STORY_VOLUME = client.defineInRange("storyVolume",.8,0.,1.);
    static final BooleanValue STORY_VISUAL = client.define("storyVisual",true);
    static final BooleanValue STORY_JUMPS = client.define("storyJumps",true);
    static final BooleanValue STORY_NEWS = client.define("storyNews",true);
    static final BooleanValue PARTY_JUMPS = client.define("groupJumps",true);
    static final BooleanValue PHANTOMS = client.define("phantoms",true);
    static final DoubleValue ORIGIN_VOLUME=client.defineInRange("originVolume",.8,0.,1.);
    static final BooleanValue ORIGIN_JUMPS=client.define("originJumps",true);
    static final BooleanValue ORIGIN_FX=client.define("originFX",true);
    static final BooleanValue ORIGIN_NEWS=client.define("originNews",true);
    static final ForgeConfigSpec CLIENT = client.build();
}
