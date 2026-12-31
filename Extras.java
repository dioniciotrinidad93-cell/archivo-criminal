package com.karime.archivocriminal;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.*;
import java.util.*;

// Personajes dibujados, vestuario, coches y teléfono
final class Extras {
    static final String[] PRENDAS = {"traje", "vestido", "bata", "chamarra", "uniforme"};
    static final String[] NOMBRES = {"azul", "rojo", "verde", "morado", "naranja", "gris"};
    static final int[] TINTAS = {0xFF1E88E5, 0xFFE53935, 0xFF43A047, 0xFF8E24AA, 0xFFFB8C00, 0xFF78909C};
    static final String[] COCHES = {"Sedán azul", "Vocho rojo", "Patrulla"};
    final MainActivity a;
    Extras(MainActivity a) { this.a = a; }

    boolean esMujer(String rol, String dicho) {
        if (rol.equals("Compañero")) return a.mujer();
        if (dicho.matches("(?s).*Soy (Clara|Nora|doña|la |Lucía|Rosa|Irma).*")) return true;
        if (dicho.matches("(?s).*Soy (Octavio|Raúl|el ).*")) return false;
        return a.p.getBoolean("fem" + rol, rol.equals("Forense") || rol.equals("AbogadaVíctima"));
    }

    void avatar(String rol, boolean fem) {
        int i = Math.max(0, Arrays.asList(MainActivity.ROLES).indexOf(rol));
        int prenda = a.p.getInt("prenda" + rol, rol.equals("Forense") ? 2 : 0);
        int color = a.p.getInt("color" + rol, i % TINTAS.length);
        View v = new View(a) {
            final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
            void ovalo(Canvas c, int tinta, float x, float y, float rx, float ry) { q.setColor(tinta); c.drawOval(x - rx, y - ry, x + rx, y + ry, q); }
            void caja(Canvas c, int tinta, float l, float t, float r, float b) { q.setColor(tinta); c.drawRect(l, t, r, b, q); }
            @Override protected void onDraw(Canvas c) {
                float x = getWidth() / 2f;
                if (fem) ovalo(c, 0xFF4E342E, x, 75, 58, 70);
                ovalo(c, 0xFFD7A77A, x, 65, 40, 45);
                q.setColor(0xFF3E2723); c.drawArc(x - 42, 16, x + 42, 90, 180, 180, true, q);
                ovalo(c, 0xFF000000, x - 14, 66, 4, 4); ovalo(c, 0xFF000000, x + 14, 66, 4, 4);
                if (fem) ovalo(c, 0xFFC62828, x, 90, 12, 4); else caja(c, 0xFF5D4037, x - 13, 86, x + 13, 91);
                int tela = prenda == 2 ? 0xFFF5F5F5 : TINTAS[color];
                caja(c, 0xFF455A64, x - 28, 215, x - 6, 275); caja(c, 0xFF455A64, x + 6, 215, x + 28, 275);
                if (prenda == 1) {
                    Path f = new Path(); f.moveTo(x - 35, 112); f.lineTo(x + 35, 112); f.lineTo(x + 75, 240); f.lineTo(x - 75, 240); f.close();
                    q.setColor(tela); c.drawPath(f, q);
                } else caja(c, tela, x - 52, 112, x + 52, prenda == 2 ? 250 : 220);
                if (prenda == 0) caja(c, 0xFF212121, x - 6, 114, x + 6, 185);
                if (prenda == 2) caja(c, TINTAS[color], x - 10, 114, x + 10, 150);
                if (prenda == 3) caja(c, 0xFFECEFF1, x - 3, 114, x + 3, 220);
                if (prenda == 4) ovalo(c, 0xFFFFD54F, x + 26, 140, 12, 12);
            }
        };
        v.setContentDescription("Personaje: " + a.etiqueta(rol) + ", " + (fem ? "mujer" : "hombre") + ", con " + PRENDAS[prenda] + ", detalle " + NOMBRES[color]);
        v.setFocusable(true);
        a.caja.addView(v, new LinearLayout.LayoutParams(-1, 290));
    }

    void vestuario() {
        a.pantalla("Vestuario");
        for (String r : MainActivity.ROLES) if (!r.equals("Narrador")) a.boton("Vestir a " + a.etiqueta(r), () -> vestir(r));
        a.boton("Volver al menú", a::menu);
    }

    void vestir(String r) {
        a.pantalla("Vestuario de " + a.etiqueta(r));
        avatar(r, esMujer(r, ""));
        a.boton("Cambiar hombre o mujer", () -> {
            String k = r.equals("Compañero") ? "mujer" : "fem" + r;
            a.p.edit().putBoolean(k, !esMujer(r, "")).apply(); vestir(r);
        });
        a.boton("Cambiar ropa", () -> { a.p.edit().putInt("prenda" + r, (a.p.getInt("prenda" + r, r.equals("Forense") ? 2 : 0) + 1) % PRENDAS.length).apply(); vestir(r); });
        a.boton("Cambiar color", () -> { a.p.edit().putInt("color" + r, (a.p.getInt("color" + r, Arrays.asList(MainActivity.ROLES).indexOf(r) % 6) + 1) % 6).apply(); vestir(r); });
        a.boton("Volver al vestuario", this::vestuario);
    }

    // ---------- Coches ----------
    void garaje(String destino) {
        a.pantalla("Escoja un coche para ir a: " + destino);
        for (int i = 0; i < COCHES.length; i++) { final int c = i; a.boton(COCHES[i], () -> manejar(destino, c, 0, new Random().nextInt(3))); }
        a.boton("Ir caminando", () -> a.lugar(destino));
    }

