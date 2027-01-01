package com.pramod.loopmidi;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class SPD20ProBackupSoundMapperTest {
    @Test
    public void resolvesIdsBySeriesCountsIncludingBothBdFolders() throws Exception {
        Map<String, List<String>> sounds = oneSoundPerSeries();

        SPD20ProBackupSoundMapper.Match<String> firstBd =
                SPD20ProBackupSoundMapper.resolve(null, 1, emptyLookup(), sounds,
                        sound -> sound);
        SPD20ProBackupSoundMapper.Match<String> secondBdFolder =
                SPD20ProBackupSoundMapper.resolve(null, 2, emptyLookup(), sounds,
                        sound -> sound);
        SPD20ProBackupSoundMapper.Match<String> firstSn =
                SPD20ProBackupSoundMapper.resolve(null, 3, emptyLookup(), sounds,
                        sound -> sound);

        assertEquals("BD", firstBd.seriesCode);
        assertEquals("SPD20_PRO_20 pro B", firstBd.seriesName);
        assertEquals("SPD20_PRO_20 pro kick b", secondBdFolder.seriesName);
        assertEquals("SN", firstSn.seriesCode);
    }

    @Test
    public void resolvesExactNameAfterCaseSpaceAndUnderscoreNormalization() throws Exception {
        Map<String, List<String>> sounds = oneSoundPerSeries();
        sounds.put("SPD20_PRO_20 pro B", Arrays.asList("BD_001  Kick.WAV"));

        SPD20ProBackupSoundMapper.Match<String> match =
                SPD20ProBackupSoundMapper.resolve("bd 001_kick.wav", 2, emptyLookup(), sounds,
                        sound -> sound);

        assertNotNull(match);
        assertEquals("BD", match.seriesCode);
        assertEquals(1, match.index);
        assertEquals("BD_001  Kick.WAV", match.sound);
        assertEquals("WAV_NAME", match.matchType);
        assertEquals("bd001kick", match.normalizedWav);
    }

    @Test
    public void resolvesNameIgnoringSeriesCodeAndNumbering() throws Exception {
        Map<String, List<String>> sounds = oneSoundPerSeries();
        sounds.put("SPD20_PRO_20 pro B",
                Arrays.asList("01-BD001_Dry-Kick.wav"));

        SPD20ProBackupSoundMapper.Match<String> match =
                SPD20ProBackupSoundMapper.resolve("SPD-20 Pro BD-001 Dry Kick", 2,
                        emptyLookup(), sounds, sound -> sound);

        assertNotNull(match);
        assertEquals("BD", match.seriesCode);
        assertEquals(1, match.index);
        assertEquals("WAV_NAME", match.matchType);
        assertEquals("01bd001drykick", match.normalizedWav);
    }

    @Test
    public void resolvesGlobalTableIndexAndLegacyCodeBeforeSeriesFallback() throws Exception {
        Map<String, List<String>> sounds = oneSoundPerSeries();
        sounds.put("SPD20_PRO_20 pro B", Arrays.asList("01-B01.wav"));
        sounds.put("SPD20_PRO_20 pro S", Arrays.asList("01-S01.wav"));

        SPD20ProBackupSoundMapper.Match<String> firstBd =
                SPD20ProBackupSoundMapper.resolve(null, 1, lookupRows(), sounds,
                        sound -> sound);
        SPD20ProBackupSoundMapper.Match<String> firstSn =
                SPD20ProBackupSoundMapper.resolve(null, 56, lookupRows(), sounds,
                        sound -> sound);

        assertEquals("BD", firstBd.seriesCode);
        assertEquals("BD001", firstBd.matchedTableCode);
        assertEquals("TABLE_INDEX", firstBd.matchType);
        assertEquals("01-B01.wav", firstBd.sound);
        assertEquals("SN", firstSn.seriesCode);
        assertEquals("SN001", firstSn.matchedTableCode);
        assertEquals("TABLE_INDEX", firstSn.matchType);
        assertEquals("01-S01.wav", firstSn.sound);

        SPD20ProBackupSoundMapper.Match<String> off =
                SPD20ProBackupSoundMapper.resolve(null, 0, lookupRows(), sounds,
                        sound -> sound);
        assertEquals("OFF", off.matchedTableCode);
        assertEquals("TABLE_INDEX", off.matchType);
        assertNull(off.sound);

        SPD20ProBackupSoundMapper.Match<String> unmapped =
                SPD20ProBackupSoundMapper.resolve(null, 2, lookupRows(), sounds,
                        sound -> sound);
        assertEquals("FALLBACK", unmapped.matchType);
        assertEquals("none", unmapped.matchedTableCode);
    }

    @Test
    public void marksIdBasedResolutionAsFallback() throws Exception {
        SPD20ProBackupSoundMapper.Match<String> match =
                SPD20ProBackupSoundMapper.resolve(null, 3, emptyLookup(),
                        oneSoundPerSeries(), sound -> sound);

        assertEquals("SN", match.seriesCode);
        assertEquals("FALLBACK", match.matchType);
        assertEquals("20pros", match.normalizedWav);
    }

    private static List<SPD20ProInstrumentLookup.Entry> emptyLookup() {
        return java.util.Collections.emptyList();
    }

    private static List<SPD20ProInstrumentLookup.Entry> lookupRows() {
        return Arrays.asList(
                new SPD20ProInstrumentLookup.Entry(
                        "OFF", 0, 0, -1, 0, "OFF", null, "OFF", "off"),
                new SPD20ProInstrumentLookup.Entry(
                        "BD", 0, 1, 0, 1, "BD001", "b01", "Dry Kick", "drykick"),
                new SPD20ProInstrumentLookup.Entry(
                        "SN", 0, 1, 55, 56, "SN001", null, "Mahogany S", "mahoganys"));
    }

    @Test
    public void assignsSourceKitsToOnlyUnoccupiedSlotsInAscendingOrder() {
        List<SPD20ProBackupParser.Kit> sourceKits = new ArrayList<>();
        for (int index = 0; index < 4; index++) {
            sourceKits.add(new SPD20ProBackupParser.Kit(index, "Kit " + index,
                    new SPD20ProBackupParser.Layer[8], new SPD20ProBackupParser.Layer[8]));
        }
        HashSet<Integer> occupied = new HashSet<>(Arrays.asList(26, 28));

        ArrayList<SPD20ProBackupSoundMapper.KitTarget> targets =
                SPD20ProBackupSoundMapper.assignEmptyKitTargets(sourceKits, occupied, 26, 29);

        assertEquals(2, targets.size());
        assertEquals(27, targets.get(0).kitNumber);
        assertEquals(sourceKits.get(0), targets.get(0).sourceKit);
        assertEquals(29, targets.get(1).kitNumber);
        assertEquals(sourceKits.get(1), targets.get(1).sourceKit);
    }

    private static Map<String, List<String>> oneSoundPerSeries() {
        Map<String, List<String>> sounds = new HashMap<>();
        String[] folders = {
                "20 pro B", "20 pro kick b", "20 pro S", "20 pro T", "20 pro h",
                "spd 20 pro H", "20 pro C", "20 pro L", "20 pro I", "20 pro F",
                "20 pro J", "20 pro O", "20 pro M", "20 pro A", "20 pro D",
                "20 pro E", "20 pro N"
        };
        for (String folder : folders) {
            sounds.put("SPD20_PRO_" + folder, new ArrayList<>(Arrays.asList(folder)));
        }
        return sounds;
    }
}
