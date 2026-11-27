package es.sintonia.check;

import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.IBinder;

/** Standalone, command-driven fixture. Does not request audio focus or produce sound. */
public final class PlayerService extends Service {
    private MediaSession session;
    private boolean playing;
    private boolean art = true;
    private boolean skip = true;
    private boolean progress = true;
    private int number;
    private String title = "Pista de prueba";
    private long position = 17000;

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        session = new MediaSession(this, "Prueba de sesiones");
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { playing = true; publishState(); }
            @Override public void onPause() { playing = false; publishState(); }
            @Override public void onSkipToNext() { if (skip) next(1); }
            @Override public void onSkipToPrevious() { if (skip) next(-1); }
        });
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;
        String state = intent.getStringExtra("state");
        if ("released".equals(state)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (state != null) playing = "playing".equals(state);
        art = intent.getBooleanExtra("art", art);
        skip = intent.getBooleanExtra("skip", skip);
        progress = intent.getBooleanExtra("progress", progress);
        if (intent.hasExtra("title")) {
            title = intent.getStringExtra("title");
            number = 0;
        }
        publishMetadata();
        publishState();
        session.setActive(true);
        return START_NOT_STICKY;
    }

    private void next(int step) {
        number += step;
        position = 0;
        publishMetadata();
        publishState();
    }

    private void publishMetadata() {
        Bitmap cover = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        cover.eraseColor(getPackageName().endsWith("uno") ? 0xffc06334 : 0xff257c81);
        MediaMetadata.Builder meta = new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, number == 0 ? title : title + " " + number)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "Artista de prueba")
                .putString(MediaMetadata.METADATA_KEY_ALBUM, "Álbum de prueba");
        if (art) meta.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, cover);
        if (progress) meta.putLong(MediaMetadata.METADATA_KEY_DURATION, 215000);
        session.setMetadata(meta.build());
    }

    private void publishState() {
        long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE;
        if (skip) actions |= PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS;
        session.setPlaybackState(new PlaybackState.Builder().setActions(actions)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                        progress ? position : PlaybackState.PLAYBACK_POSITION_UNKNOWN, playing ? 1 : 0).build());
    }

    @Override public void onDestroy() {
        session.release();
        super.onDestroy();
    }
}
