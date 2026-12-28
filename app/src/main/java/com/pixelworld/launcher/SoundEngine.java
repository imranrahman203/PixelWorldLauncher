package com.pixelworld.launcher;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight 8-bit square/triangle chiptune synthesizer using AudioTrack.
 * Zero bundled audio files needed!
 */
public final class SoundEngine {
    private static final int SAMPLE_RATE = 22050;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean enabled = true;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean on) {
        this.enabled = on;
    }

    public void playCoin() {
        if (!enabled) return;
        playSequence(new Note[]{
                new Note(988, 988, 60, true, 0.22f),
                new Note(1319, 1319, 190, true, 0.20f)
        });
    }

    public void playJump() {
        if (!enabled) return;
        playSequence(new Note[]{
                new Note(240, 620, 140, true, 0.20f)
        });
    }

    public void playBump() {
        if (!enabled) return;
        playSequence(new Note[]{
                new Note(160, 72, 95, false, 0.28f)
        });
    }

    public void playPipe() {
        if (!enabled) return;
        playSequence(new Note[]{
                new Note(520, 220, 55, true, 0.18f),
                new Note(460, 190, 55, true, 0.18f),
                new Note(400, 165, 55, true, 0.18f),
                new Note(340, 140, 55, true, 0.18f),
                new Note(280, 120, 55, true, 0.16f)
        });
    }

    public void playOneUp() {
        if (!enabled) return;
        playSequence(new Note[]{
                new Note(659, 659, 80, true, 0.18f),
                new Note(784, 784, 80, true, 0.18f),
                new Note(1319, 1319, 80, true, 0.18f),
                new Note(1046, 1046, 80, true, 0.18f),
                new Note(1175, 1175, 80, true, 0.18f),
                new Note(1568, 1568, 140, true, 0.18f)
        });
    }

    public void playLaunch() {
        if (!enabled) return;
        playSequence(new Note[]{
                new Note(523, 523, 55, true, 0.18f),
                new Note(659, 659, 55, true, 0.18f),
                new Note(784, 784, 55, true, 0.18f),
                new Note(1047, 1047, 105, true, 0.18f)
        });
    }

    public void playThemeSwitch() {
        if (!enabled) return;
        playSequence(new Note[]{
                new Note(440, 440, 50, false, 0.25f),
                new Note(554, 554, 50, false, 0.25f),
                new Note(659, 659, 50, false, 0.25f),
                new Note(880, 880, 90, false, 0.25f)
        });
    }

    public void playStar() {
        if (!enabled) return;
        playSequence(new Note[]{
                new Note(784, 784, 48, true, 0.18f),
                new Note(988, 988, 48, true, 0.18f),
                new Note(1175, 1175, 48, true, 0.18f),
                new Note(1568, 1568, 55, true, 0.18f),
                new Note(1976, 1976, 120, true, 0.16f)
        });
    }

    public void playClick() {
        if (!enabled) return;
        playSequence(new Note[]{
                new Note(740, 520, 38, true, 0.15f)
        });
    }

    public void release() {
        executor.shutdownNow();
    }

    private void playSequence(final Note[] notes) {
        try {
            executor.execute(() -> {
                int totalSamples = 0;
                for (Note n : notes) totalSamples += (SAMPLE_RATE * n.durationMs) / 1000;
                if (totalSamples <= 0) return;

                short[] pcm = new short[totalSamples];
                int offset = 0;
                double phase = 0;
                for (Note n : notes) {
                    int count = (SAMPLE_RATE * n.durationMs) / 1000;
                    for (int i = 0; i < count && offset < totalSamples; i++, offset++) {
                        double t = (double) i / count;
                        double freq = n.startFreq + (n.endFreq - n.startFreq) * t;
                        phase += (2.0 * Math.PI * freq) / SAMPLE_RATE;
                        double sample;
                        if (n.square) {
                            sample = Math.sin(phase) >= 0 ? 1.0 : -1.0;
                        } else {
                            sample = (2.0 / Math.PI) * Math.asin(Math.sin(phase));
                        }
                        double env = 1.0 - t * 0.85;
                        pcm[offset] = (short) (sample * n.volume * env * Short.MAX_VALUE);
                    }
                }

                AudioTrack track = null;
                try {
                    track = new AudioTrack.Builder()
                            .setAudioAttributes(new AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                    .build())
                            .setAudioFormat(new AudioFormat.Builder()
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setSampleRate(SAMPLE_RATE)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                    .build())
                            .setBufferSizeInBytes(Math.max(pcm.length * 2, 2048))
                            .setTransferMode(AudioTrack.MODE_STATIC)
                            .build();
                    track.write(pcm, 0, pcm.length);
                    track.play();
                    Thread.sleep(Math.max(60, (totalSamples * 1000L) / SAMPLE_RATE + 30));
                } catch (Throwable ignored) {
                } finally {
                    if (track != null) {
                        try { track.stop(); } catch (Throwable ignored) {}
                        try { track.release(); } catch (Throwable ignored) {}
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private static final class Note {
        final double startFreq;
        final double endFreq;
        final int durationMs;
        final boolean square;
        final float volume;

        Note(double startFreq, double endFreq, int durationMs, boolean square, float volume) {
            this.startFreq = startFreq;
            this.endFreq = endFreq;
            this.durationMs = durationMs;
            this.square = square;
            this.volume = volume;
        }
    }
}
