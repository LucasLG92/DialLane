package es.sintonia.inicio;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.PowerManager;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

/** Optional global navigation. No window content, input events or accessibility events are requested. */
public final class FloatingService extends AccessibilityService implements SharedPreferences.OnSharedPreferenceChangeListener {
    private static FloatingService instance;
    private static MainActivity resumed;
    private FloatingControls pad;
    private SharedPreferences prefs;
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { update(); }
    };

    static void foreground(MainActivity activity, boolean active) {
        if (active) resumed = activity;
        else if (resumed == activity) resumed = null;
        if (instance != null) instance.update();
    }

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        if (instance == this) return;
        instance = this;
        prefs = getSharedPreferences("atajos", MODE_PRIVATE);
        prefs.registerOnSharedPreferenceChangeListener(this);
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(screen,filter);
        update();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (FloatingControls.X.equals(key) || FloatingControls.Y.equals(key)) return;
        if (key == null || FloatingControls.ENABLED.equals(key) || "theme".equals(key) || "accent".equals(key)
                || "appLanguage".equals(key) || "textSize".equals(key) || "schedule".equals(key)
                || "dayAt".equals(key) || "nightAt".equals(key)) { hidePad(); update(); }
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        if (instance == this) { hidePad(); update(); }
    }

    private void update() {
        if (resumed != null || !prefs.getBoolean(FloatingControls.ENABLED,true)
                || !getSystemService(PowerManager.class).isInteractive()
                || getSystemService(KeyguardManager.class).isKeyguardLocked()) {
            hidePad();
            return;
        }
        if (pad == null) {
            Context styled = AppLanguage.serviceContext(this);
            pad = new FloatingControls(new Design(styled,prefs),null,getSystemService(WindowManager.class),
                    () -> { if (!performGlobalAction(GLOBAL_ACTION_BACK)) unavailable(); },
                    () -> {
                        Intent intent = new Intent(Intent.ACTION_MAIN).setClass(this,MainActivity.class)
                                .addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                        | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        try { startActivity(intent); }
                        catch (android.content.ActivityNotFoundException | SecurityException e) { unavailable(); }
                    });
            try { pad.show(); }
            catch (WindowManager.BadTokenException | WindowManager.InvalidDisplayException e) { pad = null; }
        }
    }

    private void unavailable() { Toast.makeText(this,R.string.float_blocked,Toast.LENGTH_SHORT).show(); }
    private void hidePad() {
        if (pad != null) { pad.hide(); pad = null; }
    }

    private void disconnect() {
        if (instance != this) return;
        instance = null;
        hidePad();
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        unregisterReceiver(screen);
    }
    @Override public boolean onUnbind(Intent intent) { disconnect(); return super.onUnbind(intent); }
    @Override public void onDestroy() { disconnect(); super.onDestroy(); }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }
}
