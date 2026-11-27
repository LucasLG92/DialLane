package es.sintonia.inicio;

import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;

import java.util.LinkedHashSet;
import java.util.Set;

/** Android grants media-session discovery to an enabled notification listener. */
public final class SessionAccess extends NotificationListenerService {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Set<Runnable> observers = new LinkedHashSet<>();

    static void observe(Runnable observer) {
        observers.add(observer);
    }

    static void remove(Runnable observer) {
        observers.remove(observer);
    }

    private void accessChanged() {
        MAIN.post(() -> {
            for (Runnable observer : observers.toArray(new Runnable[0])) {
                observer.run();
            }
        });
    }

    @Override
    public void onListenerConnected() {
        accessChanged();
    }

    @Override
    public void onListenerDisconnected() {
        accessChanged();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        accessChanged();
    }
}
