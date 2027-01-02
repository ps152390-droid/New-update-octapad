package com.pramod.loopmidi;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class SPD20ProBackupSoundMapperTest {
    @Test
    public void resolvesGlobalIdOnlyThroughExactLegacyOrProCode() throws Exception {
        Map<String, List<String>> sounds = oneSoundPerSeries();
        sounds.put("SPD20_PRO_20 pro B", Arrays.asList("01-b01.wav"));
        sounds.put("SPD20_PRO_20 pro S", Arrays.asList("SN001.wav"));

        SPD20ProBackupSoundMapper.Match<String> firstBd =
                SPD20ProBackupSoundMapper.resolve(1, lookupRows(), sounds, sound -> sound);
        SPD20ProBackupSoundMapper.Match<String> firstSn =
                SPD20ProBackupSoundMapper.resolve(56, lookupRows(), sounds, sound -> sound);

        assertEquals("BD", firstBd.seriesCode);
        assertEquals("BD001", firstBd.matchedTableCode);
        assertEquals("EXACT_CODE", firstBd.matchType);
        assertEquals("01-b01.wav", firstBd.sound);
        assertEquals("SN", firstSn.seriesCode);
        assertEquals("SN001", firstSn.matchedTableCode);
        assertEquals("EXACT_CODE", firstSn.matchType);
        assertEquals("SN001.wav", firstSn.sound);
    }

    @Test
    public void doesNotUseInstrumentNameOrPartialCodeWhenNoExactTokenExists() throws Exception {
        Map<String, List<String>> sounds = oneSoundPerSeries();
        sounds.put("SPD20_PRO_20 pro B", Arrays.asList("Dry Kick.wav", "01-b010.wav"));

        SPD20ProBackupSoundMapper.Match<String> unresolved =
                SPD20ProBackupSoundMapper.resolve(1, lookupRows(), sounds, sound -> sound);

        assertNull(unresolved.sound);
        assertEquals("BD001", unresolved.matchedTableCode);
        assertEquals("NO_EXACT_CODE_MATCH", unresolved.matchType);
    }

    @Test
    public void prefersCanonicalBdFolderWhenAliasHasSameCode() throws Exception {
        Map<String, List<String>> sounds = oneSoundPerSeries();
        sounds.put("SPD20_PRO_20 pro B", Arrays.asList("01-B01.wav"));
        sounds.put("SPD20_PRO_20 pro kick b", Arrays.asList("alternate-B01.wav"));

        SPD20ProBackupSoundMapper.Match<String> resolved =
                SPD20ProBackupSoundMapper.resolve(1, lookupRows(), sounds, sound -> sound);

        assertEquals("01-B01.wav", resolved.sound);
        assertEquals("SPD20_PRO_20 pro B", resolved.seriesName);
        assertEquals("EXACT_CODE", resolved.matchType);
    }

    @Test
    public void resolvesEveryBdProCodeFromCanonicalFolderDespiteDuplicateAlias() throws Exception {
        Map<String, List<String>> sounds = oneSoundPerSeries();
        ArrayList<SPD20ProInstrumentLookup.Entry> lookup = new ArrayList<>();
        lookup.add(new SPD20ProInstrumentLookup.Entry(
                "OFF", 0, 0, -1, 0, "OFF", null, "OFF", "off"));
        ArrayList<String> canonical = new ArrayList<>();
        ArrayList<String> alias = new ArrayList<>();
        for (int index = 0; index < 55; index++) {
            String code = String.format(java.util.Locale.US, "BD%03d", index + 1);
            lookup.add(new SPD20ProInstrumentLookup.Entry(
                    "BD", index, index + 1, index, index + 1, code, null,
                    "Kick " + (index + 1), "kick" + (index + 1)));
            canonical.add(code + " Kick.wav");
            alias.add(code + " Kick alias.wav");
        }
        sounds.put("SPD20_PRO_20 pro B", canonical);
        sounds.put("SPD20_PRO_20 pro kick b", alias);

        for (int instrumentId = 1; instrumentId <= 55; instrumentId++) {
            SPD20ProBackupSoundMapper.Match<String> match =
                    SPD20ProBackupSoundMapper.resolve(
                            instrumentId, lookup, sounds, sound -> sound);
            assertEquals("BD", match.seriesCode);
            assertEquals(String.format(java.util.Locale.US, "BD%03d", instrumentId),
                    match.matchedTableCode);
            assertEquals("SPD20_PRO_20 pro B", match.seriesName);
            assertEquals(String.format(java.util.Locale.US, "BD%03d Kick.wav", instrumentId),
                    match.sound);
        }
    }

    @Test
    public void leavesOffAndOutOfTableIdsUnassignedWithoutFallback() throws Exception {
        Map<String, List<String>> sounds = oneSoundPerSeries();
        SPD20ProBackupSoundMapper.Match<String> off =
                SPD20ProBackupSoundMapper.resolve(0, lookupRows(), sounds, sound -> sound);
        assertEquals("OFF", off.matchedTableCode);
        assertEquals("OFF", off.matchType);
        assertNull(off.sound);

        SPD20ProBackupSoundMapper.Match<String> unmapped =
                SPD20ProBackupSoundMapper.resolve(933, lookupRows(), sounds, sound -> sound);
        assertEquals("UNMAPPED_ID", unmapped.matchType);
        assertEquals("none", unmapped.matchedTableCode);
        assertNull(unmapped.sound);
    }

    @Test
    public void leavesOffPadsSilentEvenWhenSeriesAssetsAreUnavailable() throws Exception {
        SPD20ProBackupSoundMapper.Match<String> off =
                SPD20ProBackupSoundMapper.resolve(0, lookupRows(),
                        new HashMap<>(), sound -> sound);

        assertEquals("OFF", off.matchType);
        assertNull(off.sound);
    }

    @Test
    public void resolvesAssignedSoundWithoutRequiringGuessedLayerByte() throws Exception {
        Map<String, List<String>> sounds = oneSoundPerSeries();
        sounds.put("SPD20_PRO_20 pro B", Arrays.asList("BD001 Kick.wav"));
        SPD20ProBackupSoundMapper.Match<String> assigned =
                SPD20ProBackupSoundMapper.resolve(1, lookupRows(),
                        sounds, sound -> sound);

        assertEquals("BD", assigned.seriesCode);
        assertEquals("EXACT_CODE", assigned.matchType);
        assertEquals("BD001 Kick.wav", assigned.sound);
    }

    @Test
    public void silencesBankBPlaceholderCr001ButKeepsExplicitCr001InBankA()
            throws Exception {
        Map<String, List<String>> sounds = oneSoundPerSeries();
        sounds.put("SPD20_PRO_20 pro C", Arrays.asList("CR001 Crash.wav"));

        SPD20ProBackupSoundMapper.Match<String> bankB =
                SPD20ProBackupSoundMapper.resolve(
                        271, true, lookupRows(), sounds, sound -> sound);
        SPD20ProBackupSoundMapper.Match<String> bankA =
                SPD20ProBackupSoundMapper.resolve(
                        271, false, lookupRows(), sounds, sound -> sound);

        assertEquals("OFF", bankB.matchType);
        assertNull(bankB.sound);
        assertEquals("CR", bankA.seriesCode);
        assertEquals("CR001 Crash.wav", bankA.sound);
    }

    private static List<SPD20ProInstrumentLookup.Entry> lookupRows() {
        return Arrays.asList(
                new SPD20ProInstrumentLookup.Entry(
                        "OFF", 0, 0, -1, 0, "OFF", null, "OFF", "off"),
                new SPD20ProInstrumentLookup.Entry(
                        "BD", 0, 1, 0, 1, "BD001", "b01", "Dry Kick", "drykick"),
                new SPD20ProInstrumentLookup.Entry(
                        "CR", 0, 1, 270, 271, "CR001", null, "Bright C1", "brightc1"),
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
