package com.pramod.loopmidi;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

final class SPD20ProBackupSoundMapper {
    private static final SeriesGroup[] SERIES_GROUPS = {
            new SeriesGroup("BD", "20 pro B", "20 pro kick b"),
            new SeriesGroup("SN", "20 pro S"),
            new SeriesGroup("TM", "20 pro T"),
            new SeriesGroup("HH", "20 pro h"),
            new SeriesGroup("HC", "spd 20 pro H"),
            new SeriesGroup("CR", "20 pro C"),
            new SeriesGroup("LT", "20 pro L"),
            new SeriesGroup("IN", "20 pro I"),
            new SeriesGroup("WR", "20 pro F"),
            new SeriesGroup("EA", "20 pro J"),
            new SeriesGroup("OC", "20 pro O"),
            new SeriesGroup("ML", "20 pro M"),
            new SeriesGroup("AN", "20 pro A"),
            new SeriesGroup("DC", "20 pro D"),
            new SeriesGroup("ES", "20 pro E"),
            new SeriesGroup("NT", "20 pro N")
    };

    static final class Match<T> {
        final String seriesCode;
        final String seriesName;
        final int index;
        final T sound;
        final String matchType;
        final String normalizedWav;
        final String matchedTableCode;

        Match(String seriesCode, String seriesName, int index, T sound,
                String matchType, String normalizedWav, String matchedTableCode) {
            this.seriesCode = seriesCode;
            this.seriesName = seriesName;
            this.index = index;
            this.sound = sound;
            this.matchType = matchType;
            this.normalizedWav = normalizedWav;
            this.matchedTableCode = matchedTableCode;
        }
    }

    static final class KitTarget {
        final int kitNumber;
        final SPD20ProBackupParser.Kit sourceKit;

        KitTarget(int kitNumber, SPD20ProBackupParser.Kit sourceKit) {
            this.kitNumber = kitNumber;
            this.sourceKit = sourceKit;
        }
    }

    private static final class SeriesGroup {
        final String code;
        final String[] folders;

        SeriesGroup(String code, String... folders) {
            this.code = code;
            this.folders = folders;
        }
    }

    private SPD20ProBackupSoundMapper() {}

    static <T> Match<T> resolve(String instrumentName, int instrumentId,
            List<SPD20ProInstrumentLookup.Entry> lookup,
            Map<String, ? extends List<T>> series, Function<T, String> soundName)
            throws IOException {
        validateSeries(series);
        String normalizedRawName = normalize(instrumentName);
        if (!normalizedRawName.isEmpty()) {
            for (SeriesGroup group : SERIES_GROUPS) {
                for (String folder : group.folders) {
                    String seriesName = "SPD20_PRO_" + folder;
                    List<T> sounds = series.get(seriesName);
                    if (sounds == null) continue;
                    for (int index = 0; index < sounds.size(); index++) {
                        T sound = sounds.get(index);
                        String normalizedWav = normalize(soundName.apply(sound));
                        if (namesMatch(normalizedRawName, normalizedWav, group)) {
                            return wavNameMatch(group, seriesName, index + 1, sound,
                                    normalizedWav, lookup);
                        }
                    }
                }
            }
        }

        SPD20ProInstrumentLookup.Entry tableEntry = findByGlobalIndex(instrumentId, lookup);
        if (tableEntry != null) {
            if ("OFF".equals(tableEntry.seriesCode)) {
                return new Match<>("OFF", null, 0, null, "TABLE_INDEX", "off", "OFF");
            }
            Match<T> tableMatch = resolveTableEntry(tableEntry, series, soundName);
            if (tableMatch == null) {
                throw new IOException("No WAV found for SPD-20 Pro instrument "
                        + tableEntry.proCode + " (" + tableEntry.name + ").");
            }
            return tableMatch;
        }
        if (instrumentId <= 0) return null;

        int remainingIndex = instrumentId - 1;
        for (SeriesGroup group : SERIES_GROUPS) {
            for (String folder : group.folders) {
                String seriesName = "SPD20_PRO_" + folder;
                List<T> sounds = series.get(seriesName);
                if (sounds == null) continue;
                if (remainingIndex < sounds.size()) {
                    T sound = sounds.get(remainingIndex);
                    return new Match<>(group.code, seriesName, remainingIndex + 1, sound,
                            "FALLBACK", normalize(soundName.apply(sound)), "none");
                }
                remainingIndex -= sounds.size();
            }
        }
        return null;
    }

    private static SPD20ProInstrumentLookup.Entry findByGlobalIndex(int instrumentId,
            List<SPD20ProInstrumentLookup.Entry> lookup) {
        if (instrumentId < 0) return null;
        for (SPD20ProInstrumentLookup.Entry entry : lookup) {
            if (entry.globalIndex1 == instrumentId) return entry;
        }
        return null;
    }

    private static <T> Match<T> wavNameMatch(SeriesGroup group, String seriesName, int index,
            T sound, String normalizedWav, List<SPD20ProInstrumentLookup.Entry> lookup) {
        SPD20ProInstrumentLookup.Entry entry = findBySeriesIndex(group.code, index, lookup);
        return new Match<>(group.code, seriesName, index, sound, "WAV_NAME", normalizedWav,
                entry == null ? "none" : entry.proCode);
    }

