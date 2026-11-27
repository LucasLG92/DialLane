package es.sintonia.inicio;

import android.content.Context;
import android.graphics.*;
import android.media.MediaMetadata;
import android.net.Uri;
import android.os.*;
import android.util.LruCache;
import java.io.*;
import java.security.MessageDigest;
import java.util.concurrent.*;
import java.util.HashSet;
import java.util.Locale;

final class Artwork {
    private final Context context;
    private final Runnable update;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(4*1024*1024){
        protected int sizeOf(String k,Bitmap b){return b.getByteCount();}
    };
    private final HashSet<String> requested=new HashSet<>();
    private boolean closed;
    Artwork(Context c,Runnable cb){context=c;update=cb;}
    interface CatalogueReady { void onReady(StationDirectory stations); }
    void loadCatalogue(CatalogueReady callback) {
        worker.execute(() -> {
            StationDirectory stations = StationDirectory.get(context);
            main.post(() -> { if (!closed) callback.onReady(stations); });
        });
    }
    interface CreditReady { void show(String text); }

    void credit(String artId, CreditReady callback) {
        worker.execute(() -> {
            try (BufferedReader input = new BufferedReader(new InputStreamReader(
                    context.getAssets().open("artwork.tsv"), "UTF-8"))) {
                for (String line; (line = input.readLine()) != null;) {
                    if (!line.startsWith(artId + "\t")) continue;
                    String[] row = line.split("\t", -1);
                    String text = row[1] + "\n\n" + row[2] + "\n" + row[3] + "\n" + row[4] + "\n\n" + row[5];
                    main.post(() -> { if (!closed) callback.show(text); });
                    return;
                }
            } catch (IOException ignored) {}
        });
    }

    Bitmap metadata(MediaMetadata data){
        if(data==null)return null;
        Bitmap b=data.getDescription().getIconBitmap();
        if(b!=null)return b;
        Uri uri=data.getDescription().getIconUri();
        if(uri==null || !("content".equals(uri.getScheme()) || "android.resource".equals(uri.getScheme())))return null;
        return load(uri.toString(),()->context.getContentResolver().openInputStream(uri));
    }
    private interface Source {InputStream open() throws IOException;}
    private interface ImageTask {Bitmap read() throws IOException;}

    private static Bitmap decode(Source source, boolean requireWebp) throws IOException {
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        try(InputStream in=source.open()){BitmapFactory.decodeStream(in,null,options);}
        if(options.outWidth<=0 || options.outHeight<=0)return null;
        if(requireWebp && !"image/webp".equals(options.outMimeType))return null;
        options.inJustDecodeBounds=false;
        options.inSampleSize=1;
        int longest=Math.max(options.outWidth,options.outHeight);
        while(longest/options.inSampleSize>640)options.inSampleSize*=2;
        try(InputStream in=source.open()){return BitmapFactory.decodeStream(in,null,options);}
    }

    private Bitmap load(String key,Source source){
        return requestImage(key,()->decode(source,false));
    }

    private Bitmap requestImage(String key,ImageTask task){
        Bitmap cached=cache.get(key);
        if(cached!=null || closed || !requested.add(key))return cached;
        worker.execute(()->{
            Bitmap image=null;
            try{image=task.read();}catch(IOException|RuntimeException ignored){}
            Bitmap result=image;
            main.post(()->{
                if(!closed && result!=null && requested.remove(key)){
                    cache.put(key,result);
                    update.run();
                }
            });
        });
        return null;
    }
    private File file(Station station){
        try{
            byte[] bytes=MessageDigest.getInstance("SHA-256").digest(station.uri.toString().getBytes("UTF-8"));
            StringBuilder s=new StringBuilder("station-");
            for(byte value:bytes)s.append(String.format(java.util.Locale.ROOT,"%02x",value & 255));
            return new File(context.getFilesDir(),s.toString());
        }catch(Exception impossible){throw new IllegalStateException(impossible);}
    }
    Bitmap logo(StationDirectory.Entry entry){
        if(entry==null)return null;
        // Regional editions can share a logo ID but have different initials.
        String key="catalog:"+entry.logo+":"+entry.bundledArt+":"+entry.name;
        return requestImage(key,()->{
            try{
                File external=context.getExternalFilesDir(null);
                if(external!=null){
                    File folder=new File(external,"station-logos");
                    File file=new File(folder,entry.logo+".webp");
                    if(file.isFile()){
                        Bitmap local=decode(()->new FileInputStream(file),true);
                        if(local!=null)return local;
                    }
                }
            }catch(IOException|RuntimeException ignored){}
            if (!entry.bundledArt.isEmpty()) {
                try {
                    Bitmap bundled = decode(() -> context.getAssets().open("logos/" + entry.bundledArt + ".webp"), true);
                    if (bundled != null) return bundled;
                } catch (IOException ignored) {}
            }
            return monogram(entry);
        });
    }

