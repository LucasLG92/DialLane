package es.sintonia.inicio;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
            pair.addView(card(apple,cardWidth,cardHeight,small || stack),p);
        }
        panel.addView(statusRow(small),d.row(small?12:18));
        updateStatus();
    }

    private FrameLayout card(boolean apple,int width,int height,boolean compact){
        String name=apple?"CarPlay":"Android Auto";
        String app=apple?carPlayApp:androidApp;
        String action=app==null?host.getString(R.string.ui_choose_receiver):host.getString(R.string.ui_open_app,app);
        int base=apple?0xff1b1825:0xff102124;
        int ink=0xfff5f4f1;
        int secondary=apple?0xffded5df:0xffcddedc;
        FrameLayout card=new FrameLayout(host);
        card.setBackground(d.shape(base,0,18));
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

        ImageView wallpaper=d.icon(apple?R.drawable.wallpaper_carplay:R.drawable.wallpaper_android_auto);
        wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);
        card.addView(wallpaper,new FrameLayout.LayoutParams(-1,-1));

        int inset=compact?16:24;
        ImageView scene=d.icon(apple?R.drawable.preview_carplay:R.drawable.preview_android_auto);
        int sceneWidth=apple?Math.min(Math.round(width*.77f),300):Math.min(Math.round(width*.34f),132);
        int sceneHeight=Math.min(Math.round(height*.53f),Math.round(sceneWidth*(apple?.56f:.62f)));
        FrameLayout.LayoutParams art=new FrameLayout.LayoutParams(d.dp(sceneWidth),d.dp(sceneHeight),
                Gravity.TOP|(apple?Gravity.CENTER_HORIZONTAL:Gravity.RIGHT));
        art.topMargin=d.dp(Math.round(height*(apple?.09f:.12f)));
        if(!apple)art.rightMargin=d.dp(inset);
        scene.setAlpha(d.light?.98f:.91f);
        card.addView(scene,art);

        View shade=new View(host);
        int low=base & 0x00ffffff;
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{low,low|(d.light?0x10000000:0x21000000),low|0xef000000,base}));
        shade.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(shade,new FrameLayout.LayoutParams(-1,-1));

        LinearLayout identity=d.box(false);
        identity.setGravity(Gravity.CENTER_VERTICAL);
        identity.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        FrameLayout.LayoutParams caption=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);
        caption.setMargins(d.dp(inset),0,d.dp(inset),d.dp(compact?15:22));
        card.addView(identity,caption);
        int size=d.dp(compact?35:46);
        identity.addView(d.icon(apple?R.drawable.icon_carplay:R.drawable.icon_android_auto),
                new LinearLayout.LayoutParams(size,size));

        LinearLayout labels=d.box(true);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
        lp.setMargins(d.dp(compact?9:13),0,d.dp(compact?5:10),0);
        identity.addView(labels,lp);
        TextView title=d.text(name,compact?(width<260?21:24):33,ink,true);
        title.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        title.setLetterSpacing(-.028f);
        title.setSingleLine(false);
        title.setMaxLines(2);
        labels.addView(title,new LinearLayout.LayoutParams(-1,-2));
        labels.addView(d.text(action,compact?13:16,secondary,false),d.row(compact?2:4));

        FrameLayout arrow=new FrameLayout(host);
        arrow.setBackground(d.shape(0x13ffffff,0x40ffffff,24));
        int glyph=d.dp(compact?16:21);
        arrow.addView(d.icon(R.drawable.icon_chevron,ink),new FrameLayout.LayoutParams(glyph,glyph,Gravity.CENTER));
        int side=d.dp(compact?29:37);
        identity.addView(arrow,new LinearLayout.LayoutParams(side,side));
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
