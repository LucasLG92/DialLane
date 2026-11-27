package es.sintonia.inicio;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.service.media.MediaBrowserService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Observes Android's prioritized sessions only while the launcher is visible. */
final class Sessions {
    private final Context context;
    private final Runnable update;
    private final MediaSessionManager manager;
    private final AudioManager audio;
    private final ComponentName listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable accessChanged = this::refresh;
    private final MediaSessionManager.OnActiveSessionsChangedListener listChanged = ignored -> refresh();

    private final Map<MediaSession.Token, Observed> observed = new LinkedHashMap<>();
    private final Map<ComponentName, MediaBrowser> bluetoothBrowsers = new HashMap<>();
    private final List<ComponentName> bluetoothServices = new ArrayList<>();
    private String fmPackage;
    private boolean started;
    private boolean registered;
    private boolean access;

    Sessions(Context context, Runnable update) {
        this.context = context.getApplicationContext();
        this.update = update;
        manager = this.context.getSystemService(MediaSessionManager.class);
        audio = this.context.getSystemService(AudioManager.class);
        listener = new ComponentName(this.context, SessionAccess.class);
    }

    void start() {
        if (started) return;
        started = true;
        SessionAccess.observe(accessChanged);
        discoverBluetoothServices();
        refresh();
    }

    void stop() {
        if (!started) return;
        started = false;
        SessionAccess.remove(accessChanged);
        release();
        bluetoothServices.clear();
    }

    void exclude(String packageName) {
        if (Objects.equals(fmPackage, packageName)) return;
        fmPackage = packageName;
        if (started) update.run();
    }

    boolean hasAccess() {
        return access;
    }

    private void refresh() {
        if (!started || manager == null) return;
        try {
            if (!registered) {
                manager.addOnActiveSessionsChangedListener(listChanged, listener, main);
                registered = true;
            }
            reconcile(manager.getActiveSessions(listener));
            access = true;
        } catch (SecurityException denied) {
            release();
        }
        update.run();
    }

    private void release() {
        access = false;
        if (registered) {
            manager.removeOnActiveSessionsChangedListener(listChanged);
            registered = false;
        }
        reconcile(Collections.emptyList());
    }

    private void reconcile(List<MediaController> controllers) {
        Map<MediaSession.Token, Observed> next = new LinkedHashMap<>();
        for (MediaController controller : controllers) {
            MediaSession.Token token = controller.getSessionToken();
            Observed existing = observed.remove(token);
            next.put(token, existing != null ? existing : new Observed(controller));
        }
        for (Observed old : observed.values()) {
            old.controller.unregisterCallback(old);
        }
        observed.clear();
        observed.putAll(next);
        reconcileBluetooth(controllers);
    }

    private final class Observed extends MediaController.Callback {
        final MediaController controller;
        int state;
        boolean fmMetadata;

        Observed(MediaController controller) {
            this.controller = controller;
            controller.registerCallback(this, main);
            state = stateOf(controller);
            rememberMetadata(controller.getMetadata());
        }

        @Override
        public void onPlaybackStateChanged(PlaybackState playback) {
            if (!isCurrent()) return;
            state = playback == null ? PlaybackState.STATE_NONE : playback.getState();
            update.run();
        }

        @Override
        public void onMetadataChanged(MediaMetadata metadata) {
            rememberMetadata(metadata);
            if (isCurrent()) update.run();
        }
        private void rememberMetadata(MediaMetadata metadata) {
            fmMetadata = metadata != null && Station.isFmUri(metadata.getDescription().getMediaUri());
        }

        @Override
        public void onSessionDestroyed() {
            if (isCurrent()) refresh();
        }

        private boolean isCurrent() {
            return started && observed.get(controller.getSessionToken()) == this;
        }
    }

    MediaController forPackage(String pkg){
        MediaController first = null;
        if (pkg == null) return null;
        for (Observed item : observed.values()) {
            if (!pkg.equals(item.controller.getPackageName())) continue;
            if (item.fmMetadata) return item.controller;
            if (first == null) first = item.controller;
        }
        return first;
    }
    MediaController selected() {
        Observed best = null;
        int bestPriority = 0;
        for (Observed candidate : observed.values()) {
            if (candidate.controller.getPackageName().equals(fmPackage) || candidate.controller.getPackageName().equals(context.getPackageName())) continue;
            int priority = priority(candidate.state);
            if (priority > bestPriority) {
                best = candidate;
                bestPriority = priority;
            }
        }
        return best == null ? null : best.controller;
    }

