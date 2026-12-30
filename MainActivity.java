package com.karime.archivocriminal;

import android.app.*;
import android.content.*;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.speech.tts.*;
import android.widget.*;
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
    static final String[] ROLES = {"Narrador","Detective","Compañero","Forense","Testigo","Perito","Sospechoso","AbogadoDefensa","AbogadaVíctima"};
    SharedPreferences p;
    TextToSpeech tts;
    boolean listo, enMenu, conMusica = true;
    MediaPlayer melodia;
    LinearLayout caja;
    final List<List<String>> niveles = new ArrayList<>();

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        p = getSharedPreferences("juego", 0);
        cargar();
        iniciarVoz();
        conMusica = p.getBoolean("musica", true);
        melodia = prepararMusica();
        if (conMusica && melodia != null) melodia.start();
        menu();
    }

    void cargar() {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open("caso.txt"), "UTF-8"))) {
            String s;
            while ((s = r.readLine()) != null) {
                if (s.startsWith("#")) niveles.add(new ArrayList<String>());
                if (!s.isEmpty()) niveles.get(niveles.size() - 1).add(s);
            }
        } catch (IOException e) { throw new RuntimeException(e); }
    }

    void iniciarVoz() {
        if (tts != null) tts.shutdown();
        listo = false;
        TextToSpeech.OnInitListener l = estado -> {
            listo = estado == TextToSpeech.SUCCESS;
            if (listo) tts.setLanguage(new Locale("es", "MX"));
        };
        String motor = p.getString("motor", null);
        tts = motor == null ? new TextToSpeech(this, l) : new TextToSpeech(this, l, motor);
    }

    void hablar(String rol, String texto) {
        if (!listo) { aviso("La voz aún no está lista. Intente de nuevo."); return; }
        tts.setLanguage(new Locale("es", "MX"));
        String nombre = p.getString("voz" + rol, "");
        if (tts.getVoices() != null)
            for (Voice v : tts.getVoices()) if (v.getName().equals(nombre)) tts.setVoice(v);
        tts.setSpeechRate(p.getFloat("vel" + rol, 1f));
        tts.setPitch(p.getFloat("tono" + rol, 1f));
        tts.speak(texto, TextToSpeech.QUEUE_ADD, null, "t" + System.nanoTime());
    }

    void callar() { if (tts != null) tts.stop(); }
    void aviso(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    void pantalla(String titulo) {
        callar();
        enMenu = false;
        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true);
        caja = new LinearLayout(this);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding(32, 32, 32, 32);
        sv.addView(caja);
        setContentView(sv);
        TextView t = texto(titulo);
        t.setTextSize(p.getInt("letra", 22) + 6);
        if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
    }

    TextView texto(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(p.getInt("letra", 22));
        t.setPadding(0, 16, 0, 16);
        t.setFocusable(true);
        caja.addView(t);
        return t;
    }

    void boton(String s, Runnable r) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(p.getInt("letra", 22));
        b.setOnClickListener(v -> r.run());
        caja.addView(b);
    }

    void menu() {
        pantalla("Archivo Criminal");
        enMenu = true;
        int n = p.getInt("nivel", 0);
        if (n < niveles.size()) boton(n == 0 ? "Comenzar caso: La última página" : "Continuar caso", this::nivel);
        boton("Mi novela criminal", this::novela);
        boton("Nueva partida", () -> new AlertDialog.Builder(this).setMessage("¿Borrar el avance y empezar de nuevo?")
            .setPositiveButton("Sí", (d, w) -> { p.edit().remove("nivel").remove("novela").remove("fallos").apply(); menu(); })
            .setNegativeButton("No", null).show());
        boton("Configurar voces", this::voces);
        boton("Cambiar tamaño de letra", () -> {
            int t = p.getInt("letra", 22) + 4;
            p.edit().putInt("letra", t > 34 ? 18 : t).apply();
            menu();
        });
        boton("Biblioteca de dominio público", this::biblioteca);
        boton(conMusica ? "Música: activada" : "Música: desactivada", () -> {
            conMusica = !conMusica;
            p.edit().putBoolean("musica", conMusica).apply();
            if (melodia != null) {
                if (conMusica) melodia.start();
                else if (melodia.isPlaying()) melodia.pause();
            }
            menu();
        });
        boton("Buscar actualizaciones", this::buscarActualizacion);
        boton("Salir del juego", this::finish);
    }

    void nivel() {
        int n = p.getInt("nivel", 0);
        List<String> l = niveles.get(n);
        pantalla(l.get(0).substring(1));
        List<String[]> dialogos = new ArrayList<>();
        List<String> opciones = new ArrayList<>();
        String pregunta = null;
        for (String s : l.subList(1, l.size())) {
            if (s.startsWith("?")) pregunta = s.substring(1);
            else if (s.startsWith("+") || s.startsWith("-")) opciones.add(s);
            else {
                String[] d = s.split("\\|", 2);
                dialogos.add(d);
                texto(d[0] + ": " + d[1]);
            }
        }
        boton("Escuchar escena", () -> { callar(); for (String[] d : dialogos) hablar(d[0], d[1]); });
        boton("Detener narración", this::callar);
        if (pregunta == null) {
            boton("Cerrar el caso", () -> {
                guardar(l.get(0).substring(1), dialogos, "");
                p.edit().putInt("nivel", n + 1).apply();
                novela();
            });
        } else {
            final String q = pregunta;
            texto(q);
            boton("Escuchar pregunta y opciones", () -> {
                callar();
                hablar("Compañero", q);
                for (int i = 2; i < caja.getChildCount(); i++) {
                    View v = caja.getChildAt(i);
                    if (v.getTag() != null) hablar("Compañero", (String) v.getTag());
                }
            });
            Collections.shuffle(opciones);
            for (String o : opciones) {
                String[] x = o.substring(1).split("\\|", 2);
                boton(x[0], () -> {
                    callar();
                    boolean bien = o.startsWith("+");
                    if (bien) {
                        guardar(l.get(0).substring(1), dialogos, x[1]);
                        p.edit().putInt("nivel", n + 1).apply();
                    } else p.edit().putInt("fallos", p.getInt("fallos", 0) + 1).apply();
                    AlertDialog.Builder a = new AlertDialog.Builder(this)
                        .setTitle(bien ? "Buena deducción" : "Revise las pistas")
                        .setMessage(x[1]).setCancelable(false)
                        .setPositiveButton(bien ? "Siguiente nivel" : "Intentar otra vez",
                            (d, w) -> { callar(); if (bien) nivel(); });
                    a.show();
                });
                caja.getChildAt(caja.getChildCount() - 1).setTag(x[0]);
            }
        }
        boton("Volver al menú", this::menu);
    }

    void guardar(String titulo, List<String[]> dialogos, String resultado) {
        StringBuilder s = new StringBuilder(p.getString("novela", ""));
        s.append(titulo).append("\n");
        for (String[] d : dialogos) {
            if (d[0].equals("Narrador")) s.append(d[1]).append("\n");
            else s.append("—").append(d[1]).append(" (").append(d[0]).append(")\n");
        }
        if (!resultado.isEmpty()) s.append(resultado).append("\n");
        p.edit().putString("novela", s.append("\n").toString()).apply();
    }

    void novela() {
        pantalla("Mi novela criminal");
        String s = p.getString("novela", "");
        if (s.isEmpty()) texto("Su novela comenzará cuando resuelva el primer nivel.");
        else {
            for (String linea : s.split("\n")) if (!linea.isEmpty()) texto(linea);
            texto("Deducciones fallidas: " + p.getInt("fallos", 0));
            boton("Escuchar novela", () -> { callar(); for (String x : s.split("\n")) if (!x.isEmpty()) hablar("Narrador", x); });
            boton("Detener narración", this::callar);
            boton("Compartir novela", () -> startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, s), "Compartir")));
        }
        boton("Volver al menú", this::menu);
    }

    void voces() {
        pantalla("Configurar voces");
        texto("Elija el motor y después personalice cada personaje.");
        boton("Motor de texto a voz", () -> {
            List<TextToSpeech.EngineInfo> m = tts.getEngines();
            String[] nombres = new String[m.size()];
            for (int i = 0; i < m.size(); i++) nombres[i] = m.get(i).label;
            new AlertDialog.Builder(this).setTitle("Motor").setItems(nombres, (d, i) -> {
                SharedPreferences.Editor e = p.edit().putString("motor", m.get(i).name);
                for (String r : ROLES) e.remove("voz" + r);
                e.apply();
                iniciarVoz();
                aviso("Motor cambiado");
            }).show();
        });
        for (String r : ROLES) boton("Voz de " + r, () -> personaje(r));
        boton("Volver al menú", this::menu);
    }

    void personaje(String r) {
        pantalla("Voz de " + r);
        texto("Velocidad: " + Math.round(p.getFloat("vel" + r, 1f) * 100) + " por ciento. Tono: "
            + Math.round(p.getFloat("tono" + r, 1f) * 100) + " por ciento.");
        boton("Elegir voz en español", () -> {
            List<String> v = new ArrayList<>();
            if (listo && tts.getVoices() != null)
                for (Voice x : tts.getVoices()) if (x.getLocale().getLanguage().startsWith("es")) v.add(x.getName());
            if (v.isEmpty()) { aviso("Este motor no muestra voces en español."); return; }
            Collections.sort(v);
            String[] etiquetas = new String[v.size()];
            for (int i = 0; i < v.size(); i++) etiquetas[i] = "Voz " + (i + 1) + ": " + v.get(i);
            new AlertDialog.Builder(this).setTitle("Voces").setItems(etiquetas, (d, i) -> {
                p.edit().putString("voz" + r, v.get(i)).apply();
                callar();
                hablar(r, "Hola, esta será mi voz.");
            }).show();
        });
        boton("Más rápido", () -> ajustar("vel", r, .1f));
        boton("Más lento", () -> ajustar("vel", r, -.1f));
        boton("Tono más agudo", () -> ajustar("tono", r, .1f));
        boton("Tono más grave", () -> ajustar("tono", r, -.1f));
        boton("Probar voz", () -> { callar(); hablar(r, "Investigador, tenemos un nuevo caso."); });
        boton("Volver a las voces", this::voces);
    }

    void ajustar(String clave, String r, float paso) {
        float v = Math.max(.5f, Math.min(2f, p.getFloat(clave + r, 1f) + paso));
        p.edit().putFloat(clave + r, v).apply();
        personaje(r);
        aviso((clave.equals("vel") ? "Velocidad " : "Tono ") + Math.round(v * 100) + " por ciento");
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
    @Override protected void onStop() { super.onStop(); callar(); }
    @Override protected void onDestroy() {
        if (melodia != null) melodia.release();
        if (tts != null) tts.shutdown();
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
