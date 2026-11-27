package es.sintonia.inicio;

import android.content.Context;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.text.Normalizer;
import java.util.*;

/** Offline station identities. A frequency alone is never a station ID. */
final class SpanishStations {
    static final class Entry {
        final String name, region, logo, search;
        Entry(String[] row){
            name=row[0];region=row[1];logo=row[2];search=key(name+" "+region);
        }
    }
    static final SpanishStations EMPTY = new SpanishStations();
    private SpanishStations() {}
    private static SpanishStations instance;
    final ArrayList<Entry> entries=new ArrayList<>();
    private final Map<String,Entry> names=new HashMap<>(), codes=new HashMap<>();
    private final Set<String> ambiguous=new HashSet<>();
    static synchronized SpanishStations get(Context context){
        if(instance==null)instance=new SpanishStations(context.getApplicationContext());
        return instance;
    }
    private SpanishStations(Context context){
        try(BufferedReader input=new BufferedReader(new InputStreamReader(context.getAssets().open("espana.tsv"),"UTF-8"))){
            for(String line;(line=input.readLine())!=null;){
                String[] row=line.split("\t",-1);if(row.length!=5)continue;
                Entry e=new Entry(row);entries.add(e);
                alias(e.name,e);for(String s:row[3].split("\\|"))alias(s,e);
                for(String s:row[4].split("\\|"))if(!s.isEmpty())codes.put(s,e);
            }
        }catch(IOException missing){android.util.Log.e("DialLane","Error al cargar el catálogo español",missing);}
    }
    private static final java.util.regex.Pattern MARKS=java.util.regex.Pattern.compile("\\p{M}+");
    private static final java.util.regex.Pattern SEPARATORS=java.util.regex.Pattern.compile("[^\\p{L}\\p{N}]+");
    static String key(String s){
        String folded=Normalizer.normalize(s==null?"":s.toLowerCase(Locale.ROOT),Normalizer.Form.NFD);
        return SEPARATORS.matcher(MARKS.matcher(folded).replaceAll("")).replaceAll("");
    }
    private void alias(String s,Entry e){
        String k=key(s);if(k.isEmpty()||ambiguous.contains(k))return;
        Entry old=names.get(k);
        if(old==null||old==e)names.put(k,e);else{names.remove(k);ambiguous.add(k);}
    }
    Entry byName(String name){return names.get(key(name));}
    Entry identify(Station st){
        if(st==null)return null;
        Entry named=names.get(key(st.name));
        if(named!=null)return named;
        List<String> parts=st.uri.getPathSegments();
        String raw=parts.size()==2 && "RDS_PI".equals(parts.get(0))?parts.get(1):st.uri.getQueryParameter("RDS_PI");
        if(raw!=null)try{
            long id=raw.startsWith("0x")||raw.startsWith("0X")?Long.parseLong(raw.substring(2),16):
                    raw.matches("(?i)[a-f0-9]*[a-f][a-f0-9]*")?Long.parseLong(raw,16):Long.parseLong(raw);
            if(id>=0 && id<=65535)return codes.get(String.format(Locale.ROOT,"%04X",id));
        }catch(NumberFormatException ignored){}
        return null;
    }
    String display(Station st){Entry e=identify(st);return e==null?st.name:e.name;}
}
