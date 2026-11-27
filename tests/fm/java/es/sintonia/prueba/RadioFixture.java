package es.sintonia.prueba;

import android.content.Intent;
import android.graphics.BitmapFactory;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Bundle;
import android.service.media.MediaBrowserService;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

public final class RadioFixture extends MediaBrowserService {
    private static final String[] STATIONS = {"RNE", "LOS40", "Cadena SER", "COPE"};
    private static final int[] FREQUENCIES = {89100, 96000, 100400, 106300};
    private int index = 1;
    private boolean rawChannel;
    private String piFixture = "";
    private boolean hideRne, many, presetOnly;
    private boolean playing = true;
    private MediaSession session;

    @Override
    public void onCreate() {
        super.onCreate();
        session = new MediaSession(this, "RadioFixture");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { playing = true; update("PLAY"); }
            @Override public void onStop() { playing = false; update("STOP"); }
            @Override public void onSkipToPrevious() { step(-1); }
            @Override public void onSkipToNext() {
                rawChannel = true;
                update("SKIP_TO_SILENT_PRESET");
            }
            @Override public void onPlayFromMediaId(String id, Bundle options) {
                if ("channel:87500".equals(id)) {
                    rawChannel = true;
                } else if (!"root".equals(id) && !"fm".equals(id)) {
                    if (!id.matches("[0-3]")) return;
                    rawChannel = false;
                    index = Integer.parseInt(id);
                }
                playing = true;
                update("MEDIA_ID");
            }
            @Override public void onPlayFromUri(Uri uri, Bundle options) {
                if ("broadcastradio://program/AMFM_FREQUENCY/87500".equals(uri.toString())) {
                    onPlayFromMediaId("channel:87500", options);
                    return;
                }
                for (int candidate = 0; candidate < STATIONS.length; candidate++) {
                    if (program(candidate).equals(uri.toString())) {
                        rawChannel = false;
                        index = candidate;
                        playing = true;
                        update("URI");
                        return;
                    }
                }
            }
        });
        setSessionToken(session.getSessionToken());
        session.setActive(true);
        update("START");
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "android.car.intent.action.PLAY_BROADCASTRADIO".equals(intent.getAction())) {
            playing = true;
            update("GENERAL_PLAY");
        }
        if(intent!=null && intent.hasExtra("catalogMode")){
            String mode=intent.getStringExtra("catalogMode");
            many="many".equals(mode);hideRne="reduced".equals(mode);presetOnly="presets".equals(mode);
            notifyChildrenChanged("root");
        }
        if (intent != null && intent.hasExtra("piFixture")) {
            piFixture = intent.getStringExtra("piFixture");
            update("PI_ONLY");
        }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        session.release();
        super.onDestroy();
    }

    @Override public BrowserRoot onGetRoot(String client, int uid, Bundle options) {
        return new BrowserRoot("root", null);
    }

    @Override public void onLoadChildren(String parent, Result<List<MediaBrowser.MediaItem>> reply) {
        ArrayList<MediaBrowser.MediaItem> items = new ArrayList<>();
        if ("root".equals(parent)) {
            Bundle type = new Bundle();
            type.putLong("android.media.extra.EXTRA_BCRADIO_FOLDER_TYPE", 1L);
            if(!presetOnly)items.add(new MediaBrowser.MediaItem(new MediaDescription.Builder().setMediaId("stations")
                    .setTitle("Emisoras").setExtras(type).build(), MediaBrowser.MediaItem.FLAG_BROWSABLE));
            Bundle fav = new Bundle();fav.putLong("android.media.extra.EXTRA_BCRADIO_FOLDER_TYPE",2);
            items.add(new MediaBrowser.MediaItem(new MediaDescription.Builder().setMediaId("presets")
                    .setExtras(fav).build(),MediaBrowser.MediaItem.FLAG_BROWSABLE));
            Bundle band = new Bundle();
            band.putLong("android.media.extra.EXTRA_BCRADIO_FOLDER_TYPE", 3L);
            band.putString("android.media.extra.EXTRA_BCRADIO_BAND_NAME_EN", "FM");
            items.add(new MediaBrowser.MediaItem(new MediaDescription.Builder().setMediaId("fm")
                    .setTitle("FM").setExtras(band).build(),
                    MediaBrowser.MediaItem.FLAG_BROWSABLE | MediaBrowser.MediaItem.FLAG_PLAYABLE));
        } else if ("fm".equals(parent) || "presets".equals(parent)) {
            // Un canal físico de la banda no prueba que haya señal en esa frecuencia.
            items.add(new MediaBrowser.MediaItem(new MediaDescription.Builder().setMediaId("channel:87500")
                    .setTitle("87,5 MHz").setMediaUri(
                            Uri.parse("broadcastradio://program/AMFM_FREQUENCY/87500")).build(),
                    MediaBrowser.MediaItem.FLAG_PLAYABLE));
        } else if ("stations".equals(parent)) {
            for (int item : new int[]{3,1,0,2}) {
                if(hideRne && item==0)continue;
                items.add(new MediaBrowser.MediaItem(new MediaDescription.Builder()
                        .setMediaId(Integer.toString(item)).setTitle(STATIONS[item])
                        .setMediaUri(Uri.parse(program(item))).build(), MediaBrowser.MediaItem.FLAG_PLAYABLE));
            }
        }
        if(many && "stations".equals(parent))for(int i=0;i<430;i++){
            int k=76000+i*50;
            items.add(new MediaBrowser.MediaItem(new MediaDescription.Builder().setMediaId("extra:"+k)
                .setTitle("Frecuencia "+k).setMediaUri(Uri.parse("broadcastradio://program/AMFM_FREQUENCY/"+k)).build(),MediaBrowser.MediaItem.FLAG_PLAYABLE));
        }
        reply.sendResult(items);
    }

    private void step(int delta) {
        rawChannel = false;
        index = (index + delta + STATIONS.length) % STATIONS.length;
        update("STEP");
    }

    private static String program(int i) {
        if(i==0)return "broadcastradio://program/RDS_PI/0xE211?AMFM_FREQUENCY=89100";
        return "broadcastradio://program/AMFM_FREQUENCY/" + FREQUENCIES[i];
    }

    private void update(String from) {
        MediaMetadata.Builder data = new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, Integer.toString(index))
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, index==0?"89,1 MHz":STATIONS[index]);
        if (index != 2) {
            data.putString(MediaMetadata.METADATA_KEY_MEDIA_URI, program(index));
        }
        if (index == 1) {
            data.putString(MediaMetadata.METADATA_KEY_TITLE, "Blinding Lights")
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, "The Weeknd")
                    .putBitmap(MediaMetadata.METADATA_KEY_ART, BitmapFactory.decodeResource(
                            getResources(), R.drawable.station_art));
        }
        if (rawChannel) {
            data = new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, "channel:87500")
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, "87,5 MHz")
                    .putString(MediaMetadata.METADATA_KEY_MEDIA_URI, "broadcastradio://program/AMFM_FREQUENCY/87500");
        }
        if ("us".equals(piFixture) || "gb".equals(piFixture)) {
            boolean uk = "gb".equals(piFixture);
            data = new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, uk ? "98.5 MHz" : "90.3 MHz")
                    .putString(MediaMetadata.METADATA_KEY_MEDIA_URI,
                            uk ? "broadcastradio://program/RDS_PI/0xC201?AMFM_FREQUENCY=98500"
                               : "broadcastradio://program/RDS_PI/0x1CF5?AMFM_FREQUENCY=90300");
        }
        session.setMetadata(data.build());
        session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY
                | PlaybackState.ACTION_STOP | PlaybackState.ACTION_SKIP_TO_PREVIOUS
                | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_PLAY_FROM_URI
                | PlaybackState.ACTION_PLAY_FROM_MEDIA_ID).setState(playing ? PlaybackState.STATE_PLAYING
                : PlaybackState.STATE_STOPPED, 0, playing ? 1 : 0).build());
        Log.i("RadioFixture", from + " " + (rawChannel ? "87,5 MHz" : STATIONS[index]) + " " + playing);
    }
}
