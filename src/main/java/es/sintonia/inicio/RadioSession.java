package es.sintonia.inicio;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.media.MediaBrowserService;
import android.text.TextUtils;
import android.util.SparseArray;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Map;

final class RadioSession {
    private static final String PLAY_RADIO = "android.car.intent.action.PLAY_BROADCASTRADIO";
    private static final String FOLDER_TYPE = "android.media.extra.EXTRA_BCRADIO_FOLDER_TYPE";
    private static final String BAND_NAME = "android.media.extra.EXTRA_BCRADIO_BAND_NAME_EN";
    private static final int PAGE_SIZE = 100;
    private static final class Folder {
        final String id;
        final boolean programs;
        final SparseArray<List<MediaBrowser.MediaItem>> pages = new SparseArray<>();
        int requested;
        boolean loading = true;
        Folder(String id, boolean programs) { this.id = id; this.programs = programs; }
    }

    private final Context context;
    private final Runnable update;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final LinkedHashMap<Uri, Station> catalog = new LinkedHashMap<>();
    private final Map<String, Folder> folders = new LinkedHashMap<>();
    private List<Station> available = Collections.emptyList();
    private boolean loadingRoot, listFailed;
    private Intent seekUp, seekDown;
    private final Map<Integer,Station> sought = new LinkedHashMap<>();
    private final HashSet<Integer> visited = new HashSet<>();
    private boolean sweeping, awaitingSeek;
    private int seekFrom, candidate, sweepOrigin;
    private String searchStatus = "";
    private final Runnable seekTimeout = this::seekTimedOut;
    private final Runnable settled = this::confirmSeek;

    private List<MediaBrowser.MediaItem> rootItems = Collections.emptyList();
    private MediaBrowser browser;
    private MediaController controller;
    private MediaMetadata liveMetadata;
    private PlaybackState liveState;
    private int generation;
    private int catalogRevision;
    private String fmFolder;
    private final LinkedHashMap<String, String> bands = new LinkedHashMap<>();
    private ComponentName service;
    private String selectedPackage;
    private boolean broadcastContract;
    private boolean browserSession;
    private MediaController.Callback playback;
    private final Runnable reconnect = this::openBrowser;

    RadioSession(Context context, Runnable update) {
        this.context = context;
        this.update = update;
    }

    void connect(ComponentName fmActivity) {
        disconnect();
        String pkg = fmActivity == null ? null : fmActivity.getPackageName();
        selectedPackage = pkg;
        List<ResolveInfo> candidates = services(PLAY_RADIO, pkg);
        broadcastContract = !candidates.isEmpty();
        if (candidates.isEmpty()) {
            if (pkg == null) {
                // Ordinary media browsers can be players, podcasts or streaming radio.
                // Only use an identified antenna service without an explicit selection.
                candidates = services(MediaBrowserService.SERVICE_INTERFACE, OpenRadioFm.PACKAGE);
                for (int i = candidates.size() - 1; i >= 0; i--) {
                    if (!OpenRadioFm.SERVICE.equals(component(candidates.get(i)))) candidates.remove(i);
                }
            } else {
                candidates = services(MediaBrowserService.SERVICE_INTERFACE, pkg);
            }
        }
        if (candidates.size() == 1) {
            service = component(candidates.get(0));
            if (OpenRadioFm.SERVICE.equals(service)) {
                seekUp = OpenRadioFm.seekIntent(context, true);
                seekDown = OpenRadioFm.seekIntent(context, false);
            }
            openBrowser();
        }
        update.run();
    }

    private static ComponentName component(ResolveInfo candidate) {
        return new ComponentName(candidate.serviceInfo.packageName, candidate.serviceInfo.name);
    }

    String packageName() {
        return service == null ? selectedPackage : service.getPackageName();
    }

    String providerDescription() {
        if (controller != null && !browserSession) return context.getString(R.string.ui_radio_session,controller.getPackageName());
        if (service != null) return service.flattenToShortString();
        return context.getString(R.string.ui_not_detected);
    }

