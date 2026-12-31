package com.karime.archivocriminal;

import android.app.*;
import android.content.*;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.speech.tts.*;
import android.widget.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.View;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;

// Archivo Criminal, aplicación de Karime. Compilación y firma de Café Tecnológico.
public class MainActivity extends Activity {

    // Repositorio donde se publican las versiones en Releases.
    // Dionisio debe crear el repositorio con este nombre exacto: archivo-criminal
    private static final String REPO = "dioniciotrinidad93-cell/archivo-criminal";
    static final String[] ROLES = {"Narrador","Detective","Compañero","Forense","Testigo","Perito","Sospechoso","AbogadoDefensa","AbogadaVíctima","Juez"};
    SharedPreferences p;
    static final float[] TONOS = {1f, .9f, 1.1f, 1.2f, 1.3f, .8f, .65f, .75f, 1.4f, .7f};
    static final int[] COLORES = {0xFFFFD54F, 0xFF4FC3F7, 0xFF81C784, 0xFFCE93D8, 0xFFFFAB91, 0xFF80CBC4, 0xFFEF9A9A, 0xFFB0BEC5, 0xFFF48FB1, 0xFFFFE082};
    
    boolean enMenu, ocupado, conMusica = true;
    MediaPlayer melodia;
    LinearLayout caja;
    int caso, turno;
    final List<List<List<String>>> casos = new ArrayList<>();
    final List<String> titulos = new ArrayList<>();
    final List<List<String[]>> lugares = new ArrayList<>();
    final Map<String, TextToSpeech> motores = new HashMap<>();
    final Set<String> listos = new HashSet<>(), fallidos = new HashSet<>();
    final ArrayDeque<String[]> cola = new ArrayDeque<>();
    final Handler ui = new Handler(Looper.getMainLooper());
    final Sonidos sonidos = new Sonidos();
    final Extras extras = new Extras(this);
    final List<List<String[]>> contactos = new ArrayList<>();

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        p = getSharedPreferences("juego", 0);
        cargar();
        motor(motorDe("Narrador"));
        conMusica = p.getBoolean("musica", true);
        melodia = prepararMusica();
        if (conMusica && melodia != null) melodia.start();
        menu();
    }

    void cargar() {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open("caso.txt"), "UTF-8"))) {
            String s;
            while ((s = r.readLine()) != null) {
                if (s.startsWith("%")) { casos.add(new ArrayList<List<String>>()); titulos.add(s.substring(1)); lugares.add(new ArrayList<String[]>()); contactos.add(new ArrayList<String[]>()); }
                else if (s.startsWith("*")) contactos.get(casos.size() - 1).add(s.substring(1).split("\\|"));
            else if (s.startsWith("&")) lugares.get(casos.size() - 1).add(s.substring(1).split("\\|"));
                else if (s.startsWith("#")) casos.get(casos.size() - 1).add(new ArrayList<String>(Collections.singletonList(s)));
                else if (!s.isEmpty()) { List<List<String>> c = casos.get(casos.size() - 1); c.get(c.size() - 1).add(s); }
            }
        } catch (IOException e) { throw new RuntimeException(e); }
    }

    // ---------- Voces: cada personaje puede usar su propio motor ----------
    String motorDe(String r) { return p.getString("motor" + r, p.getString("motor", "")); }

    TextToSpeech motor(String nombre) {
        TextToSpeech t = motores.get(nombre);
        if (t != null) return t;
        TextToSpeech.OnInitListener l = estado -> ui.post(() -> {
            if (estado == TextToSpeech.SUCCESS) listos.add(nombre);
            else fallidos.add(nombre);
            if (ocupado) { ocupado = false; siguiente(); }
        });
        t = nombre.isEmpty() ? new TextToSpeech(this, l) : new TextToSpeech(this, l, nombre);
        t.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            public void onStart(String id) {}
            public void onDone(String id) { termino(id); }
            public void onError(String id) { termino(id); }
        });
        motores.put(nombre, t);
        return t;
    }

    void termino(String id) {
        ui.post(() -> { if (id.equals("t" + turno)) { ocupado = false; siguiente(); } });
    }

    void hablar(String rol, String texto) {
        cola.add(new String[]{rol, texto});
        if (!ocupado) siguiente();
    }

    // Habla una frase a la vez para que distintos motores no se encimen
    void siguiente() {
        String[] f = cola.peek();
        if (f == null) return;
        String nombre = motorDe(f[0]);
        if (fallidos.contains(nombre)) nombre = "";
        if (fallidos.contains(nombre)) { cola.clear(); aviso("No se pudo iniciar la voz del teléfono."); return; }
        TextToSpeech t = motor(nombre);
        ocupado = true;
        if (!listos.contains(nombre)) return;
        cola.poll();
        int i = Math.max(0, Arrays.asList(ROLES).indexOf(f[0]));
        t.setLanguage(new Locale("es", "MX"));
        List<Voice> v = vocesEs(t);
        String elegida = p.getString("voz" + f[0], "");
        Voice usar = null;
        for (Voice x : v) if (x.getName().equals(elegida)) usar = x;
        if (usar == null) { // sin elección: repartir voces distintas
            List<Voice> locales = new ArrayList<>();
            for (Voice x : v) if (!x.isNetworkConnectionRequired()) locales.add(x);
            if (!locales.isEmpty()) usar = locales.get(i % locales.size());
        }
        if (usar != null) t.setVoice(usar);
        t.setSpeechRate(p.getFloat("vel" + f[0], 1f));
        t.setPitch(p.getFloat("tono" + f[0], TONOS[i]));
        turno++;
        if (t.speak(f[1], TextToSpeech.QUEUE_FLUSH, null, "t" + turno) != TextToSpeech.SUCCESS) { ocupado = false; siguiente(); }
    }

    List<Voice> vocesEs(TextToSpeech t) {
        List<Voice> v = new ArrayList<>();
        try {
            for (Voice x : t.getVoices())
                if (x.getLocale().getLanguage().startsWith("es") && !x.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) v.add(x);
        } catch (Exception e) { /* algunos motores no entregan lista */ }
        Collections.sort(v, (a, b) -> a.getName().compareTo(b.getName()));
        return v;
    }

    void callar() {
        cola.clear(); ocupado = false; turno++;
        for (TextToSpeech t : motores.values()) t.stop();
    }

    void aviso(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    // ---------- Apariencia ----------
    GradientDrawable fondo(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(32);
        return g;
    }

    void pantalla(String titulo) {
        callar();
        enMenu = false;
        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true);
        sv.setBackgroundColor(0xFF0B1426);
        caja = new LinearLayout(this);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding(32, 32, 32, 32);
        sv.addView(caja);
        setContentView(sv);
        TextView t = texto(titulo);
        t.setTextSize(p.getInt("letra", 22) + 6);
        t.setTextColor(0xFFFFD54F);
        t.setTypeface(Typeface.SERIF, Typeface.BOLD);
        if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
    }

    TextView texto(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(p.getInt("letra", 22));
        t.setTextColor(0xFFFFFFFF);
        t.setPadding(16, 16, 16, 16);
        t.setFocusable(true);
        caja.addView(t);
        return t;
    }

    void tarjeta(String rol, String dicho) {
        if (!rol.equals("Narrador")) extras.avatar(rol, extras.esMujer(rol, dicho));
        SpannableString s = new SpannableString(etiqueta(rol) + "\n" + dicho);
        int i = Math.max(0, Arrays.asList(ROLES).indexOf(rol));
        s.setSpan(new ForegroundColorSpan(COLORES[i]), 0, etiqueta(rol).length(), 0);
        s.setSpan(new StyleSpan(Typeface.BOLD), 0, etiqueta(rol).length(), 0);
        TextView t = texto("");
        t.setText(s);
        t.setBackground(fondo(0xFF16233D));
        t.setPadding(32, 24, 32, 24);
        separar(t);
    }

    void separar(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 12, 0, 12);
        v.setLayoutParams(lp);
    }

    void boton(String s, Runnable r) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(p.getInt("letra", 22));
        b.setTextColor(0xFF0B1426);
        b.setBackground(fondo(0xFFFFD54F));
        b.setPadding(24, 28, 24, 28);
        b.setOnClickListener(v -> r.run());
        caja.addView(b);
        separar(b);
    }

    // ---------- Juego ----------
    String suf() { return sufijo(caso); }
    String sufijo(int c) { return c == 0 ? "" : String.valueOf(c + 1); }
    boolean mujer() { return p.getBoolean("mujer", false); }
    String compa() { return p.getString("compa", mujer() ? "Marina" : "Mateo"); }
    String etiqueta(String r) {
        if (r.equals("Compañero")) return compa() + (mujer() ? ", compañera" : ", compañero");
        if (r.equals("AbogadoDefensa")) return "Abogado de la defensa";
        if (r.equals("Juez")) return "Juez";
        if (r.equals("AbogadaVíctima")) return "Abogada de la víctima";
        return r;
    }
    String poner(String s) {
        s = s.replace("Mateo Ríos", compa()).replace("Mateo", compa());
        return mujer() ? s.replace("su compañero", "su compañera") : s;
    }

    void sonido(String s) {
        int v = p.getInt("sonido", 2);
        if (v > 0) sonidos.tocar(s, v == 1 ? .35f : 1f);
    }

    void vibrar(long... patron) {
        Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (p.getBoolean("vibra", true) && v != null) v.vibrate(patron, -1);
    }

    String rango() {
        int puntos = 0;
        for (int c = 0; c < casos.size(); c++) puntos += p.getInt("nivel" + sufijo(c), 0) * 2 - p.getInt("fallos" + sufijo(c), 0);
        puntos += p.getStringSet("entrevistas", new HashSet<String>()).size();
        return puntos >= 60 ? "Detective maestro" : puntos >= 35 ? "Inspector" : puntos >= 12 ? "Investigador" : "Novato";
    }

    // ---------- Escenas: el detective y su compañero entrevistan ----------
    void escenas() {
        pantalla("¿A dónde vamos?");
        Set<String> nombres = new LinkedHashSet<>();
        for (String[] x : lugares.get(caso)) nombres.add(x[0]);
        for (String n : nombres) boton(n, () -> extras.garaje(n));
        boton("Evento sorpresa en el camino", this::evento);
        boton("Volver al caso", this::abrirCaso);
    }

    void lugar(String nombre) {
        pantalla(nombre);
        sonido(nombre.contains("Restaurante") ? "restaurante" : nombre.contains("Hospital") ? "hospital" : nombre.contains("Calle") ? "calle" : "puerta");
        for (String[] x : lugares.get(caso)) if (x[0].equals(nombre)) boton("Hablar con " + x[1], () -> persona(x));
        boton("Ir a otro lugar", this::escenas);
    }

    void persona(String[] x) {
        pantalla(x[1] + ", en " + x[0]);
        boton("Pregunta usted: " + x[2], () -> entrevista(x, "Detective", x[2], x[3]));
        boton("Pregunta " + compa() + ": " + x[4], () -> entrevista(x, "Compañero", x[4], x[5]));
        boton("Volver al lugar", () -> lugar(x[0]));
    }

    void entrevista(String[] x, String quien, String pregunta, String respuesta) {
        persona(x);
        tarjeta(quien, pregunta);
        TextView t = texto(x[1] + " responde: " + respuesta);
        Set<String> hechas = new HashSet<>(p.getStringSet("entrevistas", new HashSet<String>()));
        hechas.add(caso + ": " + x[1] + ", " + quien);
        p.edit().putStringSet("entrevistas", hechas).apply();
        hablar(quien, pregunta);
        hablar("Testigo", respuesta);
        t.postDelayed(() -> t.performAccessibilityAction(64, null), 300);
    }

    void evento() {
        String[] e = {"Un voceador grita las noticias: el caso ya está en primera plana.",
            "Un perro callejero los sigue y olfatea la libreta. Parece querer ser el tercer detective.",
            "Empieza a llover. Comparten un paraguas y repasan las pistas.",
            "Una llamada anónima dice: revisen las horas. Luego cuelga.",
            "El carrito de tamales está abierto. Se piensa mejor con el estómago contento.",
            "Se va la luz en toda la calle. Alguien corre entre las sombras... era solo el cartero."};
        String d = e[new Random().nextInt(e.length)];
        aviso(d); callar(); hablar("Narrador", d);
    }

    void medallas() {
        pantalla("Mis medallas. Rango: " + rango());
        int n = p.getStringSet("entrevistas", new HashSet<String>()).size();
        texto("Entrevistas realizadas: " + n + (n >= 30 ? ". Medalla de oro." : n >= 15 ? ". Medalla de plata." : n >= 5 ? ". Medalla de bronce." : "."));
        for (int c = 0; c < casos.size(); c++)
            if (p.getInt("nivel" + sufijo(c), 0) >= casos.get(c).size())
                texto("Caso resuelto: " + titulos.get(c) + (p.getInt("fallos" + sufijo(c), 0) == 0 ? ". Medalla de deducción perfecta." : "."));
        boton("Volver al menú", this::menu);
    }

    void menu() {
        pantalla("Archivo Criminal");
        enMenu = true;
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.icono_esposas);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        caja.addView(logo, 0, new LinearLayout.LayoutParams(-1, 360));
        texto("Su rango: " + rango());
        for (int i = 0; i < casos.size(); i++) {
            final int c = i;
            int n = p.getInt("nivel" + sufijo(i), 0);
            boton("Caso " + (i + 1) + ": " + titulos.get(i) + (n >= casos.get(i).size() ? " (resuelto)" : ""), () -> { caso = c; abrirCaso(); });
        }
        boton("Mi compañero de investigación", this::companero);
        boton("Vestuario de personajes", extras::vestuario);
        boton("Configurar voces", this::voces);
        boton("Mis medallas", this::medallas);
        boton("Sonidos, vibración y letra", this::opciones);
        boton("Biblioteca de dominio público", this::biblioteca);
        boton("Buscar actualizaciones", this::buscarActualizacion);
        boton("Salir del juego", this::finish);
    }

    void abrirCaso() {
        pantalla(titulos.get(caso));
        if (p.getInt("nivel" + suf(), 0) < casos.get(caso).size()) boton("Jugar", this::nivel);
        boton("Investigar escenas", this::escenas);
        boton("Teléfono", () -> extras.telefono(this::abrirCaso));
        boton("Libreta de pistas", this::libreta);
        boton("Mi novela criminal", this::novela);
        boton("Empezar este caso de nuevo", () -> new AlertDialog.Builder(this).setMessage("¿Borrar el avance de este caso?")
            .setPositiveButton("Sí", (d, w) -> { p.edit().remove("nivel" + suf()).remove("novela" + suf()).remove("fallos" + suf()).remove("contactados").apply(); abrirCaso(); })
            .setNegativeButton("No", null).show());
        boton("Volver al menú", this::menu);
    }

    void libreta() {
        pantalla("Libreta de pistas");
        List<List<String>> c = casos.get(caso);
        int hasta = Math.min(p.getInt("nivel" + suf(), 0) + 1, c.size());
        for (int i = 0; i < hasta; i++)
            for (String s : c.get(i)) {
                if (s.startsWith("!")) texto("Pista: " + s.substring(1));
                else if (s.startsWith("Testigo|") || s.startsWith("Sospechoso|") || s.startsWith("Perito|")) {
                    String[] d = s.split("\\|", 2);
                    tarjeta(d[0], d[1]);
                }
            }
        boton("Volver al caso", this::abrirCaso);
    }

    void nivel() {
        int n = p.getInt("nivel" + suf(), 0);
        List<String> l = casos.get(caso).get(n);
        String titulo = l.get(0).substring(1);
        pantalla(titulo);
        List<String[]> dialogos = new ArrayList<>();
        List<String> opciones = new ArrayList<>();
        String pregunta = null, ayuda = null, ambiente = null, llamar = null;
        for (String s : l.subList(1, l.size())) {
            char c = s.charAt(0);
            if (c == '?') pregunta = s.substring(1);
            else if (c == '+' || c == '-' || c == '~') opciones.add(s);
            else if (c == '^') llamar = s.substring(1);
            else if (c == '=') ayuda = s.substring(1);
            else if (c == '@') ambiente = s.substring(1);
            else if (c == '!') texto("Nueva pista: " + s.substring(1));
            else {
                String[] d = s.split("\\|", 2);
                d[1] = poner(d[1]);
                dialogos.add(d);
                tarjeta(d[0], d[1]);
            }
        }
        if (ambiente != null) { sonido(ambiente); vibrar(0, 40, 80, 40, 80, 40); }
        boton("Escuchar escena", () -> { callar(); for (String[] d : dialogos) hablar(d[0], d[1]); });
        boton("Detener narración", this::callar);
        if (llamar != null && !p.getStringSet("contactados", new HashSet<String>()).contains(caso + ":" + llamar)) {
            texto("Para avanzar, llame o envíe un mensaje de voz a " + llamar + ".");
            boton("Abrir el teléfono", () -> extras.telefono(this::nivel));
        }
        else if (pregunta == null) boton("Cerrar el caso", () -> {
            guardar(titulo, dialogos, "");
            p.edit().putInt("nivel" + suf(), n + 1).apply();
            novela();
        });
        else {
            final String q = pregunta, h = ayuda;
            texto(q);
            Collections.shuffle(opciones);
            boton("Escuchar pregunta y opciones", () -> {
                callar();
                hablar("Narrador", q);
                for (String o : opciones) hablar("Narrador", o.substring(1).split("\\|")[0]);
            });
            for (String o : opciones) {
                String[] x = o.substring(1).split("\\|", 2);
                boton(x[0], () -> {
                    callar();
                    boolean bien = o.startsWith("+");
                    if (bien) {
                        guardar(titulo, dialogos, x[1]);
                        p.edit().putInt("nivel" + suf(), n + 1).apply();
                        vibrar(0, 100, 100, 100);
                    } else {
                        p.edit().putInt("fallos" + suf(), p.getInt("fallos" + suf(), 0) + 1).apply();
                        if (o.startsWith("~")) p.edit().putString("novela" + suf(), p.getString("novela" + suf(), "") + "Un giro inesperado\n" + x[1] + "\n").apply();
                        vibrar(0, 600);
                    }
                    new AlertDialog.Builder(this)
                        .setTitle(bien ? "Buena deducción" : o.startsWith("~") ? "La historia toma otro rumbo" : "Revise las pistas")
                        .setMessage(x[1]).setCancelable(false)
                        .setPositiveButton(bien ? "Siguiente nivel" : "Intentar otra vez", (d, w) -> { if (bien) nivel(); })
                        .show();
                });
            }
            if (h != null) boton("Pedir una pista a " + compa(), () -> { aviso(h); callar(); hablar("Compañero", h); });
        }
        boton("Volver al caso", this::abrirCaso);
    }

    void guardar(String titulo, List<String[]> dialogos, String resultado) {
        StringBuilder s = new StringBuilder(p.getString("novela" + suf(), ""));
        s.append(titulo).append("\n");
        for (String[] d : dialogos) {
            if (d[0].equals("Narrador")) s.append(d[1]).append("\n");
            else s.append("—").append(d[1]).append(" (").append(etiqueta(d[0])).append(")\n");
        }
        if (!resultado.isEmpty()) s.append(resultado).append("\n");
        p.edit().putString("novela" + suf(), s.append("\n").toString()).apply();
    }

    void novela() {
        pantalla("Mi novela: " + titulos.get(caso));
        String s = p.getString("novela" + suf(), "");
        if (s.isEmpty()) texto("Su novela comenzará cuando resuelva el primer nivel.");
        else {
            for (String x : s.split("\n")) if (!x.isEmpty()) texto(x);
            texto("Deducciones fallidas: " + p.getInt("fallos" + suf(), 0) + ". Rango: " + rango());
            boton("Escuchar novela", () -> { callar(); for (String x : s.split("\n")) if (!x.isEmpty()) hablar("Narrador", x); });
            boton("Detener narración", this::callar);
            boton("Compartir novela", () -> startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, s), "Compartir")));
        }
        boton("Volver al caso", this::abrirCaso);
    }

    void companero() {
        pantalla("Mi compañero de investigación");
        texto("Ahora: " + etiqueta("Compañero") + ". La voz se cambia en Configurar voces.");
        boton("Cambiar a hombre o mujer", () -> { p.edit().putBoolean("mujer", !mujer()).remove("compa").apply(); companero(); });
        boton("Cambiar nombre", () -> {
            EditText e = new EditText(this);
            e.setHint("Nombre");
            new AlertDialog.Builder(this).setTitle("Nombre").setView(e).setPositiveButton("Guardar", (d, w) -> {
                String s = e.getText().toString().trim();
                if (!s.isEmpty()) p.edit().putString("compa", s).apply();
                companero();
            }).show();
        });
        boton("Volver al menú", this::menu);
    }

    void opciones() {
        pantalla("Sonidos, vibración y letra");
        int v = p.getInt("sonido", 2);
        boton("Efectos de ambiente: " + (v == 0 ? "apagados" : v == 1 ? "volumen bajo" : "volumen alto"), () -> {
            p.edit().putInt("sonido", (v + 1) % 3).apply(); opciones(); sonido("reloj");
        });
        boton(p.getBoolean("vibra", true) ? "Vibración: activada" : "Vibración: desactivada", () -> {
            p.edit().putBoolean("vibra", !p.getBoolean("vibra", true)).apply(); opciones(); vibrar(0, 100);
        });
        boton(conMusica ? "Música: activada" : "Música: desactivada", () -> {
            conMusica = !conMusica;
            p.edit().putBoolean("musica", conMusica).apply();
            if (melodia != null) { if (conMusica) melodia.start(); else if (melodia.isPlaying()) melodia.pause(); }
            opciones();
        });
        boton("Cambiar tamaño de letra", () -> {
            int t = p.getInt("letra", 22) + 4;
            p.edit().putInt("letra", t > 34 ? 18 : t).apply();
            opciones();
        });
        boton("Volver al menú", this::menu);
    }

    void voces() {
        pantalla("Configurar voces");
        texto("Cada personaje puede tener su propio motor, voz, velocidad y tono.");
        for (String r : ROLES) boton("Voz de " + etiqueta(r), () -> personaje(r));
        boton("Abrir ajustes de voz del teléfono", () -> {
            try { startActivity(new Intent("com.android.settings.TTS_SETTINGS")); }
            catch (Exception e) { aviso("Abra los ajustes del teléfono y busque Texto a voz."); }
        });
        boton("Volver al menú", this::menu);
    }

    void personaje(String r) {
        pantalla("Voz de " + etiqueta(r));
        TextToSpeech actual = motor(motorDe(r));
        texto("Toque un motor y escuchará la prueba.");
        for (TextToSpeech.EngineInfo m : actual.getEngines())
            boton((m.name.equals(motorDe(r)) ? "Elegido: " : "Usar ") + m.label, () -> {
                p.edit().putString("motor" + r, m.name).remove("voz" + r).apply();
                fallidos.remove(m.name);
                personaje(r);
                hablar(r, "Hola, esta será mi voz.");
            });
        boton("Cambiar a la siguiente voz", () -> {
            List<Voice> v = vocesEs(motor(motorDe(r)));
            if (v.isEmpty()) { aviso("Este motor todavía no muestra voces en español. Intente otra vez."); return; }
            int k = -1;
            for (int j = 0; j < v.size(); j++) if (v.get(j).getName().equals(p.getString("voz" + r, ""))) k = j;
            k = (k + 1) % v.size();
            p.edit().putString("voz" + r, v.get(k).getName()).apply();
            aviso("Voz " + (k + 1) + " de " + v.size());
            callar(); hablar(r, "Esta es la voz número " + (k + 1));
        });
        boton("Más rápido", () -> ajustar("vel", r, .1f));
        boton("Más lento", () -> ajustar("vel", r, -.1f));
        boton("Tono más agudo", () -> ajustar("tono", r, .1f));
        boton("Tono más grave", () -> ajustar("tono", r, -.1f));
        boton("Volver a las voces", this::voces);
    }

    void ajustar(String clave, String r, float paso) {
        float base = clave.equals("vel") ? 1f : TONOS[Arrays.asList(ROLES).indexOf(r)];
        float v = Math.max(.5f, Math.min(2f, p.getFloat(clave + r, base) + paso));
        p.edit().putFloat(clave + r, v).apply();
        personaje(r);
        callar(); hablar(r, "Así sueno ahora.");
    }

    void biblioteca() {
        pantalla("Biblioteca de dominio público");
        texto("El caso de este juego es una historia original. Aquí puede leer más en bibliotecas en línea. Se abren en su navegador.");
        String[][] sitios = {
            {"Biblioteca Virtual Miguel de Cervantes", "https://www.cervantesvirtual.com"},
            {"Wikisource en español", "https://es.wikisource.org"},
            {"Proyecto Gutenberg en español", "https://www.gutenberg.org/browse/languages/es"}};
        for (String[] s : sitios) boton(s[0], () -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(s[1]))));
        boton("Volver al menú", this::menu);
    }

    @Override public void onBackPressed() { if (enMenu) super.onBackPressed(); else menu(); }
    @Override protected void onResume() {
        super.onResume();
        if (conMusica && melodia != null && !melodia.isPlaying()) melodia.start();
    }
    @Override protected void onPause() {
        if (melodia != null && melodia.isPlaying()) melodia.pause();
        super.onPause();
    }
    @Override protected void onStop() { super.onStop(); callar(); sonidos.liberar(); }
    @Override protected void onDestroy() {
        if (melodia != null) melodia.release();
        for (TextToSpeech t : motores.values()) t.shutdown();
        sonidos.liberar();
        super.onDestroy();
    }

    // Música de fondo en loop, bajita bajo la voz del lector y la
    // narración, igual que en Voces Famosas. La pista va en los
    // recursos de la app y se copia a la memoria temporal para sonar.
    MediaPlayer prepararMusica() {
        try {
            File archivo = new File(getCacheDir(), "musica.m4a");
            if (!archivo.exists() || archivo.length() == 0) {
                try (InputStream entrada = getAssets().open("musica.m4a");
                     FileOutputStream salida = new FileOutputStream(archivo)) {
                    byte[] bufer = new byte[8192];
                    int leidos;
                    while ((leidos = entrada.read(bufer)) != -1) {
                        salida.write(bufer, 0, leidos);
                    }
                }
            }
            MediaPlayer reproductor = new MediaPlayer();
            reproductor.setDataSource(archivo.getAbsolutePath());
            reproductor.setLooping(true);
            reproductor.setVolume(0.18f, 0.18f);
            reproductor.prepare();
            return reproductor;
        } catch (Exception e) {
            return null;
        }
    }

    // Consulta la última versión publicada en Releases y, si es más nueva
    // que la instalada, ofrece descargarla. Sin internet avisa y regresa.
    void buscarActualizacion() {
        pantalla("Buscando actualizaciones. Espera un momento.");
        new Thread(() -> {
            String mensaje;
            String enlaceDescarga = null;
            try {
                String actual = getPackageManager()
                        .getPackageInfo(getPackageName(), 0).versionName;
                HttpURLConnection conexion = (HttpURLConnection) new URL(
                        "https://api.github.com/repos/" + REPO + "/releases/latest")
                        .openConnection();
                conexion.setConnectTimeout(15000);
                conexion.setReadTimeout(15000);
                conexion.setRequestProperty("Accept", "application/vnd.github+json");
                StringBuilder cuerpo = new StringBuilder();
                try (BufferedReader lector = new BufferedReader(new InputStreamReader(
                        conexion.getInputStream(), StandardCharsets.UTF_8))) {
                    String linea;
                    while ((linea = lector.readLine()) != null) cuerpo.append(linea);
                }
                JSONObject publicacion = new JSONObject(cuerpo.toString());
                String ultima = publicacion.optString("tag_name", "").replaceFirst("^v", "");
                if (ultima.isEmpty() || compararVersiones(ultima, actual) <= 0) {
                    mensaje = "Ya tienes la última versión, la " + actual + ".";
                } else {
                    mensaje = "Hay una versión nueva, la " + ultima
                            + ". La tuya es la " + actual + ".";
                    JSONArray archivos = publicacion.optJSONArray("assets");
                    if (archivos != null) {
                        for (int i = 0; i < archivos.length(); i++) {
                            JSONObject archivo = archivos.getJSONObject(i);
                            if (archivo.optString("name").endsWith(".apk")) {
                                enlaceDescarga = archivo.optString("browser_download_url");
                                break;
                            }
                        }
                    }
                    if (enlaceDescarga == null || enlaceDescarga.isEmpty()) {
                        enlaceDescarga = publicacion.optString("html_url");
                    }
                }
            } catch (Exception e) {
                mensaje = "No se pudo buscar. Revisa tu conexión a internet e inténtalo otra vez.";
            }
            final String textoFinal = mensaje;
            final String enlaceFinal = enlaceDescarga;
            runOnUiThread(() -> {
                pantalla(textoFinal);
                if (enlaceFinal != null && !enlaceFinal.isEmpty()) {
                    boton("Descargar la actualización", () -> startActivity(
                            new Intent(Intent.ACTION_VIEW, Uri.parse(enlaceFinal))));
                }
                boton("Volver al menú", this::menu);
            });
        }).start();
    }

    // Compara versiones como 1.10 contra 1.9, número por número
    int compararVersiones(String a, String b) {
        String[] pa = a.split("\\.");
        String[] pb = b.split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            int na = i < pa.length ? soloNumero(pa[i]) : 0;
            int nb = i < pb.length ? soloNumero(pb[i]) : 0;
            if (na != nb) return Integer.compare(na, nb);
        }
        return 0;
    }

    int soloNumero(String parte) {
        String digitos = parte.replaceAll("[^0-9]", "");
        return digitos.isEmpty() ? 0 : Integer.parseInt(digitos);
    }
}
