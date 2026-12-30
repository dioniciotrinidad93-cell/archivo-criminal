package com.karime.archivocriminal;

import android.media.*;

// Sonidos generados por la app, sin archivos de terceros
final class Sonidos {
    private static final int HZ = 22050;
    private AudioTrack pista;

    void tocar(String nombre, float volumen) {
        liberar();
        short[] m = new short[HZ * 2];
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

    private void golpe(short[] m, int inicio, double nota, double caida) {
        for (int i = 0; i < caida * 4 && inicio + i < m.length; i++)
            m[inicio + i] = (short) (15000 * Math.exp(-i / caida) * Math.sin(2 * Math.PI * nota * i / HZ));
    }

    void liberar() {
        if (pista != null) pista.release();
        pista = null;
    }
}
