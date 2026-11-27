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
    private ImageView wifiIcon, bluetoothIcon, selectedRailIcon;
    private int selectedRailAccent;
    TextView pageName;
    String page="Inicio";
    private final String[] pages={"Inicio","Radio","Conexión","Aplicaciones","Ajustes"};
    private final int[] pageLabels={R.string.ui_home,R.string.radio_heading,R.string.ui_connect,R.string.ui_apps,R.string.ui_settings};
    private String pageLabel(){return a.getString(pageLabels[Arrays.asList(pages).indexOf(page)]);}
    private final int[] icons={R.drawable.ic_home,R.drawable.ic_tuner,R.drawable.ic_link,R.drawable.ic_apps,R.drawable.icon_settings};
    private final ArrayList<View> nav=new ArrayList<>();
    private HomePanel home;
    private RadioPanel tuner;
    private ConnectionPanel connections;
    final Options.State settings=new Options.State();
    Cockpit(MainActivity host){a=host;}
    void build(){
        d=new Design(a,a.prefs());
        root=d.box(false);root.setBackgroundColor(d.background);
        if(android.os.Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets b=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(b.left,b.top,b.right,b.bottom);return i;
        });
        boolean compact=width()<760;
        rail=d.box(true);rail.setGravity(Gravity.CENTER);rail.setBackgroundColor(d.rail);
        int railWidth=d.dp(Math.max(62,Math.min(145,Math.round(width()*.118f))))+d.dp(1);
        root.addView(rail,new LinearLayout.LayoutParams(railWidth,-1));
        body=d.box(true);
        root.addView(body,new LinearLayout.LayoutParams(0,-1,1));

        pageName=d.heading(pageLabel(),compact?25:34);
        pageName.setGravity(Gravity.CENTER_VERTICAL);body.addView(pageName,new LinearLayout.LayoutParams(-1,d.dp(compact?54:74)));
        content=d.box(true);body.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        a.setContentView(root); drawPage(false);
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
        rail.removeAllViews();nav.clear();selectedRailIcon=null;
        TextClock clock=new TextClock(a);clock.setTextColor(Color.WHITE);
        clock.setGravity(Gravity.CENTER);clock.setSingleLine(true);
        clock.setTextSize(android.text.format.DateFormat.is24HourFormat(a)?(width()<760?23:31):19);
        clock.setTypeface(Typeface.create("sans-serif-medium",0));
        rail.addView(clock,new LinearLayout.LayoutParams(-1,d.dp(height()<450?51:75)));
        ScrollView scroll=new ScrollView(a);scroll.setVerticalScrollBarEnabled(false);scroll.setFillViewport(true);
        rail.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        addConnectivityFooter();
        int inset=d.dp(width()<760?4:5);
        railItems=d.box(true);railItems.setGravity(Gravity.CENTER_VERTICAL);
        railItems.setPadding(inset,d.dp(5),0,d.dp(5));
        scroll.addView(railItems);
        for(int i=0;i<pages.length;i++){
            String section=pages[i];boolean active=page.equals(section);
            String title=i==2?a.projectionLabel():a.getString(pageLabels[i]);
            int res=i==2 && title.equals("CarPlay")?R.drawable.icon_projection:i==2 && title.equals("Android Auto")?R.drawable.icon_android_auto:icons[i];
            LinearLayout b=d.box(true);b.setGravity(Gravity.CENTER);boolean locked=a.restricted()&&(i==3||i==4);
            b.setPadding(0,0,inset,0);
            int c=locked?0xff929793:0xffe2e4e1;
            ImageView icon=d.icon(res,active?d.accent:c);
            if(active){selectedRailIcon=icon;selectedRailAccent=d.accent;}
            FrameLayout box=new FrameLayout(a);box.addView(icon,new FrameLayout.LayoutParams(d.dp(height()<450?24:31),d.dp(height()<450?24:31),Gravity.CENTER));
            if(i==2 && (a.projectionFailed() || a.vehicle.projectionKnown && a.vehicle.state>0 && a.vehicle.state!=5)){
                View dot=new View(a);dot.setBackground(d.shape(a.projectionFailed()?0xffef6464:a.vehicle.state==1||a.vehicle.state==4?d.accent:0xff34c77b,0,8));
                box.addView(dot,new FrameLayout.LayoutParams(d.dp(7),d.dp(7),Gravity.TOP|Gravity.RIGHT));
            }
            b.addView(box,new LinearLayout.LayoutParams(d.dp(38),d.dp(height()<450?27:34)));
            TextView t=d.text(title,width()<760?11:15,active?d.primary:c,active);t.setGravity(Gravity.CENTER);
            if(active)t.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
            b.addView(t,d.row(4));
            d.touch(b,tabShape(active?d.background:Color.TRANSPARENT),tabShape(Color.WHITE),()->navigate(section));
            b.setEnabled(!locked);b.setSelected(active);b.setContentDescription(i==2 && a.projectionFailed()?a.getString(R.string.ui_retry,title):title);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,d.dp(Math.max(48,Math.min(80,(height()-(height()<450?98:143))/5-3))));p.bottomMargin=d.dp(3);
            railItems.addView(b,p);nav.add(b);
        }
    }
    private GradientDrawable tabShape(int fill){
        GradientDrawable tab=d.shape(fill,0,0);
        float r=d.dp(height()<450?11:15);
        tab.setCornerRadii(new float[]{r,r,0,0,0,0,r,r});
        return tab;
    }
    private void addConnectivityFooter(){
        boolean compact=width()<760;
        FrameLayout footer=new FrameLayout(a);
        rail.addView(footer,new LinearLayout.LayoutParams(-1,d.dp(height()<450?38:52)));
        LinearLayout capsule=d.box(false);
        capsule.setGravity(Gravity.CENTER);
        int rim=Design.mix(d.rail,Color.WHITE,.19f);
        capsule.setBackground(d.shape(Design.mix(d.rail,Color.WHITE,.045f),rim,24));
        FrameLayout.LayoutParams bounds=new FrameLayout.LayoutParams(-1,d.dp(height()<450?29:34),Gravity.CENTER);
        bounds.leftMargin=bounds.rightMargin=d.dp(compact?4:11);
        footer.addView(capsule,bounds);

        int size=d.dp(compact?17:20);
        wifiIcon=d.icon(R.drawable.ic_wifi,Color.WHITE);
        bluetoothIcon=d.icon(R.drawable.ic_bt,Color.WHITE);
        wifiIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        bluetoothIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        capsule.addView(wifiIcon,new LinearLayout.LayoutParams(size,size));
        LinearLayout.LayoutParams divider=new LinearLayout.LayoutParams(d.dp(1),d.dp(14));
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
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(on?0xffbbdfd3:0xffa3aaa6));
        icon.setContentDescription(label);
    }
    void updateMedia(){updateMedia(a.now());}
    void updateMedia(Now snapshot){
        if(selectedRailIcon!=null && selectedRailAccent!=d.accent){
            selectedRailIcon.setImageTintList(ColorStateList.valueOf(d.accent));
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
