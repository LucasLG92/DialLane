package es.sintonia.inicio;

import android.content.res.ColorStateList;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.text.Collator;
import java.text.Normalizer;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;

final class AppGrid {
    private static final Pattern ACCENTS=Pattern.compile("\\p{M}+");
    static final class Entry {
        String title, searchKey; ComponentName component; ResolveInfo info;
    }
    private final MainActivity host;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private List<Entry> entries=Collections.emptyList();
    private final android.util.LruCache<Entry,Drawable.ConstantState> icons = new android.util.LruCache<>(32);
    private int generation;
    private boolean loaded, scanning, watching;
    private Drawer current;
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            generation++;
            loaded = false;
            icons.evictAll();
            refreshIfNeeded();
        }
    };
    AppGrid(MainActivity host){this.host=host;}
    View screen(Design d){
        if (!watching) {
            IntentFilter changes = new IntentFilter(Intent.ACTION_PACKAGE_CHANGED);
            changes.addAction(Intent.ACTION_PACKAGE_ADDED);
            changes.addAction(Intent.ACTION_PACKAGE_REMOVED);
            changes.addDataScheme("package");
            IntentFilter storage = new IntentFilter(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE);
            storage.addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE);
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                host.registerReceiver(packages, changes, Context.RECEIVER_NOT_EXPORTED);
                host.registerReceiver(packages, storage, Context.RECEIVER_NOT_EXPORTED);
            } else {
                host.registerReceiver(packages, changes);
                host.registerReceiver(packages, storage);
            }
            watching = true;
        }
        current = new Drawer(d);
        refreshIfNeeded();
        return current;
    }
    void refreshIfNeeded() {
        if (loaded || scanning || current == null || !host.visible) return;
        scanning = true;
        int revision = generation;
        worker.execute(()->{
            PackageManager pm=host.getPackageManager();ArrayList<Entry> apps=new ArrayList<>();
            for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
                ActivityInfo a=r.activityInfo;
                if(!a.exported || a.packageName.equals(host.getPackageName()) || (a.permission!=null &&
                        host.checkSelfPermission(a.permission)!=PackageManager.PERMISSION_GRANTED))continue;
                Entry e=new Entry();e.title=r.loadLabel(pm).toString();e.info=r;
                e.component=new ComponentName(a.packageName,a.name);e.searchKey=searchKey(e.title);apps.add(e);
            }
            Collator order=Collator.getInstance();Collections.sort(apps,(a,b)->order.compare(a.title,b.title));
            host.runOnUiThread(()->{
                scanning = false;
                if (host.isDestroyed()) return;
                if (revision != generation) {
                    refreshIfNeeded();
                    return;
                }
                entries = apps;
                loaded = true;
                if (current != null) current.filterApps();
            });
        });
    }

    private static String searchKey(String value){
        String normalized=Normalizer.normalize(value.trim(),Normalizer.Form.NFD);
        return ACCENTS.matcher(normalized).replaceAll("").toLowerCase(Locale.ROOT);
    }

    private final class Drawer extends LinearLayout {
        private final Design d;
        private final LinearLayout header,search;
        private final TextView count,empty;
        private final EditText filter;
        private final FrameLayout clear;
        private final GridView grid;
        private final ArrayList<Entry> shown=new ArrayList<>();
        private final BaseAdapter adapter;
        private int headerWidth=-1;

        Drawer(Design design){
            super(host);
            d=design;
            setOrientation(VERTICAL);
            setFocusableInTouchMode(true);
            boolean compact=host.getResources().getConfiguration().screenWidthDp<760;
            header=d.box(false);
            header.setGravity(Gravity.CENTER_VERTICAL);
            addView(header,new LayoutParams(-1,-2));
            LinearLayout heading=d.box(true);
            heading.setGravity(Gravity.CENTER_VERTICAL);
            heading.addView(d.heading(host.getString(R.string.ui_apps),compact?25:34));
            count=d.text("",compact?13:15,d.secondary,false);
            count.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
            heading.addView(count,d.row(3));
            header.addView(heading);

            search=d.box(false);
            search.setGravity(Gravity.CENTER_VERTICAL);
            search.setBackground(d.shape(d.surface,d.border,24));
            header.addView(search);
            filter=new EditText(host);
            filter.setSingleLine();
            filter.setTextColor(d.primary);
            filter.setTextSize(16*d.textScale);
            filter.setHint(host.getString(R.string.ui_find_app));
            filter.setHintTextColor(d.secondary);
            filter.setBackgroundColor(Color.TRANSPARENT);
            filter.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
            d.pad(filter,14,0);
            Drawable lens=host.getDrawable(R.drawable.icon_search).mutate();
            lens.setTint(d.accent);
            lens.setBounds(0,0,d.dp(21),d.dp(21));
            filter.setCompoundDrawables(lens,null,null,null);
            filter.setCompoundDrawablePadding(d.dp(9));
            search.addView(filter,new LayoutParams(0,-1,1));
            clear=new FrameLayout(host);
            clear.addView(d.icon(R.drawable.ic_clear,d.secondary),
                    new FrameLayout.LayoutParams(d.dp(21),d.dp(21),Gravity.CENTER));
            clear.setContentDescription(host.getString(R.string.ui_clear));
            d.touch(clear,Color.TRANSPARENT,0,24,()->filter.setText(""));
            search.addView(clear,new LayoutParams(d.dp(48),-1));
            filter.setOnEditorActionListener((v,action,event)->{
                if(action!=EditorInfo.IME_ACTION_SEARCH)return false;
                InputMethodManager ime=host.getSystemService(InputMethodManager.class);
                if(ime!=null)ime.hideSoftInputFromWindow(v.getWindowToken(),0);
                return true;
            });
            filter.setOnFocusChangeListener((v,focused)->search.setBackground(
                    d.shape(d.surface,focused?d.accent:d.border,24)));

            grid=new GridView(host);
            grid.setNumColumns(GridView.AUTO_FIT);
            grid.setColumnWidth(d.dp(224*d.textScale));
            grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
            grid.setBackground(d.shape(d.surface,d.border,18));
            grid.setClipToOutline(true);
            d.pad(grid,1,1);
            grid.setVerticalScrollBarEnabled(true);
            grid.setScrollBarStyle(SCROLLBARS_INSIDE_OVERLAY);
            grid.setSelector(new RippleDrawable(ColorStateList.valueOf((d.accent & 0xffffff)|0x3b000000),
                    null,d.shape(Color.WHITE,0,10)));
            grid.setDrawSelectorOnTop(true);
            LayoutParams shelf=d.row(compact?10:16);
            addView(grid,shelf);
            empty=d.text("",16,d.secondary,false);
            empty.setGravity(Gravity.CENTER);
            empty.setSingleLine(false);
            empty.setMinHeight(d.dp(96));
            d.pad(empty,12,12);
            empty.setBackground(d.shape(d.surface,d.border,18));
            addView(empty,d.row(compact?10:16));
            grid.setEmptyView(empty);

            adapter=new BaseAdapter(){
                public int getCount(){return shown.size();}
                public Entry getItem(int index){return shown.get(index);}
                public long getItemId(int index){return index;}
                public View getView(int index,View recycled,ViewGroup parent){
                    AppTile tile=recycled==null?new AppTile(d,compact):(AppTile)recycled;
                    int columns=Math.max(1,grid.getNumColumns());
                    boolean anotherColumn=(index+1)%columns!=0 && index+1<getCount();
                    boolean anotherRow=index/columns<(getCount()-1)/columns;
                    tile.bind(getItem(index),anotherColumn,anotherRow);
                    return tile;
                }
            };
            grid.setAdapter(adapter);
            grid.setOnItemClickListener((parent,v,index,id)->host.launch(shown.get(index).component));
            grid.setOnItemLongClickListener((parent,v,index,id)->{
                Entry e=shown.get(index);
                host.dialog().setTitle(e.title).setItems(new String[]{host.getString(R.string.ui_hide_app)},(dialog,which)->{
                    Set<String> hidden=new HashSet<>(host.prefs().getStringSet("hidden",Collections.emptySet()));
                    hidden.add(e.component.flattenToString());
                    host.prefs().edit().putStringSet("hidden",hidden).apply();
                    filterApps();
                }).show();
                return true;
            });
            filter.addTextChangedListener(new TextWatcher(){
                public void beforeTextChanged(CharSequence s,int start,int n,int after){}
                public void onTextChanged(CharSequence s,int start,int before,int n){
                    filterApps();
                    grid.setSelection(0);
                }
                public void afterTextChanged(Editable s){}
            });
            filterApps();
        }

        @Override protected void onMeasure(int widthSpec,int heightSpec){
            int width=MeasureSpec.getSize(widthSpec);
            if(width!=headerWidth){
                headerWidth=width;
                boolean stacked=width<d.dp(480*d.textScale);
                header.setOrientation(stacked?VERTICAL:HORIZONTAL);
                header.setMinimumHeight(d.dp(stacked?0:78));
                header.getChildAt(0).setLayoutParams(stacked?new LayoutParams(-1,-2):new LayoutParams(0,-2,1));
                int searchWidth=Math.min(d.dp(300),Math.round(width*.44f));
                LayoutParams box=new LayoutParams(stacked?-1:searchWidth,d.dp(48));
                if(stacked)box.topMargin=d.dp(10);
                search.setLayoutParams(box);
            }
            super.onMeasure(widthSpec,heightSpec);
        }

        @Override protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (current == this) current = null;
        }

        private void filterApps(){
            Set<String> hidden=host.prefs().getStringSet("hidden",Collections.emptySet());
            String term=searchKey(filter.getText().toString());
            shown.clear();
            for(Entry app:entries){
                if(!hidden.contains(app.component.flattenToString()) && app.searchKey.contains(term))shown.add(app);
            }
            int n=shown.size();
            count.setText(!loaded?"":host.getResources().getQuantityString(term.isEmpty()?R.plurals.ui_app_count:R.plurals.ui_result_count,n,n));
            clear.setVisibility(filter.length()==0?GONE:VISIBLE);
            empty.setText(!loaded?host.getString(R.string.ui_loading_apps):term.isEmpty()?host.getString(R.string.ui_no_visible_apps):host.getString(R.string.ui_no_apps_found));
            adapter.notifyDataSetChanged();
        }
    }

    private final class AppTile extends FrameLayout {
        private Entry bound;
        private Future<?> request;
        private final ImageView icon;
        private final TextView title;
        private final View sideRule,bottomRule;

        AppTile(Design d,boolean compact){
            super(d.context);
            int rowHeight=compact?79:96;
            setLayoutParams(new AbsListView.LayoutParams(-1,d.dp(rowHeight)));
            LinearLayout row=d.box(false);
            row.setGravity(Gravity.CENTER_VERTICAL);
            d.pad(row,compact?12:16,0);
            addView(row,new FrameLayout.LayoutParams(-1,-1));
            FrameLayout well=new FrameLayout(d.context);
            well.setBackground(d.shape(Design.mix(d.surface,d.raised,.62f),0,15));
            int side=d.dp(compact?50:58);
            row.addView(well,new LinearLayout.LayoutParams(side,side));
            icon=new ImageView(d.context);
            icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int glyph=d.dp(compact?39:46);
            well.addView(icon,new FrameLayout.LayoutParams(glyph,glyph,Gravity.CENTER));
            title=d.text("",compact?15:17,d.primary,true);
            title.setSingleLine(false);
            title.setMaxLines(2);
            title.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams label=new LinearLayout.LayoutParams(0,-2,1);
            label.leftMargin=d.dp(compact?10:13);
            row.addView(title,label);
            int rule=Design.mix(d.surface,d.border,.65f);
            sideRule=d.line(rule);
            addView(sideRule,new FrameLayout.LayoutParams(d.dp(1),d.dp(34),Gravity.RIGHT|Gravity.CENTER_VERTICAL));
            bottomRule=d.line(rule);
            FrameLayout.LayoutParams bottom=new FrameLayout.LayoutParams(-1,d.dp(1),Gravity.BOTTOM);
            bottom.leftMargin=bottom.rightMargin=d.dp(compact?12:16);
            addView(bottomRule,bottom);
        }

        void bind(Entry entry,boolean anotherColumn,boolean anotherRow){
            if (entry != bound) {
                cancelIcon();
                bound = entry;
                icon.setImageDrawable(null);
                if (isAttachedToWindow()) loadIcon();
            }
            title.setText(entry.title);
            setContentDescription(entry.title);
            sideRule.setVisibility(anotherColumn?VISIBLE:GONE);
            bottomRule.setVisibility(anotherRow?VISIBLE:GONE);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (bound != null && icon.getDrawable() == null) loadIcon();
        }
        @Override protected void onDetachedFromWindow() {
            cancelIcon();
            super.onDetachedFromWindow();
        }
        private void cancelIcon() {
            if (request != null) request.cancel(false);
            request = null;
        }
        private void loadIcon() {
            if (request != null || worker.isShutdown()) return;
            Entry entry = bound;
            Drawable.ConstantState cached = icons.get(entry);
            if (cached != null) {
                icon.setImageDrawable(cached.newDrawable(getResources()));
                return;
            }
            request = worker.submit(() -> {
                Drawable image = entry.info.loadIcon(host.getPackageManager());
                host.runOnUiThread(() -> {
                    if (host.isDestroyed() || bound != entry || !isAttachedToWindow()) return;
                    request = null;
                    if (image != null && image.getConstantState() != null) icons.put(entry,image.getConstantState());
                    icon.setImageDrawable(image);
                });
            });
        }
    }

    void restore(){
        Set<String> hidden=new HashSet<>(host.prefs().getStringSet("hidden",Collections.emptySet()));
        if(hidden.isEmpty()){host.message(host.getString(R.string.ui_all_visible));return;}
        ArrayList<String> ids=new ArrayList<>(hidden);String[] names=new String[ids.size()];
        for(int i=0;i<names.length;i++){
            names[i]=ids.get(i);ComponentName c=ComponentName.unflattenFromString(ids.get(i));
            try{if(c!=null)names[i]=host.getPackageManager().getActivityInfo(c,0).loadLabel(host.getPackageManager()).toString();}
            catch(PackageManager.NameNotFoundException ignored){}
        }
        host.dialog().setTitle(host.getString(R.string.ui_show_again)).setItems(names,(x,i)->{
            hidden.remove(ids.get(i));host.prefs().edit().putStringSet("hidden",hidden).apply();
        }).show();
    }
    void close(){
        if (watching) host.unregisterReceiver(packages);
        current = null;
        icons.evictAll();
        generation++;
        worker.shutdownNow();
    }
}
