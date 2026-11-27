package es.sintonia.inicio;

import android.content.SharedPreferences;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.Collections;

final class Favorites {
    final ArrayList<Station> list = new ArrayList<>();
    private final SharedPreferences prefs;
    Favorites(SharedPreferences prefs) {
        this.prefs = prefs;
        if (prefs.contains("favorites.v3")) {
            try {
                JSONArray data=new JSONArray(prefs.getString("favorites.v3","[]"));
                for(int i=0;i<data.length();i++) {
                    JSONArray row=data.optJSONArray(i);
                    if(row!=null) read(row.optString(0),row.optString(1));
                }
            } catch(JSONException ignored) {}
        } else {
            for(int i=0;i<4;i++) read(prefs.getString("fm."+i+".name",""),prefs.getString("fm."+i+".uri",""));
            save();
        }
    }
    private void read(String name,String address) {
        Uri uri=Uri.parse(address);
        if(Station.isProgram(uri))list.add(new Station(name,uri,null));
    }
    int index(Station station) {
        for(int i=0;i<list.size();i++) if(list.get(i).matches(station))return i;
        return -1;
    }
    void add(Station station) {
        int i=index(station);
        if(i<0) list.add(station); else list.set(i,station);
        save();
    }
    void identify(Station live,StationDirectory.Entry identity){
        if(live==null||identity==null)return;
        int i=index(live);if(i<0)return;
        Station saved=list.get(i);
        if(saved.name.trim().isEmpty() || saved.name.equals(saved.bandLabel()) || saved.name.equals(saved.frequencyLabel())
                || saved.name.equals(saved.frequencyLabel()+" MHz")){
            list.set(i,new Station(identity.name,live.uri,live.mediaId));save();
        }
    }
    void remove(int i){list.remove(i);save();}
    void move(int index,int to){Collections.swap(list,index,to);save();}
    private void save() {
        JSONArray array=new JSONArray();
        for(Station station:list)array.put(new JSONArray().put(station.name).put(station.uri.toString()));
        prefs.edit().putString("favorites.v3",array.toString()).apply();
    }
}
