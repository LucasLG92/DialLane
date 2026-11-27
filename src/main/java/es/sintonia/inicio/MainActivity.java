package es.sintonia.inicio;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.widget.*;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.math.BigDecimal;
import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private SharedPreferences shortcuts;
    private enum Shortcut {
        RADIO("radio", R.string.radio, "radio", "fmradio"),
        CARPLAY("carplay", R.string.carplay,
                "carplay", "zlink", "tlink", "phonelink", "carletter", "autokit", "carlink"),
        ANDROID_AUTO("android_auto", R.string.android_auto,
                "android auto", "androidauto", "zlink", "tlink", "phonelink", "carletter", "carlink"),
        SOUND("sound", R.string.sound,
                "ecualizador", "equalizer", "dsp", "soundeffect", "audioeffect");

        final String key;
        final int label;
        final String[] keywords;

        Shortcut(String key, int label, String... keywords) {
            this.key = key;
            this.label = label;
            this.keywords = keywords;
        }
    }

    Cockpit ui;
    RadioSession radio;
    Sessions sessions;
    Artwork art;
    StationDirectory names = StationDirectory.EMPTY;
    StationPicker picker;
    AppGrid grid;
    DeviceState device;
    Vehicle vehicle;
    Favorites favs;
    private AudioManager audio;
    private final Handler main=new Handler(Looper.getMainLooper());
    boolean visible;
    private final List<android.app.Dialog> dialogs=new ArrayList<>();
    private boolean needsRestore=true,wasRestricted,projectionError;
    private long hiddenAt,restoreDeadline;
    private String restorePackage="",restoreUri="",restoreName="";
    private String lastAuto="",storedSource="",storedStation="";
    private int appAccent;
    private Bitmap sampled;
    private final Runnable refresh=this::refresh;
    private final Runnable restore=this::restoreAudio;
    private Station pending;
    private final Runnable timeout=()->{pending=null;message(getString(R.string.tune_timeout));};
    private final java.util.HashMap<String,String> labels=new java.util.HashMap<>();

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        AppLanguage.configure(this, base);
    }

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        // Legacy Android applies the app locale only to this activity's resources.
        // Use it for Java formatters, including station frequencies and list sorting.
        if(Build.VERSION.SDK_INT<33)Locale.setDefault(getResources().getConfiguration().locale);
        shortcuts=getSharedPreferences("atajos",MODE_PRIVATE);
        if(shortcuts.contains("lastWeb") || "radio-web".equals(shortcuts.getString("lastSource",""))){
            SharedPreferences.Editor editor=shortcuts.edit().remove("lastWeb");
            if("radio-web".equals(shortcuts.getString("lastSource","")))editor.remove("lastSource");
            editor.apply();
        }
        audio=getSystemService(AudioManager.class);setVolumeControlStream(AudioManager.STREAM_MUSIC);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                |View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        picker=new StationPicker(this);favs=new Favorites(shortcuts);grid=new AppGrid(this);art=new Artwork(this,this::queueRefresh);
        radio=new RadioSession(this,this::queueRefresh);sessions=new Sessions(this,this::queueRefresh);
        device=new DeviceState(this,this::statusChanged,this::clockChanged);vehicle=new Vehicle(this,this::vehicleChanged);
        ui=new Cockpit(this);
        if(state!=null){
            ui.page=state.getString("page","Inicio");
            ui.settings.restore(state);
        }
        ui.build();
        art.loadCatalogue(stations -> {
            names = stations;
            names.selectCountry(this, shortcuts.getString("stationCountry", ""));
            picker.catalogueReady();
            queueRefresh();
        });
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("page",ui.page);ui.settings.save(b);}
    @Override protected void onStart(){
        super.onStart();visible=true;grid.refreshIfNeeded();
        if(hiddenAt>0 && SystemClock.elapsedRealtime()-hiddenAt>90000)needsRestore=true;
        ComponentName fm=binding(Shortcut.RADIO);sessions.exclude(fm==null?null:fm.getPackageName());
        sessions.start();radio.connect(fm);device.start();vehicle.start();
        if(needsRestore){
            restorePackage=shortcuts.getString("lastSource","");
            restoreUri=shortcuts.getString("lastFm","");
            restoreName=shortcuts.getString("lastFmName","FM");
            restoreDeadline=SystemClock.elapsedRealtime()+6000;
            main.removeCallbacks(restore);main.postDelayed(restore,1600);
        }
        clockChanged();statusChanged();queueRefresh();
    }
    @Override protected void onStop(){
        visible=false;hiddenAt=SystemClock.elapsedRealtime();persistVolume();cancelTune();
        main.removeCallbacks(restore);main.removeCallbacks(refresh);
        ui.pause();sessions.stop();radio.disconnect();device.stop();vehicle.stop();super.onStop();
    }
    @Override protected void onDestroy(){grid.close();art.close();super.onDestroy();}
    @Override public void onBackPressed(){if(!ui.page.equals("Inicio"))ui.navigate("Inicio");else super.onBackPressed();}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);if(i.hasCategory(Intent.CATEGORY_HOME))ui.navigate("Inicio");}
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus && Build.VERSION.SDK_INT>=30){
            WindowInsetsController c=getWindow().getInsetsController();
            if(c!=null){c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                c.hide(WindowInsets.Type.systemBars());}
        }
    }
    SharedPreferences prefs(){return shortcuts;}
    boolean restricted(){return vehicle.restrictionKnown && vehicle.restricted;}
    void track(android.app.Dialog panel){
        dialogs.add(panel);
        panel.setOnDismissListener(ignored->dialogs.remove(panel));
    }
    AlertDialog.Builder dialog(){return new AlertDialog.Builder(this,ui!=null&&ui.d!=null&&ui.d.light?
        android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert){
            @Override public AlertDialog create(){AlertDialog panel=super.create();track(panel);return panel;}
        };}
    private void queueRefresh(){if(visible){main.removeCallbacks(refresh);main.post(refresh);}}
    void statusChanged(){
        if(visible)ui.header();
    }
    void clockChanged(){
        if(visible && "Automático".equals(shortcuts.getString("theme","Automático"))
                && Design.automaticLight(this,shortcuts)!=ui.d.light)restyle();
    }
    void vehicleChanged(){
        if(!visible)return;
        if(restricted()&&!wasRestricted){
            wasRestricted=true;
            for(android.app.Dialog panel:new ArrayList<>(dialogs))panel.dismiss();
            ui.navigate("Inicio");
        }
        wasRestricted=restricted();
        if(vehicle.projectionKnown){
            if(vehicle.state==0){lastAuto="";projectionError=false;}
            Shortcut kind=projectionKind();
            if(kind!=null && binding(kind)!=null && vehicle.state==1 && !kind.key.equals(lastAuto)
                    && shortcuts.getBoolean(kind==Shortcut.CARPLAY?"autoCP":"autoAA",false)){
                lastAuto=kind.key;openShortcut(kind);
            }
        }
        ui.projectionChanged();
    }
    void restyle(){int scroll=0;View before=ui.content.getChildAt(0);if(before instanceof ScrollView)scroll=before.getScrollY();
        ui.build();applyAccent();final int y=scroll;View after=ui.content.getChildAt(0);
        if(after instanceof ScrollView)after.post(()->after.scrollTo(0,y));
        if(ui.d.animate()){ui.body.setAlpha(.8f);ui.body.animate().alpha(1).setDuration(180).start();}}
    void refresh(){
        if(!visible)return;
        sessions.exclude(radio.packageName());
        radio.syncActive(sessions.forPackage(radio.packageName()));
        picker.changed();
        Cockpit.Now n=now();String source=n.packageName;
        if(n.playing && !source.equals(storedSource)){storedSource=source;shortcuts.edit().putString("lastSource",source).apply();}
        if(n.fm && n.station!=null && !n.station.uri.toString().equals(storedStation)){
            storedStation=n.station.uri.toString();shortcuts.edit().putString("lastFm",storedStation).putString("lastFmName",n.station.name).apply();
        }
        Station live=radio.current();
        if(live!=null)favs.identify(live,names.identify(live));
        if(pending!=null && pending.matches(live))cancelTune();
        applyAccent(n);ui.updateMedia(n);
    }
    private void applyAccent(){applyAccent(now());ui.updateMedia();}
    private void applyAccent(Cockpit.Now n){
        int base=shortcuts.getInt("accent",Design.DEFAULT_ACCENT);
        if(shortcuts.getBoolean("dynamic",false)){
            if(n.cover!=sampled){sampled=n.cover;appAccent=Artwork.accent(sampled,0);}
            if(n.cover!=null && appAccent!=0)base=appAccent;
            else if(n.station!=null){
                String s=n.station.name.toLowerCase(Locale.ROOT);
                if(s.contains("los40"))base=0xffd89b67;
                else if(s.contains("cope"))base=0xff668fbe;
                else if(s.contains("ser"))base=0xffc5aa57;
                else if(s.contains("rock fm")||s.contains("cadena 100"))base=0xffc87573;
            }
        }
        ui.d.accent=ui.d.tone(base);
    }
    private MediaController media(){
        MediaController c=sessions.selected();if(c==null)return null;
        if(Sessions.playing(c))return c;
        if(radio.isPlaying() || (radio.current()!=null && "fm".equals(shortcuts.getString("lastSource","fm"))))return null;
        return c;
    }
    Bitmap stationLogo(Station st){
        if(st==null)return null;
        return fmArtwork(st, names.identify(st), st.matches(radio.current()) ? radio.metadata() : null);
    }

    private Bitmap fmArtwork(Station station, StationDirectory.Entry identity, MediaMetadata live) {
        // A receiver may send a generic radio icon or the current track's cover.
        if (identity != null && !identity.bundledArt.isEmpty()) {
            Bitmap logo = art.logo(identity);
            if (logo != null) return logo;
        }
        Bitmap image = art.metadata(live);
        if (image == null && station != null) image = art.station(station);
        return image != null ? image : art.logo(identity);
    }
    Cockpit.Now now(){
        Cockpit.Now n=new Cockpit.Now();
        n.source=n.title=getString(R.string.radio);
        MediaController c=media();MediaMetadata m;
        if(c==null){
            n.station=radio.current();m=radio.metadata();n.playing=radio.isPlaying();
            if(n.station!=null){n.title=names.display(n.station);n.frequency=n.station.kilohertz==0?"":getString(R.string.main_frequency_mhz,n.station.frequencyLabel());}
            else if(m!=null && m.getDescription().getTitle()!=null)n.title=m.getDescription().getTitle().toString();
            if(m!=null){n.song=val(m,MediaMetadata.METADATA_KEY_TITLE);n.artist=val(m,MediaMetadata.METADATA_KEY_ARTIST);
                if(n.song.isEmpty())n.song=val(m,MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
                if(n.artist.isEmpty())n.artist=val(m,MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION);
                if(n.song.equals(n.title))n.song="";}
            if(m==null)n.song=radio.connected()?getString(R.string.main_tuner_ready):getString(R.string.main_open_tuner);
            n.toggle=n.playing?radio.canSilence():radio.canPlay();
            n.previous=radio.canStep(false);n.next=radio.canStep(true);
        }else{
            n.fm=false;n.packageName=c.getPackageName();n.playing=Sessions.playing(c);m=c.getMetadata();
            n.source=sessions.bluetooth(c)?"Bluetooth":packageLabel(c.getPackageName());
            if(n.source.equals(c.getPackageName()))n.source=getString(R.string.main_media);
            n.title=val(m,MediaMetadata.METADATA_KEY_TITLE);
            if(n.title.isEmpty() && m!=null && m.getDescription().getTitle()!=null)n.title=m.getDescription().getTitle().toString();
            if(n.title.isEmpty())n.title=n.source;
            n.artist=val(m,MediaMetadata.METADATA_KEY_ARTIST);n.album=val(m,MediaMetadata.METADATA_KEY_ALBUM);
            PlaybackState p=c.getPlaybackState();long flags=p==null?0:p.getActions();
            n.previous=(flags&PlaybackState.ACTION_SKIP_TO_PREVIOUS)!=0;n.next=(flags&PlaybackState.ACTION_SKIP_TO_NEXT)!=0;
            n.toggle=(flags&((n.playing?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY)|PlaybackState.ACTION_PLAY_PAUSE))!=0;
            if(p!=null && m!=null){n.position=p.getPosition();n.updated=p.getLastPositionUpdateTime();n.speed=p.getPlaybackSpeed();n.duration=m.getLong(MediaMetadata.METADATA_KEY_DURATION);}
        }
        StationDirectory.Entry identity=n.fm?(n.station==null?names.byName(n.title):names.identify(n.station)):null;
        if(identity!=null)n.title=identity.name;
        n.cover=n.fm ? fmArtwork(n.station, identity, m) : art.metadata(m);
        return n;
    }
    private String packageLabel(String pkg){
        if(!labels.containsKey(pkg)){try{labels.put(pkg,getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg,0)).toString());}
            catch(PackageManager.NameNotFoundException e){labels.put(pkg,pkg);}}
        return labels.get(pkg);
    }
    private static String val(MediaMetadata m,String key){CharSequence t=m==null?null:m.getText(key);return t==null?"":t.toString();}
    void toggle(){
        MediaController c=media();
        if(c==null){radio.toggle();return;}
        Cockpit.Now n=now();if(!n.toggle)return;
        PlaybackState state=c.getPlaybackState();
        if(state==null)return;
        long explicit=n.playing?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY;
        if((state.getActions()&explicit)!=0){
            if(n.playing)c.getTransportControls().pause();else c.getTransportControls().play();
        }else if((state.getActions()&PlaybackState.ACTION_PLAY_PAUSE)!=0){
            int key=android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
            c.dispatchMediaButtonEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN,key));
            c.dispatchMediaButtonEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP,key));
        }
    }
    void step(boolean forward){
        MediaController c=media();if(c==null){seekFm(forward);return;}
        Cockpit.Now n=now();if(forward&&n.next)c.getTransportControls().skipToNext();
        else if(!forward&&n.previous)c.getTransportControls().skipToPrevious();}
    void radioControls(LinearLayout row,Design d,int size){
        row.setGravity(Gravity.CENTER_VERTICAL);
        radioControl(row,d,size,R.drawable.icon_previous,getString(R.string.previous_station),radio.canStep(false),false,()->seekFm(false));
        radioControl(row,d,size,radio.isPlaying()?R.drawable.ic_mute:R.drawable.ic_volume,radio.isPlaying()?getString(R.string.main_mute_fm):getString(R.string.main_unmute_fm),
            radio.isPlaying()?radio.canSilence():radio.canPlay(),true,()->radio.toggle());
        radioControl(row,d,size,R.drawable.icon_next,getString(R.string.next_station),radio.canStep(true),false,()->seekFm(true));
        radioControl(row,d,size,R.drawable.ic_volume,getString(R.string.main_volume),true,false,this::volume);
    }
    private void radioControl(LinearLayout row,Design d,int size,int id,String name,boolean enabled,boolean main,Runnable go){
        int height=main?size:Math.max(48,size-6);
        int width=main?Math.round(size*1.48f):height;
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(d.dp(width),d.dp(size));
        if(row.getChildCount()>0)p.leftMargin=d.dp(size<60?6:9);
        row.addView(d.transportControl(id,name,enabled,main,width,height,go),p);
    }
    void volume(){
        if(audio==null || audio.isVolumeFixed()){setting(Settings.ACTION_SOUND_SETTINGS);return;}
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_SAME,AudioManager.FLAG_SHOW_UI);
    }
    int volumeMin(){return audio!=null && Build.VERSION.SDK_INT>=28?audio.getStreamMinVolume(AudioManager.STREAM_MUSIC):0;}
    int volumeMax(){return audio==null?0:audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);}
    int volumeLevel(){return audio==null?0:audio.getStreamVolume(AudioManager.STREAM_MUSIC);}
    boolean adjustableVolume(int min,int max){return audio!=null && !audio.isVolumeFixed() && max>min;}
    void setVolumeLevel(int level){
        if(!adjustableVolume(volumeMin(),volumeMax()))return;
        try{audio.setStreamVolume(AudioManager.STREAM_MUSIC,Math.max(volumeMin(),Math.min(volumeMax(),level)),0);}
        catch(SecurityException e){message(getString(R.string.main_hardware_volume));}
    }
    void persistVolume(){
        if(shortcuts.getBoolean("rememberVolume",false)&&audio!=null&&!audio.isVolumeFixed())
            shortcuts.edit().putInt("volume",audio.getStreamVolume(AudioManager.STREAM_MUSIC)).apply();
    }
    private void restoreAudio(){
        if(!visible||!needsRestore)return;
        boolean wantsRadio=restorePackage.equals("fm") && radio.packageName()!=null &&
                (shortcuts.getBoolean("restoreSource",false)||shortcuts.getBoolean("restoreFm",false));
        if(wantsRadio && !radio.canPlay() && SystemClock.elapsedRealtime()<restoreDeadline){
            main.postDelayed(restore,400);return;
        }
        needsRestore=false;
        if(audio==null || audio.getMode()!=AudioManager.MODE_NORMAL)return;
        if(shortcuts.getBoolean("rememberVolume",false)&&shortcuts.contains("volume")&&!audio.isVolumeFixed()){
            try{audio.setStreamVolume(AudioManager.STREAM_MUSIC,Math.min(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),shortcuts.getInt("volume",0)),0);}
            catch(SecurityException ignored){}
        }
        if(audio.isMusicActive()||radio.isPlaying()||Sessions.playing(sessions.selected()))return;
        String last=restorePackage;
        if(last.equals("fm") && shortcuts.getBoolean("restoreFm",false)){
            Uri uri=Uri.parse(restoreUri);if(Station.isProgram(uri))radio.tune(new Station(restoreName,uri,null));
        }else if(!last.equals("fm") && shortcuts.getBoolean("restoreSource",false))sessions.restore(last);
        else if(last.equals("fm") && shortcuts.getBoolean("restoreSource",false) && radio.canPlay())radio.toggle();
    }
    void tune(Station station){
        needsRestore=false;main.removeCallbacks(restore);cancelTune();
        MediaController active=media();
        if(radio.tune(station)){
            pauseOtherMedia(active);
            pending=station;main.postDelayed(timeout,6500);return;
        }
        openFm();if(binding(Shortcut.RADIO)!=null)message(getString(R.string.manual_tune,station.bandLabel()));
    }
    void activateFm(){
        needsRestore=false;main.removeCallbacks(restore);
        if(!radio.activate())openFm();
        queueRefresh();
    }
    private void cancelTune(){pending=null;main.removeCallbacks(timeout);}
    void selectBand(){String[] b=radio.bandNames();dialog().setTitle(R.string.main_band).setItems(b,(q,i)->radio.band(b[i])).show();}
    void seekFm(boolean forward){
        needsRestore=false;main.removeCallbacks(restore);cancelTune();
        MediaController active=media();
        if(radio.step(forward))pauseOtherMedia(active);
    }
    void sweepFm(){
        if(restricted())return;
        needsRestore=false;main.removeCallbacks(restore);cancelTune();
        MediaController active=media();
        if(radio.startSweep())pauseOtherMedia(active);
    }
    private void pauseOtherMedia(MediaController active){
        if(Sessions.playing(active) && active.getPlaybackState()!=null
                && (active.getPlaybackState().getActions() & PlaybackState.ACTION_PAUSE)!=0)
            active.getTransportControls().pause();
    }
    void toggleFavorite(Station s){
        if(restricted())return;
        int i=favs.index(s);if(i<0)saveStation(s);else deleteStation(i);
    }
    void saveStation(Station s){favs.add(s);if(s.matches(radio.current()))art.remember(s,art.metadata(radio.metadata()));ui.updateMedia();}
    void moveStation(int i,int offset){if(!restricted()){favs.move(i,i+offset);ui.updateMedia();}}
    void deleteStation(int i){if(!restricted()){art.forget(favs.list.get(i));favs.remove(i);ui.updateMedia();}}
    void nudge(int delta){
        Station current=radio.current();if(current==null||current.kilohertz==0)return;
        int k=current.kilohertz+delta;
        if(Station.isFm(k) && radio.supports(PlaybackState.ACTION_PLAY_FROM_URI))tune(Station.manual("",k));
    }
    void stationCountry(String country) {
        names.selectCountry(this, country);
        shortcuts.edit().putString("stationCountry", names.country()).apply();
        queueRefresh();
    }

    void chooseStation(StationDirectory.Entry entry){
        if(restricted())return;
        List<Station> available=new ArrayList<>(radio.stations());
        if(radio.current()!=null)available.add(radio.current());
        available.addAll(favs.list);
        List<Station> matches=new ArrayList<>();
        for(Station candidate:available){
            if(names.identify(candidate)!=entry)continue;
            boolean duplicate=false;
            for(Station found:matches)if(candidate.matches(found)){duplicate=true;break;}
            if(!duplicate)matches.add(candidate);
        }
        if(matches.isEmpty()){manual(true,entry.name);return;}
        if(matches.size()==1){tune(matches.get(0));return;}
        String[] options=new String[matches.size()];
        for(int i=0;i<options.length;i++)options[i]=matches.get(i).bandLabel();
        dialog().setTitle(entry.name).setItems(options,(q,i)->{if(!restricted())tune(matches.get(i));})
            .setNegativeButton(R.string.cancel,null).show();
    }
    void manual(boolean save){manual(save,null);}
    private void manual(boolean save,String stationName){
        if(restricted())return;
        AlertDialog.Builder builder=dialog();Context ctx=builder.getContext();LinearLayout form=new LinearLayout(ctx);form.setOrientation(1);
        form.setPadding(dp(24),dp(8),dp(24),0);EditText freq=new EditText(ctx);freq.setSingleLine();freq.setHint(R.string.frequency_hint);
        freq.setKeyListener(DigitsKeyListener.getInstance("0123456789.,"));
        freq.setRawInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);form.addView(freq);
        EditText name=new EditText(ctx);name.setSingleLine();name.setHint(R.string.station_name);if(save && stationName==null)form.addView(name);
        if(stationName!=null)builder.setMessage(R.string.main_missing_frequency);
        AlertDialog box=builder.setTitle(stationName!=null?stationName:getString(save?R.string.main_save_frequency:R.string.main_tune_frequency)).setView(form)
                .setPositiveButton(save?R.string.save:R.string.main_tune,null).setNegativeButton(R.string.cancel,null).show();
        box.getButton(-1).setOnClickListener(v->{
            if(restricted()){box.dismiss();return;}
            int k=parseFrequency(freq.getText().toString());if(!Station.isFm(k)){freq.setError(getString(R.string.invalid_frequency));return;}
            String text=stationName!=null?stationName:name.getText().toString().trim();Station s=Station.manual(text.isEmpty()?Station.manual("",k).bandLabel():text,k);
            box.dismiss();if(save)saveStation(s);else tune(s);
        });
    }
    void openFm(){openShortcut(Shortcut.RADIO);}
    void openDsp(){
        if(binding(Shortcut.SOUND)==null){
            Intent panel=new Intent(android.media.audiofx.AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL);
            panel.putExtra(android.media.audiofx.AudioEffect.EXTRA_PACKAGE_NAME,getPackageName());
            if(tryStart(panel))return;
        }
        openShortcut(Shortcut.SOUND);
    }
    void homeSettings(){showHomeSettings();} void bindings(){openSettings();}
    void setting(String action){if(!tryStart(new Intent(action)))message(getString(R.string.main_no_setting));}
    void launch(ComponentName c){if(!tryStart(Intent.makeMainActivity(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)))message(getString(R.string.main_no_app));}
    void message(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    void sessionSettings(){setting("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");}
    void bluetoothAccess(){if(Build.VERSION.SDK_INT>=31 && checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=PackageManager.PERMISSION_GRANTED)
        requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},51);else setting(Settings.ACTION_BLUETOOTH_SETTINGS);}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);statusChanged();}
    private Shortcut projectionKind(){
        if(!vehicle.projectionKnown||vehicle.state==0||vehicle.provider==null)return null;
        ComponentName cp=binding(Shortcut.CARPLAY),aa=binding(Shortcut.ANDROID_AUTO);
        boolean apple=cp!=null && cp.getPackageName().equals(vehicle.provider);
        boolean android=aa!=null && aa.getPackageName().equals(vehicle.provider);
        return apple==android?null:apple?Shortcut.CARPLAY:Shortcut.ANDROID_AUTO;
    }
    boolean projectionFailed(){return projectionError;}
    String projectionLabel(){Shortcut kind=projectionKind();return getString(kind==null?R.string.main_connection:kind.label);}
    void openProjection(){
        Shortcut kind=projectionKind();
        if(kind!=null){openShortcut(kind);return;}
        ComponentName cp=binding(Shortcut.CARPLAY),aa=binding(Shortcut.ANDROID_AUTO);
        if(cp!=null && cp.equals(aa)){launch(cp);return;}
        String preference=shortcuts.getString("preferred","Preguntar");
        if(!preference.equals("Preguntar")){openShortcut(preference.equals("CarPlay")?Shortcut.CARPLAY:Shortcut.ANDROID_AUTO);return;}
        if(restricted()){if(cp!=null && aa==null)launch(cp);else if(aa!=null && cp==null)launch(aa);else message(getString(R.string.main_park_to_connect));return;}
        ui.showPage("Conexión");
    }
    String projectionBinding(boolean apple){
        ComponentName app=binding(apple?Shortcut.CARPLAY:Shortcut.ANDROID_AUTO);
        if(app==null)return null;
        try{
            return getPackageManager().getActivityInfo(app,0).loadLabel(getPackageManager()).toString();
        }catch(PackageManager.NameNotFoundException missing){
            return packageLabel(app.getPackageName());
        }
    }
    void launchProjection(boolean apple){openShortcut(apple?Shortcut.CARPLAY:Shortcut.ANDROID_AUTO);}
    String projectionState(){
        if(projectionError)return getString(R.string.main_receiver_error);
        if(!vehicle.projectionKnown)return null;
        switch(vehicle.state){
            case 0:return getString(R.string.main_offline);
            case 1:return getString(R.string.main_available);
            case 2:case 3:return getString(R.string.main_connected);
            case 4:return getString(R.string.main_connecting);
            case 5:return getString(R.string.main_disconnecting);
            default:return null;
        }
    }
    void projectionDiagnostics(){
        String state=projectionState();
        if(state==null)state=getString(R.string.main_no_projection_status);
        dialog().setTitle(R.string.main_projection).setMessage(getString(R.string.main_projection_detail,state,boundLabel(Shortcut.CARPLAY),boundLabel(Shortcut.ANDROID_AUTO)))
                .setPositiveButton(R.string.main_open_connection,(q,i)->openProjection()).setNegativeButton(R.string.close,null).show();
    }
    private String boundLabel(Shortcut s){
        if(s==Shortcut.CARPLAY || s==Shortcut.ANDROID_AUTO){
            String label=projectionBinding(s==Shortcut.CARPLAY);
            return label==null?getString(R.string.main_unlinked):label;
        }
        ComponentName c=binding(s);
        return c==null?getString(R.string.main_unlinked):packageLabel(c.getPackageName());
    }
    private String boundComponent(Shortcut shortcut){
        ComponentName app = binding(shortcut);
        return app == null ? getString(R.string.main_unlinked) : app.flattenToShortString();
    }
    void diagnostics(){
        String title=getString(R.string.app_name);
        try{
            String version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
            if(version!=null)title=getString(R.string.diag_title,title,version);
        }catch(PackageManager.NameNotFoundException ignored){}
        String device=getString(R.string.diag_device,Build.MANUFACTURER,Build.MODEL,Build.VERSION.RELEASE,
                Build.VERSION.SDK_INT,Build.DISPLAY,Build.BOARD,Build.HARDWARE);
        String tuner=getString(R.string.diag_radio,boundComponent(Shortcut.RADIO),radio.providerDescription(),
                getString(radio.connected()?R.string.diag_session_connected:R.string.diag_session_disconnected));
        int restrictions=vehicle.restrictionKnown?(restricted()?R.string.diag_active:R.string.diag_inactive):R.string.diag_no_signal;
        String services=getString(R.string.diag_services,boundComponent(Shortcut.CARPLAY),boundComponent(Shortcut.SOUND),
                getString(sessions.hasAccess()?R.string.diag_authorized:R.string.diag_no_access),
                getString(vehicle.projectionKnown?R.string.diag_state_available:R.string.diag_no_state),getString(restrictions));
        dialog().setTitle(title).setMessage(device+"\n\n"+tuner+"\n"+services).setPositiveButton(R.string.close,null).show();
    }
    void reset(){dialog().setTitle(R.string.main_reset_title).setMessage(R.string.main_reset_details)
        .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.main_reset,(q,i)->{for(Station s:favs.list)art.forget(s);shortcuts.edit().clear().commit();AppLanguage.reset(this);}).show();}
    private void refreshBinding(Shortcut s){
        if(s==Shortcut.RADIO){cancelTune();ComponentName c=binding(s);sessions.exclude(c==null?null:c.getPackageName());radio.connect(c);}
        projectionError=false;ui.drawPage(false);
    }
    private ComponentName binding(Shortcut shortcut) {
        String saved = shortcuts.getString(shortcut.key, null);
        return saved == null ? null : ComponentName.unflattenFromString(saved);
    }

    private static int parseFrequency(String input) {
        try {
            return new BigDecimal(input.trim().replace(',', '.')).movePointRight(3).intValueExact();
        } catch (NumberFormatException | ArithmeticException invalid) {
            return 0;
        }
    }

    private static String normalized(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).replace('.', ',');
    }

    private void openShortcut(Shortcut shortcut) {
        ComponentName component = binding(shortcut);
        if (component == null) {
            if(restricted()){message(getString(R.string.main_park_to_link));return;}
            chooseApp(shortcut);
            return;
        }
        Intent launch = Intent.makeMainActivity(component);
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        boolean projection=shortcut==Shortcut.CARPLAY || shortcut==Shortcut.ANDROID_AUTO;
        if (!tryStart(launch)) {
            if(projection){projectionError=true;ui.projectionChanged();}
            toast(R.string.error_opening);
            if(restricted())return;
            chooseApp(shortcut);
        }else if(projection && projectionError){
            projectionError=false;ui.projectionChanged();
        }
    }

    private void openSettings() {
        List<ResolveInfo> otherHomes = availableActivities(entryIntent(Intent.CATEGORY_HOME));
        ArrayList<CharSequence> items = new ArrayList<>();
        Shortcut[] all = Shortcut.values();
        for (Shortcut shortcut : all) {
            items.add(getText(shortcut.label));
        }
        items.add(getText(R.string.change_home));
        if (!otherHomes.isEmpty()) {
            items.add(getText(R.string.open_other_home));
        }
        dialog()
                .setTitle(R.string.settings)
                .setItems(items.toArray(new CharSequence[0]), (dialog, index) -> {
                    if (index < all.length) {
                        chooseApp(all[index]);
                    } else if (index == all.length) {
                        showHomeSettings();
                    } else {
                        chooseOtherHome(otherHomes);
                    }
                })
                .setNegativeButton(R.string.close, null)
                .show();
    }

    private void showHomeSettings() {
        if (!tryStart(new Intent(Settings.ACTION_HOME_SETTINGS))) {
            tryStart(new Intent(Settings.ACTION_SETTINGS));
            toast(R.string.home_settings_unavailable);
        }
    }

    private void chooseOtherHome(List<ResolveInfo> apps) {
        String[] labels = new String[apps.size()];
        for (int index = 0; index < apps.size(); index++) {
            labels[index] = activityLabel(apps.get(index));
        }
        dialog()
                .setTitle(R.string.open_other_home)
                .setItems(labels, (dialog, index) -> {
                    Intent intent = entryIntent(Intent.CATEGORY_HOME);
                    intent.setComponent(componentOf(apps.get(index)));
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                    if (!tryStart(intent)) {
                        toast(R.string.home_unavailable);
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void chooseApp(Shortcut shortcut) {
        List<ResolveInfo> apps = availableActivities(entryIntent(Intent.CATEGORY_LAUNCHER));
        String title = getString(R.string.choose_app_for, getText(shortcut.label));
        AlertDialog.Builder dialog = dialog()
                .setTitle(title)
                .setNegativeButton(R.string.cancel, null);
        if (binding(shortcut) != null) {
            dialog.setNeutralButton(R.string.remove_shortcut, (ignored, index) -> {
                shortcuts.edit().remove(shortcut.key).apply();
                refreshBinding(shortcut);
            });
        }
        if (apps.isEmpty()) {
            dialog.setMessage(R.string.no_apps).show();
            return;
        }

        Collator collator = Collator.getInstance();
        Collections.sort(apps, (left, right) -> {
            int relevance = Boolean.compare(suggested(right, shortcut), suggested(left, shortcut));
            return relevance == 0 ? collator.compare(activityLabel(left), activityLabel(right)) : relevance;
        });
        ArrayAdapter<ResolveInfo> adapter = new ArrayAdapter<ResolveInfo>(
                dialog.getContext(), android.R.layout.simple_list_item_2, android.R.id.text1, apps) {
            @Override
            public View getView(int index, View recycled, ViewGroup parent) {
                View row = super.getView(index, recycled, parent);
                ResolveInfo activity = getItem(index);
                TextView name = row.findViewById(android.R.id.text1);
                TextView identifier = row.findViewById(android.R.id.text2);
                name.setText(activityLabel(activity));
                identifier.setText(componentOf(activity).flattenToShortString());
                identifier.setMaxLines(1);
                identifier.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                return row;
            }
        };
        dialog.setAdapter(adapter, (ignored, index) -> {
            String chosen = componentOf(apps.get(index)).flattenToString();
            shortcuts.edit().putString(shortcut.key, chosen).apply();
            refreshBinding(shortcut);
        }).show();
    }

    private List<ResolveInfo> availableActivities(Intent entry) {
        List<ResolveInfo> apps = new ArrayList<>();
        for (ResolveInfo candidate : getPackageManager().queryIntentActivities(entry, 0)) {
            ActivityInfo info = candidate.activityInfo;
            if (info != null && !getPackageName().equals(info.packageName)
                    && info.exported
                    && (info.permission == null
                    || checkSelfPermission(info.permission) == PackageManager.PERMISSION_GRANTED)) {
                apps.add(candidate);
            }
        }
        return apps;
    }

    private boolean suggested(ResolveInfo activity, Shortcut shortcut) {
        String searchable = Normalizer.normalize(activityLabel(activity) + " "
                + componentOf(activity).flattenToString(), Normalizer.Form.NFD);
        searchable = searchable.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        for (String keyword : shortcut.keywords) {
            if (searchable.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private String activityLabel(ResolveInfo activity) {
        return activity.loadLabel(getPackageManager()).toString();
    }

    private static ComponentName componentOf(ResolveInfo activity) {
        return new ComponentName(activity.activityInfo.packageName, activity.activityInfo.name);
    }

    private static Intent entryIntent(String category) {
        return new Intent(Intent.ACTION_MAIN).addCategory(category);
    }

    private boolean tryStart(Intent intent) {
        try {
            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException denied) {
            return false;
        }
    }

    private void toast(int text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