    private void openBrowser() {
        if (service == null) return;
        final int attempt = ++generation;
        browser = new MediaBrowser(context, service, new MediaBrowser.ConnectionCallback() {
            @Override
            public void onConnected() {
                if (generation != attempt) return;
                MediaController remote = new MediaController(context, browser.getSessionToken());
                if (!service.getPackageName().equals(remote.getPackageName())) {
                    loseBrowser(attempt, false);
                    return;
                }
                attach(remote, true);
                subscribeRoot(attempt);
                update.run();
            }

            @Override public void onConnectionFailed() { loseBrowser(attempt, false); }
            @Override public void onConnectionSuspended() { loseBrowser(attempt, true); }
        }, null);
        try {
            browser.connect();
        } catch (SecurityException denied) {
            loseBrowser(attempt, false);
        }
    }

    /** An explicit OEM binding can expose a broadcast-radio session without a browsable service. */
    void syncActive(MediaController active) {
        if (browserSession) return;
        if (active != null && !active.getPackageName().equals(packageName())) active = null;
        if (active != null && !OpenRadioFm.SERVICE.equals(service)) {
            MediaMetadata metadata = controller != null && controller.getSessionToken().equals(active.getSessionToken())
                    ? liveMetadata : active.getMetadata();
            if (selectedPackage == null || metadata == null || !Station.isFmUri(metadata.getDescription().getMediaUri())) active = null;
        }
        if (active == null) {
            if (controller != null) detach();
        } else if (controller == null || !controller.getSessionToken().equals(active.getSessionToken())) {
            attach(active, false);
        }
    }

    private void attach(MediaController remote, boolean fromBrowser) {
        detach();
        controller = remote;
        browserSession = fromBrowser;
        playback = new MediaController.Callback() {
            @Override public void onMetadataChanged(MediaMetadata metadata) {
                if (playback != this) return;
                liveMetadata = metadata;
                observeSeek();
                update.run();
            }
            @Override public void onPlaybackStateChanged(PlaybackState state) {
                if (playback != this) return;
                liveState = state;
                update.run();
            }
            @Override public void onSessionDestroyed() {
                if (playback != this) return;
                if (browserSession) loseBrowser(generation, true);
                else {
                    detach();
                    update.run();
                }
            }
        };
        remote.registerCallback(playback, handler);
        liveMetadata = remote.getMetadata();
        liveState = remote.getPlaybackState();
    }

    private void detach() {
        cancelSearch();
        if (controller != null) controller.unregisterCallback(playback);
        playback = null;
        controller = null;
        browserSession = false;
        liveMetadata = null;
        liveState = null;
    }

    private List<ResolveInfo> services(String action, String packageName) {
        List<ResolveInfo> candidates = new ArrayList<>();
        Intent intent = new Intent(action).setPackage(packageName);
        for (ResolveInfo candidate : context.getPackageManager().queryIntentServices(intent, 0)) {
            if (candidate.serviceInfo != null && candidate.serviceInfo.exported
                    && (candidate.serviceInfo.permission == null || context.checkSelfPermission(
                    candidate.serviceInfo.permission) == PackageManager.PERMISSION_GRANTED)) {
                candidates.add(candidate);
            }
        }
        return candidates;
    }

    private void loseBrowser(int attempt, boolean retry) {
        if (generation != attempt) return;
        generation++;
        if (browserSession) detach();
        closeBrowser();
        if (retry) handler.postDelayed(reconnect, 1000);
        update.run();
    }

    void disconnect() {
        generation++;
        handler.removeCallbacks(reconnect);
        detach();
        closeBrowser();
        service = null;
        selectedPackage = null;
        seekUp = null;
        seekDown = null;
        sought.clear();
        available = Collections.emptyList();
        searchStatus = "";
        broadcastContract = false;
    }

    private void closeBrowser() {
        catalogRevision++;
        if (browser != null) {
            browser.disconnect();
            browser = null;
        }
        folders.clear();
        loadingRoot = false;
        listFailed = false;
        available = Collections.emptyList();
        fmFolder = null;
        bands.clear();
        rootItems = Collections.emptyList();
        catalog.clear();
    }

