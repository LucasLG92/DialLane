package es.sintonia.inicio;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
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
    private View frequencyDivider;
    private ProgressBar progress;
    private boolean compact;
    private int panelW, panelH, playerW, artworkSide, detailWidth, keyHeight;
    private ListView memories;
    private BaseAdapter presets;
    private FrameLayout prevKey, centerKey, nextKey;
    private int centerIcon;
    private final Runnable layoutWork=this::layoutParts;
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
    void suspend(){removeCallbacks(tick);}
    void update(Cockpit.Now snapshot){
        now=snapshot;
        if(artwork!=null)bind();
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        if(w>0 && h>0){removeCallbacks(layoutWork);post(layoutWork);}
    }
    @Override protected void onDetachedFromWindow(){
        suspend();removeCallbacks(layoutWork);super.onDetachedFromWindow();
    }
    private int unit(int pixels){return Math.round(pixels/getResources().getDisplayMetrics().density);}
    private int clamp(int x,int low,int high){return Math.max(low,Math.min(high,x));}
    private LinearLayout.LayoutParams box(int w,int h){return new LinearLayout.LayoutParams(d.dp(w),d.dp(h));}
    private void layoutParts(){
        panelW=unit(getWidth());panelH=unit(getHeight());
        if(panelW<=0||panelH<=0 || !isAttachedToWindow())return;
        removeCallbacks(tick);removeAllViews();
        boolean stacked=panelW<475 && panelH>panelW;
        compact=panelW<625 || panelH<385;
        int outer=clamp(panelW/85,4,14), gap=clamp(panelW/68,5,17);
        int top=clamp(panelH/25,5,26), bottom=clamp(panelH/32,4,22);
        setPadding(d.dp(outer),d.dp(top),d.dp(outer),d.dp(bottom));
        int innerW=panelW-2*outer, innerH=panelH-top-bottom;
        int bankW=stacked?innerW:Math.round((innerW-gap)*.405f);
        playerW=stacked?innerW:innerW-bankW-gap;
        int playerH=stacked?Math.round((innerH-gap)*.55f):innerH;
        setOrientation(stacked?VERTICAL:HORIZONTAL);
        LinearLayout player=d.box(true);
        int panelEdge=Design.mix(d.background,d.primary,d.light?.13f:.075f);
        player.setBackground(d.panel(d.surface,Design.mix(d.surface,d.background,.77f),panelEdge,23));
        player.setGravity(Gravity.CENTER_VERTICAL);
        addView(player,stacked?new LayoutParams(-1,d.dp(playerH)):new LayoutParams(0,-1,1));
        int gutter=clamp(Math.round(playerW*.05f),8,28);
        player.setPadding(d.dp(gutter),d.dp(6),d.dp(gutter),d.dp(6));
        artworkSide=clamp(Math.min(Math.round(playerW*.36f),Math.round(playerH*.40f)),48,265);
        LinearLayout middle=d.box(false);middle.setGravity(Gravity.CENTER_VERTICAL);
        player.addView(middle,new LayoutParams(-1,-2));
        artwork=new ImageView(host);artwork.setBackground(d.shape(d.raised,0,18));artwork.setClipToOutline(true);
        artwork.setScaleType(ImageView.ScaleType.FIT_CENTER);
        middle.addView(artwork,box(artworkSide,artworkSide));
        details=d.box(true);details.setGravity(Gravity.CENTER_VERTICAL);
        int textGap=clamp(playerW/28,8,24);
        detailWidth=playerW-2*gutter-artworkSide-textGap;
        LayoutParams dp=new LayoutParams(0,-2,1);dp.leftMargin=d.dp(textGap);middle.addView(details,dp);
        boolean wrapFrequency=detailWidth<153*d.textScale;
        LinearLayout meta=d.box(wrapFrequency);meta.setGravity(Gravity.CENTER_VERTICAL);details.addView(meta,new LayoutParams(-1,-2));
        source=d.text("",compact?12:17,d.onAccent(),true);source.setGravity(Gravity.CENTER);
        d.pad(source,compact?5:10,compact?3:4);meta.addView(source,new LayoutParams(-2,-2));
        frequency=d.text("",compact?12:18,d.primary,false);
        frequencyDivider=d.line(d.secondary);
        LayoutParams divider=box(1,compact?13:18);
        divider.leftMargin=divider.rightMargin=d.dp(compact?5:10);
        if (!wrapFrequency) meta.addView(frequencyDivider,divider);
        LayoutParams fp=wrapFrequency?new LayoutParams(-1,-2):new LayoutParams(0,-2,1);
        if(wrapFrequency)fp.topMargin=d.dp(4);
        meta.addView(frequency,fp);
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
        keyHeight=clamp(Math.round(playerH*.185f),48,110);
        LayoutParams keys=new LayoutParams(-1,d.dp(keyHeight));keys.topMargin=d.dp(clamp(playerH/11,8,48));
        player.addView(transport,keys);
        LinearLayout bank=d.box(true);
        bank.setBackground(d.panel(Design.mix(d.background,d.surface,.55f),Design.mix(d.background,d.surface,.2f),panelEdge,20));
        int inset=clamp(bankW/27,6,14), rowGap=clamp(innerH/54,5,12);
        d.pad(bank,inset,inset);
        LayoutParams bankParams=stacked?new LayoutParams(-1,0,1):new LayoutParams(d.dp(bankW),-1);
        if(stacked)bankParams.topMargin=d.dp(gap);else bankParams.leftMargin=d.dp(gap);
        addView(bank,bankParams);
        memories=new ListView(host);
        memories.setContentDescription(host.getString(R.string.ui_presets));
        memories.setDivider(new ColorDrawable(Color.TRANSPARENT));memories.setDividerHeight(d.dp(rowGap));
        memories.setVerticalScrollBarEnabled(false);memories.setDrawSelectorOnTop(true);
        TextView empty=d.text(host.getString(R.string.ui_save_presets),16,d.secondary,false);
        empty.setSingleLine(false);d.pad(empty,10,14);bank.addView(empty,d.row(2));memories.setEmptyView(empty);
        bank.addView(memories,new LayoutParams(-1,0,1));
        int rowHeight=stacked?64:clamp((innerH-2*inset-3*rowGap)/4,52,168);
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
        if(now!=null)bind();
    }
    private final class Preset extends LinearLayout {
        final View marker;
        final ImageView logo;
        final TextView name,band;
        private int lastFill;
        Preset(int rowHeight){
            super(host);setGravity(Gravity.CENTER_VERTICAL);setClipToOutline(true);setLayoutParams(new android.widget.AbsListView.LayoutParams(-1,d.dp(rowHeight)));
            marker=new View(host);addView(marker,new LayoutParams(d.dp(compact?4:6),-1));
            logo=new ImageView(host);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            logo.setBackground(d.shape(d.raised,0,9));logo.setClipToOutline(true);
            int size=clamp(Math.round(rowHeight*.65f),32,83);LayoutParams pic=box(size,size);pic.leftMargin=d.dp(compact?8:14);addView(logo,pic);
            LinearLayout text=d.box(true);name=d.heading("",compact?16:clamp(panelW/36,19,27));
            band=d.text("",compact?13:clamp(panelW/46,16,23),d.secondary,false);
            text.addView(name);text.addView(band,d.row(3));
            LayoutParams lp=new LayoutParams(0,-2,1);lp.setMargins(d.dp(compact?8:15),0,d.dp(5),0);addView(text,lp);
        }
        void show(Station st){
            boolean active=now!=null && st.matches(now.station);
            int fill=active?Design.mix(d.surface,d.accent,d.light?.15f:.16f):d.surface;
            if(lastFill!=fill){
                int edge=Design.mix(fill,d.primary,d.light?.14f:.09f);
                setBackground(d.panel(fill,Design.mix(fill,d.background,.20f),edge,14));
                lastFill=fill;
            }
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
        frequencyDivider.setVisibility(frequency.getVisibility());
        title.setText(now.title);
        float font=clamp(Math.round(playerW*.142f),28,93);
        android.text.TextPaint measure=new android.text.TextPaint(title.getPaint());
        measure.setTextSize(d.dp(font)*d.textScale);
        float ratio=d.dp(detailWidth)/Math.max(1f,measure.measureText(now.title));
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
        presets.notifyDataSetChanged();
        removeCallbacks(tick);
        if (timing.getVisibility()==VISIBLE) tick.run();
    }
    private void bindKeys(){
        int icon=now.playing?R.drawable.icon_pause:R.drawable.icon_play;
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
        int height=Math.min(slot,central?keyHeight:Math.round(keyHeight*.93f));
        int width=central?Math.min(slot,Math.round(height*1.65f)):height;
        FrameLayout key=d.transportControl(icon,label,enabled,central,width,height,action);
        LayoutParams lp=box(slot,keyHeight);
        if(transport.getChildCount()>0)lp.leftMargin=d.dp(compact?5:8);
        transport.addView(key,lp);
        return key;
    }
}
