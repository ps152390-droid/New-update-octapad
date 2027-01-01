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

        Match(String seriesCode, String seriesName, int index, T sound) {
            this.seriesCode = seriesCode;
            this.seriesName = seriesName;
            this.index = index;
            this.sound = sound;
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
            Map<String, ? extends List<T>> series, Function<T, String> soundName)
            throws IOException {
        validateSeries(series);
        if (instrumentName != null) {
            String normalizedName = normalize(instrumentName);
            if (!normalizedName.isEmpty()) {
                for (SeriesGroup group : SERIES_GROUPS) {
                    for (String folder : group.folders) {
                        String seriesName = "SPD20_PRO_" + folder;
                        List<T> sounds = series.get(seriesName);
                        if (sounds == null) continue;
                        for (int index = 0; index < sounds.size(); index++) {
                            if (normalizedName.equals(normalize(soundName.apply(sounds.get(index))))) {
                                return new Match<>(group.code, seriesName, index + 1,
                                        sounds.get(index));
                            }
                        }
                    }
                }
            }
        }
        if (instrumentId <= 0) return null;

        int remainingIndex = instrumentId - 1;
        for (SeriesGroup group : SERIES_GROUPS) {
            for (String folder : group.folders) {
                String seriesName = "SPD20_PRO_" + folder;
                List<T> sounds = series.get(seriesName);
                if (sounds == null) continue;
                if (remainingIndex < sounds.size()) {
                    return new Match<>(group.code, seriesName, remainingIndex + 1,
                            sounds.get(remainingIndex));
                }
                remainingIndex -= sounds.size();
            }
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
            char character = normalized.charAt(i);
            if (character != '_' && !Character.isWhitespace(character)) {
                result.append(Character.toLowerCase(character));
            }
        }
        return result.toString();
    }
}