    private void subscribeRoot(int attempt) {
        loadingRoot = true;
        listFailed = false;
        int subscription = ++catalogRevision;
        browser.subscribe(browser.getRoot(), new MediaBrowser.SubscriptionCallback() {
            @Override public void onChildrenLoaded(String id, List<MediaBrowser.MediaItem> children) {
                if (generation == attempt && catalogRevision == subscription) loadRoot(children, attempt);
            }
            @Override public void onError(String id) {
                if (generation != attempt || catalogRevision != subscription) return;
                loadRoot(Collections.emptyList(), attempt);
                listFailed = true;
                update.run();
            }
        });
    }

    private void clearFolders() {
        for (Folder group : folders.values()) browser.unsubscribe(group.id);
        folders.clear();
    }

    void reloadPrograms() {
        if (browser == null || !browser.isConnected()) return;
        clearFolders();
        browser.unsubscribe(browser.getRoot());
        subscribeRoot(generation);
        update.run();
    }

    private void loadRoot(List<MediaBrowser.MediaItem> items, int attempt) {
        clearFolders();
        rootItems = items;
        fmFolder = null;
        bands.clear();
        loadingRoot = false;
        listFailed = false;
        for (MediaBrowser.MediaItem item : items) {
            String id = item.getMediaId();
            if (!item.isBrowsable() || id == null || id.equals(browser.getRoot())) continue;
            Bundle extras = item.getDescription().getExtras();
            Object tag = extras == null ? null : extras.get(FOLDER_TYPE);
            int type = tag instanceof Number ? ((Number) tag).intValue() : 0;
            if (type == 1 || type == 2 || (OpenRadioFm.SERVICE.equals(service) && "favorites".equals(id))) {
                folders.put(id, new Folder(id, type == 1));
            }
            if (type == 3 && item.isPlayable()) {
                CharSequence title = item.getDescription().getTitle();
                if (title != null) bands.put(title.toString(), id);
                if ("FM".equals(extras.getString(BAND_NAME))) fmFolder = id;
            }
        }
        for (Folder group : folders.values()) {
            if (Build.VERSION.SDK_INT >= 24) loadPage(group, 0, attempt);
            else subscribeWhole(group, attempt);
        }
        rebuildCatalog();
    }

    private void subscribeWhole(Folder group, int attempt) {
        browser.subscribe(group.id, new MediaBrowser.SubscriptionCallback() {
            @Override public void onChildrenLoaded(String id, List<MediaBrowser.MediaItem> items) {
                if (generation != attempt || folders.get(id) != group) return;
                group.pages.put(0, items);
                group.loading = false;
                rebuildCatalog();
            }
            @Override public void onError(String id) {
                if (generation == attempt && folders.get(id) == group) failed(group);
            }
        });
    }

    private void failed(Folder group) {
        group.loading = false;
        if (group.programs) listFailed = true;
        rebuildCatalog();
    }

    private void loadPage(Folder group, int page, int attempt) {
        group.requested = page;
        Bundle options = new Bundle();
        options.putInt(MediaBrowser.EXTRA_PAGE, page);
        options.putInt(MediaBrowser.EXTRA_PAGE_SIZE, PAGE_SIZE);
        browser.subscribe(group.id, options, new MediaBrowser.SubscriptionCallback() {
            @Override public void onChildrenLoaded(String parent, List<MediaBrowser.MediaItem> items, Bundle opts) {
                if (generation != attempt || folders.get(parent) != group) return;
                // Some services return the same whole list for every page.
                for (int i=0; i<page; i++) {
                    if (samePage(group.pages.get(i), items)) { items = Collections.emptyList(); break; }
                }
                group.pages.put(page, items);
                if (page == group.requested) {
                    group.loading = items.size() == PAGE_SIZE;
                    if (group.loading) loadPage(group, page + 1, attempt);
                }
                rebuildCatalog();
            }
            @Override public void onError(String parent, Bundle opts) {
                if (generation != attempt || folders.get(parent) != group) return;
                if (page == 0) {
                    browser.unsubscribe(parent);
                    subscribeWhole(group, attempt);
                } else failed(group);
            }
        });
    }

