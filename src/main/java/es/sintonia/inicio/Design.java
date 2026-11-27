package es.sintonia.inicio;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.Calendar;

final class Design {
    static final int MATCH = -1, WRAP = -2;
    static final int DEFAULT_ACCENT = 0xff075858;
    final Context context;
    final SharedPreferences prefs;
    final boolean light;
    final int background, surface, raised, border, primary, secondary, rail, disabled;
    int accent;
    final float textScale;
    Design(Context context, SharedPreferences prefs) {
        this.context = context;
        this.prefs = prefs;
        String mode = prefs.getString("theme", "Automático");
        light = mode.equals("Claro") || mode.equals("Automático") && automaticLight(context, prefs);
        boolean oled = mode.equals("OLED");
        background = light ? 0xffeae6df : oled ? Color.BLACK : 0xff101315;
        rail = light ? 0xff282a2b : oled ? 0xff191c1c : 0xff0c0f10;
        surface = light ? 0xfff2eee8 : oled ? 0xff101212 : 0xff222626;
        raised = light ? 0xffdfdbd4 : 0xff303636;
        border = light ? 0xffc3bfb7 : 0xff414747;
        primary = light ? 0xff161817 : 0xfff1f0e9;
        secondary = light ? 0xff545651 : 0xffb6bcb8;
        disabled = light ? 0xff787a73 : 0xff8a918c;
        accent = tone(prefs.getInt("accent",DEFAULT_ACCENT));
        textScale = prefs.getInt("textSize",100) / 100f;
    }
    static boolean automaticLight(Context context, SharedPreferences prefs) {
        boolean automatic = (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_NO;
        if (prefs.getBoolean("schedule", true)) {
            Calendar time = Calendar.getInstance();
            int minutes = time.get(Calendar.HOUR_OF_DAY) * 60 + time.get(Calendar.MINUTE);
            int start = prefs.getInt("dayAt", 420), end = prefs.getInt("nightAt", 1200);
            automatic = start <= end ? minutes >= start && minutes < end : minutes >= start || minutes < end;
        }
        return automatic;
    }
    int tone(int color) {
        if (color == DEFAULT_ACCENT) return light ? DEFAULT_ACCENT : 0xff79e2c6;
        float[] hsv = new float[3];
        Color.colorToHSV(color,hsv);
        hsv[1] = Math.min(.64f,Math.max(.28f,hsv[1]));
        hsv[2] = light ? .51f : Math.min(.96f,Math.max(.80f,hsv[2]));
        return Color.HSVToColor(hsv);
    }
    static int mix(int a, int b, float p) {
        return Color.rgb((int)(Color.red(a)*(1-p)+Color.red(b)*p),
                (int)(Color.green(a)*(1-p)+Color.green(b)*p),
                (int)(Color.blue(a)*(1-p)+Color.blue(b)*p));
    }
    int dp(float value) { return Math.round(value * context.getResources().getDisplayMetrics().density); }
    GradientDrawable shape(int color,int stroke,int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if(stroke != 0) drawable.setStroke(dp(1),stroke);
        return drawable;
    }
    GradientDrawable panel(int top, int bottom, int edge, int radius) {
        GradientDrawable face = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{top, bottom});
        face.setCornerRadius(dp(radius));
        face.setStroke(dp(1), edge);
        return face;
    }
    void touch(View view, int color, int stroke, int radius, Runnable action) {
        touch(view,shape(color,stroke,radius),shape(Color.WHITE,0,radius),action);
    }
    void touch(View view, Drawable fill, Drawable mask, Runnable action) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf((accent & 0xffffff)|0x38000000),fill,mask));
        view.setFocusable(true);
        view.setOnClickListener(v -> action.run());
    }
    LinearLayout box(boolean vertical) {
        LinearLayout box=new LinearLayout(context);
        box.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        return box;
    }
    TextView text(String value,float size,int color,boolean medium) {
        TextView t=new TextView(context);
        t.setText(value); t.setTextColor(color); t.setTextSize(size*textScale);
        t.setTypeface(Typeface.create(medium?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END);
        t.setIncludeFontPadding(false);
        return t;
    }
    ImageView icon(int resource) {
        ImageView i=new ImageView(context);
        i.setScaleType(ImageView.ScaleType.FIT_CENTER);
        i.setImageResource(resource);
        i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return i;
    }
    ImageView icon(int resource,int color) {
        ImageView view=icon(resource);
        view.setImageTintList(ColorStateList.valueOf(color));
        return view;
    }
    FrameLayout control(int resource,String label,boolean enabled,boolean main,Runnable action) {
        FrameLayout b=new FrameLayout(context);
        ImageView i=icon(resource,enabled?(main?onAccent():primary):disabled);
        int size=dp(main?29:24);
        b.addView(i,new FrameLayout.LayoutParams(size,size,Gravity.CENTER));
        touch(b,main?(enabled?accent:raised):surface,main?0:border,12,action);
        b.setEnabled(enabled); b.setContentDescription(label); return b;
    }
    FrameLayout transportControl(int resource,String label,boolean enabled,boolean main,int width,int height,Runnable action) {
        FrameLayout button=new FrameLayout(context);
        int base=mix(surface,background,prefs.getInt("glass",2)/3f);
        int fill=enabled?(main?accent:mix(base,light?accent:Color.WHITE,light?.13f:.085f)):raised;
        int ink=enabled?(main?onAccent():primary):disabled;
        int glyph=dp(Math.round(height*(main?.56f:.55f)));
        button.addView(icon(resource,ink),new FrameLayout.LayoutParams(glyph,glyph,Gravity.CENTER));
        int ripple=(ink & 0x00ffffff) | 0x44000000;
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple),
                capsule(width,height,fill),capsule(width,height,Color.WHITE)));
        button.setOnClickListener(v -> action.run());
        button.setFocusable(true);
        button.setEnabled(enabled);
        button.setContentDescription(label);
        return button;
    }
    private LayerDrawable capsule(int width,int height,int color) {
        GradientDrawable face=shape(color,0,height);
        LayerDrawable layer=new LayerDrawable(new Drawable[]{face});
        layer.setLayerSize(0,dp(width),dp(height));
        layer.setLayerGravity(0,Gravity.CENTER);
        return layer;
    }
    int onAccent(){return light?Color.WHITE:0xff112222;}
    TextView heading(String value,float size){
        TextView view=text(value,size,primary,true);
        view.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        return view;
    }
    View line(int color){View view=new View(context);view.setBackgroundColor(color);return view;}
    TextView action(String label,Runnable action) {
        TextView t=text(label,16,primary,true);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(16),0,dp(16),0); t.setMinHeight(dp(48));
        touch(t,surface,border,8,action); return t;
    }
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    LinearLayout.LayoutParams row(int top) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(MATCH,WRAP);
        p.topMargin=dp(top); return p;
    }
    boolean animate(){return prefs.getBoolean("animate",true);}
}
