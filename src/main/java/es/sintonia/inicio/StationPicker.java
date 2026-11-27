package es.sintonia.inicio;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;
import java.text.Collator;

/** Recycles list rows and only decodes logos for stations visible in the chooser. */
final class StationPicker {
    private static final String[] REGION_KEYS = {
        "Nacionales", "Musicales", "Deportivas", "Infantiles",
        "Andalucía", "C. Valenciana", "Cataluña", "Castilla y León",
        "C. de Madrid", "Galicia", "Castilla-La Mancha", "País Vasco",
        "Aragón", "Illes Balears", "Canarias", "R. de Murcia",
        "P. de Asturias", "Extremadura", "Cantabria", "C. Foral de Navarra",
        "La Rioja", "Ceuta", "Melilla"
    };
    final MainActivity a;
    BaseAdapter visible;
    private Runnable reload;
    void catalogueReady(){ if(reload!=null)reload.run(); }
    StationPicker(MainActivity host){a=host;}
    void changed(){if(visible!=null)visible.notifyDataSetChanged();}
    void show(){
        if(a.restricted())return;
        Design d=a.ui.d;
        AlertDialog.Builder builder=a.dialog();Context ctx=builder.getContext();
        LinearLayout panel=new LinearLayout(ctx);panel.setOrientation(1);d.pad(panel,20,4);
        panel.setFocusableInTouchMode(true);
        Locale language = a.getResources().getConfiguration().locale;
        Map<String,String> countryNames = new HashMap<>(), searchCountries = new HashMap<>();
        String[] regionLabels = a.getResources().getStringArray(R.array.directory_regions);
        Map<String,String> regions = new HashMap<>(), searchRegions = new HashMap<>();
        for (int i = 0; i < REGION_KEYS.length; i++) {
            regions.put(REGION_KEYS[i], regionLabels[i]);
            searchRegions.put(REGION_KEYS[i], StationDirectory.key(regionLabels[i]));
        }
        Button country = new Button(ctx, null, android.R.attr.borderlessButtonStyle);
        country.setAllCaps(false);
        LinearLayout filters = new LinearLayout(ctx);
        panel.addView(filters);
        EditText search=new EditText(ctx);search.setSingleLine(true);search.setHint(a.getString(R.string.ui_catalog_search));filters.addView(search,new LinearLayout.LayoutParams(0,-2,1));filters.addView(country);
        ListView list=new ListView(ctx);list.setDividerHeight(0);
        TextView empty=new TextView(ctx);empty.setText(a.getString(R.string.ui_catalog_empty));empty.setGravity(Gravity.CENTER);d.pad(empty,8,18);
        panel.addView(empty);list.setEmptyView(empty);panel.addView(list,new LinearLayout.LayoutParams(-1,d.dp(Math.min(340,a.ui.height()/2))));
        if (a.names == StationDirectory.EMPTY) empty.setText(a.getString(R.string.ui_catalog_loading));
        ArrayList<StationDirectory.Entry> found=new ArrayList<>();
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return found.size();}
            public StationDirectory.Entry getItem(int position){return found.get(position);}
            public long getItemId(int position){return position;}
            public View getView(int index,View recycled,ViewGroup parent){
                LinearLayout row=(LinearLayout)recycled;
                if(row==null){
                    row=d.box(false);row.setGravity(Gravity.CENTER_VERTICAL);d.pad(row,4,5);
                    ImageView mark=new ImageView(ctx);mark.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    mark.setBackground(d.shape(d.surface,0,7));mark.setClipToOutline(true);
                    row.addView(mark,new LinearLayout.LayoutParams(d.dp(46),d.dp(46)));
                    LinearLayout labels=d.box(true);labels.addView(d.text("",17,d.primary,true));labels.addView(d.text("",13,d.secondary,false));
                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=d.dp(14);row.addView(labels,lp);
                    ImageButton info = new ImageButton(ctx, null, android.R.attr.borderlessButtonStyle);
                    info.setImageResource(android.R.drawable.ic_menu_info_details);
                    info.setContentDescription(a.getString(R.string.directory_credit));
                    info.setFocusable(false);
                    row.addView(info,new LinearLayout.LayoutParams(d.dp(48),d.dp(48)));
                }
                StationDirectory.Entry e=getItem(index);ImageView mark=(ImageView)row.getChildAt(0);
                Bitmap logo=a.art.logo(e);if(logo==null)mark.setImageResource(R.drawable.radio_art);else mark.setImageBitmap(logo);
                LinearLayout labels=(LinearLayout)row.getChildAt(1);
                ((TextView)labels.getChildAt(0)).setText(e.name);String place = countryNames.get(e.country);
                ((TextView)labels.getChildAt(1)).setText(e.region.isEmpty() ? place : place + " · " + (regions.containsKey(e.region) ? regions.get(e.region) : e.region));
                View info = row.getChildAt(2);
                info.setVisibility(e.bundledArt.isEmpty() ? View.GONE : View.VISIBLE);
                info.setOnClickListener(v -> {
                    if (a.restricted()) return;
                    a.art.credit(e.bundledArt, text -> {
                        if (a.restricted()) return;
                        a.dialog().setTitle(e.name).setMessage(text)
                            .setPositiveButton(R.string.close,null).show();
                    });
                });
                return row;
            }
        };
        visible=adapter;list.setAdapter(adapter);
        reload = () -> {
            String term = StationDirectory.key(search.getText().toString());
            if (countryNames.size() != a.names.countries.size()) {
                for (String code : a.names.countries.keySet()) {
                    String label = new Locale("",code).getDisplayCountry(language);
                    countryNames.put(code,label);
                    searchCountries.put(code,StationDirectory.key(label + " " + code));
                }
            }
            String selected = a.names.country();
            country.setEnabled(!countryNames.isEmpty());
            country.setText(selected.isEmpty() ? a.getString(R.string.directory_all) : countryNames.get(selected));
            found.clear();
            for (StationDirectory.Entry entry : a.names.entries) {
                if (!selected.isEmpty() && !entry.country.equals(selected)) continue;
                if (entry.search.contains(term) || searchCountries.get(entry.country).contains(term)
                        || (!entry.region.isEmpty() && searchRegions.containsKey(entry.region)
                        && searchRegions.get(entry.region).contains(term))) found.add(entry);
            }
            if (a.names != StationDirectory.EMPTY) empty.setText(a.getString(R.string.ui_catalog_empty));
            adapter.notifyDataSetChanged();
            list.setSelection(0);
        };
        final Runnable applyFilter = reload;
        applyFilter.run();
        country.setOnClickListener(v -> {
            if (a.restricted()) return;
            List<String> codes = new ArrayList<>(countryNames.keySet());
            Collator collator = Collator.getInstance(language);
            Collections.sort(codes,(left,right) -> collator.compare(countryNames.get(left),countryNames.get(right)));
            codes.add(0,"");
            String[] labels = new String[codes.size()];
            labels[0] = a.getString(R.string.directory_all);
            for (int i = 1; i < labels.length; i++) labels[i] = countryNames.get(codes.get(i));
            a.dialog().setTitle(R.string.directory_country).setSingleChoiceItems(labels,
                codes.indexOf(a.names.country()), (whichDialog,which) -> {
                    whichDialog.dismiss();
                    if (a.restricted()) return;
                    a.stationCountry(codes.get(which));
                    applyFilter.run();
                }).setNegativeButton(R.string.close,null).show();
        });
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void afterTextChanged(Editable s){}
            public void onTextChanged(CharSequence s,int start,int before,int count){
                applyFilter.run();
            }
        });
        AlertDialog dialog=builder.setTitle(a.getString(R.string.ui_directory)).setView(panel)
                .setNegativeButton(a.getString(R.string.close),null).show();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        panel.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){if(visible==adapter){visible=null;reload=null;}}
        });
        list.setOnItemClickListener((parent,view,index,id)->{
            StationDirectory.Entry e=found.get(index);
            ctx.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(),0);
            dialog.dismiss();if(!a.restricted())a.chooseStation(e);
        });
    }
}
