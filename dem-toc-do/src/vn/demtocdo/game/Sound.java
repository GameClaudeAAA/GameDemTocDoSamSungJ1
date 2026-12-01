package vn.demtocdo.game;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import java.util.Random;

/** Âm thanh tự tổng hợp bằng mã (không dùng file), chạy ở luồng riêng. */
final class Sound implements Runnable {
    static final int SR = 22050;
    static final int COIN = 0, CRASH = 1, BEEP = 2, GO = 3, LAND = 4, WHOOSH = 5, CLICK = 6, WIN = 7, FAIL = 8, TRICK = 9, BUMP = 10;
    final short[][] sfx = new short[11][];

    volatile boolean enabled = true;
    volatile float engineVol, rpm, pitchMul = 1;
    volatile boolean nitro, drift;
    volatile float siren;

    private AudioTrack track;
    private Thread th;
    private volatile boolean running;
    private final Random rnd = new Random(5);
    static final int MAXV = 8;
    private final short[][] vBuf = new short[MAXV][];
    private final int[] vPos = new int[MAXV];
    private final float[] vVol = new float[MAXV];

    Sound() {
        sfx[COIN] = tones(new float[]{1320, 1760}, 0.06f, 0.5f);
        sfx[BEEP] = tones(new float[]{880}, 0.16f, 0.5f);
        sfx[GO] = tones(new float[]{1320}, 0.4f, 0.55f);
        sfx[CLICK] = tones(new float[]{1800}, 0.03f, 0.35f);
        sfx[WIN] = tones(new float[]{523, 659, 784, 1047, 1319}, 0.11f, 0.5f);
        sfx[FAIL] = tones(new float[]{440, 370, 311, 247}, 0.16f, 0.5f);
        sfx[TRICK] = tones(new float[]{784, 1047, 1568}, 0.07f, 0.45f);
        sfx[CRASH] = noiseHit(0.45f, 0.9f, 60);
        sfx[BUMP] = noiseHit(0.2f, 0.6f, 90);
        sfx[LAND] = noiseHit(0.22f, 0.7f, 55);
        sfx[WHOOSH] = whoosh(0.5f);
    }

    private short[] tones(float[] f, float each, float vol) {
        int n = (int) (SR * each);
        short[] b = new short[n * f.length];
        for (int k = 0; k < f.length; k++) {
            double ph = 0;
            for (int i = 0; i < n; i++) {
                float env = Math.min(1f, i / (SR * 0.004f)) * (1 - (float) i / n);
                ph += 2 * Math.PI * f[k] / SR;
                double v = Math.sin(ph) * 0.8 + Math.sin(ph * 2) * 0.2;
                b[k * n + i] = (short) (v * env * vol * 32767);
            }
        }
        return b;
    }

