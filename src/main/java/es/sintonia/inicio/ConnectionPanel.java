package es.sintonia.inicio;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

final class ConnectionPanel extends ScrollView {
    private final MainActivity host;
    private final Design d;
    private final LinearLayout panel;
    private final String carPlayApp, androidApp;
    private TextView status;
    private int layoutWidth, layoutHeight;

    ConnectionPanel(MainActivity host,Design design){
        super(host);
        this.host=host;
        d=design;
        carPlayApp=host.projectionBinding(true);
        androidApp=host.projectionBinding(false);
        setVerticalScrollBarEnabled(false);
        panel=d.box(true);
        addView(panel);
    }

    @Override protected void onMeasure(int widthSpec,int heightSpec){
        int w=MeasureSpec.getSize(widthSpec),h=MeasureSpec.getSize(heightSpec);
        if(w>0 && (layoutWidth!=w || layoutHeight!=h)){
            layoutWidth=w;
            layoutHeight=h;
            float density=getResources().getDisplayMetrics().density;
            arrange(Math.round(w/density),Math.round(h/density));
        }
        super.onMeasure(widthSpec,heightSpec);
    }

    private void arrange(int width,int height){
        panel.removeAllViews();
        boolean stack=width<485*d.textScale;
        int gap=width<635?12:16;
        int cardWidth=stack?width:(width-gap)/2;
        boolean small=cardWidth<320 || height<325;
        int cardHeight=stack?(small?175:192):
                Math.min(350,Math.max(small?184:226,height-(small?85:108)));
        LinearLayout pair=d.box(stack);
        panel.addView(pair,d.row(5));
        for(boolean apple:new boolean[]{true,false}){
            LinearLayout.LayoutParams p=stack?new LinearLayout.LayoutParams(-1,d.dp(cardHeight)):
                    new LinearLayout.LayoutParams(0,d.dp(cardHeight),1);
            if(!apple){
                if(stack)p.topMargin=d.dp(gap);
                else p.leftMargin=d.dp(gap);
            }
            pair.addView(card(apple,cardWidth,small || stack),p);
        }
        panel.addView(statusRow(small),d.row(small?12:18));
        updateStatus();
    }

