package edu.estudiantat.upc.EETACEscape;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import java.text.NumberFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Utilitats visuals compartides: textos, formats i detalls de joc. */
public final class Ui {
    private Ui() {}

    public static final String[] STATIONS = {"MV", "CESA", "INFO", "ERM", "ER", "EG"};
    private static final Map<String, String> LEVEL_NAMES = new HashMap<>();
    private static final Map<String, String[]> ITEMS = new HashMap<>();
    static {
        LEVEL_NAMES.put("MV", "Mecànica de vol");
        LEVEL_NAMES.put("CESA", "CESA");
        LEVEL_NAMES.put("INFO", "Informàtica");
        LEVEL_NAMES.put("ERM", "Estructures");
        LEVEL_NAMES.put("ER", "Emissors i receptors");
        LEVEL_NAMES.put("EG", "Expressió gràfica");
        ITEMS.put("CAFE", new String[]{"Cafè", "Recupera energia entre classes. Un error més abans de perdre."});
        ITEMS.put("PISTA", new String[]{"Pista extra", "Desbloqueja una pista a qualsevol assignatura."});
        ITEMS.put("CASC", new String[]{"Casc", "Imprescindible per sobreviure a Estructures (ERM)."});
    }

    public static String levelName(Level level) {
        String n = LEVEL_NAMES.get(level.getAssignatura());
        if (n == null) n = LEVEL_NAMES.get(level.getId());
        return n != null ? n : level.getNom();
    }
    public static String levelName(String code) {
        String n = LEVEL_NAMES.get(code);
        return n != null ? n : code;
    }
    public static String levelCode(Level level) {
        return level.getAssignatura() != null ? level.getAssignatura() : level.getId();
    }
    public static String itemName(String id, Item item) {
        String[] c = ITEMS.get(id);
        if (c != null) return c[0];
        return item != null ? item.getNom() : id;
    }
    public static String itemDescription(String id, Item item) {
        String[] c = ITEMS.get(id);
        if (c != null) return c[1];
        return item != null ? item.getDescripcio() : "";
    }
    public static int artFor(String id) {
        String v = id == null ? "" : id.toUpperCase(Locale.ROOT);
        if (v.contains("CAFE")) return R.drawable.art_v_cafe;
        if (v.contains("CASC")) return R.drawable.art_v_casc;
        if (v.contains("PISTA")) return R.drawable.art_v_pista;
        return R.drawable.art_v_generic;
    }

    public static String number(int n) { return NumberFormat.getIntegerInstance(Locale.forLanguageTag("ca-ES")).format(n); }
    public static String euros(int cents) {
        return NumberFormat.getCurrencyInstance(new Locale("ca", "ES")).format(cents / 100.0);
    }
    public static String time(int seconds) {
        int s = Math.max(0, seconds), h = s / 3600, m = (s % 3600) / 60, r = s % 60;
        if (h > 0) return h + " h " + m + " min";
        if (m > 0) return m + " min " + String.format(Locale.ROOT, "%02d", r) + " s";
        return r + " s";
    }
    public static String initial(String name) {
        return name == null || name.trim().isEmpty() ? "?" : name.trim().substring(0, 1).toUpperCase(Locale.ROOT);
    }

    /* ---------- El llum: encès o apagat, com l'interruptor de la web ---------- */

    private static SharedPreferences settings(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
    public static void applyLight(Context c) {
        AppCompatDelegate.setDefaultNightMode(settings(c).getBoolean("llum", true)
                ? AppCompatDelegate.MODE_NIGHT_NO : AppCompatDelegate.MODE_NIGHT_YES);
    }
    public static void wireSwitch(ImageView view) {
        Context c = view.getContext();
        boolean on = settings(c).getBoolean("llum", true);
        view.setImageResource(on ? R.drawable.switch_on : R.drawable.switch_off);
        ViewCompat.setStateDescription(view, on ? "Encès" : "Apagat");
        view.setOnClickListener(v -> {
            settings(c).edit().putBoolean("llum", !on).apply();
            applyLight(c);
        });
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Comptador d'ECTS: compta xifra a xifra. */
    public static void countTo(TextView view, int from, int to, int duration) {
        if (animationsOff(view.getContext()) || from == to) { view.setText(number(to)); return; }
        ValueAnimator a = ValueAnimator.ofInt(from, to);
        a.setDuration(duration);
        a.addUpdateListener(an -> view.setText(number((int) an.getAnimatedValue())));
        a.start();
    }
    /** Diferència flotant (−5 / +5) que puja i s'esvaeix. */
    public static void floatDelta(TextView view, int delta) {
        if (delta == 0) return;
        Context c = view.getContext();
        view.setText((delta > 0 ? "+" : "−") + Math.abs(delta));
        view.setTextColor(ContextCompat.getColor(c, delta > 0 ? R.color.accent : R.color.stop));
        view.setAlpha(1f);
        view.setTranslationY(0);
        view.animate().alpha(0f).translationY(-dp(c, 16)).setStartDelay(500).setDuration(900).start();
    }

    static boolean animationsOff(Context c) {
        try {
            return android.provider.Settings.Global.getFloat(c.getContentResolver(),
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        } catch (Exception e) { return false; }
    }
}
