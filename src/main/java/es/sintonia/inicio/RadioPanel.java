package es.sintonia.inicio;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.PlaybackState;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

/** Live FM list. Tuning a row and changing its local favourite are independent actions. */
final class RadioPanel extends LinearLayout {
    private final MainActivity host;
    private final Design d;
    private final LinearLayout hero, toolbar;
    private final ListView stations;
    private final EditText search;
    private final TextView notice;
    private final BaseAdapter adapter;
    private final ArrayList<Station> shown = new ArrayList<>();
    private Station current;
    private boolean favorites;
    private final boolean compact;

    RadioPanel(MainActivity host, Design design) {
        super(host);
        this.host=host;
        d=design;
        compact=host.ui.width()<760;
        setOrientation(VERTICAL);
        setFocusableInTouchMode(true);
        hero=d.box(true);
        addView(hero,new LayoutParams(-1,-2));
        HorizontalScrollView scroll=new HorizontalScrollView(host);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        toolbar=d.box(false);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(toolbar);
        addView(scroll,d.row(compact?4:10));

        search=new EditText(host);
        search.setSingleLine(true);
        search.setHint(host.getString(R.string.ui_filter_hint));
        search.setTextColor(d.primary);
        search.setHintTextColor(d.secondary);
        search.setTextSize(16*d.textScale);
        search.setBackground(d.shape(d.surface,d.border,8));
        d.pad(search,12,0);
        addView(search,new LayoutParams(-1,d.dp(44)));
        search.setVisibility(GONE);

        notice=d.text("",15,d.secondary,false);
        notice.setSingleLine(false);
        d.pad(notice,6,8);
        addView(notice,new LayoutParams(-1,-2));
        stations=new ListView(host);
        stations.setDivider(null);
        addView(stations,new LayoutParams(-1,0,1));
        adapter=new BaseAdapter() {
            public int getCount(){return shown.size();}
            public Station getItem(int i){return shown.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                StationRow row=recycled==null?new StationRow():(StationRow)recycled;
                row.bind(getItem(i));
                return row;
            }
        };
        stations.setAdapter(adapter);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void afterTextChanged(Editable text){}
            public void onTextChanged(CharSequence s,int start,int before,int count){updateRows();stations.setSelection(0);}
        });
        update();
    }

    void update(){
        current=host.radio.current();
        hero.removeAllViews();
        makeHeader();
        toolbar.removeAllViews();
        tab(host.getString(R.string.ui_available),false);
        tab(host.getString(R.string.favorites),true);
        toolbar.addView(new View(host),new LayoutParams(0,1,1));
        if(!host.restricted()){
            boolean refresh=host.radio.canReload() && (host.radio.offersPrograms() || host.radio.listFailed() || host.radio.loadingPrograms());
            String action=host.radio.searching()?host.getString(R.string.ui_stop):host.radio.canSweep()?host.getString(R.string.ui_scan):
                    refresh?host.getString(R.string.ui_refresh):host.getString(R.string.ui_factory);
            TextView scan=d.action(action,()->{
                if(host.restricted())return;
                if(host.radio.searching()){host.radio.cancelSearch();update();}
                else if(host.radio.canSweep()){select(false);host.sweepFm();}
                else if(refresh)host.radio.reloadPrograms();
                else host.openFm();
            });
            toolbar.addView(scan);
            tool(R.drawable.icon_search,host.getString(R.string.ui_filter_stations),()->{
                if(search.getVisibility()==VISIBLE){search.setText("");search.setVisibility(GONE);}
                else{search.setVisibility(VISIBLE);search.requestFocus();}
            });
            tool(R.drawable.icon_settings,host.getString(R.string.ui_fm_options),this::options);
        }
        updateRows();
    }

    private void makeHeader(){
        LinearLayout strip=d.box(false);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setBackground(d.shape(d.surface,d.border,10));
        d.pad(strip,compact?9:15,compact?6:10);
        hero.addView(strip);
        ImageView logo=new ImageView(host);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);logo.setBackground(d.shape(d.raised,0,8));logo.setClipToOutline(true);
        MediaMetadata m=host.radio.metadata();
        Bitmap bitmap=host.stationLogo(current);
        if(bitmap==null)bitmap=host.art.metadata(m);
        if(bitmap==null)logo.setImageResource(R.drawable.radio_art);else logo.setImageBitmap(bitmap);
        int size=d.dp(compact?49:66);
        strip.addView(logo,new LayoutParams(size,size));
        LinearLayout text=d.box(true);
        LayoutParams labels=new LayoutParams(0,-2,1);labels.leftMargin=d.dp(12);strip.addView(text,labels);
        String station=current==null?host.getString(R.string.radio):host.names.display(current);
        if(current==null && m!=null && m.getDescription().getTitle()!=null)station=m.getDescription().getTitle().toString();
        String frequency=current==null||current.kilohertz==0?"FM":"FM  ·  "+current.frequencyLabel()+" MHz";
        text.addView(d.text(frequency,14,d.accent,true));
        text.addView(d.heading(station,compact?22:27),d.row(1));
        if(m!=null){
            String song=m.getString(MediaMetadata.METADATA_KEY_TITLE),artist=m.getString(MediaMetadata.METADATA_KEY_ARTIST);
            if(song==null)song=m.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
            if(artist==null)artist=m.getString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION);
            if(song!=null && !song.equals(station) && !song.isEmpty())
                text.addView(d.text(artist==null||artist.isEmpty()?song:song+"  ·  "+artist,14,d.secondary,false));
        }
        if(current!=null && !host.restricted())strip.addView(star(current),new LayoutParams(d.dp(48),d.dp(48)));
        LinearLayout controls=d.box(false);
        int screenWidth=host.ui.width();
        host.radioControls(controls,d,screenWidth<380?48:compact?56:68);
        if(screenWidth<650){
            HorizontalScrollView actions=new HorizontalScrollView(host);
            actions.setHorizontalScrollBarEnabled(false);
            actions.setFillViewport(true);
            actions.addView(controls);
            hero.addView(actions,d.row(5));
        }else strip.addView(controls);
    }

    private void tab(String title,boolean saved){
        boolean active=favorites==saved;
        LinearLayout button=d.box(true);
        button.setGravity(Gravity.BOTTOM);
        TextView text=d.text(title,compact?15:18,active?d.accent:d.secondary,active);
        text.setGravity(Gravity.CENTER);d.pad(text,compact?7:13,0);
        button.addView(text,new LayoutParams(-2,d.dp(44)));
        button.addView(d.line(active?d.accent:d.background),new LayoutParams(-1,d.dp(3)));
        d.touch(button,d.background,0,4,()->select(saved));
        button.setSelected(active);button.setContentDescription(title);
        toolbar.addView(button);
    }
    private void select(boolean saved){
        if(favorites==saved)return;
        favorites=saved;
        update();
        stations.setSelection(0);
    }
    private void tool(int icon,String label,Runnable go){
        LayoutParams p=new LayoutParams(d.dp(48),d.dp(48));p.leftMargin=d.dp(5);
        toolbar.addView(d.control(icon,label,true,false,go),p);
    }
    private FrameLayout star(Station station){
        boolean saved=host.favs.index(station)>=0;
        String name=host.names.display(station);
        FrameLayout key=new FrameLayout(host);
        int icon=saved?R.drawable.icon_star_full:R.drawable.icon_star;
        key.addView(d.icon(icon,saved?d.accent:d.secondary),new FrameLayout.LayoutParams(d.dp(25),d.dp(25),Gravity.CENTER));
        d.touch(key,0,0,8,()->host.toggleFavorite(station));
        key.setSelected(saved);key.setContentDescription(host.getString(saved?R.string.ui_remove_star:R.string.ui_save_station,name));
        return key;
    }

    private void updateRows(){
        if(adapter==null)return;
        List<Station> source=favorites?host.favs.list:host.radio.availableStations();
        String term=StationDirectory.key(search.getText().toString());
        shown.clear();
        for(Station station:source){
            if(term.isEmpty()||StationDirectory.key(host.names.display(station)+" "+station.bandLabel()).contains(term))
                shown.add(station);
        }
        String status=favorites?"":host.radio.searchStatus();
        if(!favorites && host.radio.loadingPrograms())status=host.getString(R.string.ui_refreshing);
        else if(!favorites && host.radio.listFailed())status=host.getString(R.string.ui_list_failed);
        if(status.isEmpty() && shown.isEmpty()){
            if(!term.isEmpty())status=host.getString(R.string.ui_none_match);
            else if(favorites)status=host.getString(R.string.ui_stars_hint);
            else if(host.radio.canSweep())status=host.getString(R.string.ui_scan_hint);
            else if(host.radio.offersPrograms())status=host.getString(R.string.ui_none_detected);
            else status=host.getString(R.string.ui_no_programs);
        }
        notice.setText(status);notice.setVisibility(status.isEmpty()?GONE:VISIBLE);
        adapter.notifyDataSetChanged();
    }

    private final class StationRow extends LinearLayout {
        final LinearLayout line,body;
        final View marker;
        final ImageView logo;
        final TextView name,band;
        final LinearLayout actions;
        StationRow(){
            super(host);setOrientation(VERTICAL);
            line=d.box(false);line.setGravity(Gravity.CENTER_VERTICAL);
            addView(line,new LayoutParams(-1,d.dp(compact?51:58)));
            marker=new View(host);line.addView(marker,new LayoutParams(d.dp(4),-1));
            body=d.box(false);body.setGravity(Gravity.CENTER_VERTICAL);d.pad(body,compact?7:12,0);
            line.addView(body,new LayoutParams(0,-1,1));
            logo=new ImageView(host);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            logo.setBackground(d.shape(d.raised,0,7));logo.setClipToOutline(true);
            int side=d.dp(compact?35:40);body.addView(logo,new LayoutParams(side,side));
            name=d.text("",compact?16:19,d.primary,true);
            LayoutParams title=new LayoutParams(0,-2,1);title.setMargins(d.dp(12),0,d.dp(5),0);body.addView(name,title);
            band=d.text("",compact?13:16,d.secondary,false);body.addView(band);
            actions=d.box(false);line.addView(actions);
            addView(d.line(d.border),new LayoutParams(-1,d.dp(1)));
        }
        void bind(Station station){
            boolean playing=station.matches(current);
            int background=playing?Design.mix(d.background,d.accent,.10f):d.background;
            line.setBackgroundColor(background);marker.setBackgroundColor(playing?d.accent:background);
            String title=host.names.display(station);
            name.setText(title);band.setText(station.bandLabel());
            Bitmap mark=host.stationLogo(station);
            if(mark==null)logo.setImageResource(R.drawable.radio_art);else logo.setImageBitmap(mark);
            d.touch(body,background,0,0,()->host.tune(station));
            body.setSelected(playing);body.setContentDescription(host.getString(R.string.ui_tune_station,title,station.bandLabel()));
            actions.removeAllViews();
            if(!host.restricted()){
                if(favorites){
                    int index=host.favs.index(station);
                    addMove(index,-1,title);addMove(index,1,title);
                }
                actions.addView(star(station),new LayoutParams(d.dp(48),d.dp(48)));
            }else if(host.favs.index(station)>=0)actions.addView(d.icon(R.drawable.icon_star_full,d.accent),new LayoutParams(d.dp(32),d.dp(32)));
        }
        void addMove(int index,int delta,String title){
            boolean valid=index+delta>=0 && index+delta<host.favs.list.size();
            FrameLayout button=d.control(delta<0?R.drawable.ic_up:R.drawable.ic_down,host.getString(delta<0?R.string.ui_move_up:R.string.ui_move_down,title),valid,false,()->host.moveStation(index,delta));
            actions.addView(button,new LayoutParams(d.dp(48),d.dp(48)));
        }
    }

    private void options(){
        if(host.restricted())return;
        java.util.LinkedHashMap<String,Runnable> items=new java.util.LinkedHashMap<>();
        items.put(host.getString(R.string.ui_directory),host.picker::show);
        items.put(host.getString(R.string.ui_frequency_tune),()->host.manual(false));
        items.put(host.getString(R.string.ui_frequency_save),()->host.manual(true));
        if(current!=null && current.kilohertz>0 && host.radio.supports(PlaybackState.ACTION_PLAY_FROM_URI)){
            if(Station.isFm(current.kilohertz-100))items.put(host.getString(R.string.ui_nudge_down),()->host.nudge(-100));
            if(Station.isFm(current.kilohertz+100))items.put(host.getString(R.string.ui_nudge_up),()->host.nudge(100));
        }
        if(!host.radio.isPlaying() && host.radio.canPlay())items.put(host.getString(R.string.ui_activate_fm),host::activateFm);
        if(host.radio.hasBandSelection())items.put(host.getString(R.string.ui_band),host::selectBand);
        if(OpenRadioFm.PACKAGE.equals(host.radio.packageName()) && !host.sessions.hasAccess())
            items.put(host.getString(R.string.ui_session_access),host::sessionSettings);
        items.put(host.getString(R.string.ui_open_tuner),host::openFm);
        String[] labels=items.keySet().toArray(new String[0]);
        host.dialog().setTitle(host.getString(R.string.ui_fm_options)).setItems(labels,(q,i)->{
            if(!host.restricted())items.get(labels[i]).run();
        }).setNegativeButton(host.getString(R.string.close),null).show();
    }
}