    private static boolean samePage(List<MediaBrowser.MediaItem> a, List<MediaBrowser.MediaItem> b) {
        if (a == null || a.size() != b.size() || a.isEmpty()) return false;
        for (int i=0; i<a.size(); i++) {
            if (!android.text.TextUtils.equals(a.get(i).getMediaId(), b.get(i).getMediaId())) return false;
        }
        return true;
    }

    private void rebuildCatalog() {
        catalog.clear();
        LinkedHashMap<String,Station> received = new LinkedHashMap<>();
        addStations(rootItems, null);
        for (Folder group : folders.values()) {
            for (int i=0; i<group.pages.size(); i++) {
                List<MediaBrowser.MediaItem> items = group.pages.get(i);
                if (items == null) break;
                addStations(items, group.programs ? received : null);
                if (items.size() != PAGE_SIZE) break;
            }
        }
        for (Station station : sought.values()) {
            String key = channelKey(station);
            if (!received.containsKey(key)) received.put(key, station);
        }
        ArrayList<Station> ordered = new ArrayList<>(received.values());
        Collections.sort(ordered, (first, second) -> {
            int a = first.kilohertz == 0 ? Integer.MAX_VALUE : first.kilohertz;
            int b = second.kilohertz == 0 ? Integer.MAX_VALUE : second.kilohertz;
            return a == b ? first.name.compareToIgnoreCase(second.name) : Integer.compare(a, b);
        });
        available = Collections.unmodifiableList(ordered);
        update.run();
    }

    private static String channelKey(Station station) {
        return station.kilohertz > 0 ? String.valueOf(station.kilohertz) : station.uri.toString();
    }

    private void addStations(List<MediaBrowser.MediaItem> items, Map<String,Station> received) {
        for (MediaBrowser.MediaItem item : items) {
            if (!item.isPlayable() || item.isBrowsable()) continue;
            Station station = station(item.getDescription());
            if (station == null && OpenRadioFm.SERVICE.equals(service)) station = OpenRadioFm.preset(item.getDescription());
            if (station == null) continue;
            if (received != null) received.put(channelKey(station), station);
            // Preserve program IDs in preference to preset IDs for the same selector.
            if (received != null || !catalog.containsKey(station.uri)) catalog.put(station.uri, station);
        }
    }

    List<Station> availableStations() { return available; }
    boolean offersPrograms() {
        for (Folder group : folders.values()) if (group.programs) return true;
        return false;
    }
    boolean loadingPrograms() {
        if (loadingRoot) return true;
        for (Folder group : folders.values()) if (group.programs && group.loading) return true;
        return false;
    }
    boolean listFailed() { return listFailed; }
    boolean canReload() { return browser != null && browser.isConnected(); }

    private Station station(MediaDescription description) {
        Uri uri = description.getMediaUri();
        if (!Station.isProgram(uri)) {
            return null;
        }
        CharSequence title = description.getTitle();
        Station station = new Station(TextUtils.isEmpty(title) ? "" : title.toString(),
                uri, description.getMediaId());
        if (!station.isFmProgram()) {
            return null;
        }
        return station.name.isEmpty()
                ? new Station(station.kilohertz == 0 ? context.getString(R.string.radio)
                : station.frequencyLabel() + " FM", uri, station.mediaId) : station;
    }

    List<Station> stations() {
        return new ArrayList<>(catalog.values());
    }

    MediaMetadata metadata() {
        if (liveMetadata == null) {
            return null;
        }
        MediaDescription description = liveMetadata.getDescription();
        Uri uri = description.getMediaUri();
        if (!Station.isProgram(uri) && OpenRadioFm.SERVICE.equals(service)) {
            return OpenRadioFm.current(description) != null ? liveMetadata : null;
        }
        return (Station.isProgram(uri) ? station(description) != null : hasFmCatalog())
                ? liveMetadata : null;
    }

    Station current() {
        MediaMetadata data = metadata();
        if (data == null) {
            return null;
        }
        MediaDescription description = data.getDescription();
        if (Station.isProgram(description.getMediaUri())) {
            return station(description);
        }

        if (OpenRadioFm.SERVICE.equals(service)) {
            Station tuned = OpenRadioFm.current(description);
            if (tuned != null) return tuned;
        }
        Station matched = null;
        boolean ambiguous = false;
        CharSequence title = description.getTitle();
        for (Station item : catalog.values()) {
            if (item.mediaId != null && item.mediaId.equals(description.getMediaId())) {
                return item;
            }
            if (!TextUtils.isEmpty(title) && item.name.contentEquals(title)) {
                if (matched != null && !matched.matches(item)) {
                    ambiguous = true;
                }
                matched = item;
            }
        }
        return ambiguous ? null : matched;
    }

