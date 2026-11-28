package es.sintonia.inicio;

import android.app.TimePickerDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

final class Options {
    private enum Section {
        APPEARANCE(R.string.opt_appearance,R.drawable.ic_appearance), CONNECTION(R.string.opt_connectivity,R.drawable.ic_link),
        AUDIO(R.string.opt_audio,R.drawable.icon_sound), APPS(R.string.opt_apps,R.drawable.ic_apps),
        SYSTEM(R.string.opt_system,R.drawable.icon_settings);
        final int label;
        final int icon;
        Section(int label,int icon){this.label=label;this.icon=icon;}
    }

    static final class State {
        private Section section=Section.APPEARANCE;
        private int scroll;
        void save(Bundle bundle){
            bundle.putString("settings.section",section.name());
            bundle.putInt("settings.scroll",scroll);
        }
        void restore(Bundle bundle){
            for(Section s:Section.values())if(s.name().equals(bundle.getString("settings.section")))section=s;
            scroll=bundle.getInt("settings.scroll");
        }
    }

    private static final String[] THEMES={"Automático","Claro","Oscuro","OLED"};
    private static final int[] COLORS={Design.DEFAULT_ACCENT,0xff9274e8,0xff6999ed,0xff69bba0,0xffd8aa68,0xffde8c89};
    private final MainActivity a;
    private final Design d;
    private final SharedPreferences prefs;
    private final State state;
    private final boolean compact;
    private final HorizontalScrollView tabScroll;
    private final LinearLayout tabs,list;
    private final ScrollView scroll;
    private LinearLayout group;

    Options(MainActivity a,Design d){
        this.a=a;this.d=d;prefs=a.prefs();state=a.ui.settings;
        compact=a.ui.width()<760;
        tabScroll=new HorizontalScrollView(a);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setFillViewport(true);
        tabs=d.box(false);d.pad(tabs,4,4);
        tabs.setBackground(d.shape(Design.mix(d.surface,d.raised,.42f),d.border,16));
        tabScroll.addView(tabs);
        scroll=new ScrollView(a);
        list=d.box(true);list.setPadding(0,0,0,d.dp(4));scroll.addView(list);
    }

    View screen(){
        LinearLayout panel=d.box(true);
        panel.addView(tabScroll,d.row(2));
        panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        for(Section s:Section.values()){
            LinearLayout tab=d.box(false);
            tab.setGravity(Gravity.CENTER);
            d.pad(tab,compact?10:14,0);
            int iconSize=d.dp(compact?17:19);
            tab.addView(d.icon(s.icon,d.secondary),new LinearLayout.LayoutParams(iconSize,iconSize));
            TextView text=d.text(a.getString(s.label),compact?14:16,d.primary,true);
            LinearLayout.LayoutParams label=new LinearLayout.LayoutParams(-2,-2);
            label.leftMargin=d.dp(7);tab.addView(text,label);
            tab.setContentDescription(a.getString(R.string.opt_category, a.getString(s.label)));
            tabs.addView(tab,new LinearLayout.LayoutParams(-2,d.dp(48),1));
        }
        show(state.section,state.scroll);
        scroll.setOnScrollChangeListener((v,x,y,oldX,oldY)->{
            if(scroll.isAttachedToWindow())state.scroll=y;
        });
        return panel;
    }

