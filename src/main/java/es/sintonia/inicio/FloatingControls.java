package es.sintonia.inicio;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.database.ContentObserver;
import android.graphics.Color;
import android.graphics.Point;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.text.NumberFormat;

/** The same controls occupy a small view in the cockpit or a small accessibility window. */
final class FloatingControls {
    static final String ENABLED = "floatingControls", X = "floatingX", Y = "floatingY";
    private static final float INITIAL_Y = .65f;
    private final Design d;
    private final SharedPreferences prefs;
    private final FrameLayout local;
    private final WindowManager manager;
    private final WindowManager.LayoutParams window;
    private final FrameLayout surface;
    private final Runnable back, home;
    private final AudioManager audio;
    private float anchorX, anchorY, downX, downY, originX, originY;
    private boolean moving, cancelled, expanded, attached;
    private Runnable afterFocusLoss;
    private int x, y, width, height;
    private TextView level;
    private ImageButton lower, raise, handle;
    private final ContentObserver volumeChanges = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override public void onChange(boolean selfChange) { if (expanded) refreshVolume(); }
    };

    FloatingControls(Design design, FrameLayout local, WindowManager manager, Runnable back, Runnable home) {
        d = design;
        prefs = d.prefs;
        this.local = local;
        this.manager = manager;
        this.back = back;
        this.home = home;
        audio = d.context.getSystemService(AudioManager.class);
        window = local == null ? new WindowManager.LayoutParams(
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                android.graphics.PixelFormat.TRANSLUCENT) : null;
        if (window != null) {
            window.gravity = Gravity.TOP | Gravity.LEFT;
            window.setTitle(d.context.getString(R.string.float_title));
        }
        surface = new FrameLayout(d.context) {
            @Override public void onWindowFocusChanged(boolean focused) {
                super.onWindowFocusChanged(focused);
                if (!focused && afterFocusLoss != null) {
                    Runnable navigation = afterFocusLoss;
                    afterFocusLoss = null;
                    post(navigation);
                }
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE && expanded) { collapse(); return true; }
                return super.onTouchEvent(e);
            }
            @Override public boolean dispatchKeyEvent(KeyEvent e) {
                if (expanded && (e.getKeyCode() == KeyEvent.KEYCODE_BACK || e.getKeyCode() == KeyEvent.KEYCODE_ESCAPE)) {
                    if (e.getAction() == KeyEvent.ACTION_UP) collapse();
                    return true;
                }
                return super.dispatchKeyEvent(e);
            }
        };
        surface.setClipToPadding(false);
        surface.setElevation(d.dp(5));
        if (local != null) local.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            if (attached && (r-l != or-ol || b-t != ob-ot)) position();
        });
    }

    void show() {
        anchorX = prefs.getFloat(X, 1f);
        anchorY = prefs.getFloat(Y, INITIAL_Y);
        if (attached) { position(); return; }
        collapsedView();
        if (local != null) local.addView(surface, new FrameLayout.LayoutParams(width, height));
        else { position(); manager.addView(surface, window); }
        attached = true;
        position();
    }

    void hide() {
        if (!attached) return;
        afterFocusLoss = null;
        if (expanded) stopVolumeUpdates();
        attached = expanded = false;
        if (local != null) local.removeView(surface);
        else manager.removeViewImmediate(surface);
    }

    boolean collapse() {
        if (!expanded) return false;
        stopVolumeUpdates();
        expanded = false;
        collapsedView();
        position();
        if (local != null && !handle.isInTouchMode()) handle.requestFocus();
        return true;
    }

    void outside(float touchX, float touchY) {
        if (expanded && (touchX < x || touchY < y || touchX >= x+width || touchY >= y+height)) collapse();
    }

    void boundsChanged() { if (attached) position(); }

    private ImageButton icon(int image, int label, int ink, int fill, int stroke, int radius, Runnable action) {
        ImageButton button = new ImageButton(d.context);
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setImageResource(image);
        button.setImageTintList(ColorStateList.valueOf(ink));
        button.setPadding(0, 0, 0, 0);
        button.setContentDescription(d.context.getString(label));
        d.touch(button, fill, stroke, radius, action);
        return button;
    }

    private void collapsedView() {
        surface.removeAllViews();
        surface.setBackground(null);
        width = height = d.dp(54);
        handle = icon(R.drawable.ic_float_speaker, R.string.float_title, d.accent,
                Design.mix(d.surface, d.accent, .09f), Design.mix(d.border, d.accent, .47f), 19, this::open);
        if (Build.VERSION.SDK_INT >= 26) handle.setTooltipText(d.context.getText(R.string.float_hint));
        handle.setOnTouchListener(this::drag);
        surface.addView(handle, new FrameLayout.LayoutParams(-1,-1));
    }

    private boolean drag(View v, MotionEvent e) {
        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getRawX(); downY = e.getRawY();
                originX = anchorX; originY = anchorY;
                moving = cancelled = false;
                v.setPressed(true);
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                cancelled = true; v.setPressed(false);
                anchorX = originX; anchorY = originY; position();
                return true;
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP:
                if (cancelled) return true;
                if (Math.hypot(dx, dy) > ViewConfiguration.get(d.context).getScaledTouchSlop()) moving = true;
                if (moving) {
                    Point bounds = available();
                    v.setPressed(false);
                    int margin = d.dp(8);
                    anchorX = fraction(originX + dx / Math.max(1, bounds.x - width - 2*margin));
                    anchorY = fraction(originY + dy / Math.max(1, bounds.y - height - 2*margin));
                    position();
                }
                if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                    v.setPressed(false);
                    if (moving) prefs.edit().putFloat(X, anchorX).putFloat(Y, anchorY).apply();
                    else v.performClick();
                }
                return true;
            default: return true;
        }
    }

    private static float fraction(float value) { return Math.max(0f, Math.min(1f, value)); }

    private Point available() {
        if (local != null) return new Point(local.getWidth()-local.getPaddingLeft()-local.getPaddingRight(),
                local.getHeight()-local.getPaddingTop()-local.getPaddingBottom());
        Point size = new Point();
        manager.getDefaultDisplay().getSize(size);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowMetrics metrics = manager.getCurrentWindowMetrics();
            android.graphics.Insets safe = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            size.set(metrics.getBounds().width()-safe.left-safe.right, metrics.getBounds().height()-safe.top-safe.bottom);
        }
        return size;
    }

    private void position() {
        Point size = available();
        int margin = d.dp(8);
        x = margin + Math.round(anchorX * Math.max(0,size.x-width-2*margin));
        y = margin + Math.round(anchorY * Math.max(0,size.y-height-2*margin));
        if (local != null) {
            if (!attached) return;
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) surface.getLayoutParams();
            lp.gravity = Gravity.TOP | Gravity.LEFT;
            lp.width = width; lp.height = height; lp.leftMargin = x; lp.topMargin = y;
            surface.setLayoutParams(lp);
        } else {
            window.width = width; window.height = height; window.x = x; window.y = y;
            if (expanded) window.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            else window.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            if (attached) manager.updateViewLayout(surface, window);
        }
    }

    private void open() {
        if (expanded) return;
        expanded = true;
        surface.removeAllViews();
        surface.setBackground(d.shape(d.surface, Design.mix(d.border, d.accent, .25f), 20));
        LinearLayout card = d.box(true);
        int inset = d.dp(8), target = d.dp(48);
        card.setPadding(inset, 0, inset, inset);
        surface.addView(card, new FrameLayout.LayoutParams(-1,-1));
        LinearLayout head = d.box(false);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = d.text(d.context.getString(R.string.float_volume), 15, d.primary, true);
        title.setPadding(d.dp(6), 0, 0, 0);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        level = d.text("", 14, d.accent, true);
        level.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        head.addView(level);
        ImageButton close = icon(R.drawable.ic_clear,R.string.close,d.secondary,Color.TRANSPARENT,0,20,this::collapse);
        head.addView(close, target, target);
        card.addView(head, -1, target);
        LinearLayout volume = d.box(false);
        int tint = Design.mix(d.surface, d.accent, .14f);
        lower = icon(R.drawable.ic_float_minus,R.string.float_lower,d.accent,tint,0,15,
                () -> change(AudioManager.ADJUST_LOWER));
        raise = icon(R.drawable.ic_plus,R.string.float_raise,d.accent,tint,0,15,
                () -> change(AudioManager.ADJUST_RAISE));
        pair(volume,lower,raise);
        card.addView(volume,-1,target);
        LinearLayout nav = d.box(false);
        pair(nav, navigation(R.drawable.ic_float_back,R.string.float_back,back),
                navigation(R.drawable.ic_home,R.string.ui_home,home));
        LinearLayout.LayoutParams row = new LinearLayout.LayoutParams(-1,target);
        row.topMargin = d.dp(6);
        card.addView(nav,row);
        width = Math.max(target*2,Math.min(d.dp(250),available().x - d.dp(16)));
        height = target*3 + inset + row.topMargin;
        d.context.getContentResolver().registerContentObserver(Settings.System.CONTENT_URI,true,volumeChanges);
        refreshVolume();
        position();
        if (!close.isInTouchMode()) close.requestFocus();
    }

    private void pair(LinearLayout row, View left, View right) {
        row.addView(left,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout.LayoutParams next = new LinearLayout.LayoutParams(0,-1,1);
        next.setMarginStart(d.dp(6));
        row.addView(right,next);
    }

    private LinearLayout navigation(int image,int label,Runnable action) {
        LinearLayout button = d.box(false);
        button.setGravity(Gravity.CENTER);
        d.touch(button,d.raised,0,14,() -> {
            // Deliver global Back only after focus returns to the application beneath this window.
            boolean waitForFocus = local == null && surface.hasWindowFocus();
            if (waitForFocus) afterFocusLoss = action;
            collapse();
            if (!waitForFocus) action.run();
        });
        button.setContentDescription(d.context.getString(label));
        button.addView(d.icon(image,d.primary),d.dp(19),d.dp(19));
        TextView text = d.text(d.context.getString(label),14,d.primary,true);
        text.setPaddingRelative(d.dp(6),0,0,0);
        text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        button.addView(text);
        return button;
    }

    private void refreshVolume() {
        int max = audio == null ? 0 : audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int min = audio != null && Build.VERSION.SDK_INT >= 28 ? audio.getStreamMinVolume(AudioManager.STREAM_MUSIC) : 0;
        int value = audio == null ? 0 : audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        boolean adjustable = audio != null && !audio.isVolumeFixed() && max > min;
        String label = adjustable ? NumberFormat.getPercentInstance(d.context.getResources().getConfiguration().locale)
                .format((value-min)/(double)(max-min)) : d.context.getString(R.string.float_fixed);
        if (!label.contentEquals(level.getText())) level.setText(label);
        lower.setEnabled(adjustable && value>min);
        raise.setEnabled(adjustable && value<max);
        lower.setAlpha(lower.isEnabled()?1f:.45f); raise.setAlpha(raise.isEnabled()?1f:.45f);
    }

    private void change(int direction) {
        if (audio == null || audio.isVolumeFixed()) return;
        try { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,direction,0); }
        catch (SecurityException e) { Toast.makeText(d.context,R.string.float_blocked,Toast.LENGTH_SHORT).show(); }
        refreshVolume();
        surface.removeCallbacks(afterAdjustment);
        surface.postDelayed(afterAdjustment,180);
    }

    private final Runnable afterAdjustment = () -> { if (expanded) refreshVolume(); };
    private void stopVolumeUpdates() {
        surface.removeCallbacks(afterAdjustment);
        d.context.getContentResolver().unregisterContentObserver(volumeChanges);
    }
}