    private boolean hasFmCatalog() {
        return fmFolder != null || !catalog.isEmpty();
    }

    boolean isPlaying() {
        return liveState != null && liveState.getState() == PlaybackState.STATE_PLAYING
                && (metadata() != null || (liveMetadata == null && (hasFmCatalog() || broadcastContract
                || OpenRadioFm.SERVICE.equals(service))));
    }

    boolean supports(long action) {
        if (controller == null || (!broadcastContract && !OpenRadioFm.SERVICE.equals(service)
                && metadata() == null && !hasFmCatalog())) {
            return false;
        }
        return liveState != null && (liveState.getActions() & action) != 0;
    }

    boolean hasBandSelection() {
        return !bands.isEmpty() && supports(PlaybackState.ACTION_PLAY_FROM_MEDIA_ID);
    }

    String[] bandNames() { return bands.keySet().toArray(new String[0]); }

    void band(String name) {
        if (hasBandSelection() && bands.containsKey(name)) {
            cancelSearch();
            controller.getTransportControls().playFromMediaId(bands.get(name), null);
        }
    }

    boolean connected() { return controller != null; }

    boolean canPlay() {
        if (controller == null) return service != null && broadcastContract;
        return supports(PlaybackState.ACTION_PLAY) || (browserSession && (fmFolder != null || broadcastContract)
                && supports(PlaybackState.ACTION_PLAY_FROM_MEDIA_ID));
    }

    boolean canSilence() {
        return supports(PlaybackState.ACTION_STOP) || supports(PlaybackState.ACTION_PAUSE);
    }

    boolean activate() {
        if (isPlaying()) return true;
        if (controller == null && service != null && broadcastContract) {
            // The public AAOS general-play intent also works without a browser session.
            try {
                return context.startService(new Intent(PLAY_RADIO).setComponent(service)) != null;
            } catch (SecurityException | IllegalStateException unavailable) {
                return false;
            }
        }
        if (fmFolder != null && (metadata() == null || !supports(PlaybackState.ACTION_PLAY))
                && supports(PlaybackState.ACTION_PLAY_FROM_MEDIA_ID)) {
            controller.getTransportControls().playFromMediaId(fmFolder, null);
        } else if (supports(PlaybackState.ACTION_PLAY)) {
            controller.getTransportControls().play();
        } else if (browserSession && broadcastContract && supports(PlaybackState.ACTION_PLAY_FROM_MEDIA_ID)) {
            controller.getTransportControls().playFromMediaId(browser.getRoot(), null);
        } else return false;
        return true;
    }

    boolean toggle() {
        cancelSearch();
        if (!isPlaying()) return activate();
        if (supports(PlaybackState.ACTION_STOP)) controller.getTransportControls().stop();
        else if (supports(PlaybackState.ACTION_PAUSE)) controller.getTransportControls().pause();
        else return false;
        return true;
    }

    boolean canStep(boolean forward) {
        return !awaitingSeek && (hardwareSeek(forward) || adjacentStation(forward) != null);
    }

    boolean step(boolean forward) {
        if (awaitingSeek) return false;
        if (hardwareSeek(forward)) {
            searchStatus = "";
            return issueSeek(forward);
        }
        Station next = adjacentStation(forward);
        return next != null && tune(next);
    }

    private Station adjacentStation(boolean forward) {
        Station live = current();
        int n = available.size();
        if (n == 0) return null;
        for (int i=0; i<n; i++) {
            if (!available.get(i).matches(live)) continue;
            int direction = forward ? 1 : -1;
            for (int distance=1; distance<n; distance++) {
                Station entry = available.get((i + distance * direction + n) % n);
                if (canTune(entry)) return entry;
            }
            return null;
        }
        // Manual tuning can leave the dial between programs. Find the nearest on the chosen side.
        int cursor = live == null ? 0 : live.kilohertz;
        Station wrap = null;
        for (int i=0; i<n; i++) {
            Station entry = available.get(forward ? i : n-1-i);
            if (!canTune(entry)) continue;
            if (wrap == null) wrap = entry;
            if (entry.kilohertz > 0 && (cursor == 0 || (forward ? entry.kilohertz > cursor : entry.kilohertz < cursor))) return entry;
        }
        return wrap;
    }