    private void show(Section section,int savedY){
        state.section=section;
        for(Section s:Section.values()){
            LinearLayout tab=(LinearLayout)tabs.getChildAt(s.ordinal());
            boolean selected=s==section;
            int ink=selected?d.onAccent():d.secondary;
            ((ImageView)tab.getChildAt(0)).setImageTintList(ColorStateList.valueOf(ink));
            ((TextView)tab.getChildAt(1)).setTextColor(selected?ink:d.primary);
            d.touch(tab,selected?d.accent:0,0,12,()->{if(state.section!=s)show(s,0);});
            tab.setSelected(selected);
        }
        View active=tabs.getChildAt(section.ordinal());
        tabScroll.post(()->{
            if(state.section==section)tabScroll.scrollTo(active.getLeft()-(tabScroll.getWidth()-active.getWidth())/2,0);
        });
        list.removeAllViews();group=null;
        switch(section){
            case APPEARANCE:appearance();break;
            case AUDIO:audio();break;
            case CONNECTION:connectivity();break;
            case APPS:
                section(a.getString(R.string.opt_manage_apps));
                entry(a.getString(R.string.opt_link_apps),null,R.drawable.ic_link,a::bindings);
                entry(a.getString(R.string.opt_restore_apps),a.grid::restore);
                entry(a.getString(R.string.opt_default_home),a::homeSettings);
                break;
            case SYSTEM:
                section(a.getString(R.string.float_title));
                toggle(a.getString(R.string.float_show),FloatingControls.ENABLED,true);
                entry(a.getString(R.string.float_position),this::placeFloating);
                entry(a.getString(R.string.float_other),()->a.setting(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                section(a.getString(R.string.opt_device));
                language();
                entry(a.getString(R.string.opt_diagnostics),null,R.drawable.icon_settings,a::diagnostics);
                entry(a.getString(R.string.opt_android_settings),()->a.setting(Settings.ACTION_SETTINGS));
                section(a.getString(R.string.opt_reset_heading));
                entry(a.getString(R.string.opt_reset_settings),a::reset);
                break;
        }
        scroll.scrollTo(0,0);
        state.scroll=savedY;
        if(savedY>0)scroll.post(()->{if(state.section==section)scroll.scrollTo(0,savedY);});
    }

    private void appearance(){
        String theme=prefs.getString("theme","Automático");
        heading(a.getString(R.string.opt_theme));
        String[] themeLabels=a.getResources().getStringArray(R.array.opt_themes);
        int columns=a.ui.width()>=650*d.textScale?4:2;
        LinearLayout band=null;
        for(int i=0;i<THEMES.length;i++){
            if(i%columns==0){band=d.box(false);list.addView(band,d.row(i==0?0:8));}
            LinearLayout.LayoutParams tile=new LinearLayout.LayoutParams(0,-2,1);
            if(i%columns!=0)tile.leftMargin=d.dp(compact?7:12);
            band.addView(themeTile(THEMES[i],themeLabels[i],theme),tile);
        }
        if(theme.equals("Automático")){
            section(a.getString(R.string.opt_schedule));
            toggle(a.getString(R.string.opt_use_schedule),"schedule",true);
            if(prefs.getBoolean("schedule",true)){
                boolean stack=a.ui.width()<500*d.textScale;
                LinearLayout times=d.box(stack);row(times);
                for(boolean day:new boolean[]{true,false}){
                    if(!day)times.addView(d.line(rule()),new LinearLayout.LayoutParams(stack?-1:d.dp(1),stack?d.dp(1):-1));
                    times.addView(timeButton(day),stack?d.row(0):new LinearLayout.LayoutParams(0,-2,1));
                }
            }
        }
        section(a.getString(R.string.opt_personalization));
        int color=prefs.getInt("accent",Design.DEFAULT_ACCENT);
        String[] colorNames=a.getResources().getStringArray(R.array.opt_colors);
        String colorName=a.getString(R.string.opt_custom);
        for(int i=0;i<COLORS.length;i++)if(COLORS[i]==color)colorName=colorNames[i];
        entry(a.getString(R.string.opt_accent),prefs.getBoolean("dynamic",false)?a.getString(R.string.opt_from_art):colorName,0,()->a.dialog().setTitle(a.getString(R.string.opt_accent)).setItems(colorNames,(q,i)->{
            prefs.edit().putInt("accent",COLORS[i]).putBoolean("dynamic",false).apply();a.restyle();
        }).show());
        toggle(a.getString(R.string.opt_use_art),"dynamic",false);
        int[] sizes={90,100,110,120};
        String[] sizeLabels=new String[sizes.length];
        java.text.NumberFormat percent=java.text.NumberFormat.getPercentInstance();
        for(int i=0;i<sizes.length;i++)sizeLabels[i]=percent.format(sizes[i]/100.0);
        level(a.getString(R.string.opt_text_size),"textSize",100,sizes,sizeLabels);
        level(a.getString(R.string.opt_transparency),"glass",2,new int[]{0,1,2,3},a.getResources().getStringArray(R.array.opt_transparency_levels));
        toggle(a.getString(R.string.opt_animations),"animate",true);
        toggle(a.getString(R.string.opt_play_indicator),"indicator",true);
    }

    private View themeTile(String mode,String label,String theme){
        boolean selected=mode.equals(theme);
        LinearLayout tile=d.box(true);
        d.pad(tile,compact?7:9,compact?7:9);
        d.touch(tile,selected?Design.mix(d.surface,d.accent,.075f):d.surface,selected?d.accent:d.border,14,()->{
            if(!mode.equals(prefs.getString("theme","Automático"))){
                prefs.edit().putString("theme",mode).apply();
                a.restyle();
            }
        });
        ThemePreview mini=new ThemePreview(a,mode,prefs.getInt("accent",Design.DEFAULT_ACCENT));
        mini.setBackground(d.shape(d.surface,0,7));mini.setClipToOutline(true);
        tile.addView(mini,new LinearLayout.LayoutParams(-1,d.dp(compact?42:58)));
        LinearLayout caption=d.box(false);caption.setGravity(Gravity.CENTER_VERTICAL);
        caption.setPadding(d.dp(3),0,d.dp(3),0);
        tile.addView(caption,d.row(compact?7:10));
        caption.addView(d.text(label,compact?14:16,d.primary,selected),new LinearLayout.LayoutParams(0,-2,1));
        if(selected){
            FrameLayout tick=new FrameLayout(a);
            tick.setBackground(d.shape(d.accent,0,12));
            tick.addView(d.icon(R.drawable.ic_check,d.onAccent()),new FrameLayout.LayoutParams(d.dp(13),d.dp(13),Gravity.CENTER));
            caption.addView(tick,new LinearLayout.LayoutParams(d.dp(18),d.dp(18)));
        }
        tile.setSelected(selected);tile.setContentDescription(a.getString(R.string.opt_theme_accessible,label));
        return tile;
    }

    private void audio(){
        section(a.getString(R.string.opt_sound));
        entry(a.getString(R.string.sound),null,R.drawable.icon_sound,a::openDsp);
        entry(a.getString(R.string.opt_android_audio),()->a.setting(Settings.ACTION_SOUND_SETTINGS));
        entry(a.getString(R.string.opt_media_access),a::sessionSettings);
        section(a.getString(R.string.opt_on_start));
        toggle(a.getString(R.string.opt_restore_source),"restoreSource",false);
        toggle(a.getString(R.string.opt_restore_fm),"restoreFm",false);
        toggle(a.getString(R.string.opt_remember_volume),"rememberVolume",false);
    }

    private void connectivity(){
        section(a.getString(R.string.opt_phone_projection));
        connectionPreference();
        toggle(a.getString(R.string.opt_auto_carplay),"autoCP",false);
        toggle(a.getString(R.string.opt_auto_android),"autoAA",false);
        section(a.getString(R.string.opt_status));
        entry(a.getString(R.string.opt_projection_status),a::projectionDiagnostics);
        entry(a.getString(R.string.opt_bluetooth_status),a::bluetoothAccess);
    }

    private void heading(String name){
        LinearLayout.LayoutParams p=d.row(list.getChildCount()==0?16:18);
        p.bottomMargin=d.dp(8);
        list.addView(d.heading(name,compact?18:21),p);
    }
    private void section(String name){
        heading(name);
        group=d.box(true);
        group.setBackground(d.shape(d.surface,d.border,14));d.pad(group,1,1);
        group.setClipToOutline(true);
        list.addView(group,d.row(0));
    }
    private int rule(){return Design.mix(d.surface,d.border,.68f);}
    private void row(View view){
        if(group.getChildCount()>0){
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,d.dp(1));
            p.leftMargin=p.rightMargin=d.dp(15);
            group.addView(d.line(rule()),p);
        }
        group.addView(view,new LinearLayout.LayoutParams(-1,-2));
    }
    private void entry(String label,Runnable action){entry(label,null,0,action);}
    private void entry(String label,String value,int icon,Runnable action){
        LinearLayout line=d.box(false);line.setGravity(Gravity.CENTER_VERTICAL);
        d.pad(line,16,0);line.setMinimumHeight(d.dp(icon==0?51:62));
        if(icon!=0){
            FrameLayout plate=new FrameLayout(a);
            plate.setBackground(d.shape(Design.mix(d.surface,d.accent,.10f),0,10));
            plate.addView(d.icon(icon,d.accent),new FrameLayout.LayoutParams(d.dp(22),d.dp(22),Gravity.CENTER));
            LinearLayout.LayoutParams placement=new LinearLayout.LayoutParams(d.dp(36),d.dp(36));
            placement.rightMargin=d.dp(12);line.addView(plate,placement);
        }
        TextView title=d.text(label,compact?15:17,d.primary,icon!=0);
        title.setSingleLine(false);title.setMaxLines(2);
        line.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        if(value!=null){
            TextView detail=d.text(value,compact?14:16,d.accent,true);
            d.pad(detail,9,0);line.addView(detail);
        }
        line.addView(d.icon(R.drawable.icon_chevron,d.secondary),new LinearLayout.LayoutParams(d.dp(16),d.dp(16)));
        d.touch(line,0,0,0,action);
        line.setContentDescription(value==null?label:a.getString(R.string.opt_label_value,label,value));row(line);
    }
    private void language(){
        String label=a.getString(R.string.opt_language);
        String[] names=AppLanguage.choices(a);
        int selected=AppLanguage.selected(a);
        entry(label,names[selected],0,()->a.dialog().setTitle(label).setSingleChoiceItems(names,selected,(dialog,i)->{
            dialog.dismiss();AppLanguage.choose(a,i);
        }).setNegativeButton(R.string.cancel,null).show());
    }
    private void connectionPreference(){
        String label=a.getString(R.string.opt_connection_choice);
        String[] values={"Preguntar","CarPlay","Android Auto"};
        String saved=prefs.getString("preferred",values[0]);
        int index=Arrays.asList(values).indexOf(saved);
        String[] names=a.getResources().getStringArray(R.array.opt_connection_choices);
        entry(label,names[index<0?0:index],0,()->a.dialog().setTitle(label).setSingleChoiceItems(names,index,(q,i)->{
            prefs.edit().putString("preferred",values[i]).apply();q.dismiss();a.restyle();
        }).show());
    }
    private void placeFloating(){
        a.dialog().setTitle(R.string.float_position).setItems(R.array.float_corners,(dialog,which)->{
            prefs.edit().putFloat(FloatingControls.X,which%2==0?0f:1f)
                    .putFloat(FloatingControls.Y,which<2?0f:1f).apply();
            a.ui.syncFloating();
        }).setNegativeButton(R.string.cancel,null).show();
    }
    private void level(String label,String key,int fallback,int[] values,String[] names){
        int current=prefs.getInt(key,fallback),selected=0;
        for(int i=0;i<values.length;i++)if(values[i]==current)selected=i;
        int index=selected;
        entry(label,names[index],0,()->a.dialog().setTitle(label).setSingleChoiceItems(names,index,(q,i)->{
            prefs.edit().putInt(key,values[i]).apply();q.dismiss();a.restyle();
        }).show());
    }
    private void toggle(String label,String key,boolean initial){
        Switch s=new Switch(a);s.setText(label);s.setTextSize(16*d.textScale);s.setTextColor(d.primary);
        s.setChecked(prefs.getBoolean(key,initial));s.setMinHeight(d.dp(50));s.setSwitchPadding(d.dp(12));d.pad(s,16,5);
        s.setBackground(new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf((d.accent & 0xffffff)|0x30000000),null,d.shape(-1,0,0)));
        int[][] states={{android.R.attr.state_checked},{}};
        s.setThumbTintList(new ColorStateList(states,new int[]{d.accent,d.secondary}));
        s.setTrackTintList(new ColorStateList(states,new int[]{Design.mix(d.surface,d.accent,.42f),d.border}));s.setOnCheckedChangeListener((b,on)->{
            prefs.edit().putBoolean(key,on).apply();if(key.equals("schedule")||key.equals("dynamic"))a.restyle();
            if(key.equals("rememberVolume")&&on)a.persistVolume();
            if(key.equals(FloatingControls.ENABLED))a.ui.syncFloating();
        });row(s);
    }
    private View timeButton(boolean day){
        String label=day?a.getString(R.string.opt_day_start):a.getString(R.string.opt_night_start);
        String key=day?"dayAt":"nightAt";
        int m=prefs.getInt(key,day?420:1200);
        Calendar time=Calendar.getInstance();
        time.set(Calendar.HOUR_OF_DAY,m/60);
        time.set(Calendar.MINUTE,m%60);
        String value=android.text.format.DateFormat.getTimeFormat(a).format(time.getTime());
        LinearLayout button=d.box(false);button.setGravity(Gravity.CENTER_VERTICAL);d.pad(button,16,9);
        LinearLayout text=d.box(true);button.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        text.addView(d.text(label,compact?13:14,d.secondary,false));
        text.addView(d.text(value,compact?19:22,d.primary,true),d.row(2));
        button.addView(d.icon(R.drawable.icon_chevron,d.secondary),new LinearLayout.LayoutParams(d.dp(16),d.dp(16)));
        d.touch(button,0,0,0,()->{
            TimePickerDialog picker=new TimePickerDialog(a,(p,h,min)->{
                prefs.edit().putInt(key,h*60+min).apply();a.restyle();
            },m/60,m%60,android.text.format.DateFormat.is24HourFormat(a));a.track(picker);picker.show();
        });
        button.setContentDescription(a.getString(R.string.opt_label_value,label,value));
        return button;
    }
}