    void manejar(String destino, int coche, int tramo, int orden) {
        String[] dir = {"gire a la izquierda", "siga de frente", "gire a la derecha"};
        a.pantalla(COCHES[coche] + ". Tramo " + (tramo + 1) + " de 3");
        dibujarCoche(coche);
        a.texto("GPS: " + dir[orden]);
        a.sonido(coche == 2 ? "sirena" : "motor");
        View actual = a.caja;
        a.ui.postDelayed(() -> { if (a.caja == actual) a.hablar("Narrador", dir[orden]); }, 1200);
        String[] botones = {"Izquierda", "De frente", "Derecha"};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            a.boton(botones[i], () -> {
                if (k != orden) { a.sonido("claxon"); a.aviso("Por ahí no. Escuche al GPS."); }
                else if (tramo < 2) manejar(destino, coche, tramo + 1, new Random().nextInt(3));
                else { a.aviso("Llegaron a " + destino); a.lugar(destino); }
            });
        }
        a.boton("Tocar el claxon", () -> a.sonido("claxon"));
        a.boton("Bajar del coche", a::escenas);
    }

    void dibujarCoche(int n) {
        View v = new View(a) {
            final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float x = getWidth() / 2f;
                q.setColor(n == 0 ? TINTAS[0] : n == 1 ? TINTAS[1] : 0xFFECEFF1);
                c.drawRoundRect(x - 110, 20, x + 90, 120, n == 1 ? 90 : 25, n == 1 ? 90 : 25, q);
                c.drawRoundRect(x - 180, 80, x + 180, 170, 35, 35, q);
                q.setColor(0xFFB3E5FC); c.drawRect(x - 80, 40, x - 15, 80, q); c.drawRect(x, 40, x + 65, 80, q);
                q.setColor(0xFF212121); c.drawCircle(x - 105, 170, 38, q); c.drawCircle(x + 105, 170, 38, q);
                if (n == 2) { q.setColor(TINTAS[1]); c.drawRect(x - 40, 0, x - 10, 22, q); q.setColor(TINTAS[0]); c.drawRect(x - 10, 0, x + 20, 22, q); }
            }
        };
        v.setContentDescription("Coche: " + COCHES[n]);
        a.caja.addView(v, new LinearLayout.LayoutParams(-1, 215));
    }

    // ---------- Teléfono: llamadas y mensajes de voz dentro del juego ----------
    void telefono(Runnable volver) {
        a.pantalla("Teléfono del detective");
        for (String[] x : a.contactos.get(a.caso)) {
            a.boton("Llamar a " + x[0], () -> contacto(x, true, volver));
            a.boton("Mensaje de voz a " + x[0], () -> contacto(x, false, volver));
        }
        if (a.contactos.get(a.caso).isEmpty()) a.texto("Este caso no tiene contactos. Pruebe los casos 5 y 6.");
        a.boton("Volver", volver);
    }

    // x: nombre, rol, m o h, y grupos de pregunta, palabras clave, respuesta
    void contacto(String[] x, boolean llamada, Runnable volver) {
        a.pantalla((llamada ? "En llamada con " : "Chat de voz con ") + x[0]);
        avatar(x[1], x[2].equals("m"));
        View actual = a.caja;
        if (llamada) {
            a.sonido("timbre");
            a.ui.postDelayed(() -> { if (a.caja == actual) a.hablar(x[1], "Bueno, habla " + x[0] + ". Dígame."); }, 2600);
        }
        for (int i = 3; i + 2 < x.length; i += 3) {
            final int g = i;
            a.boton((llamada ? "Decir: " : "Enviar audio: ") + x[i], () -> enviar(x, x[g], x[g + 2], llamada));
        }
        a.boton(llamada ? "Decir con mis palabras" : "Crear mi propio mensaje de voz", () -> {
            EditText e = new EditText(a);
            e.setHint("Escriba o dicte su mensaje");
            new AlertDialog.Builder(a).setTitle("Su mensaje").setView(e).setPositiveButton("Enviar", (d, w) -> {
                String m = e.getText().toString().trim(), r = "No entendí bien. Pregúnteme de otra forma.";
                for (int i = 3; i + 2 < x.length; i += 3)
                    for (String clave : x[i + 1].split(",")) if (m.toLowerCase().contains(clave)) r = x[i + 2];
                if (!m.isEmpty()) enviar(x, m, r, llamada);
            }).show();
        });
        a.boton(llamada ? "Colgar" : "Salir del chat", () -> telefono(volver));
    }

    void enviar(String[] x, String pregunta, String respuesta, boolean llamada) {
        a.callar();
        Set<String> s = new HashSet<>(a.p.getStringSet("contactados", new HashSet<String>()));
        s.add(a.caso + ":" + x[0]);
        a.p.edit().putStringSet("contactados", s).apply();
        burbuja("Usted", "Detective", pregunta);
        burbuja(x[0], x[1], respuesta);
        if (!llamada) a.sonido("mensaje");
        View actual = a.caja;
        a.ui.postDelayed(() -> { if (a.caja == actual) { a.hablar("Detective", pregunta); a.hablar(x[1], respuesta); } }, llamada ? 100 : 800);
    }

    void burbuja(String quien, String rol, String dicho) {
        a.boton("▶ Audio de " + quien + ": " + dicho, () -> { a.callar(); a.hablar(rol, dicho); });
    }
}