    static boolean playing(MediaController controller) {
        return stateOf(controller) == PlaybackState.STATE_PLAYING;
    }

    private static int stateOf(MediaController controller) {
        PlaybackState state = controller == null ? null : controller.getPlaybackState();
        return state == null ? PlaybackState.STATE_NONE : state.getState();
    }

    private static int priority(int state) {
        switch (state) {
            case PlaybackState.STATE_PLAYING:
                return 3;
            case PlaybackState.STATE_CONNECTING:
            case PlaybackState.STATE_BUFFERING:
            case PlaybackState.STATE_FAST_FORWARDING:
            case PlaybackState.STATE_REWINDING:
            case PlaybackState.STATE_SKIPPING_TO_NEXT:
            case PlaybackState.STATE_SKIPPING_TO_PREVIOUS:
            case PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM:
                return 2;
            case PlaybackState.STATE_PAUSED:
                return 1;
            default:
                return 0;
        }
    }

    boolean restore(String packageName) {
        if (!started || !access || packageName == null || packageName.equals(fmPackage)
                || audio == null || audio.getMode() != AudioManager.MODE_NORMAL || audio.isMusicActive()) {
            return false;
        }
        try {
            MediaController target = null;
            // Recheck live state; a newly started source may beat its queued list callback.
            for (MediaController controller : manager.getActiveSessions(listener)) {
                PlaybackState state = controller.getPlaybackState();
                if (state == null) continue;
                if (priority(state.getState()) >= 2) return false;
                if (target == null && packageName.equals(controller.getPackageName())
                        && (state.getState() == PlaybackState.STATE_PAUSED
                        || state.getState() == PlaybackState.STATE_STOPPED)
                        && (state.getActions() & PlaybackState.ACTION_PLAY) != 0) {
                    target = controller;
                }
            }
            if (target == null) return false;
            target.getTransportControls().play();
            return true;
        } catch (SecurityException denied) {
            release();
            update.run();
            return false;
        }
    }

    boolean bluetooth(MediaController controller) {
        if (controller == null) return false;
        for (MediaBrowser browser : bluetoothBrowsers.values()) {
            if (browser.isConnected() && browser.getSessionToken().equals(controller.getSessionToken())) {
                return true;
            }
        }
        return false;
    }

    private void discoverBluetoothServices() {
        Intent browse = new Intent(MediaBrowserService.SERVICE_INTERFACE);
        for (ResolveInfo resolved : context.getPackageManager().queryIntentServices(browse, 0)) {
            ServiceInfo service = resolved.serviceInfo;
            if (service == null || !service.exported || service.applicationInfo == null) continue;
            int system = ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP;
            if ((service.applicationInfo.flags & system) == 0) continue;
            // These AOSP AVRCP browser services publish the A2DP sink's own session token.
            if ("com.android.bluetooth.avrcpcontroller.BluetoothMediaBrowserService".equals(service.name)
                    || "com.android.bluetooth.a2dpsink.mbs.A2dpMediaBrowserService".equals(service.name)
                    || "com.google.android.a2dpsink.mbs.A2dpMediaBrowserService".equals(service.name)) {
                bluetoothServices.add(new ComponentName(service.packageName, service.name));
            }
        }
    }

    private void reconcileBluetooth(List<MediaController> controllers) {
        List<ComponentName> active = new ArrayList<>();
        for (ComponentName service : bluetoothServices) {
            for (MediaController controller : controllers) {
                if (service.getPackageName().equals(controller.getPackageName())) {
                    active.add(service);
                    break;
                }
            }
        }
        Iterator<Map.Entry<ComponentName, MediaBrowser>> iterator = bluetoothBrowsers.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<ComponentName, MediaBrowser> entry = iterator.next();
            if (!active.contains(entry.getKey())) {
                entry.getValue().disconnect();
                iterator.remove();
            }
        }
        for (ComponentName service : active) {
            if (bluetoothBrowsers.containsKey(service)) continue;
            MediaBrowser browser = new MediaBrowser(context, service, new MediaBrowser.ConnectionCallback() {
                @Override public void onConnected() { if (started) update.run(); }
                @Override public void onConnectionSuspended() { if (started) update.run(); }
                @Override public void onConnectionFailed() { if (started) update.run(); }
            }, null);
            bluetoothBrowsers.put(service, browser);
            try {
                browser.connect();
            } catch (SecurityException denied) {
                browser.disconnect();
            }
        }
    }
}