    private boolean canTune(Station station) {
        return supports(PlaybackState.ACTION_PLAY_FROM_URI)
                || (supports(PlaybackState.ACTION_PLAY_FROM_MEDIA_ID)
                && (station.mediaId != null || OpenRadioFm.SERVICE.equals(service)));
    }

    private boolean hardwareSeek(boolean forward) {
        return (forward ? seekUp : seekDown) != null;
    }
    boolean canSweep() { return hardwareSeek(true) && current() != null; }
    boolean searching() { return sweeping; }
    String searchStatus() { return searchStatus; }

    boolean startSweep() {
        if (!canSweep() || awaitingSeek) return false;
        sweepOrigin = current().kilohertz;
        sought.clear();
        visited.clear();
        sweeping = true;
        searchStatus = context.getString(R.string.ui_scanning_antenna);
        boolean started = issueSeek(true);
        rebuildCatalog();
        return started;
    }
    private boolean issueSeek(boolean forward) {
        Station current = current();
        seekFrom = current == null ? 0 : current.kilohertz;
        candidate = 0;
        awaitingSeek = true;
        try {
            context.sendBroadcast(forward ? seekUp : seekDown);
            handler.postDelayed(seekTimeout, 8000);
            update.run();
            return true;
        } catch (SecurityException unavailable) {
            finishSearch(context.getString(R.string.ui_seek_denied));
            return false;
        }
    }
    private void observeSeek() {
        Station live = current();
        if (!awaitingSeek || live == null || live.kilohertz == 0) return;
        if (live.kilohertz != candidate) {
            candidate = live.kilohertz;
            handler.removeCallbacks(settled);
            if (candidate != seekFrom) handler.postDelayed(settled, 750);
        }
    }
    private void confirmSeek() {
        Station live = current();
        if (!awaitingSeek || live == null || live.kilohertz != candidate || candidate == seekFrom) return;
        handler.removeCallbacks(seekTimeout);
        awaitingSeek = false;
        sought.put(live.kilohertz, live);
        if (sweeping) {
            if (live.kilohertz == sweepOrigin || !visited.add(live.kilohertz)) finishSearch(context.getString(R.string.ui_scan_complete));
            else issueSeek(true);
        }
        rebuildCatalog();
    }
    void cancelSearch() {
        handler.removeCallbacks(settled);
        handler.removeCallbacks(seekTimeout);
        if (sweeping) searchStatus = context.getString(R.string.ui_scan_stopped);
        sweeping = false;
        awaitingSeek = false;
        visited.clear();
    }
    private void seekTimedOut(){finishSearch(context.getString(R.string.ui_seek_timeout));}
    private void finishSearch(String status) {
        cancelSearch();
        searchStatus = status;
        update.run();
    }
    boolean tune(Station target) {
        if (target == null || !target.isFmProgram()) return false;
        cancelSearch();
        if (supports(PlaybackState.ACTION_PLAY_FROM_MEDIA_ID)) {
            if (OpenRadioFm.SERVICE.equals(service) && target.kilohertz != 0) {
                controller.getTransportControls().playFromMediaId("recent:" + target.kilohertz, null);
                return true;
            }
            if (target.mediaId != null && catalog.containsValue(target)) {
                controller.getTransportControls().playFromMediaId(target.mediaId, null);
                return true;
            }
            for (Station station : catalog.values()) {
                if (station.matches(target) && station.mediaId != null) {
                    controller.getTransportControls().playFromMediaId(station.mediaId, null);
                    return true;
                }
            }
        }
        if (supports(PlaybackState.ACTION_PLAY_FROM_URI)) {
            controller.getTransportControls().playFromUri(target.uri, null);
            return true;
        }
        return false;
    }
}
