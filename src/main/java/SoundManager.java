import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

public class SoundManager {

    public enum SoundType {
        MOVE,
        CAPTURE,
        CASTLE,
        CHECK,
        MATE
    }

    private static final float SAMPLE_RATE = 22050f;
    private boolean enabled = true;

    public void play(SoundType type) {
        if (!enabled || type == null) return;

        Thread soundThread = new Thread(() -> {
            try {
                byte[] pcm = generatePcm(type);
                AudioFormat format = new AudioFormat(SAMPLE_RATE, 8, 1, true, false);
                try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
                    line.open(format, pcm.length);
                    line.start();
                    line.write(pcm, 0, pcm.length);
                    line.drain();
                }
            } catch (Exception ignored) {
                // Pokud zvukove zarizeni neni dostupne, hra dal bezi bez chyby
            }
        }, "Chess-SFX-Thread");
        soundThread.setDaemon(true);
        soundThread.start();
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    private byte[] generatePcm(SoundType type) {
        return switch (type) {
            // Razantnejsi drevity "tuk" jako pri polozeni figurky na desku
            case MOVE -> concat(
                    woodKnock(155, 82, 0.045, 0.90),
                    woodKnock(520, 240, 0.025, 0.45)
            );
            // Hutnejsi a razantnejsi sebrani (hlubsi dopad + ostrejsi druhy raz)
            case CAPTURE -> concat(
                    woodKnock(130, 58, 0.075, 1.0),
                    silence(0.015),
                    woodKnock(440, 175, 0.045, 0.72)
            );
            // Vlastni dvoudobÃ½ zvuk rosady (dva drevite klapy rychle po sobe)
            case CASTLE -> concat(
                    woodKnock(175, 92, 0.045, 0.85),
                    silence(0.055),
                    woodKnock(215, 110, 0.050, 0.90)
            );
            case CHECK -> concat(
                    synthTone(587.33, 587.33, 0.075, 0.55),
                    silence(0.03),
                    synthTone(783.99, 783.99, 0.11, 0.65)
            );
            case MATE -> concat(
                    synthTone(440.0, 392.0, 0.13, 0.70),
                    silence(0.03),
                    synthTone(349.23, 293.66, 0.15, 0.75),
                    silence(0.03),
                    synthTone(220.0, 146.83, 0.30, 0.85)
            );
        };
    }

    // Kratky drevity impuls s rychlym startem a strmym utlumem
    private byte[] woodKnock(double startFreq, double endFreq, double durationSec, double amplitude) {
        int totalSamples = Math.max(1, (int) (SAMPLE_RATE * durationSec));
        byte[] buffer = new byte[totalSamples];

        for (int i = 0; i < totalSamples; i++) {
            double progress = (double) i / totalSamples;
            double attack = Math.min(1.0, progress / 0.03);
            double decay = Math.pow(1.0 - progress, 2.2);
            double freq = startFreq + (endFreq - startFreq) * progress;
            double phase = (2.0 * Math.PI * freq * i) / SAMPLE_RATE;

            double wave = Math.sin(phase) * 0.72
                    + Math.sin(2.0 * phase) * 0.20
                    + Math.sin(3.0 * phase) * 0.08;
            int value = (int) Math.max(-127, Math.min(127, wave * amplitude * attack * decay * 127.0));
            buffer[i] = (byte) value;
        }
        return buffer;
    }

    private byte[] synthTone(double startFreq, double endFreq, double durationSec, double amplitude) {
        int totalSamples = Math.max(1, (int) (SAMPLE_RATE * durationSec));
        byte[] buffer = new byte[totalSamples];

        for (int i = 0; i < totalSamples; i++) {
            double progress = (double) i / totalSamples;
            double envelope = Math.min(1.0, progress / 0.08) * (1.0 - progress);
            double freq = startFreq + (endFreq - startFreq) * progress;
            double phase = (2.0 * Math.PI * freq * i) / SAMPLE_RATE;

            double sample = Math.sin(phase) * 0.8 + Math.sin(2.0 * phase) * 0.2;
            int value = (int) Math.max(-127, Math.min(127, sample * amplitude * envelope * 127.0));
            buffer[i] = (byte) value;
        }
        return buffer;
    }

    private byte[] silence(double durationSec) {
        int totalSamples = Math.max(1, (int) (SAMPLE_RATE * durationSec));
        return new byte[totalSamples];
    }

    private byte[] concat(byte[]... parts) {
        int totalLen = 0;
        for (byte[] p : parts) totalLen += p.length;
        byte[] result = new byte[totalLen];
        int offset = 0;
        for (byte[] p : parts) {
            System.arraycopy(p, 0, result, offset, p.length);
            offset += p.length;
        }
        return result;
    }
}