package es.sintonia.inicio;

import android.app.LocaleManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

final class AppLanguage {
    private static final String KEY = "appLanguage";
    private static final String[] TAGS = {"", "en", "es", "fr", "de", "it", "pt"};

    private AppLanguage() {}

    static String[] choices(Context context) {
        return new String[]{context.getString(R.string.opt_system_language),
                "English", "Español", "Français", "Deutsch", "Italiano", "Português"};
    }

    static String systemRegion(Context context) {
        if (Build.VERSION.SDK_INT >= 33) return Platform.systemRegion(context);
        return context.getApplicationContext().getResources().getConfiguration().locale.getCountry();
    }

    static int selected(Context context) {
        String tag = Build.VERSION.SDK_INT >= 33 ? Platform.language(context)
                : preferences(context).getString(KEY, "");
        for (int i = 1; i < TAGS.length; i++) {
            if (TAGS[i].equals(tag)) return i;
        }
        return 0;
    }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("atajos", Context.MODE_PRIVATE);
    }

    static Context serviceContext(Context base) {
        String tag = Build.VERSION.SDK_INT >= 33 ? Platform.language(base)
                : preferences(base).getString(KEY,"");
        if (tag.isEmpty()) return base;
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(Locale.forLanguageTag(tag));
        return base.createConfigurationContext(config);
    }

    static void configure(MainActivity activity, Context base) {
        SharedPreferences prefs = preferences(base);
        String saved = prefs.getString(KEY, "");
        if (Build.VERSION.SDK_INT >= 33) {
            if (prefs.contains(KEY)) {
                // Import a pre-Android 13 selection once after a system upgrade.
                if (!saved.isEmpty() && Platform.language(base).isEmpty()) Platform.set(base, saved);
                prefs.edit().remove(KEY).apply();
            }
        } else if (!saved.isEmpty()) {
            Configuration override = new Configuration();
            override.setLocale(Locale.forLanguageTag(saved));
            activity.applyOverrideConfiguration(override);
        }
    }

    static void choose(MainActivity activity, int index) {
        if (selected(activity) == index) return;
        String tag = TAGS[index];
        if (Build.VERSION.SDK_INT >= 33) {
            Platform.set(activity, tag);
            // The effective locale may be unchanged when selecting the system default.
            activity.restyle();
        } else {
            SharedPreferences.Editor edit = preferences(activity).edit();
            if (tag.isEmpty()) edit.remove(KEY); else edit.putString(KEY, tag);
            edit.apply();
            activity.recreate();
        }
    }

    static void reset(MainActivity activity) {
        if (Build.VERSION.SDK_INT >= 33 && Platform.clearForReset(activity)) return;
        activity.recreate();
    }

    private static final class Platform {
        static String systemRegion(Context context) {
            LocaleList system = context.getSystemService(LocaleManager.class).getSystemLocales();
            return system.isEmpty() ? "" : system.get(0).getCountry();
        }

        static String language(Context context) {
            LocaleList locales = context.getSystemService(LocaleManager.class).getApplicationLocales();
            return locales.isEmpty() ? "" : locales.get(0).getLanguage();
        }

        static boolean clearForReset(Context context) {
            LocaleManager manager = context.getSystemService(LocaleManager.class);
            LocaleList selected = manager.getApplicationLocales();
            if (selected.isEmpty()) return false;
            LocaleList system = manager.getSystemLocales();
            // Android recreates the activity if removing the app locales changes
            // their combined order. Starting a second recreation races that update.
            boolean changesConfiguration = selected.size() > system.size();
            for (int i = 0; !changesConfiguration && i < selected.size(); i++) {
                changesConfiguration = !selected.get(i).equals(system.get(i));
            }
            manager.setApplicationLocales(LocaleList.getEmptyLocaleList());
            return changesConfiguration;
        }

        static void set(Context context, String tag) {
            context.getSystemService(LocaleManager.class).setApplicationLocales(LocaleList.forLanguageTags(tag));
        }
    }
}
