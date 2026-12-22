package com.diego.infodispositivo;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileReader;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int BG = Color.parseColor("#0F1115");
    private static final int CARD = Color.parseColor("#1A1E26");
    private static final int ACCENT = Color.parseColor("#4FC3F7");
    private static final int TEXT = Color.parseColor("#ECEFF1");
    private static final int MUTED = Color.parseColor("#90A4AE");

    private final List<String[]> sections = new ArrayList<>();
    private String reportText = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        collectInfo();
        setContentView(buildUi());
    }

    // ---------- coleta ----------
    private void section(String title, String[]... rows) {
        List<String> flat = new ArrayList<>();
        flat.add(title);
        for (String[] r : rows) flat.add(r[0] + "\u0001" + r[1]);
        sections.add(flat.toArray(new String[0]));
    }

    private static String[] row(String k, String v) {
        return new String[]{k, (v == null || v.trim().isEmpty()) ? "—" : v.trim()};
    }

    private void collectInfo() {
        // Aparelho
        section("📱 Aparelho",
                row("Modelo", Build.MODEL),
                row("Fabricante", capitalize(Build.MANUFACTURER)),
                row("Marca", capitalize(Build.BRAND)),
                row("Dispositivo", Build.DEVICE),
                row("Produto", Build.PRODUCT),
                row("Hardware", Build.HARDWARE),
                row("Placa (board)", Build.BOARD));

        // Sistema
        String oneUi = oneUiVersion();
        List<String[]> sys = new ArrayList<>();
        sys.add(row("Android", Build.VERSION.RELEASE + "  (API " + Build.VERSION.SDK_INT + ")"));
        if (oneUi != null) sys.add(row("One UI", oneUi));
        sys.add(row("Patch de segurança", Build.VERSION.SECURITY_PATCH));
        sys.add(row("Kernel", kernelVersion()));
        sys.add(row("Google Play Services", playServicesVersion()));
        sys.add(row("Versão da banda base", Build.getRadioVersion()));
        sys.add(row("Bootloader", Build.BOOTLOADER));
        sys.add(row("Build", Build.DISPLAY));
        sys.add(row("Fingerprint", Build.FINGERPRINT));
        sys.add(row("Tempo ligado", formatUptime()));
        section("🤖 Sistema", sys.toArray(new String[0][]));

        // Tela
        DisplayMetrics dm = new DisplayMetrics();
        Display display = ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay();
        display.getRealMetrics(dm);
        float refresh = display.getRefreshRate();
        double inches = Math.sqrt(Math.pow(dm.widthPixels / dm.xdpi, 2)
                + Math.pow(dm.heightPixels / dm.ydpi, 2));
        section("🖥️ Tela",
                row("Resolução", dm.widthPixels + " × " + dm.heightPixels + " px"),
                row("Densidade", dm.densityDpi + " dpi  (" + trim(dm.density) + "x)"),
                row("Taxa de atualização", trim(refresh) + " Hz"),
                row("Tamanho aprox.", String.format(Locale.US, "%.1f\"", inches)),
                row("Orientação", getResources().getConfiguration().orientation
                        == Configuration.ORIENTATION_LANDSCAPE ? "Paisagem" : "Retrato"));

        // Processador e memória
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        StringBuilder abis = new StringBuilder();
        for (String a : Build.SUPPORTED_ABIS) {
            if (abis.length() > 0) abis.append(", ");
            abis.append(a);
        }
        section("⚙️ Processador e memória",
                row("Arquitetura (ABI)", abis.toString()),
                row("Núcleos de CPU", String.valueOf(Runtime.getRuntime().availableProcessors())),
                row("RAM total", formatBytes(mi.totalMem)),
                row("RAM livre", formatBytes(mi.availMem)));

        // Armazenamento
        StatFs stat = new StatFs(Environment.getDataDirectory().getPath());
        section("💾 Armazenamento interno",
                row("Total", formatBytes(stat.getTotalBytes())),
                row("Livre", formatBytes(stat.getAvailableBytes())),
                row("Usado", formatBytes(stat.getTotalBytes() - stat.getAvailableBytes())));

        // Bateria
        Intent bat = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (bat != null) {
            int level = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int pct = scale > 0 ? Math.round(level * 100f / scale) : -1;
            int status = bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            int plugged = bat.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            int temp = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            int voltage = bat.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            int health = bat.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
            section("🔋 Bateria",
                    row("Carga", pct + "%"),
                    row("Estado", batteryStatus(status, plugged)),
                    row("Temperatura", trim(temp / 10f) + " °C"),
                    row("Voltagem", voltage + " mV"),
                    row("Saúde", batteryHealth(health)));
        }

        reportText = buildReport();
    }

    private String kernelVersion() {
        try (BufferedReader br = new BufferedReader(new FileReader("/proc/version"))) {
            String line = br.readLine();
            if (line != null && line.startsWith("Linux version ")) {
                String rest = line.substring("Linux version ".length());
                int sp = rest.indexOf(' ');
                return sp > 0 ? rest.substring(0, sp) : rest;
            }
        } catch (Exception ignored) { }
        String v = System.getProperty("os.version");
        return v != null ? v : "—";
    }

    private String playServicesVersion() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo("com.google.android.gms", 0);
            long code = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
            return pi.versionName + "  (" + code + ")";
        } catch (Exception e) {
            return "Não encontrado";
        }
    }

    private String oneUiVersion() {
        String v = systemProperty("ro.build.version.oneui");
        if (v == null || v.isEmpty()) return null;
        try {
            int n = Integer.parseInt(v);
            return (n / 10000) + "." + ((n % 10000) / 100);
        } catch (NumberFormatException e) {
            return v;
        }
    }

    private String systemProperty(String key) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method get = sp.getMethod("get", String.class);
            Object r = get.invoke(null, key);
            return r != null ? r.toString() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private String batteryStatus(int status, int plugged) {
        String s;
        switch (status) {
            case BatteryManager.BATTERY_STATUS_CHARGING: s = "Carregando"; break;
            case BatteryManager.BATTERY_STATUS_FULL: s = "Cheia"; break;
            case BatteryManager.BATTERY_STATUS_DISCHARGING: s = "Descarregando"; break;
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: s = "Não carregando"; break;
            default: s = "Desconhecido";
        }
        if (plugged == BatteryManager.BATTERY_PLUGGED_AC) s += " (tomada)";
        else if (plugged == BatteryManager.BATTERY_PLUGGED_USB) s += " (USB)";
        else if (plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS) s += " (sem fio)";
        return s;
    }

    private String batteryHealth(int health) {
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD: return "Boa";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: return "Superaquecida";
            case BatteryManager.BATTERY_HEALTH_DEAD: return "Morta";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return "Sobretensão";
            case BatteryManager.BATTERY_HEALTH_COLD: return "Fria";
            default: return "Desconhecida";
        }
    }

    private String formatUptime() {
        long s = SystemClock.elapsedRealtime() / 1000;
        long d = s / 86400, h = (s % 86400) / 3600, m = (s % 3600) / 60;
        if (d > 0) return d + "d " + h + "h " + m + "min";
        if (h > 0) return h + "h " + m + "min";
        return m + "min";
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double v = bytes;
        String[] units = {"KB", "MB", "GB", "TB"};
        int i = -1;
        do { v /= 1024; i++; } while (v >= 1024 && i < units.length - 1);
        return String.format(Locale.US, "%.2f %s", v, units[i]);
    }

    private static String trim(float v) {
        if (v == Math.floor(v)) return String.valueOf((int) v);
        return String.format(Locale.US, "%.1f", v);
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private String buildReport() {
        StringBuilder sb = new StringBuilder("Info do Dispositivo\n");
        for (String[] sec : sections) {
            sb.append("\n").append(sec[0]).append("\n");
            for (int i = 1; i < sec.length; i++) {
                String[] kv = sec[i].split("\u0001", 2);
                sb.append("• ").append(kv[0]).append(": ").append(kv[1]).append("\n");
            }
        }
        return sb.toString().trim();
    }

    // ---------- interface ----------
    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(24), dp(16), dp(24));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Info do Dispositivo");
        title.setTextColor(TEXT);
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(Build.MODEL + "  •  Android " + Build.VERSION.RELEASE + "  •  v1.0");
        subtitle.setTextColor(MUTED);
        subtitle.setTextSize(14);
        subtitle.setPadding(0, dp(4), 0, dp(16));
        root.addView(subtitle);

        for (String[] sec : sections) root.addView(card(sec));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(8), 0, 0);

        Button copy = makeButton("📋 Copiar tudo");
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("Info do Dispositivo", reportText));
                Toast.makeText(MainActivity.this, "Copiado!", Toast.LENGTH_SHORT).show();
            }
        });
        Button share = makeButton("↗ Compartilhar");
        share.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_SUBJECT, "Info do Dispositivo");
                i.putExtra(Intent.EXTRA_TEXT, reportText);
                startActivity(Intent.createChooser(i, "Compartilhar informações"));
            }
        });

        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        bp.rightMargin = dp(8);
        buttons.addView(copy, bp);
        buttons.addView(share, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(buttons);

        return scroll;
    }

    private Button makeButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.parseColor("#06222E"));
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setBackground(rounded(ACCENT, 14));
        b.setPadding(dp(12), dp(12), dp(12), dp(12));
        return b;
    }

    private View card(String[] sec) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(CARD, 16));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);

        TextView head = new TextView(this);
        head.setText(sec[0]);
        head.setTextColor(ACCENT);
        head.setTextSize(16);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setPadding(0, 0, 0, dp(8));
        card.addView(head);

        for (int i = 1; i < sec.length; i++) {
            String[] kv = sec[i].split("\u0001", 2);
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setPadding(0, dp(3), 0, dp(3));

            TextView k = new TextView(this);
            k.setText(kv[0]);
            k.setTextColor(MUTED);
            k.setTextSize(14);
            line.addView(k, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView val = new TextView(this);
            val.setText(kv[1]);
            val.setTextColor(TEXT);
            val.setTextSize(14);
            val.setGravity(Gravity.END);
            val.setTextIsSelectable(true);
            line.addView(val, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f));

            card.addView(line);
        }
        return card;
    }
}
