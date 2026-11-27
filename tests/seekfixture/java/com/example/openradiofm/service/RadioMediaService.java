package com.example.openradiofm.service;

import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.service.media.MediaBrowserService;
import java.util.*;

public class RadioMediaService extends MediaBrowserService {
    public static RadioMediaService instance;
    private final int[] channels={89100,96000,104500};
    private int current=1;
    private MediaSession media;
    public void onCreate(){
        super.onCreate();instance=this;
        media=new MediaSession(this,"Test FM seek");setSessionToken(media.getSessionToken());
        media.setCallback(new MediaSession.Callback(){
            public void onPlayFromMediaId(String id, Bundle options){
                for(int i=0;i<channels.length;i++)if(id.equals("recent:"+channels[i])){current=i;publish();}
            }
        });
        media.setActive(true);publish();
    }
    public BrowserRoot onGetRoot(String pkg,int uid,Bundle extra){return new BrowserRoot("root",null);}
    public void onLoadChildren(String id,Result<List<MediaBrowser.MediaItem>> result){
        MediaDescription.Builder item=new MediaDescription.Builder();
        if(id.equals("root")){
            item.setMediaId("favorites").setTitle("Favoritos");
            result.sendResult(Collections.singletonList(new MediaBrowser.MediaItem(item.build(),MediaBrowser.MediaItem.FLAG_BROWSABLE)));
        }else{
            Bundle b=new Bundle();b.putInt("freqKhz",95500);
            item.setMediaId("preset:0:1:95500").setTitle("Memoria sin señal").setExtras(b);
            result.sendResult(Collections.singletonList(new MediaBrowser.MediaItem(item.build(),MediaBrowser.MediaItem.FLAG_PLAYABLE)));
        }
    }
    public void seek(int direction){current=(current+direction+channels.length)%channels.length;publish();}
    private void publish(){
        media.setMetadata(new MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE,"Estación "+current)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,String.format(Locale.ROOT,"%.1f",channels[current]/1000d)).build());
        media.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY_FROM_MEDIA_ID|PlaybackState.ACTION_SKIP_TO_NEXT)
            .setState(PlaybackState.STATE_PLAYING,0,1).build());
    }
    public void onDestroy(){instance=null;media.release();super.onDestroy();}
}
