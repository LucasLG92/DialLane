package es.sintonia.inicio;

import android.content.Context;
import android.util.Log;
import java.io.*;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/** Identities and licensed image references. Tuning information always comes from the receiver. */
final class StationDirectory {
    static final class Entry {
        final String country, name, region, logo, bundledArt, search;
        Entry(String country, String name, String region, String id, String art, String aliases) {
            this.country = country;
            this.name = name;
            this.region = region;
            logo = id;
            bundledArt = art;
            search = key(name + " " + region + " " + aliases);
        }
    }

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SEPARATORS = Pattern.compile("[^\\p{L}\\p{N}]+");
    static String key(String s) {
        String folded = Normalizer.normalize(s == null ? "" : s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return SEPARATORS.matcher(MARKS.matcher(folded).replaceAll("")).replaceAll("");
    }

    static final StationDirectory EMPTY = new StationDirectory();
    private static StationDirectory instance;
    final ArrayList<Entry> entries = new ArrayList<>();
    final Map<String,Map<String,Entry>> countries = new TreeMap<>();
    private final Map<String,Entry> names = new HashMap<>();
    private final Map<String,Map<Integer,Entry>> codes = new HashMap<>();
    private String deviceRegion = "";
    private String selected = "";

    static synchronized StationDirectory get(Context context) {
        if (instance == null) {
            StationDirectory directory = new StationDirectory();
            directory.load(context.getApplicationContext());
            instance = directory;
        }
        return instance;
    }

    private interface RowReader { void accept(String[] row); }

    private void read(Context context, String file, RowReader reader) {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(context.getAssets().open(file), "UTF-8"))) {
            for (String line; (line = in.readLine()) != null;) reader.accept(line.split("\t", -1));
        } catch (IOException e) {
            Log.e("DialLane", "Station directory: " + file, e);
        }
    }

    private void load(Context context) {
        Map<String,Entry> usById = new HashMap<>(), ukById = new HashMap<>();
        Map<Integer,Entry> esCodes = new HashMap<>(), usCodes = new HashMap<>();
        Map<Integer,Entry> ukCodes = new HashMap<>();
        codes.put("GB", ukCodes);
        codes.put("ES", esCodes);
        codes.put("US", usCodes);
        Map<String,String> spanishArt = new HashMap<>();
        read(context, "espana-art.tsv", r -> spanishArt.put(r[0] + "\t" + r[1] + "\t" + r[2], r[3]));
        read(context, "espana.tsv", r -> {
            String art = spanishArt.get(r[2] + "\t" + r[0] + "\t" + r[1]);
            Entry entry = new Entry("ES", r[0], r[1], r[2], art == null ? "" : art, r[3]);
            add(entry, r[3]);
            for (String code : r[4].split("\\|")) if (!code.isEmpty()) esCodes.put(Integer.parseInt(code, 16), entry);
        });
        read(context, "international.tsv", r -> {
            Entry entry = new Entry(r[0], r[2], "", r[1], r[4], r[3]);
            add(entry, r[3]);
            if (entry.country.equals("US")) usById.put(entry.logo, entry);
            if (entry.country.equals("GB")) ukById.put(entry.logo, entry);
        });
        read(context, "rds-gb.tsv", r -> {
            Entry entry = ukById.get(r[2]);
            if (entry != null && r[0].equals(entry.country)) ukCodes.put(Integer.parseInt(r[1],16), entry);
        });
        read(context, "rbds.tsv", r -> {
            Entry entry = usById.get(r[2]);
            if (entry != null && r[0].equals(entry.country)) usCodes.put(Integer.parseInt(r[1],16), entry);
        });
    }

    private void add(Entry entry, String aliases) {
        entries.add(entry);
        Map<String,Entry> regional = countries.get(entry.country);
        if (regional == null) {
            regional = new HashMap<>();
            countries.put(entry.country, regional);
        }
        index(key(entry.name), entry, regional);
        for (String alias : aliases.split("\\|")) index(key(alias), entry, regional);
    }

    private void index(String name, Entry entry, Map<String,Entry> regional) {
        if (name.isEmpty()) return;
        putUnique(names, name, entry);
        putUnique(regional, name, entry);
    }

    private static void putUnique(Map<String,Entry> index, String key, Entry entry) {
        if (!index.containsKey(key)) index.put(key, entry);
        else if (index.get(key) != entry) index.put(key, null);
    }

    String country() { return selected; }

    void selectCountry(Context context, String country) {
        selected = countries.containsKey(country) ? country : "";
        // An app language override does not change the head unit's region.
        deviceRegion = AppLanguage.systemRegion(context);
    }

    Entry byName(String name) {
        Map<String,Entry> index = selected.isEmpty() ? names : countries.get(selected);
        return index.get(key(name));
    }

    Entry identify(Station st) {
        if (st == null) return null;
        Entry named = byName(st.name);
        Map<Integer,Entry> regionalCodes = codes.get(selected.isEmpty() ? deviceRegion : selected);
        if (regionalCodes == null) return named;
        List<String> parts = st.uri.getPathSegments();
        String raw = parts.size() == 2 && "RDS_PI".equals(parts.get(0)) ? parts.get(1) : st.uri.getQueryParameter("RDS_PI");
        if (raw != null) try {
            long id = raw.startsWith("0x") || raw.startsWith("0X") ? Long.parseLong(raw.substring(2), 16) :
                    raw.matches("(?i)[a-f0-9]*[a-f][a-f0-9]*") ? Long.parseLong(raw, 16) : Long.parseLong(raw);
            if (id >= 0 && id <= 65535) {
                Entry identified = regionalCodes.get((int)id);
                if (identified != null) return identified;
            }
        } catch (NumberFormatException ignored) {}
        return named;
    }

    String display(Station st) {
        Entry entry = identify(st);
        return entry == null ? st.name : entry.name;
    }
}