    private static final int[] TILE_COLORS={
        0xff245456,0xff384f65,0xff654d39,0xff55465e,0xff365546,0xff654649
    };
    private static Bitmap monogram(StationDirectory.Entry entry){
        String[] words=entry.name.toUpperCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+");
        String first="",last="";
        for(String word:words){
            if(word.isEmpty())continue;
            if(first.isEmpty())first=word;
            last=word;
        }
        String text="FM";
        if(!first.isEmpty()){
            if(first.equals(last)){
                int count=Math.min(2,first.codePointCount(0,first.length()));
                text=first.substring(0,first.offsetByCodePoints(0,count));
            }else{
                text=first.substring(0,first.offsetByCodePoints(0,1))+last.substring(0,last.offsetByCodePoints(0,1));
            }
        }
        final int side=144;
        Bitmap result=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(result);
        canvas.drawColor(TILE_COLORS[(entry.logo.hashCode() & 0x7fffffff)%TILE_COLORS.length]);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xfffaf8f2);
        paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(68);
        float width=paint.measureText(text);
        if(width>side*.8f)paint.setTextSize(paint.getTextSize()*side*.8f/width);
        canvas.drawText(text,side*.5f,(side-paint.ascent()-paint.descent())*.5f,paint);
        return result;
    }
    Bitmap station(Station station){
        File f=file(station); return load(f.getName(),()->new FileInputStream(f));
    }
    void remember(Station station,Bitmap bitmap){
        if(bitmap==null || closed)return;
        File f=file(station);requested.remove(f.getName());cache.put(f.getName(),bitmap);
        worker.execute(()->{
            int max=Math.max(bitmap.getWidth(),bitmap.getHeight());
            Bitmap small=max>192?Bitmap.createScaledBitmap(bitmap,Math.max(1,bitmap.getWidth()*192/max),
                    Math.max(1,bitmap.getHeight()*192/max),true):bitmap;
            android.util.AtomicFile output=new android.util.AtomicFile(f);
            FileOutputStream stream=null;
            try{stream=output.startWrite();if(small.compress(Bitmap.CompressFormat.PNG,100,stream))output.finishWrite(stream);
                else output.failWrite(stream);}
            catch(IOException e){if(stream!=null)output.failWrite(stream);}
        });
    }
    void forget(Station s){File f=file(s);cache.remove(f.getName());requested.remove(f.getName());worker.execute(()->new android.util.AtomicFile(f).delete());}
    static int accent(Bitmap b,int fallback){
        if(b==null || b.isRecycled() || (Build.VERSION.SDK_INT>=26 && b.getConfig()==Bitmap.Config.HARDWARE))return fallback;
        int[] bins=new int[24],colors=new int[24];
        float[] hsv=new float[3];
        for(int i=0;i<12;i++)for(int j=0;j<12;j++){
            int c=b.getPixel((2*i+1)*b.getWidth()/24,(2*j+1)*b.getHeight()/24);
            Color.colorToHSV(c,hsv);
            if(Color.alpha(c)<160 || hsv[1]<.2f || hsv[2]<.22f)continue;
            int bin=(int)(hsv[0]/15)%24;bins[bin]++;colors[bin]=c;
        }
        int best=0; for(int k=1;k<24;k++)if(bins[k]>bins[best])best=k;
        return bins[best]==0?fallback:colors[best];
    }
    void close(){closed=true;worker.shutdown();cache.evictAll();}
}