    private short[] noiseHit(float len, float vol, float thump) {
        int n = (int) (SR * len);
        short[] b = new short[n];
        float lp = 0;
        double ph = 0;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float env = (1 - t) * (1 - t);
            lp += (rnd.nextFloat() * 2 - 1 - lp) * 0.35f;
            ph += 2 * Math.PI * thump * (1 - t * 0.5f) / SR;
            float v = lp * 0.7f + (float) Math.sin(ph) * 0.6f * (1 - t);
            b[i] = (short) (Math.max(-1, Math.min(1, v * env * vol)) * 32767);
        }
        return b;
    }

    private short[] whoosh(float len) {
        int n = (int) (SR * len);
        short[] b = new short[n];
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float env = (float) Math.sin(Math.PI * t);
            float a = 0.05f + 0.5f * t;
            lp += (rnd.nextFloat() * 2 - 1 - lp) * a;
            b[i] = (short) (lp * env * 0.45f * 32767);
        }
        return b;
    }

    void play(int id) { play(id, 1f); }

    void play(int id, float vol) {
        if (!enabled) return;
        synchronized (vBuf) {
            int slot = 0;
            for (int k = 0; k < MAXV; k++) {
                if (vBuf[k] == null) { slot = k; break; }
                if (vPos[k] > vPos[slot]) slot = k;
            }
            vBuf[slot] = sfx[id];
            vPos[slot] = 0;
            vVol[slot] = vol;
        }
    }

    void start() {
        if (running) return;
        try {
            int min = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            track = new AudioTrack(AudioManager.STREAM_MUSIC, SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    Math.max(min, 4096), AudioTrack.MODE_STREAM);
            track.play();
        } catch (Throwable e) {
            track = null;
            return;
        }
        running = true;
        th = new Thread(this, "sound");
        th.setPriority(Thread.MAX_PRIORITY);
        th.start();
    }

    void stop() {
        running = false;
        Thread t = th;
        if (t != null) {
            try { t.join(300); } catch (InterruptedException ignored) { }
        }
        th = null;
        if (track != null) {
            try { track.stop(); track.release(); } catch (Throwable ignored) { }
            track = null;
        }
    }

    public void run() {
        final int N = 512;
        short[] out = new short[N];
        float[] fb = new float[N];
        double ePh = 0, sPh = 0, sLfo = 0;
        float eLp = 0, nLp = 0, dLp = 0, curF = 50, curVol = 0, sirVol = 0, nitVol = 0, drVol = 0;
        while (running) {
            float targetF = (38 + 150 * Math.min(1.3f, rpm)) * pitchMul;
            float tv = enabled ? engineVol : 0;
            for (int i = 0; i < N; i++) {
                curF += (targetF - curF) * 0.002f;
                curVol += (tv - curVol) * 0.001f;
                nitVol += ((enabled && nitro ? 1 : 0) - nitVol) * 0.001f;
                drVol += ((enabled && drift ? 1 : 0) - drVol) * 0.002f;
                sirVol += ((enabled ? siren : 0) - sirVol) * 0.001f;
                float mix = 0;
                if (curVol > 0.001f) {
                    ePh += curF / SR;
                    if (ePh > 1) ePh -= 1;
                    float saw = (float) (ePh * 2 - 1);
                    float sq = ePh < 0.5 ? 0.6f : -0.6f;
                    float raw = saw * 0.6f + sq * 0.4f + (rnd.nextFloat() - 0.5f) * 0.15f;
                    eLp += (raw - eLp) * 0.18f;
                    mix += eLp * 0.32f * curVol;
                }
                if (nitVol > 0.001f) {
                    nLp += (rnd.nextFloat() * 2 - 1 - nLp) * 0.6f;
                    mix += nLp * 0.14f * nitVol;
                }
                if (drVol > 0.001f) {
                    dLp += (rnd.nextFloat() * 2 - 1 - dLp) * 0.25f;
                    double sq2 = Math.sin(ePh * 2 * Math.PI * 9);
                    mix += (dLp * 0.6f + (float) sq2 * 0.15f) * 0.22f * drVol;
                }
                if (sirVol > 0.001f) {
                    sLfo += 1.0 / SR * 0.8;
                    float f = 650 + 350 * (float) (0.5 + 0.5 * Math.sin(sLfo * 2 * Math.PI));
                    sPh += f / SR;
                    if (sPh > 1) sPh -= 1;
                    float tri = (float) (sPh < 0.5 ? sPh * 4 - 1 : 3 - sPh * 4);
                    mix += tri * 0.12f * sirVol;
                }
                fb[i] = mix;
            }
            synchronized (vBuf) {
                for (int k = 0; k < MAXV; k++) {
                    short[] b = vBuf[k];
                    if (b == null) continue;
                    float vv = vVol[k] * 0.8f / 32767f;
                    int pos = vPos[k];
                    int cnt = Math.min(N, b.length - pos);
                    for (int i = 0; i < cnt; i++) fb[i] += b[pos + i] * vv;
                    vPos[k] = pos + cnt;
                    if (vPos[k] >= b.length) vBuf[k] = null;
                }
            }
            for (int i = 0; i < N; i++) {
                float v = fb[i];
                if (v > 1) v = 1;
                if (v < -1) v = -1;
                out[i] = (short) (v * 32000);
            }
            try {
                track.write(out, 0, N);
            } catch (Throwable e) {
                running = false;
            }
        }
    }
}
