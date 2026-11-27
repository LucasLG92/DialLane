package es.sintonia.inicio;

import android.content.*;
import android.content.res.ColorStateList;
import android.database.ContentObserver;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

/** The player and preset list remain mounted when new RDS data arrives. */
final class HomePanel extends LinearLayout {
    private final MainActivity host;
    private final Design d;
    private Cockpit.Now now;
    private TextView source, frequency, title, song, artist, elapsed, duration;
    private LinearLayout timing, details, transport;
    private ImageView artwork;
    private ProgressBar progress;
    private SeekBar volume;
    private boolean tracking, compact;
    private int panelW, panelH, playerW, artworkSide, keyHeight;
    private ListView memories;
    private BaseAdapter presets;
    private FrameLayout prevKey, centerKey, nextKey;
    private int centerIcon;
    private final Runnable layoutWork=this::layoutParts;
    private boolean observingVolume;
    private final Runnable volumeChange = this::syncVolume;
    private void queueVolumeChange() {
        if (!observingVolume) return;
        removeCallbacks(volumeChange);
        post(volumeChange);
    }
    private final ContentObserver volumeSettings = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override public void onChange(boolean selfChange) { queueVolumeChange(); }
        @Override public void onChange(boolean selfChange, android.net.Uri uri) {
            String key = uri == null ? null : uri.getLastPathSegment();
            if (key == null || "system".equals(key) || key.startsWith("volume")) queueVolumeChange();
        }
    };
    private final BroadcastReceiver volumeReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { queueVolumeChange(); }
    };
    private void watchVolume() {
        if (observingVolume || !host.visible || !isAttachedToWindow()) return;
        // Some head units publish the AOSP volume notification before persisting the setting.
        IntentFilter changes = new IntentFilter("android.media.VOLUME_CHANGED_ACTION");
        changes.addAction("android.media.STREAM_DEVICES_CHANGED_ACTION");
        if (Build.VERSION.SDK_INT >= 33) host.registerReceiver(volumeReceiver, changes, Context.RECEIVER_NOT_EXPORTED);
        else host.registerReceiver(volumeReceiver, changes);
        host.getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, volumeSettings);
        observingVolume = true;
        syncVolume();
    }
    private final Runnable tick = new Runnable() {
        public void run() {
            if (!isAttachedToWindow() || !host.visible || now == null || timing.getVisibility() != VISIBLE) return;
            long position = now.position;
            if (now.playing && now.updated > 0) position += (long)((SystemClock.elapsedRealtime()-now.updated)*now.speed);
            position = Math.max(0, Math.min(position,now.duration));
            elapsed.setText(Cockpit.time(position));
            progress.setProgress((int)(1000d*position/now.duration));
            if (now.playing && now.speed != 0) postDelayed(this,1000);
        }
    };

    HomePanel(MainActivity host,Design design){super(host);this.host=host;d=design;}
    void suspend(){
        removeCallbacks(tick);
        removeCallbacks(volumeChange);
        if (!observingVolume) return;
        observingVolume = false;
        host.unregisterReceiver(volumeReceiver);
        host.getContentResolver().unregisterContentObserver(volumeSettings);
    }
    void update(Cockpit.Now snapshot){
        now=snapshot;
        if(artwork!=null)bind();
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        if(w>0 && h>0){removeCallbacks(layoutWork);post(layoutWork);}
    }
    @Override protected void onDetachedFromWindow(){
        suspend();removeCallbacks(layoutWork);tracking=false;super.onDetachedFromWindow();
    }
    private int unit(int pixels){return Math.round(pixels/getResources().getDisplayMetrics().density);}
    private int clamp(int x,int low,int high){return Math.max(low,Math.min(high,x));}
    private LinearLayout.LayoutParams box(int w,int h){return new LinearLayout.LayoutParams(d.dp(w),d.dp(h));}
    private void layoutParts(){
        panelW=unit(getWidth());panelH=unit(getHeight());
        if(panelW<=0||panelH<=0 || !isAttachedToWindow())return;
        removeCallbacks(tick);removeAllViews();tracking=false;
        boolean stacked=panelW<475 && panelH>panelW;
        compact=panelW<625 || panelH<385;
        int bankW=clamp(Math.round(panelW*.386f),compact?165:212,435);
        playerW=stacked?panelW:panelW-bankW-1;
        int playerH=stacked?Math.round(panelH*.58f):panelH;
        setOrientation(stacked?VERTICAL:HORIZONTAL);
        LinearLayout player=d.box(true);
        addView(player,stacked?new LayoutParams(-1,d.dp(playerH)):new LayoutParams(0,-1,1));
        int gutter=clamp(Math.round(playerW*.05f),8,28);
        player.setPadding(d.dp(gutter),0,d.dp(gutter),0);
        artworkSide=clamp(Math.min(Math.round(playerW*.375f),Math.round(playerH*.375f)),55,265);
        LinearLayout middle=d.box(false);middle.setGravity(Gravity.CENTER_VERTICAL);middle.setPadding(0,d.dp(clamp(playerH/22,4,27)),0,0);
        player.addView(middle,new LayoutParams(-1,0,1));
        artwork=new ImageView(host);artwork.setBackground(d.shape(d.raised,0,14));artwork.setClipToOutline(true);
        artwork.setScaleType(ImageView.ScaleType.FIT_CENTER);
        middle.addView(artwork,box(artworkSide,artworkSide));
        details=d.box(true);details.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams dp=new LayoutParams(0,-2,1);dp.leftMargin=d.dp(clamp(playerW/29,8,24));middle.addView(details,dp);
        LinearLayout meta=d.box(false);meta.setGravity(Gravity.CENTER_VERTICAL);details.addView(meta,new LayoutParams(-1,-2));
        source=d.text("",compact?12:17,d.onAccent(),true);source.setGravity(Gravity.CENTER);
        d.pad(source,compact?5:10,compact?3:4);meta.addView(source,new LayoutParams(-2,-2));
        frequency=d.text("",compact?12:18,d.primary,false);
        LayoutParams fp=new LayoutParams(0,-2,1);fp.leftMargin=d.dp(compact?5:12);meta.addView(frequency,fp);
        title=d.heading("",32);details.addView(title,d.row(compact?8:15));
        song=d.text("",compact?18:clamp(playerW/19,20,33),d.primary,true);
        details.addView(song,d.row(compact?5:7));
        artist=d.text("",compact?15:clamp(playerW/22,17,29),d.secondary,false);
        details.addView(artist,d.row(4));
        timing=d.box(false);timing.setGravity(Gravity.CENTER_VERTICAL);details.addView(timing,d.row(7));
        elapsed=d.text("",12,d.secondary,false);duration=d.text("",12,d.secondary,false);
        progress=new ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(1000);
        timing.addView(elapsed);LayoutParams pp=new LayoutParams(0,d.dp(5),1);pp.setMargins(d.dp(5),0,d.dp(5),0);
        timing.addView(progress,pp);timing.addView(duration);
        transport=d.box(false);transport.setGravity(Gravity.CENTER);
        keyHeight=clamp(Math.round(playerH*.20f),60,116);
        player.addView(transport,new LayoutParams(-1,d.dp(keyHeight)));
        LinearLayout volumeRow=d.box(false);volumeRow.setGravity(Gravity.CENTER_VERTICAL);
        int sidePad=clamp(playerW/18,8,32);
        volumeRow.setPadding(d.dp(sidePad),0,d.dp(sidePad),0);
        player.addView(volumeRow,new LayoutParams(-1,d.dp(clamp(Math.round(playerH*.17f),48,104))));
        FrameLayout speaker=new FrameLayout(host);
        speaker.addView(d.icon(R.drawable.ic_volume,d.primary),new FrameLayout.LayoutParams(d.dp(compact?24:35),d.dp(compact?24:35),Gravity.CENTER));
        d.touch(speaker,Color.TRANSPARENT,0,8,host::volume);speaker.setContentDescription(host.getString(R.string.ui_volume));
        volumeRow.addView(speaker,box(48,48));
        volume=new SeekBar(host);volume.setContentDescription(host.getString(R.string.ui_media_volume));volume.setSplitTrack(false);
        volumeRow.addView(volume,new LayoutParams(0,d.dp(48),1));
        GradientDrawable track=d.shape(d.border,0,6),fill=d.shape(d.accent,0,6);
        ClipDrawable clip=new ClipDrawable(fill,Gravity.LEFT,ClipDrawable.HORIZONTAL);
        LayerDrawable layers=new LayerDrawable(new Drawable[]{track,clip});
        layers.setId(0,android.R.id.background);layers.setId(1,android.R.id.progress);
        for(int i=0;i<2;i++){layers.setLayerHeight(i,d.dp(compact?6:9));layers.setLayerGravity(i,Gravity.FILL_HORIZONTAL|Gravity.CENTER_VERTICAL);}
        volume.setProgressDrawable(layers);
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar bar){tracking=true;}
            public void onStopTrackingTouch(SeekBar bar){tracking=false;syncVolume();}
            public void onProgressChanged(SeekBar bar,int value,boolean fromUser){
                if(fromUser)host.setVolumeLevel(host.volumeMin()+value);
            }
        });
        addView(d.line(d.border),stacked?new LayoutParams(-1,d.dp(1)):new LayoutParams(d.dp(1),-1));
        LinearLayout bank=d.box(true);
        int inset=clamp(bankW/28,7,14);bank.setPadding(d.dp(inset),d.dp(stacked?5:clamp(panelH/16,10,35)),d.dp(inset),0);
        addView(bank,stacked?new LayoutParams(-1,0,1):new LayoutParams(d.dp(bankW),-1));
        TextView caption=d.heading(host.getString(R.string.ui_presets),compact?17:clamp(bankW/12,21,30));
        caption.setGravity(Gravity.CENTER_VERTICAL);d.pad(caption,compact?5:9,0);
        int headingH=stacked?36:clamp(Math.round(panelH*.117f),44,72);
        bank.addView(caption,new LayoutParams(-1,d.dp(headingH)));
        memories=new ListView(host);memories.setDivider(null);memories.setVerticalScrollBarEnabled(false);
        TextView empty=d.text(host.getString(R.string.ui_save_presets),16,d.secondary,false);
        empty.setSingleLine(false);d.pad(empty,10,14);bank.addView(empty,d.row(2));memories.setEmptyView(empty);
        bank.addView(memories,new LayoutParams(-1,0,1));
        int rowHeight=stacked?56:clamp(Math.round(panelH*.184f),54,120);
        presets=new BaseAdapter(){
            public int getCount(){return host.favs.list.size();}
            public Station getItem(int i){return host.favs.list.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                Preset row=recycled==null?new Preset(rowHeight):(Preset)recycled;
                row.show(getItem(i));return row;
            }
        };
        memories.setAdapter(presets);memories.setOnItemClickListener((parent,v,i,id)->host.tune(host.favs.list.get(i)));
        centerIcon=0;prevKey=null;
        if (observingVolume) syncVolume();
        if(now!=null)bind();
    }
    private final class Preset extends LinearLayout {
        final View marker;
        final ImageView logo;
        final TextView name,band;
        Preset(int rowHeight){
            super(host);setOrientation(VERTICAL);setLayoutParams(new android.widget.AbsListView.LayoutParams(-1,d.dp(rowHeight)));
            LinearLayout line=d.box(false);line.setGravity(Gravity.CENTER_VERTICAL);addView(line,new LayoutParams(-1,0,1));
            marker=new View(host);line.addView(marker,new LayoutParams(d.dp(compact?4:6),-1));
            logo=new ImageView(host);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            logo.setBackground(d.shape(d.raised,0,9));logo.setClipToOutline(true);
            int size=clamp(Math.round(rowHeight*.64f),32,76);LayoutParams pic=box(size,size);pic.leftMargin=d.dp(compact?7:11);line.addView(logo,pic);
            LinearLayout text=d.box(true);name=d.heading("",compact?16:clamp(panelW/36,19,27));
            band=d.text("",compact?13:clamp(panelW/46,16,23),d.secondary,false);
            text.addView(name);text.addView(band,d.row(3));
            LayoutParams lp=new LayoutParams(0,-2,1);lp.setMargins(d.dp(compact?7:11),0,d.dp(4),0);line.addView(text,lp);
            addView(d.line(d.border),new LayoutParams(-1,d.dp(1)));
        }
        void show(Station st){
            boolean active=now!=null && st.matches(now.station);
            setBackgroundColor(active?Design.mix(d.background,d.primary,d.light?.105f:.09f):d.background);
            marker.setBackgroundColor(active?d.accent:Color.TRANSPARENT);setSelected(active);
            String display=host.names.display(st);name.setText(display);band.setText(st.bandLabel());
            Bitmap b=host.stationLogo(st);if(b==null)logo.setImageResource(R.drawable.radio_art);else logo.setImageBitmap(b);
            setContentDescription(display+", "+st.bandLabel());
        }
    }
    private void bind(){
        source.setText(now.source);
        if(now.playing && host.prefs().getBoolean("indicator",true)){
            android.graphics.drawable.GradientDrawable dot=d.shape(d.onAccent(),0,5);
            dot.setBounds(0,0,d.dp(5),d.dp(5));
            source.setCompoundDrawablePadding(d.dp(5));source.setCompoundDrawables(dot,null,null,null);
            source.setContentDescription(host.getString(R.string.ui_playing,now.source));
        }else{source.setCompoundDrawables(null,null,null,null);source.setContentDescription(null);}
        source.setMaxWidth(d.dp(Math.max(60,Math.min(playerW/3,now.frequency.isEmpty()?170:112))));
        source.setBackground(d.shape(d.accent,0,30));source.setTextColor(d.onAccent());
        frequency.setText(now.frequency);frequency.setVisibility(now.frequency.isEmpty()?GONE:VISIBLE);
        title.setText(now.title);
        int available=playerW-artworkSide-2*clamp(Math.round(playerW*.05f),8,28)-clamp(playerW/29,8,24);
        float font=clamp(Math.round(playerW*.152f),28,100);
        android.text.TextPaint measure=new android.text.TextPaint(title.getPaint());
        measure.setTextSize(d.dp(font)*d.textScale);
        float ratio=d.dp(available)/Math.max(1f,measure.measureText(now.title));
        title.setTextSize(Math.max(compact?21:28,font*Math.min(1,ratio))*d.textScale);
        title.setSingleLine(false);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
        song.setText(now.song);song.setVisibility(now.song.isEmpty()?GONE:VISIBLE);
        if(now.station==null && now.fm){song.setSingleLine(false);song.setMaxLines(3);}else song.setSingleLine(true);
        String sub=now.artist+(now.artist.isEmpty()||now.album.isEmpty()?"":"  ·  ")+now.album;
        artist.setText(sub);artist.setVisibility(sub.isEmpty()?GONE:VISIBLE);
        artwork.setImageTintList(null);artwork.setPadding(0,0,0,0);
        if(now.cover!=null)artwork.setImageBitmap(now.cover);
        else if(now.fm)artwork.setImageResource(R.drawable.radio_art);
        else{artwork.setImageResource(R.drawable.ic_music);artwork.setImageTintList(ColorStateList.valueOf(d.accent));d.pad(artwork,16,16);}
        timing.setVisibility(!now.fm && now.duration>0 && now.position>=0?VISIBLE:GONE);
        duration.setText(Cockpit.time(now.duration));progress.setProgressTintList(ColorStateList.valueOf(d.accent));
        bindKeys();
        volume.setProgressTintList(ColorStateList.valueOf(d.accent));
        if(!Integer.valueOf(d.accent).equals(volume.getTag())){
            GradientDrawable thumb=d.shape(d.light?Color.WHITE:d.primary,d.accent,20);
            int diameter=d.dp(compact?20:26);thumb.setSize(diameter,diameter);thumb.setStroke(d.dp(2.5f),d.accent);
            volume.setThumbTintList(null);volume.setThumb(thumb);volume.setTag(d.accent);
        }
        volume.setProgressBackgroundTintList(ColorStateList.valueOf(d.border));
        presets.notifyDataSetChanged();
        watchVolume();
        removeCallbacks(tick);
        if (timing.getVisibility()==VISIBLE) tick.run();
    }
    private void syncVolume(){
        if(tracking || volume==null)return;
        int min=host.volumeMin(), max=host.volumeMax();
        volume.setEnabled(host.adjustableVolume(min,max));
        volume.setMax(Math.max(0,max-min));volume.setProgress(Math.max(0,host.volumeLevel()-min));
    }
    private void bindKeys(){
        int icon=now.fm?(now.playing?R.drawable.ic_mute:R.drawable.ic_volume):(now.playing?R.drawable.icon_pause:R.drawable.icon_play);
        String toggle=now.fm?(now.playing?host.getString(R.string.ui_mute_fm):host.getString(R.string.ui_unmute_fm)):(now.playing?host.getString(R.string.ui_pause_media):host.getString(R.string.ui_play_media));
        if(prevKey!=null && centerIcon==icon && prevKey.isEnabled()==now.previous && centerKey.isEnabled()==now.toggle
                && nextKey.isEnabled()==now.next && centerKey.getTag().equals(d.accent) && toggle.contentEquals(centerKey.getContentDescription()))return;
        transport.removeAllViews();centerIcon=icon;
        prevKey=key(R.drawable.icon_previous,now.fm?host.getString(R.string.previous_station):host.getString(R.string.ui_previous_track),now.previous,false,()->host.step(false));
        centerKey=key(icon,toggle,now.toggle,true,host::toggle);centerKey.setTag(d.accent);
        nextKey=key(R.drawable.icon_next,now.fm?host.getString(R.string.next_station):host.getString(R.string.ui_next_track),now.next,false,()->host.step(true));
    }
    private FrameLayout key(int icon,String label,boolean enabled,boolean central,Runnable action){
        int slot=clamp(Math.round(playerW*(central?.32f:.22f)),48,central?188:150);
        int height=Math.min(slot,central?keyHeight:Math.round(keyHeight*.85f));
        int width=central?Math.min(slot,Math.round(height*1.55f)):height;
        FrameLayout key=d.transportControl(icon,label,enabled,central,width,height,action);
        LayoutParams lp=box(slot,keyHeight);
        if(transport.getChildCount()>0)lp.leftMargin=d.dp(compact?5:8);
        transport.addView(key,lp);
        return key;
    }
}
