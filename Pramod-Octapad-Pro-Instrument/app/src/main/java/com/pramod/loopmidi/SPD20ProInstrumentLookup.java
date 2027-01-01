package com.pramod.loopmidi;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class SPD20ProInstrumentLookup {
    private static final int FORMAT_VERSION = 1;
    private static final int EXPECTED_ENTRY_COUNT = 914;
    private static final int MAX_LOOKUP_BYTES = 512 * 1024;
    private static final List<String> SERIES_ORDER = Collections.unmodifiableList(Arrays.asList(
            "BD", "SN", "TM", "HH", "HC", "CR", "LT", "IN",
            "WR", "EA", "OC", "ML", "AN", "DC", "ES", "NT"));
    private static final Map<String, Integer> EXPECTED_SERIES_COUNTS;

    static {
        HashMap<String, Integer> counts = new HashMap<>();
        counts.put("BD", 55);
        counts.put("SN", 104);
        counts.put("TM", 58);
        counts.put("HH", 33);
        counts.put("HC", 20);
        counts.put("CR", 43);
        counts.put("LT", 111);
        counts.put("IN", 139);
        counts.put("WR", 44);
        counts.put("EA", 55);
        counts.put("OC", 33);
        counts.put("ML", 59);
        counts.put("AN", 19);
        counts.put("DC", 51);
        counts.put("ES", 57);
        counts.put("NT", 32);
        EXPECTED_SERIES_COUNTS = Collections.unmodifiableMap(counts);
    }

    static final class Entry {
        final String seriesCode;
        final int seriesIndex0;
        final int seriesIndex1;
        final int globalIndex0;
        final int globalIndex1;
        final String proCode;
        final String legacyCode;
        final String name;
        final String normalizedName;

        Entry(String seriesCode, int seriesIndex0, int seriesIndex1, int globalIndex0,
                int globalIndex1, String proCode, String legacyCode, String name,
                String normalizedName) {
            this.seriesCode = seriesCode;
            this.seriesIndex0 = seriesIndex0;
            this.seriesIndex1 = seriesIndex1;
            this.globalIndex0 = globalIndex0;
            this.globalIndex1 = globalIndex1;
            this.proCode = proCode;
            this.legacyCode = legacyCode;
            this.name = name;
            this.normalizedName = normalizedName;
        }
    }

    private SPD20ProInstrumentLookup() {}

    static List<Entry> load(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int total = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            total += count;
            if (total > MAX_LOOKUP_BYTES) {
                throw new IOException("The SPD-20 Pro lookup table is unexpectedly large: "
                        + "read " + total + " bytes, maximum is "
                        + MAX_LOOKUP_BYTES + " bytes.");
            }
            output.write(buffer, 0, count);
        }

        try {
            JSONObject root = new JSONObject(
                    new String(output.toByteArray(), StandardCharsets.UTF_8));
            int formatVersion = root.getInt("formatVersion");
            if (formatVersion != FORMAT_VERSION) {
                throw new IOException("Unsupported SPD-20 Pro lookup table version: found "
                        + formatVersion + ", expected " + FORMAT_VERSION + ".");
            }
            JSONArray seriesOrder = root.getJSONArray("seriesOrder");
            if (seriesOrder.length() != SERIES_ORDER.size()) {
                throw new IOException("The SPD-20 Pro lookup table has an invalid series order: "
                        + "found " + seriesOrder.length() + " series, expected "
                        + SERIES_ORDER.size() + ".");
            }
            for (int i = 0; i < SERIES_ORDER.size(); i++) {
                if (!SERIES_ORDER.get(i).equals(seriesOrder.getString(i))) {
                    throw new IOException("The SPD-20 Pro lookup table has an invalid series "
                            + "order at index " + i + ": found "
                            + seriesOrder.getString(i) + ", expected "
                            + SERIES_ORDER.get(i) + ".");
                }
            }
            JSONArray entries = root.getJSONArray("entries");
            if (entries.length() != EXPECTED_ENTRY_COUNT) {
                throw new IOException("The SPD-20 Pro lookup table has an invalid entry count: "
                        + "found " + entries.length() + ", expected "
                        + EXPECTED_ENTRY_COUNT + ".");
            }
            ArrayList<Entry> result = new ArrayList<>(entries.length());
            HashMap<String, Integer> nextSeriesIndex = new HashMap<>();
            Entry off = readEntry(entries.getJSONObject(0));
            if (!"OFF".equals(off.seriesCode) || !"OFF".equals(off.proCode)
                    || off.seriesIndex0 != 0 || off.seriesIndex1 != 0
                    || off.globalIndex0 != -1 || off.globalIndex1 != 0) {
                throw new IOException("The SPD-20 Pro lookup table has an invalid OFF entry: "
                        + "seriesCode=" + off.seriesCode + ", proCode=" + off.proCode
                        + ", seriesIndex0=" + off.seriesIndex0 + ", seriesIndex1="
                        + off.seriesIndex1 + ", globalIndex0=" + off.globalIndex0
                        + ", globalIndex1=" + off.globalIndex1 + ".");
            }
            result.add(off);

            int globalIndex0 = 0;
            int seriesOrderIndex = 0;
            for (int i = 1; i < entries.length(); i++) {
                Entry entry = readEntry(entries.getJSONObject(i));
                Integer expectedCount = EXPECTED_SERIES_COUNTS.get(entry.seriesCode);
                if (expectedCount == null) {
                    throw new IOException("Unknown SPD-20 Pro series in lookup table at row "
                            + i + ": " + entry.seriesCode + ".");
                }
                while (seriesOrderIndex < SERIES_ORDER.size()
                        && isSeriesComplete(
                                SERIES_ORDER.get(seriesOrderIndex), nextSeriesIndex)) {
                    seriesOrderIndex++;
                }
                if (seriesOrderIndex >= SERIES_ORDER.size()
                        || !SERIES_ORDER.get(seriesOrderIndex).equals(entry.seriesCode)) {
                    String expectedSeries = seriesOrderIndex < SERIES_ORDER.size()
                            ? SERIES_ORDER.get(seriesOrderIndex) : "end of table";
                    throw new IOException("The SPD-20 Pro lookup table is not in series order "
                            + "at row " + i + ": found " + entry.seriesCode
                            + ", expected " + expectedSeries + ".");
                }
                int expectedSeriesIndex0 = nextSeriesIndex.containsKey(entry.seriesCode)
                        ? nextSeriesIndex.get(entry.seriesCode) : 0;
                String expectedProCode = entry.seriesCode
                        + String.format(Locale.US, "%03d", expectedSeriesIndex0 + 1);
                String expectedNormalizedName = normalize(entry.name);
                if (entry.seriesIndex0 != expectedSeriesIndex0
                        || entry.seriesIndex1 != expectedSeriesIndex0 + 1
                        || entry.globalIndex0 != globalIndex0
                        || entry.globalIndex1 != globalIndex0 + 1
                        || !entry.proCode.equals(expectedProCode)
                        || !entry.normalizedName.equals(expectedNormalizedName)) {
                    throw new IOException("Invalid lookup row " + i + " for "
                            + entry.proCode + ": expected seriesIndex0="
                            + expectedSeriesIndex0 + ", seriesIndex1="
                            + (expectedSeriesIndex0 + 1) + ", globalIndex0="
                            + globalIndex0 + ", globalIndex1=" + (globalIndex0 + 1)
                            + ", proCode=" + expectedProCode + ", normalizedName="
                            + expectedNormalizedName + "; found seriesIndex0="
                            + entry.seriesIndex0 + ", seriesIndex1=" + entry.seriesIndex1
                            + ", globalIndex0=" + entry.globalIndex0 + ", globalIndex1="
                            + entry.globalIndex1 + ", proCode=" + entry.proCode
                            + ", normalizedName=" + entry.normalizedName + ".");
                }
                nextSeriesIndex.put(entry.seriesCode, expectedSeriesIndex0 + 1);
                globalIndex0++;
                result.add(entry);
            }
            if (!nextSeriesIndex.equals(EXPECTED_SERIES_COUNTS)) {
                throw new IOException("The SPD-20 Pro lookup table is missing series entries: "
                        + "found " + nextSeriesIndex + ", expected "
                        + EXPECTED_SERIES_COUNTS + ".");
            }
            return Collections.unmodifiableList(result);
        } catch (JSONException error) {
            throw new IOException("Could not parse the SPD-20 Pro lookup table: "
                    + error.getMessage(), error);
        }
    }

    static boolean isSeriesComplete(String seriesCode, Map<String, Integer> seriesCounts) {
        Integer actualCount = seriesCounts.get(seriesCode);
        Integer expectedCount = EXPECTED_SERIES_COUNTS.get(seriesCode);
        return actualCount != null && expectedCount != null
                && actualCount.intValue() == expectedCount.intValue();
    }

    private static Entry readEntry(JSONObject value) throws JSONException {
        return new Entry(value.getString("seriesCode"),
                value.getInt("seriesIndex0"), value.getInt("seriesIndex1"),
                value.getInt("globalIndex0"), value.getInt("globalIndex1"),
                value.getString("proCode"),
                value.isNull("legacyCode") ? null : value.getString("legacyCode"),
                value.getString("name"), value.getString("normalizedName"));
    }

    private static String normalize(String value) {
        StringBuilder result = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char character = Character.toLowerCase(value.charAt(i));
            if (Character.isLetterOrDigit(character)) result.append(character);
        }
        return result.toString();
    }
}
