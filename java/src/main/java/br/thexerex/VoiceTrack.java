package br.thexerex;

import java.io.IOException;
import java.io.UncheckedIOException;

final class VoiceTrack {
    // Milliseconds from the first decoded sample. A peak marks an emphatic syllable.
    record Line(String key, int from, int to, boolean gato, int peak) {}
    static final Line[] LINES = {
        new Line("build",       0,  1250, false, 0),
        new Line("space",    1660,  4080, false, 0),
        new Line("who",      4100,  6760, true, 5690),
        new Line("name",     9510, 10370, false, 0),
        new Line("screen",  11260, 13160, false, 0),
        new Line("what",    13700, 14560, true, 14270),
        new Line("app",     15710, 18290, false, 0),
        new Line("install", 18900, 20500, true, 19590),
        new Line("pc",      20810, 23100, true, 21580),
        new Line("find",    25290, 26120, false, 0),
        new Line("virus",   33950, 36700, true, 34300),
        new Line("deny",    40220, 41020, false, 0),
        new Line("capture", 42250, 43460, false, 0),
        new Line("never",   43460, 45760, true, 43520),
        new Line("mine",    45760, 47080, true, 46910),
        new Line("delete",  47230, 50190, true, 49000),
        new Line("remove",  52860, 54380, false, 0),
        new Line("now",     57080, 59500, true, 57150)
    };

    // 10 ms frames of the original 130–3800 Hz RMS envelope, smoothed and noise gated offline.
    private static final byte[] ENERGY;
    static {
        try (var stream = VoiceTrack.class.getResourceAsStream("/assets/thexerex/voice_envelope.bin")) {
            if (stream == null) throw new IOException("Missing voice envelope");
            ENERGY = stream.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
    static float energy(int ms) {
        return ms < 0 || ms/10 >= ENERGY.length ? 0 : Byte.toUnsignedInt(ENERGY[ms/10]) / 255f;
    }
    static Line at(int ms) {
        for (Line line : LINES) {
            if (ms < line.from) break;
            if (ms < line.to) return line;
        }
        return null;
    }
}
