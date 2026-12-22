package com.diego.infodispositivo;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.BroadcastReceiver;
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
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.telephony.TelephonyManager;
import android.util.DisplayMetrics;
import android.util.Size;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileReader;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private static final int BG = Color.parseColor("#0F1115");
    private static final int CARD = Color.parseColor("#1A1E26");
    private static final int ACCENT = Color.parseColor("#4FC3F7");
    private static final int TEXT = Color.parseColor("#ECEFF1");
    private static final int MUTED = Color.parseColor("#90A4AE");
    private static final String[] TABS = {"Dispositivo", "Sistema", "Tela", "Bateria", "Sensores"};

    // aba -> lista de seções; seção = [título, "chave\u0001valor", ...]
    private final Map<String, List<String[]>> tabs = new LinkedHashMap<>();
    private String currentTab = TABS[0];
    private LinearLayout content;
    private final List<Button> tabButtons = new ArrayList<>();
    private BroadcastReceiver batteryReceiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        collectInfo();
        setContentView(buildUi());
        showTab(currentTab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        batteryReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                updateBattery(intent);
                if ("Bateria".equals(currentTab)) showTab(currentTab);
            }
        };
        registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (batteryReceiver != null) {
            unregisterReceiver(batteryReceiver);
            batteryReceiver = null;
        }
    }

    // ---------- coleta ----------
    private void section(String tab, String title, String[]... rows) {
        List<String> flat = new ArrayList<>();
        flat.add(title);
        for (String[] r : rows) flat.add(r[0] + "\u0001" + r[1]);
        List<String[]> list = tabs.get(tab);
        if (list == null) { list = new ArrayList<>(); tabs.put(tab, list); }
        list.add(flat.toArray(new String[0]));
    }

    private static String[] row(String k, String v) {
        return new String[]{k, (v == null || v.trim().isEmpty()) ? "—" : v.trim()};
    }

    private void collectInfo() {
        // ===== Dispositivo =====
        section("Dispositivo", "📱 Aparelho",
                row("Modelo", Build.MODEL),
                row("Fabricante", capitalize(Build.MANUFACTURER)),
                row("Marca", capitalize(Build.BRAND)),
                row("Dispositivo", Build.DEVICE),
                row("Produto", Build.PRODUCT),
                row("Hardware", Build.HARDWARE),
                row("Placa (board)", Build.BOARD));

        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        StringBuilder abis = new StringBuilder();
        for (String a : Build.SUPPORTED_ABIS) {
            if (abis.length() > 0) abis.append(", ");
            abis.append(a);
        }
        section("Dispositivo", "⚙️ Processador e memória",
                row("Arquitetura (ABI)", abis.toString()),
                row("Núcleos de CPU", String.valueOf(Runtime.getRuntime().availableProcessors())),
                row("RAM total", formatBytes(mi.totalMem)),
                row("RAM livre", formatBytes(mi.availMem)));

        StatFs stat = new StatFs(Environment.getDataDirectory().getPath());
        section("Dispositivo", "💾 Armazenamento interno",
                row("Total", formatBytes(stat.getTotalBytes())),
                row("Livre", formatBytes(stat.getAvailableBytes())),
                row("Usado", formatBytes(stat.getTotalBytes() - stat.getAvailableBytes())));

        collectCameras();

        // ===== Sistema =====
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
        section("Sistema", "🤖 Sistema", sys.toArray(new String[0][]));

        collectNetwork();

        // ===== Tela =====
        DisplayMetrics dm = new DisplayMetrics();
        Display display = ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay();
        display.getRealMetrics(dm);
        float refresh = display.getRefreshRate();
        double inches = Math.sqrt(Math.pow(dm.widthPixels / dm.xdpi, 2)
                + Math.pow(dm.heightPixels / dm.ydpi, 2));
        StringBuilder modes = new StringBuilder();
        if (Build.VERSION.SDK_INT >= 23) {
            for (Display.Mode m : display.getSupportedModes()) {
                String r = trim(m.getRefreshRate()) + " Hz";
                if (modes.indexOf(r) < 0) {
                    if (modes.length() > 0) modes.append(", ");
                    modes.append(r);
                }
            }
        }
        section("Tela", "🖥️ Tela",
                row("Resolução", dm.widthPixels + " × " + dm.heightPixels + " px"),
                row("Densidade", dm.densityDpi + " dpi  (" + trim(dm.density) + "x)"),
                row("Taxa de atualização", trim(refresh) + " Hz"),
                row("Modos suportados", modes.length() > 0 ? modes.toString() : trim(refresh) + " Hz"),
                row("Tamanho aprox.", String.format(Locale.US, "%.1f\"", inches)),
                row("Orientação", getResources().getConfiguration().orientation
                        == Configuration.ORIENTATION_LANDSCAPE ? "Paisagem" : "Retrato"));

        // ===== Bateria (ao vivo) =====
        Intent bat = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        updateBattery(bat);

        // ===== Sensores =====
        collectSensors();
    }

    private void collectCameras() {
        try {
            CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
            String[] ids = cm.getCameraIdList();
            List<String[]> rows = new ArrayList<>();
            rows.add(row("Quantidade", String.valueOf(ids.length)));
            for (String id : ids) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                String face = facing == null ? "?"
                        : facing == CameraCharacteristics.LENS_FACING_BACK ? "Traseira"
                        : facing == CameraCharacteristics.LENS_FACING_FRONT ? "Frontal" : "Externa";
                Size size = cc.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE);
                String desc = "—";
                if (size != null) {
                    double mp = size.getWidth() * (double) size.getHeight() / 1_000_000.0;
                    desc = String.format(Locale.US, "%.1f MP  (%d × %d)", mp,
                            size.getWidth(), size.getHeight());
                }
                Boolean flash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (flash != null && flash) desc += "  •  flash";
                rows.add(row("Câmera " + id + " (" + face + ")", desc));
            }
            section("Dispositivo", "📷 Câmeras", rows.toArray(new String[0][]));
        } catch (Exception e) {
            section("Dispositivo", "📷 Câmeras", row("Câmeras", "Não foi possível ler"));
        }
    }

    private void collectNetwork() {
        List<String[]> rows = new ArrayList<>();
        try {
            TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
            if (tm != null) {
                rows.add(row("Operadora (rede)", tm.getNetworkOperatorName()));
                rows.add(row("Operadora (SIM)", tm.getSimOperatorName()));
            }
        } catch (Exception ignored) { }
        // IPs locais sem permissão, via interfaces de rede
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (addr.isLoopbackAddress()) continue;
                    rows.add(row("IP (" + ni.getName() + ")", addr.getHostAddress()));
                }
            }
        } catch (Exception ignored) { }
        rows.add(row("Nome da rede Wi-Fi (SSID)", "Requer permissão"));
        rows.add(row("Sinal / tipo de conexão", "Requer permissão"));
        section("Sistema", "🌐 Rede", rows.toArray(new String[0][]));
    }

    private void collectSensors() {
        SensorManager sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        List<Sensor> sensors = sm.getSensorList(Sensor.TYPE_ALL);
        List<String[]> rows = new ArrayList<>();
        rows.add(row("Quantidade", String.valueOf(sensors.size())));
        for (Sensor s : sensors) {
            String detail = sensorTypeName(s.getType()) + "  •  " + s.getVendor();
            if (s.getPower() > 0) detail += "  •  " + trim(s.getPower()) + " mA";
            rows.add(row(s.getName(), detail));
        }
        section("Sensores", "🧭 Sensores", rows.toArray(new String[0][]));
    }

    private String sensorTypeName(int type) {
        switch (type) {
            case Sensor.TYPE_ACCELEROMETER: return "Acelerômetro";
            case Sensor.TYPE_MAGNETIC_FIELD: return "Magnetômetro";
            case Sensor.TYPE_GYROSCOPE: return "Giroscópio";
            case Sensor.TYPE_LIGHT: return "Luz ambiente";
            case Sensor.TYPE_PRESSURE: return "Pressão";
            case Sensor.TYPE_PROXIMITY: return "Proximidade";
            case Sensor.TYPE_GRAVITY: return "Gravidade";
            case Sensor.TYPE_LINEAR_ACCELERATION: return "Aceleração linear";
            case Sensor.TYPE_ROTATION_VECTOR: return "Vetor de rotação";
            case Sensor.TYPE_RELATIVE_HUMIDITY: return "Umidade";
            case Sensor.TYPE_AMBIENT_TEMPERATURE: return "Temperatura";
            case Sensor.TYPE_STEP_COUNTER: return "Contador de passos";
            case Sensor.TYPE_STEP_DETECTOR: return "Detector de passos";
            case Sensor.TYPE_HEART_RATE: return "Batimento cardíaco";
            case Sensor.TYPE_GAME_ROTATION_VECTOR: return "Rotação (jogo)";
            case Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR: return "Rotação geomagnética";
            case Sensor.TYPE_SIGNIFICANT_MOTION: return "Movimento significativo";
            case 22: // tilt detector return "Inclinação";
            case 23: // wake gesture return "Gesto de acordar";
            case 25: // pick up gesture return "Pegar o aparelho";
            case Sensor.TYPE_STATIONARY_DETECT: return "Parado";
            case Sensor.TYPE_MOTION_DETECT: return "Movimento";
            case Sensor.TYPE_LOW_LATENCY_OFFBODY_DETECT: return "Fora do corpo";
            default: return "Tipo " + type;
        }
    }

    private void updateBattery(Intent bat) {
        List<String[]> rows = new ArrayList<>();
        if (bat != null) {
            int level = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int pct = scale > 0 ? Math.round(level * 100f / scale) : -1;
            int status = bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            int plugged = bat.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            int temp = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            int voltage = bat.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            int health = bat.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
            rows.add(row("Carga", pct + "%"));
            rows.add(row("Estado", batteryStatus(status, plugged)));
            rows.add(row("Carregando", status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL ? "Sim" : "Não"));
            if (Build.VERSION.SDK_INT >= 34) {
                int cycles = bat.getIntExtra("cycle_count", -1);
                rows.add(row("Ciclos", cycles >= 0 ? String.valueOf(cycles) : "Não informado"));
            } else {
                rows.add(row("Ciclos", "Não informado (Android < 14)"));
            }
            rows.add(row("Saúde", batteryHealth(health)));
            rows.add(row("Temperatura", trim(temp / 10f) + " °C"));
            rows.add(row("Voltagem", voltage + " mV"));
            String tech = bat.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
            if (tech != null) rows.add(row("Tecnologia", tech));
        }
        BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        if (bm != null) {
            int current = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            if (current != Integer.MIN_VALUE && current != 0) {
                rows.add(row("Corrente agora", trim(Math.abs(current) / 1000f) + " mA"));
            }
            long energy = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER);
            if (energy != Long.MIN_VALUE && energy > 0) {
                rows.add(row("Energia restante", trim(energy / 1_000_000f) + " mWh"));
            }
        }
        tabs.remove("Bateria");
        // recoloca na posição certa da ordem das abas
        Map<String, List<String[]>> ordered = new LinkedHashMap<>();
        for (String t : TABS) {
            if ("Bateria".equals(t)) {
                List<String> flat = new ArrayList<>();
                flat.add("🔋 Bateria (ao vivo)");
                for (String[] r : rows) flat.add(r[0] + "\u0001" + r[1]);
                List<String[]> list = new ArrayList<>();
                list.add(flat.toArray(new String[0]));
                ordered.put(t, list);
            } else if (tabs.containsKey(t)) {
                ordered.put(t, tabs.get(t));
            }
        }
        tabs.clear();
        tabs.putAll(ordered);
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
        StringBuilder sb = new StringBuilder("Info do Dispositivo v2.0\n");
        for (String tab : TABS) {
            List<String[]> secs = tabs.get(tab);
            if (secs == null) continue;
            for (String[] sec : secs) {
                sb.append("\n").append(sec[0]).append("\n");
                for (int i = 1; i < sec.length; i++) {
                    String[] kv = sec[i].split("\u0001", 2);
                    sb.append("• ").append(kv[0]).append(": ").append(kv[1]).append("\n");
                }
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
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(16), dp(24), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText("Info do Dispositivo");
        title.setTextColor(TEXT);
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(Build.MODEL + "  •  Android " + Build.VERSION.RELEASE + "  •  v2.0");
        subtitle.setTextColor(MUTED);
        subtitle.setTextSize(14);
        subtitle.setPadding(0, dp(4), 0, dp(12));
        root.addView(subtitle);

        // barra de abas
        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        for (final String tab : TABS) {
            Button b = new Button(this);
            b.setText(tab);
            b.setTextSize(14);
            b.setAllCaps(false);
            b.setPadding(dp(16), dp(8), dp(16), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            b.setLayoutParams(lp);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showTab(tab); }
            });
            tabButtons.add(b);
            tabBar.addView(b);
        }
        tabScroll.addView(tabBar);
        root.addView(tabScroll);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(12), 0, dp(8));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(8), 0, 0);

        Button copy = makeButton("📋 Copiar tudo");
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("Info do Dispositivo", buildReport()));
                Toast.makeText(MainActivity.this, "Copiado!", Toast.LENGTH_SHORT).show();
            }
        });
        Button share = makeButton("↗ Compartilhar");
        share.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_SUBJECT, "Info do Dispositivo");
                i.putExtra(Intent.EXTRA_TEXT, buildReport());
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

        return root;
    }

    private void showTab(String tab) {
        currentTab = tab;
        for (int i = 0; i < TABS.length; i++) {
            Button b = tabButtons.get(i);
            boolean active = TABS[i].equals(tab);
            b.setBackground(rounded(active ? ACCENT : CARD, 20));
            b.setTextColor(active ? Color.parseColor("#06222E") : MUTED);
            b.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        content.removeAllViews();
        List<String[]> secs = tabs.get(tab);
        if (secs != null) for (String[] sec : secs) content.addView(card(sec));
        if ("Tela".equals(tab)) {
            Button test = makeButton("🎨 Teste de tela (cores)");
            test.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { startScreenTest(); }
            });
            content.addView(test);
            TextView hint = new TextView(this);
            hint.setText("Toque para trocar a cor e procurar pixel morto/manchas. "
                    + "Na última cor, toque para sair.");
            hint.setTextColor(MUTED);
            hint.setTextSize(13);
            hint.setPadding(dp(4), dp(8), dp(4), 0);
            content.addView(hint);
        }
    }

    private void startScreenTest() {
        final int[] colors = {Color.WHITE, Color.BLACK, Color.RED, Color.GREEN,
                Color.BLUE, Color.GRAY, Color.YELLOW, Color.CYAN, Color.MAGENTA};
        final String[] names = {"Branco", "Preto", "Vermelho", "Verde",
                "Azul", "Cinza", "Amarelo", "Ciano", "Magenta"};
        final TextView full = new TextView(this);
        final int[] idx = {0};
        full.setGravity(Gravity.CENTER);
        full.setTextSize(16);
        Runnable paint = new Runnable() {
            @Override public void run() {
                full.setBackgroundColor(colors[idx[0]]);
                full.setTextColor(colors[idx[0]] == Color.BLACK ? Color.WHITE : Color.BLACK);
                full.setText(names[idx[0]] + "  (" + (idx[0] + 1) + "/" + colors.length
                        + ")\ntoque para continuar");
            }
        };
        paint.run();
        full.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                idx[0]++;
                if (idx[0] >= colors.length) {
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
                    setContentView(buildUi());
                    showTab("Tela");
                } else {
                    // reutiliza o mesmo Runnable via nova pintura
                    full.setBackgroundColor(colors[idx[0]]);
                    full.setTextColor(colors[idx[0]] == Color.BLACK ? Color.WHITE : Color.BLACK);
                    full.setText(names[idx[0]] + "  (" + (idx[0] + 1) + "/" + colors.length
                            + ")\ntoque para continuar");
                }
            }
        });
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(full);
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
