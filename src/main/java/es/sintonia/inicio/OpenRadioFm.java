package es.sintonia.inicio;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.MediaDescription;
import android.os.Bundle;
import android.text.TextUtils;

/** Data published by OpenRadioFM's RadioMediaService, scoped to that component. */
final class OpenRadioFm {
    static final String PACKAGE = "com.example.openradiofm";
    static final ComponentName SERVICE =
            new ComponentName(PACKAGE, PACKAGE + ".service.RadioMediaService");

    private OpenRadioFm() {}

    static Intent seekIntent(Context context, boolean up) {
        String action = up ? "customize/radio/seek_up" : "customize/radio/seek_down";
        Intent intent = new Intent(action).setPackage(PACKAGE);
        ComponentName receiver = new ComponentName(PACKAGE, PACKAGE + ".receiver.OemRadioWidgetReceiver");
        for (ResolveInfo match : context.getPackageManager().queryBroadcastReceivers(intent, 0)) {
            android.content.pm.ActivityInfo info = match.activityInfo;
            if (info != null && info.exported && receiver.equals(new ComponentName(info.packageName, info.name))
                    && (info.permission == null || context.checkSelfPermission(info.permission) == PackageManager.PERMISSION_GRANTED)) {
                return intent.setComponent(receiver);
            }
        }
        return null;
    }

    static Station preset(MediaDescription item) {
        Bundle extras = item.getExtras();
        if (extras == null || item.getMediaId() == null) return null;
        Object frequency = extras.get("freqKhz");
        if (!(frequency instanceof Integer) || !Station.isFm((Integer) frequency)) return null;
        return station(item.getTitle(), (Integer) frequency, item.getMediaId());
    }

    static Station current(MediaDescription item) {
        // RadioMediaService formats DISPLAY_SUBTITLE as MHz with one decimal, even with an RDS name.
        CharSequence subtitle = item.getSubtitle();
        if (subtitle == null || !subtitle.toString().matches("[0-9]{2,3}\\.[0-9]")) return null;
        int khz = Integer.parseInt(subtitle.toString().replace(".", "")) * 100;
        return Station.isFm(khz) ? station(item.getTitle(), khz, null) : null;
    }

    private static Station station(CharSequence title, int khz, String mediaId) {
        Station frequency = Station.manual("", khz);
        String name = TextUtils.isEmpty(title) ? frequency.bandLabel() : title.toString();
        return new Station(name, frequency.uri, mediaId);
    }
}
