package es.sintonia.inicio;

import android.app.Dialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.*;

import java.text.NumberFormat;

final class QuickSettings extends Dialog {
    private static final String LEVEL = "launcherBrightness";
    private static final int SYSTEM = -1, MIN = 5;
    private final MainActivity host;
    private final Design d;
    private final NumberFormat percent = NumberFormat.getPercentInstance();
    private TextView wifiState, btState, value, reset;
    private SeekBar slider;
    private int level;
    private boolean dragging, dirty;

    QuickSettings(MainActivity host, Design design) {
        super(host, design.light ? android.R.style.Theme_Material_Light_Dialog_NoActionBar
                : android.R.style.Theme_Material_Dialog_NoActionBar);
        this.host = host;
        d = design;
        level = saved(host);
        setTitle(R.string.quick_title);
        setCanceledOnTouchOutside(true);
        createPanel();
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        window.getDecorView().setSystemUiVisibility(host.getWindow().getDecorView().getSystemUiVisibility()
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        WindowManager.LayoutParams lp = window.getAttributes();
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = d.dp(8);
        lp.width = Math.min(d.dp(670), host.ui.root.getWidth() - d.dp(16));
        lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
        lp.dimAmount = .50f;
        window.setAttributes(lp);
    }

    private static int saved(MainActivity host) {
        int n = host.prefs().getInt(LEVEL, SYSTEM);
        return n < MIN || n > 100 ? SYSTEM : n;
    }

    static void restoreWindow(MainActivity host, Window window) {
        applyLevel(window, saved(host));
    }

    private static void applyLevel(Window window, int n) {
        float brightness = n == SYSTEM ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE : n / 100f;
        WindowManager.LayoutParams lp = window.getAttributes();
        if (lp.screenBrightness != brightness) {
            lp.screenBrightness = brightness;
            window.setAttributes(lp);
        }
    }

    private void createPanel() {
        PanelSwipeLayout sheet = new PanelSwipeLayout(host, false, this::dismiss);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(d.shape(d.surface, d.border, 22));
        sheet.setClipToOutline(true);
        ScrollView scroll = new ScrollView(host);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout body = d.box(true);
        body.setPadding(d.dp(18), d.dp(8), d.dp(18), d.dp(10));
        scroll.addView(body);
        LinearLayout head = d.box(false);
        head.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(head, d.row(4));
        TextView title = d.heading(host.getString(R.string.quick_title), 23);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(d.control(R.drawable.ic_clear, host.getString(R.string.close), true, false,
                this::dismiss), d.dp(48), d.dp(48));

        LinearLayout tiles = d.box(false);
        // Stack on narrow windows so translated labels have room.
        boolean narrow = host.ui.width() < 430;
        tiles.setOrientation(narrow ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        body.addView(tiles, d.row(10));
        wifiState = tile(tiles, R.drawable.ic_wifi, R.string.quick_wifi, narrow, false, () -> {
            if (Build.VERSION.SDK_INT >= 29) open(Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS);
            else open(Settings.ACTION_WIFI_SETTINGS);
        });
        btState = tile(tiles, R.drawable.ic_bt, R.string.quick_bluetooth, narrow, true,
                () -> open(Settings.ACTION_BLUETOOTH_SETTINGS));

        LinearLayout light = d.box(true);
        light.setPadding(d.dp(14), d.dp(10), d.dp(14), d.dp(2));
        light.setBackground(d.shape(d.background, d.border, 14));
        body.addView(light, d.row(10));
        LinearLayout label = d.box(false);
        label.setGravity(Gravity.CENTER_VERTICAL);
        label.addView(d.icon(R.drawable.ic_appearance, d.accent), d.dp(22), d.dp(22));
        TextView brightness = d.text(host.getString(R.string.quick_brightness), 17, d.primary, true);
        brightness.setPadding(d.dp(10), 0, d.dp(8), 0);
        label.addView(brightness, new LinearLayout.LayoutParams(0, -2, 1));
        value = d.text("", 15, d.secondary, false);
        label.addView(value);
        light.addView(label);
        slider = new SeekBar(host);
        slider.setMax(100 - MIN);
        slider.setContentDescription(host.getString(R.string.quick_brightness));
        slider.setProgressTintList(ColorStateList.valueOf(d.accent));
        slider.setThumbTintList(ColorStateList.valueOf(d.accent));
        light.addView(slider, new LinearLayout.LayoutParams(-1, d.dp(48)));
        reset = textAction(R.string.quick_follow, this::followSystem);
        LinearLayout actions = d.box(narrow);
        body.addView(actions, d.row(2));
        actions.addView(reset, new LinearLayout.LayoutParams(narrow ? -1 : 0, -2, narrow ? 0 : 1));
        actions.addView(textAction(R.string.quick_display, () -> open(Settings.ACTION_DISPLAY_SETTINGS)),
                new LinearLayout.LayoutParams(narrow ? -1 : 0, -2, narrow ? 0 : 1));
        View grip = new View(host);
        grip.setBackground(d.shape(Design.mix(d.surface, d.secondary, .55f), 0, 3));
        LinearLayout.LayoutParams gripSize = new LinearLayout.LayoutParams(d.dp(40), d.dp(4));
        gripSize.gravity = Gravity.CENTER_HORIZONTAL;
        gripSize.topMargin = d.dp(4);
        body.addView(grip, gripSize);
        syncBrightness();
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) { dragging = true; }
            @Override public void onStopTrackingTouch(SeekBar bar) { dragging = false; saveLevel(); }
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) changeLevel(progress + MIN);
            }
        });
        refreshStatus();
        setContentView(sheet);
    }

    private TextView tile(LinearLayout parent, int icon, int title, boolean narrow, boolean second, Runnable launch) {
        LinearLayout tile = d.box(false);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(d.dp(14), d.dp(10), d.dp(12), d.dp(10));
        tile.setMinimumHeight(d.dp(68));
        d.touch(tile, Design.mix(d.surface, d.accent, .08f), d.border, 14, launch);
        tile.addView(d.icon(icon, d.accent), d.dp(26), d.dp(26));
        LinearLayout labels = d.box(true);
        labels.setPadding(d.dp(12), 0, 0, 0);
        tile.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        labels.addView(d.text(host.getString(title), 18, d.primary, true));
        TextView state = d.text("", 14, d.secondary, false);
        labels.addView(state, d.row(3));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(narrow ? -1 : 0, -2, narrow ? 0 : 1);
        if (second) { if (narrow) size.topMargin = d.dp(8); else size.setMarginStart(d.dp(10)); }
        parent.addView(tile, size);
        return state;
    }

    private TextView textAction(int label, Runnable action) {
        TextView button = d.text(host.getString(label), 15, d.accent, true);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(d.dp(48));
        button.setSingleLine(false);
        button.setMaxLines(2);
        d.touch(button, Color.TRANSPARENT, 0, 10, action);
        return button;
    }

    void refreshStatus() {
        wifiState.setText(host.device.wifi().shortLabel);
        Boolean bt = host.device.bluetooth();
        btState.setText(bt == null ? R.string.quick_view : bt ? R.string.quick_on : R.string.quick_off);
    }

    private void open(String... routes) {
        dismiss();
        for (String action : routes) {
            if (host.tryStart(new Intent(action))) return;
        }
        host.setting(Settings.ACTION_SETTINGS);
    }

    private void followSystem() { changeLevel(SYSTEM); syncBrightness(); }

    private void changeLevel(int requested) {
        if (level == requested) return;
        level = requested;
        dirty = true;
        applyLevel(host.getWindow(), level);
        applyLevel(getWindow(), level);
        renderValue();
        if (!dragging) saveLevel();
    }

    private void syncBrightness() {
        int n = level;
        if (n == SYSTEM) {
            int raw = Settings.System.getInt(host.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
            n = Math.max(MIN, Math.min(100, Math.round(raw * 100f / 255)));
        }
        slider.setProgress(n - MIN);
        renderValue();
    }

    private void renderValue() {
        value.setText(level == SYSTEM ? host.getString(R.string.opt_system) : percent.format(level / 100f));
        reset.setEnabled(level != SYSTEM);
        reset.setTextColor(level == SYSTEM ? d.secondary : d.accent);
    }

    private void saveLevel() {
        if (!dirty) return;
        if (level == SYSTEM) host.prefs().edit().remove(LEVEL).apply();
        else host.prefs().edit().putInt(LEVEL, level).apply();
        dirty = false;
    }

    @Override public void dismiss() { saveLevel(); super.dismiss(); }
}
