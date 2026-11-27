package es.sintonia.inicio;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.ArrayList;

/** Recycles list rows and only decodes logos for stations visible in the chooser. */
final class StationPicker {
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
        EditText search=new EditText(ctx);search.setSingleLine(true);search.setHint(a.getString(R.string.ui_catalog_search));panel.addView(search);
        ListView list=new ListView(ctx);list.setDividerHeight(0);
        TextView empty=new TextView(ctx);empty.setText(a.getString(R.string.ui_catalog_empty));empty.setGravity(Gravity.CENTER);d.pad(empty,8,18);
        panel.addView(empty);list.setEmptyView(empty);panel.addView(list,new LinearLayout.LayoutParams(-1,d.dp(Math.min(340,a.ui.height()/2))));
        if (a.names == SpanishStations.EMPTY) empty.setText(a.getString(R.string.ui_catalog_loading));
        ArrayList<SpanishStations.Entry> found=new ArrayList<>(a.names.entries);
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return found.size();}
            public SpanishStations.Entry getItem(int position){return found.get(position);}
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
                }
                SpanishStations.Entry e=getItem(index);ImageView mark=(ImageView)row.getChildAt(0);
                Bitmap logo=a.art.logo(e);if(logo==null)mark.setImageResource(R.drawable.radio_art);else mark.setImageBitmap(logo);
                LinearLayout labels=(LinearLayout)row.getChildAt(1);
                ((TextView)labels.getChildAt(0)).setText(e.name);((TextView)labels.getChildAt(1)).setText(e.region);
                return row;
            }
        };
        visible=adapter;list.setAdapter(adapter);
        reload = () -> {
            String term = SpanishStations.key(search.getText().toString());
            found.clear();
            for (SpanishStations.Entry entry : a.names.entries) if (entry.search.contains(term)) found.add(entry);
            if (a.names != SpanishStations.EMPTY) empty.setText(a.getString(R.string.ui_catalog_empty));
            adapter.notifyDataSetChanged();
            list.setSelection(0);
        };
        final Runnable applyFilter = reload;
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
            SpanishStations.Entry e=found.get(index);
            ctx.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(),0);
            dialog.dismiss();if(!a.restricted())a.chooseStation(e);
        });
    }
}