    private static <T> Match<T> resolveTableEntry(
            SPD20ProInstrumentLookup.Entry entry, Map<String, ? extends List<T>> series,
            Function<T, String> soundName) throws IOException {
        SeriesGroup group = findSeriesGroup(entry.seriesCode);
        if (group == null) return null;
        for (String folder : group.folders) {
            String seriesName = "SPD20_PRO_" + folder;
            List<T> sounds = series.get(seriesName);
            if (sounds == null) continue;
            for (int index = 0; index < sounds.size(); index++) {
                T sound = sounds.get(index);
                String normalizedWav = normalize(soundName.apply(sound));
                if (namesMatch(entry.normalizedName, normalizedWav, group)
                        || containsCode(normalizedWav, entry.proCode)
                        || containsCode(normalizedWav, entry.legacyCode)) {
                    return new Match<>(group.code, seriesName, index + 1, sound,
                            "TABLE_INDEX", normalizedWav, entry.proCode);
                }
            }
        }
        String preferredSeriesName = "SPD20_PRO_" + group.folders[0];
        List<T> preferredSounds = series.get(preferredSeriesName);
        if (preferredSounds != null && entry.seriesIndex0 < preferredSounds.size()) {
            T sound = preferredSounds.get(entry.seriesIndex0);
            return new Match<>(group.code, preferredSeriesName, entry.seriesIndex1, sound,
                    "TABLE_INDEX", normalize(soundName.apply(sound)), entry.proCode);
        }
        return null;
    }

    private static boolean containsCode(String normalizedWav, String code) {
        if (code == null || code.isEmpty()) return false;
        String normalizedCode = normalize(code);
        return normalizedWav.equals(normalizedCode)
                || normalizedWav.startsWith(normalizedCode)
                || normalizedWav.endsWith(normalizedCode)
                || normalizedWav.contains(normalizedCode);
    }

    private static boolean namesMatch(String first, String second, SeriesGroup group) {
        if (first.equals(second)) return true;
        String firstCore = stripSeriesAndNumbering(first, group);
        String secondCore = stripSeriesAndNumbering(second, group);
        return firstCore.length() >= 3 && firstCore.equals(secondCore);
    }

    private static SPD20ProInstrumentLookup.Entry findBySeriesIndex(String seriesCode,
            int index, List<SPD20ProInstrumentLookup.Entry> lookup) {
        for (SPD20ProInstrumentLookup.Entry entry : lookup) {
            if (entry.seriesCode.equals(seriesCode) && entry.seriesIndex1 == index) {
                return entry;
            }
        }
        return null;
    }

    private static SeriesGroup findSeriesGroup(String seriesCode) {
        for (SeriesGroup group : SERIES_GROUPS) {
            if (group.code.equals(seriesCode)) return group;
        }
        return null;
    }

    static ArrayList<KitTarget> assignEmptyKitTargets(
            List<SPD20ProBackupParser.Kit> sourceKits, Set<Integer> occupiedKitNumbers,
            int firstKitNumber, int lastKitNumber) {
        ArrayList<KitTarget> targets = new ArrayList<>();
        int nextKitNumber = firstKitNumber;
        for (SPD20ProBackupParser.Kit sourceKit : sourceKits) {
            while (nextKitNumber <= lastKitNumber
                    && occupiedKitNumbers.contains(nextKitNumber)) {
                nextKitNumber++;
            }
            if (nextKitNumber > lastKitNumber) break;
            targets.add(new KitTarget(nextKitNumber, sourceKit));
            occupiedKitNumbers.add(nextKitNumber++);
        }
        return targets;
    }

    private static void validateSeries(Map<String, ? extends List<?>> series)
            throws IOException {
        for (SeriesGroup group : SERIES_GROUPS) {
            for (String folder : group.folders) {
                List<?> sounds = series.get("SPD20_PRO_" + folder);
                if (sounds == null || sounds.isEmpty()) {
                    throw new IOException("SPD-20 Pro series is missing or empty: "
                            + group.code + " (" + folder + ").");
                }
            }
        }
    }

    private static String normalize(String value) {
        if (value == null) return "";
        String normalized = value.trim();
        if (normalized.toLowerCase(java.util.Locale.US).endsWith(".wav")) {
            normalized = normalized.substring(0, normalized.length() - 4);
        }
        StringBuilder result = new StringBuilder(normalized.length());
        for (int i = 0; i < normalized.length(); i++) {
            char character = Character.toLowerCase(normalized.charAt(i));
            if (Character.isLetterOrDigit(character)) {
                result.append(Character.toLowerCase(character));
            }
        }
        return result.toString();
    }

    private static String stripSeriesAndNumbering(String value, SeriesGroup group) {
        String result = value;
        String[] prefixes = {"spd20pro", "20pro", normalize(group.code)};
        boolean changed;
        do {
            changed = false;
            for (String prefix : prefixes) {
                if (!prefix.isEmpty() && result.startsWith(prefix)) {
                    result = result.substring(prefix.length());
                    changed = true;
                }
            }
            int leadingDigits = 0;
            while (leadingDigits < result.length()
                    && Character.isDigit(result.charAt(leadingDigits))) {
                leadingDigits++;
            }
            if (leadingDigits > 0) {
                result = result.substring(leadingDigits);
                changed = true;
            }
            int trailingDigits = result.length();
            while (trailingDigits > 0
                    && Character.isDigit(result.charAt(trailingDigits - 1))) {
                trailingDigits--;
            }
            if (trailingDigits < result.length()) {
                result = result.substring(0, trailingDigits);
                changed = true;
            }
            for (String prefix : prefixes) {
                if (!prefix.isEmpty() && result.endsWith(prefix)) {
                    result = result.substring(0, result.length() - prefix.length());
                    changed = true;
                }
            }
        } while (changed && !result.isEmpty());
        return result;
    }
}