    private LinearLayout card(boolean apple,int width,boolean compact){
        String name=apple?"CarPlay":"Android Auto";
        String app=apple?carPlayApp:androidApp;
        String action=app==null?host.getString(R.string.ui_choose_receiver):host.getString(R.string.ui_open_app,app);
        int ink=d.light?0xfffbfcf6:0xffe2eae6;
        int tint=apple?0xffb2e7ba:0xffb5d9f3;
        int dark=apple?(d.light?0xff102925:0xff0e1b18):(d.light?0xff132535:0xff101922);
        int edge=apple?(d.light?0xff325d48:0xff203e32):(d.light?0xff315575:0xff213448);
        LinearLayout card=d.box(true);
        card.setBackground(d.shape(dark,0,18));
        card.setClipToOutline(true);
        card.setForeground(new RippleDrawable(ColorStateList.valueOf(0x44d8f1ea),null,
                d.shape(Color.WHITE,0,18)));
        card.setFocusable(true);
        card.setOnClickListener(v->host.launchProjection(apple));
        card.setContentDescription(name+" · "+action);
        card.setAccessibilityDelegate(new AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo node){
                super.onInitializeAccessibilityNodeInfo(v,node);
                node.setClassName("android.widget.Button");
                node.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                        AccessibilityNodeInfo.ACTION_CLICK,action));
            }
        });

        int inset=compact?16:24;
        LinearLayout hero=d.box(true);
        hero.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        card.addView(hero,new LinearLayout.LayoutParams(-1,0,1));
        GradientDrawable surface=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{edge,dark,dark});
        GradientDrawable corner=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Design.mix(dark,edge,.65f),dark & 0x00ffffff});
        corner.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        corner.setGradientCenter(1f,1f);
        corner.setGradientRadius(d.dp(width*.62f));
        hero.setBackground(new LayerDrawable(new Drawable[]{surface,corner}));

        int size=compact?44:64;
        FrameLayout illustration=new FrameLayout(host);
        hero.addView(illustration,new LinearLayout.LayoutParams(-1,0,1));
        ImageView preview=d.icon(apple?R.drawable.preview_carplay:R.drawable.preview_android_auto);
        FrameLayout.LayoutParams scene=new FrameLayout.LayoutParams(-1,-1);
        scene.setMargins(d.dp(inset+size+(compact?6:10)),d.dp(compact?8:14),
                d.dp(compact?10:16),d.dp(compact?3:6));
        preview.setAlpha(d.light?.97f:.88f);
        illustration.addView(preview,scene);

        ImageView mark=d.icon(apple?R.drawable.icon_carplay:R.drawable.icon_android_auto);
        FrameLayout.LayoutParams logo=new FrameLayout.LayoutParams(d.dp(size),d.dp(size),Gravity.TOP|Gravity.LEFT);
        logo.leftMargin=d.dp(inset);
        logo.topMargin=d.dp(inset);
        illustration.addView(mark,logo);

        TextView title=d.text(name,compact?27:37,ink,true);
        title.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        title.setLetterSpacing(-.028f);
        LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2);
        tp.setMargins(d.dp(inset),0,d.dp(inset),d.dp(compact?12:19));
        hero.addView(title,tp);

        card.addView(d.line(Design.mix(dark,tint,.28f)),new LinearLayout.LayoutParams(-1,d.dp(1)));
        LinearLayout command=d.box(false);
        command.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        command.setGravity(Gravity.CENTER_VERTICAL);
        d.pad(command,inset,0);
        command.setBackgroundColor(Design.mix(dark,Color.BLACK,.10f));
        card.addView(command,new LinearLayout.LayoutParams(-1,d.dp(compact?49:61)));
        TextView label=d.text(action,compact?15:18,ink,true);
        command.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        FrameLayout arrow=new FrameLayout(host);
        arrow.setBackground(d.shape(Design.mix(dark,tint,.13f),0,18));
        arrow.addView(d.icon(R.drawable.icon_chevron,tint),
                new FrameLayout.LayoutParams(d.dp(21),d.dp(21),Gravity.CENTER));
        int side=d.dp(compact?30:36);
        LinearLayout.LayoutParams arrowBox=new LinearLayout.LayoutParams(side,side);
        arrowBox.leftMargin=d.dp(6);
        command.addView(arrow,arrowBox);
        return card;
    }

    private View statusRow(boolean compact){
        LinearLayout row=d.box(false);
        row.setGravity(Gravity.CENTER_VERTICAL);
        d.touch(row,d.surface,d.border,14,host::projectionDiagnostics);
        d.pad(row,compact?13:20,compact?10:14);
        FrameLayout badge=new FrameLayout(host);
        badge.setBackground(d.shape(d.raised,0,12));
        ImageView display=d.icon(R.drawable.ic_link,d.secondary);
        badge.addView(display,new FrameLayout.LayoutParams(d.dp(23),d.dp(23),Gravity.CENTER));
        int side=d.dp(compact?37:44);
        row.addView(badge,new LinearLayout.LayoutParams(side,side));
        LinearLayout labels=d.box(true);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
        lp.setMargins(d.dp(compact?11:16),0,d.dp(8),0);
        row.addView(labels,lp);
        labels.addView(d.text(host.getString(R.string.ui_projection_status),compact?16:19,d.primary,true));
        status=d.text("",compact?13:15,d.secondary,false);
        status.setSingleLine(false);
        status.setMaxLines(2);
        labels.addView(status,d.row(3));
        row.addView(d.icon(R.drawable.icon_chevron,d.secondary),new LinearLayout.LayoutParams(d.dp(21),d.dp(21)));
        return row;
    }

    void updateStatus(){
        if(status==null)return;
        String state=host.projectionState();
        if(state==null)state=carPlayApp==null && androidApp==null?
                host.getString(R.string.ui_receivers_unlinked):host.getString(R.string.ui_phone_unknown);
        status.setText(state);
    }
}
