package es.sintonia.inicio;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;

final class Cockpit {
    static class Now {
        String packageName="fm", source="", title="", song="", artist="", album="", frequency="";
        boolean fm=true, playing, previous, next, toggle;
        Bitmap cover;
        Station station;
        long duration, position, updated;
        float speed;
    }
    final MainActivity a;
    Design d;
    LinearLayout root,rail,body,content,railItems;
    private ImageView wifiIcon, bluetoothIcon;
    private final ArrayList<ImageView> selectedRailIcons=new ArrayList<>(2);
    private GradientDrawable selectedFill, selectedEdge;
    private int selectedRailAccent;
    TextView pageName;
    String page="Inicio";
    private final String[] pages={"Inicio","Radio","Conexión","Aplicaciones","Ajustes"};
    private final int[] pageLabels={R.string.ui_home,R.string.radio_heading,R.string.ui_connect,R.string.ui_apps,R.string.ui_settings};
    private String pageLabel(){return a.getString(pageLabels[Arrays.asList(pages).indexOf(page)]);}
    private final int[] icons={R.drawable.ic_home,R.drawable.ic_tuner,R.drawable.ic_link,R.drawable.ic_apps,R.drawable.icon_settings};
    private HomePanel home;
    private RadioPanel tuner;
    private ConnectionPanel connections;
    FloatingControls floating;
    final Options.State settings=new Options.State();
    Cockpit(MainActivity host){a=host;}
    void build(){
        d=new Design(a,a.prefs());
        if(floating!=null)floating.hide();
        FrameLayout layer=new FrameLayout(a){
            @Override public boolean dispatchTouchEvent(MotionEvent e){
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN && floating!=null)
                    floating.outside(e.getX()-getPaddingLeft(),e.getY()-getPaddingTop());
                return super.dispatchTouchEvent(e);
            }
        };
        layer.setBackgroundColor(d.background);
        root=new PanelSwipeLayout(a,true,a::openQuickSettings);
        root.setOrientation(LinearLayout.HORIZONTAL);root.setBackgroundColor(d.background);
        if(android.os.Build.VERSION.SDK_INT>=30)layer.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets b=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(b.left,b.top,b.right,b.bottom);
            if(floating!=null)v.post(floating::boundsChanged);
            return i;
        });
        boolean compact=width()<760;
        rail=d.box(true);
        rail.setGravity(Gravity.CENTER);
        rail.setBackgroundColor(d.rail);
        int railWidth=d.dp(Math.max(72,Math.min(184,Math.round(width()*.137f))));
        root.addView(rail,new LinearLayout.LayoutParams(railWidth,-1));
        body=d.box(true);
        root.addView(body,new LinearLayout.LayoutParams(0,-1,1));

        pageName=d.heading(pageLabel(),compact?25:34);
        pageName.setGravity(Gravity.CENTER_VERTICAL);body.addView(pageName,new LinearLayout.LayoutParams(-1,d.dp(compact?54:74)));
        content=d.box(true);body.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        layer.addView(root,new FrameLayout.LayoutParams(-1,-1));
        floating=new FloatingControls(d,layer,null,a::onBackPressed,()->navigate("Inicio"));
        a.setContentView(layer); drawPage(false);
        syncFloating();
    }
    void syncFloating(){
        if(a.prefs().getBoolean(FloatingControls.ENABLED,true))floating.show();
        else floating.hide();
    }
    int width(){return a.getResources().getConfiguration().screenWidthDp;}
    int height(){return a.getResources().getConfiguration().screenHeightDp;}
    void navigate(String p){
        if(a.restricted() && (p.equals("Ajustes") || p.equals("Aplicaciones"))){a.message(a.getString(R.string.ui_parked));return;}
        if(p.equals("Conexión")){a.openProjection();return;}
        showPage(p);
    }
    void showPage(String p){
        boolean changed=!page.equals(p);
        if(changed && page.equals("Radio") && a.radio.searching())a.radio.cancelSearch();
        page=p;drawPage(changed);
    }
    void drawPage(boolean transition){
        if(content==null)return;
        home=null;
        tuner=null;
        connections=null;
        content.removeAllViews();
        pageName.setText(pageLabel());
        pageName.setVisibility(page.equals("Inicio") || page.equals("Aplicaciones")?View.GONE:View.VISIBLE);
        renderRail();
        int x=width()<760?14:27;
        if(page.equals("Inicio")){
            body.setPadding(0,0,0,0);
            home=new HomePanel(a,d);content.addView(home,new LinearLayout.LayoutParams(-1,-1));
            home.update(a.now());
        }else{
            body.setPadding(d.dp(x),d.dp(7),d.dp(x),d.dp(12));
            if(page.equals("Conexión")){
                connections=new ConnectionPanel(a,d);
                content.addView(connections,new LinearLayout.LayoutParams(-1,-1));
            }
            else if(page.equals("Radio")){tuner=new RadioPanel(a,d);content.addView(tuner,new LinearLayout.LayoutParams(-1,-1));}
            else if(page.equals("Aplicaciones"))content.addView(a.grid.screen(d),new LinearLayout.LayoutParams(-1,-1));
            else content.addView(new Options(a,d).screen(),new LinearLayout.LayoutParams(-1,-1));
        }
        if(transition && d.animate()){content.setAlpha(.65f);content.animate().alpha(1).setDuration(170).start();}
    }
    void renderRail(){
        rail.removeAllViews();
        selectedRailIcons.clear();
        selectedFill=null;
        selectedEdge=null;
        boolean shortRail=height()<450;
        boolean narrow=width()<760;
        int clockH=Math.max(44,Math.min(88,Math.round(height()*.142f)));
        int footerH=Math.max(42,Math.min(86,Math.round(height()*.142f)));
        int gap=shortRail?2:4;
        int itemH=Math.max(48,Math.min(104,(height()-clockH-footerH)/pages.length-gap));
        int accent=railAccent();
        selectedRailAccent=d.accent;

        TextClock clock=new TextClock(a);
        clock.setTextColor(Color.WHITE);
        clock.setGravity(Gravity.CENTER);
        clock.setSingleLine(true);
        boolean hours24=android.text.format.DateFormat.is24HourFormat(a);
        clock.setTextSize(hours24?(narrow?23:30):(narrow?16:22));
        clock.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        rail.addView(clock,new LinearLayout.LayoutParams(-1,d.dp(clockH)));
        ScrollView scroll=new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        rail.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        addConnectivityFooter(footerH);
        int inset=d.dp(narrow?4:7);
        railItems=d.box(true);
        railItems.setGravity(Gravity.CENTER_VERTICAL);
        railItems.setPadding(inset,0,inset,0);
        scroll.addView(railItems);
        for(int i=0;i<pages.length;i++){
            String section=pages[i];
            boolean active=page.equals(section);
            boolean locked=a.restricted()&&(i==3||i==4);
            boolean projection=i==2;
            int labelId=projection?a.projectionLabel():pageLabels[i];
            String title=a.getString(labelId);
            boolean dual=projection && labelId==R.string.main_connection;
            int resource=projection?(labelId==R.string.android_auto?R.drawable.icon_android_auto_mono:R.drawable.icon_carplay_mono):icons[i];
            int ink=locked?0xff929793:0xfff1f4f3;
            int iconSize=shortRail?25:narrow?28:36;
            int radius=shortRail?12:16;
            FrameLayout tab=new FrameLayout(a);
            tab.setClipToOutline(true);
            GradientDrawable fill=d.shape(active?Design.mix(d.rail,accent,.16f):Color.TRANSPARENT,0,radius);
            d.touch(tab,fill,d.shape(Color.WHITE,0,radius),()->navigate(section));
            if(active){
                selectedFill=fill;
                selectedEdge=d.shape(accent,0,0);
                View edge=new View(a);
                edge.setBackground(selectedEdge);
                tab.addView(edge,new FrameLayout.LayoutParams(d.dp(narrow?4:6),-1,Gravity.LEFT));
            }
            LinearLayout label=d.box(true);
            label.setGravity(Gravity.CENTER);
            tab.addView(label,new FrameLayout.LayoutParams(-1,-1));
            FrameLayout iconArea=new FrameLayout(a);
            LinearLayout symbols=d.box(false);
            symbols.setGravity(Gravity.CENTER);
            iconArea.addView(symbols,new FrameLayout.LayoutParams(-1,-1));
            addRailIcon(symbols,resource,iconSize,projection,active,ink,accent);
            if(dual){
                View separator=d.line(active?Color.WHITE:ink);
                separator.setRotation(21);
                LinearLayout.LayoutParams sep=new LinearLayout.LayoutParams(d.dp(1.5f),d.dp(iconSize*.52f));
                sep.leftMargin=sep.rightMargin=d.dp(1);
                symbols.addView(separator,sep);
                addRailIcon(symbols,R.drawable.icon_android_auto_mono,iconSize,true,active,ink,accent);
            }
            if(i==2 && (a.projectionFailed() || a.vehicle.projectionKnown && a.vehicle.state>0 && a.vehicle.state!=5)){
                View dot=new View(a);dot.setBackground(d.shape(a.projectionFailed()?0xffef6464:a.vehicle.state==1||a.vehicle.state==4?accent:0xff34c77b,0,8));
                iconArea.addView(dot,new FrameLayout.LayoutParams(d.dp(7),d.dp(7),Gravity.TOP|Gravity.RIGHT));
            }
            label.addView(iconArea,new LinearLayout.LayoutParams(d.dp(dual?iconSize*2+5:iconSize+4),d.dp(iconSize)));
            TextView text=d.text(title,narrow?11:16,active?Color.WHITE:ink,active);
            text.setGravity(Gravity.CENTER);
            label.addView(text,d.row(shortRail?2:4));
            tab.setEnabled(!locked);
            tab.setSelected(active);
            tab.setContentDescription(i==2 && a.projectionFailed()?a.getString(R.string.ui_retry,title):title);
            LinearLayout.LayoutParams row=new LinearLayout.LayoutParams(-1,d.dp(itemH));
            if(i>0)row.topMargin=d.dp(gap);
            railItems.addView(tab,row);
        }
    }

    private int railAccent(){
        // The rail stays dark even in day mode. Lift the day accent enough for the active icon.
        return d.light?Design.mix(d.accent,Color.WHITE,.62f):d.accent;
    }

    private void addRailIcon(LinearLayout group,int resource,int size,boolean branded,boolean active,int ink,int accent){
        ImageView icon=branded?d.icon(resource):d.icon(resource,active?accent:ink);
        group.addView(icon,new LinearLayout.LayoutParams(d.dp(size),d.dp(size)));
        if(active && !branded)selectedRailIcons.add(icon);
    }

    private void addConnectivityFooter(int height){
        boolean compact=width()<760 || height<50;
        FrameLayout footer=new FrameLayout(a);
        rail.addView(footer,new LinearLayout.LayoutParams(-1,d.dp(height)));
        int rim=Design.mix(d.rail,Color.WHITE,.20f);
        FrameLayout.LayoutParams rule=new FrameLayout.LayoutParams(-1,d.dp(1),Gravity.TOP);
        rule.leftMargin=rule.rightMargin=d.dp(compact?12:22);
        footer.addView(d.line(rim),rule);
        LinearLayout capsule=d.box(false);
        capsule.setGravity(Gravity.CENTER);
        capsule.setBackground(d.shape(Design.mix(d.rail,Color.WHITE,.035f),rim,24));
        FrameLayout.LayoutParams bounds=new FrameLayout.LayoutParams(-1,d.dp(compact?29:40),Gravity.CENTER);
        bounds.leftMargin=bounds.rightMargin=d.dp(compact?5:12);
        footer.addView(capsule,bounds);
        footer.setOnClickListener(v->a.openQuickSettings());
        footer.setFocusable(true);
        footer.setContentDescription(a.getString(R.string.quick_title));

        int size=d.dp(compact?18:25);
        wifiIcon=d.icon(R.drawable.ic_wifi,Color.WHITE);
        bluetoothIcon=d.icon(R.drawable.ic_bt,Color.WHITE);
        wifiIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        bluetoothIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        capsule.addView(wifiIcon,new LinearLayout.LayoutParams(size,size));
        LinearLayout.LayoutParams divider=new LinearLayout.LayoutParams(d.dp(1),d.dp(compact?14:18));
        divider.leftMargin=divider.rightMargin=d.dp(compact?3:8);
        capsule.addView(d.line(rim),divider);
        capsule.addView(bluetoothIcon,new LinearLayout.LayoutParams(size,size));
        header();
    }

    void header(){
        if(wifiIcon==null)return;
        DeviceState.Wifi wifi=a.device.wifi();
        setStatus(wifiIcon,wifi==DeviceState.Wifi.OFF?R.drawable.ic_offline:R.drawable.ic_wifi,
                a.getString(wifi.label),wifi==DeviceState.Wifi.ONLINE || wifi==DeviceState.Wifi.LOCAL);
        Boolean bt=a.device.bluetooth();
        boolean supported=a.getPackageManager().hasSystemFeature("android.hardware.bluetooth");
        String label=bt==null?(supported?a.getString(R.string.ui_bt_unknown):a.getString(R.string.ui_bt_absent)):
                bt?a.getString(R.string.ui_bt_on):a.getString(R.string.ui_bt_off);
        setStatus(bluetoothIcon,Boolean.FALSE.equals(bt) || bt==null && !supported?
                R.drawable.ic_bt_off:R.drawable.ic_bt,label,Boolean.TRUE.equals(bt));
    }

    private void setStatus(ImageView icon,int resource,String label,boolean on){
        if(android.text.TextUtils.equals(label,icon.getContentDescription()))return;
        icon.setImageResource(resource);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(on?0xff85e6d1:0xffa3aaa6));
        icon.setContentDescription(label);
    }
    void updateMedia(){updateMedia(a.now());}
    void updateMedia(Now snapshot){
        if(selectedFill!=null && selectedRailAccent!=d.accent){
            int accent=railAccent();
            selectedFill.setColor(Design.mix(d.rail,accent,.16f));
            selectedEdge.setColor(accent);
            for(ImageView icon:selectedRailIcons)icon.setImageTintList(ColorStateList.valueOf(accent));
            selectedRailAccent=d.accent;
        }
        if(home!=null){home.update(snapshot);return;}
        if(tuner!=null)tuner.update();
    }
    void projectionChanged(){
        renderRail();
        if(connections!=null)connections.updateStatus();
    }
    static String time(long ms){long s=Math.max(0,ms/1000);return String.format(Locale.ROOT,"%d:%02d",s/60,s%60);}
    void pause(){if(home!=null)home.suspend();}
}
