package com.pramod.loopmidi;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SPD20ProBackupParserTest {
    private static final int KITS_OFFSET = 0xA38;
    private static final int KIT_SIZE = 0x8E0;
    private static final int REQUIRED_SIZE = KITS_OFFSET + 200 * KIT_SIZE;

    @Test
    public void parsesKitNamesAndBankLayerFieldsIncludingSignedPitch() throws Exception {
        byte[] data = new byte[REQUIRED_SIZE];
        putAscii(data, 0, "SPD20PBK");
        putAscii(data, 0x80, "SPD-20");
        putAscii(data, KITS_OFFSET, "Test Kit");

        int bankA = KITS_OFFSET + 0x220;
        putUnsignedShortLittleEndian(data, bankA, 0x0123);
        data[bankA + 15] = 14;
        data[bankA + 3] = 111;
        data[bankA + 18] = 80;
        data[bankA + 19] = (byte) -7;
        data[bankA + 21] = 75;
        data[bankA + 22] = 1;
        putAscii(data, KITS_OFFSET + 0x520 + 4, "Sample One");

        int bankB = KITS_OFFSET + 0x3A0;
        putUnsignedShortLittleEndian(data, bankB, 0x0134);
        data[bankB + 3] = 98;
        data[bankB + 18] = 60;
        data[bankB + 19] = 4;
        data[bankB + 21] = 45;

        SPD20ProBackupParser.Backup backup = SPD20ProBackupParser.parse(
                new ByteArrayInputStream(data));

        assertEquals("SPD-20", backup.model);
        assertEquals(200, backup.kits.size());
        SPD20ProBackupParser.Kit kit = backup.kits.get(0);
        assertEquals("Test Kit", kit.name);
        assertEquals(0x0123, kit.bankA[0].instrumentId);
        assertTrue(kit.bankA[0].enabled);
        assertEquals("Sample One", kit.bankA[0].instrumentName);
        assertEquals(111, kit.bankA[0].volume);
        assertEquals(80, kit.bankA[0].decay);
        assertEquals(-7, kit.bankA[0].pitchSemitones);
        assertEquals(75, kit.bankA[0].delayTimeMs);
        assertTrue(kit.bankA[0].delayEnabled);
        assertFalse(kit.bankA[0].amfxSendEnabled);
        assertEquals(0x0134, kit.bankB[0].instrumentId);
        assertFalse(kit.bankB[0].enabled);
        assertNull(kit.bankB[0].instrumentName);
        assertEquals(4, kit.bankB[0].pitchSemitones);
        assertFalse(kit.bankB[0].delayEnabled);
        assertFalse(kit.bankB[0].amfxSendEnabled);
    }

    @Test
    public void mapsBackupDecayAroundNormalCenterAndKeepsFxPerLayer() throws Exception {
        byte[] data = new byte[REQUIRED_SIZE];
        putAscii(data, 0, "SPD20PBK");
        putAscii(data, 0x80, "SPD-20");
        int bankA = KITS_OFFSET + 0x220;
        putUnsignedShortLittleEndian(data, bankA, 0x0123);
        data[bankA + 15] = 14;
        data[bankA + 18] = 100;
        data[bankA + 22] = 1;
        data[bankA + 23] = 0;
        int bankB = KITS_OFFSET + 0x3A0;
        putUnsignedShortLittleEndian(data, bankB, 0x0134);
        data[bankB + 15] = 14;
        data[bankB + 18] = 127;
        data[bankB + 23] = 1;
        int unassignedPad = KITS_OFFSET + 0x220 + 24;
        data[unassignedPad + 23] = 1;

        SPD20ProBackupParser.Backup backup = SPD20ProBackupParser.parse(
                new ByteArrayInputStream(data));

        assertEquals(50, PadDecay.fromBackupValue(backup.kits.get(0).bankA[0].decay));
        assertEquals(100, PadDecay.fromBackupValue(backup.kits.get(0).bankB[0].decay));
        assertTrue(backup.kits.get(0).bankA[0].delayEnabled);
        assertFalse(backup.kits.get(0).bankA[0].amfxSendEnabled);
        assertFalse(backup.kits.get(0).bankA[1].amfxSendEnabled);
        assertTrue(backup.kits.get(0).bankB[0].amfxSendEnabled);
        assertTrue(backup.kits.get(0).bankB[0].enabled);
        assertEquals(1f, PadDecay.releaseMillis(0), 0f);
        assertEquals(500f, PadDecay.releaseMillis(50), 0f);
        assertEquals(1000f, PadDecay.releaseMillis(100), 0f);
        assertEquals(50f, PadDecay.migrateLegacyValue(0), 0f);
        assertEquals(50f, PadDecay.migrateLegacyValue(100), 0f);
    }

    @Test
    public void keepsSelectedInstrumentSilentWhenBankLayerIsDisabled() throws Exception {
        byte[] data = new byte[REQUIRED_SIZE];
        putAscii(data, 0, "SPD20PBK");
        putAscii(data, 0x80, "SPD-20");
        int bankB = KITS_OFFSET + 0x3A0;
        putUnsignedShortLittleEndian(data, bankB, 273);
        data[bankB + 22] = 1;
        data[bankB + 23] = 1;

        SPD20ProBackupParser.Layer layer = SPD20ProBackupParser.parse(
                new ByteArrayInputStream(data)).kits.get(0).bankB[0];

        assertEquals(273, layer.instrumentId);
        assertFalse(layer.enabled);
        assertFalse(layer.delayEnabled);
        assertFalse(layer.amfxSendEnabled);
    }

    @Test
    public void readsAmfxSendPerPadForBothBanks() throws Exception {
        byte[] data = new byte[REQUIRED_SIZE];
        putAscii(data, 0, "SPD20PBK");
        putAscii(data, 0x80, "SPD-20");
        int bankA = KITS_OFFSET + 0x220;
        int bankB = KITS_OFFSET + 0x3A0;
        for (int pad = 0; pad < 2; pad++) {
            putUnsignedShortLittleEndian(data, bankA + pad * 24, 100 + pad);
            data[bankA + pad * 24 + 15] = 14;
            putUnsignedShortLittleEndian(data, bankB + pad * 24, 200 + pad);
            data[bankB + pad * 24 + 15] = 14;
        }
        data[bankA + 23] = 1;
        data[bankA + 24 + 22] = 1;
        data[bankB + 23] = 0;
        data[bankB + 24 + 23] = 1;

        SPD20ProBackupParser.Kit kit = SPD20ProBackupParser.parse(
                new ByteArrayInputStream(data)).kits.get(0);

        assertTrue(kit.bankA[0].amfxSendEnabled);
        assertFalse(kit.bankA[1].amfxSendEnabled);
        assertFalse(kit.bankB[0].amfxSendEnabled);
        assertTrue(kit.bankB[1].amfxSendEnabled);
        assertTrue(kit.bankA[0].delayEnabled);
        assertTrue(kit.bankA[1].delayEnabled);
        assertFalse(kit.bankB[0].delayEnabled);
        assertTrue(kit.bankB[1].delayEnabled);
    }

    @Test(expected = IOException.class)
    public void rejectsFilesWithoutBackupHeader() throws Exception {
        byte[] data = new byte[REQUIRED_SIZE];
        SPD20ProBackupParser.parse(new ByteArrayInputStream(data));
    }

    @Test(expected = IOException.class)
    public void rejectsTruncatedBackupFiles() throws Exception {
        SPD20ProBackupParser.parse(new ByteArrayInputStream(new byte[32]));
    }

    private static void putAscii(byte[] data, int offset, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(bytes, 0, data, offset, bytes.length);
    }

    private static void putUnsignedShortLittleEndian(byte[] data, int offset, int value) {
        data[offset] = (byte) value;
        data[offset + 1] = (byte) (value >>> 8);
    }
}
