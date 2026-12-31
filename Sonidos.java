package com.karime.archivocriminal;

import android.media.*;

// Sonidos generados por la app, sin archivos de terceros
final class Sonidos {
    private static final int HZ = 22050;
    private AudioTrack pista;

    void tocar(String nombre, float volumen) {
        liberar();
        short[] m = new short[HZ * 5 / 2];
        java.util.Random azar = new java.util.Random();
        if (nombre.equals("lluvia")) {
            double s = 0;
            for (int i = 0; i < m.length; i++) {
                s = s * .6 + (azar.nextDouble() - .5) * .4;
                m[i] = (short) (14000 * s * Math.sin(Math.PI * i / m.length));
            }
        } else if (nombre.equals("mazo")) {
            for (int k = 0; k < 3; k++) golpe(m, k * HZ / 2, 180, 900);
        } else if (nombre.equals("puerta")) {
            golpe(m, 0, 110, 1800);
            golpe(m, HZ / 3, 110, 1800);
            for (int i = 0; i < HZ / 2; i++)
                m[HZ + i] = (short) (5000 * Math.sin(Math.PI * i / (HZ / 2.0)) * Math.sin(2 * Math.PI * (300 + i / 60.0) * i / HZ));
        } else if (nombre.equals("restaurante")) {
            ruido(m, azar, .9, 3500);
            for (int k = 0; k < 9; k++) golpe(m, azar.nextInt(HZ * 2), 1800 + azar.nextInt(900), 500);
        } else if (nombre.equals("hospital")) {
            for (int k = 0; k < 4; k++) tono(m, k * .6, .15, 950, 950);
        } else if (nombre.equals("calle")) {
            ruido(m, azar, .97, 9000);
            tono(m, 1.0, .25, 420, 420); tono(m, 1.35, .35, 420, 420);
        } else if (nombre.equals("motor")) {
            tono(m, 0, 2.3, 60, 150);
        } else if (nombre.equals("claxon")) {
            tono(m, 0, .6, 400, 400);
        } else if (nombre.equals("sirena")) {
            for (int k = 0; k < 3; k++) { tono(m, k * .8, .4, 600, 1100); tono(m, k * .8 + .4, .4, 1100, 600); }
        } else if (nombre.equals("timbre")) {
            for (int k = 0; k < 2; k++) for (int j = 0; j < 8; j++) tono(m, k * 1.2 + j * .08, .08, j % 2 == 0 ? 880 : 1100, j % 2 == 0 ? 880 : 1100);
        } else if (nombre.equals("mensaje")) {
            tono(m, 0, .12, 700, 700); tono(m, .14, .18, 1050, 1050);
        } else {
            for (int k = 0; k < 4; k++) golpe(m, k * HZ / 4, 1800, 150);
            golpe(m, HZ, 660, 7000);
        }
        try {
            pista = new AudioTrack(AudioManager.STREAM_MUSIC, HZ, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, m.length * 2, AudioTrack.MODE_STATIC);
            pista.write(m, 0, m.length);
            pista.setStereoVolume(volumen, volumen);
            pista.play();
        } catch (RuntimeException e) { liberar(); }
    }

    private void ruido(short[] m, java.util.Random azar, double suave, int fuerza) {
        double s = 0;
        for (int i = 0; i < m.length; i++) {
            s = s * suave + (azar.nextDouble() - .5) * (1 - suave);
            m[i] = (short) (fuerza * 4 * s * Math.sin(Math.PI * i / m.length));
        }
    }

    private void tono(short[] m, double inicio, double dur, double de, double a) {
        int n = (int) (dur * HZ), o = (int) (inicio * HZ);
        double fase = 0;
        for (int i = 0; i < n && o + i < m.length; i++) {
            fase += 2 * Math.PI * (de + (a - de) * i / n) / HZ;
            m[o + i] = (short) (9000 * Math.min(1, Math.min(i, n - i) / 200.0) * Math.sin(fase));
        }
    }

    private void golpe(short[] m, int inicio, double nota, double caida) {
        for (int i = 0; i < caida * 4 && inicio + i < m.length; i++)
            m[inicio + i] = (short) (15000 * Math.exp(-i / caida) * Math.sin(2 * Math.PI * nota * i / HZ));
    }

    void liberar() {
        if (pista != null) pista.release();
        pista = null;
    }
}
