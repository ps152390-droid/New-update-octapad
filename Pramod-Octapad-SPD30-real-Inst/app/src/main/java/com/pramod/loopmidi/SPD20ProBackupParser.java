package com.pramod.loopmidi;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

final class SPD20ProBackupParser {
    private static final byte[] MAGIC = "SPD20PBK".getBytes(StandardCharsets.US_ASCII);
    private static final int MODEL_OFFSET = 0x80;
    private static final int MODEL_LENGTH = 16;
    private static final int VERSION_OFFSET = 0x10;
    private static final int VERSION_LENGTH = 24;
    private static final int KITS_OFFSET = 0xA38;
    private static final int KIT_COUNT = 200;
    private static final int KIT_SIZE = 0x8E0;
    private static final int KIT_NAME_LENGTH = 12;
    private static final int LAYER_SIZE = 24;
    private static final int PAD_COUNT = 8;
    private static final int BANK_A_OFFSET = 0x220;
    private static final int BANK_B_OFFSET = 0x3A0;
    private static final int BANK_A_NAME_OFFSET = 0x520;
    private static final int BANK_B_NAME_OFFSET = 0x6A0;
    private static final int LAYER_ENABLED_OFFSET = 15;
    private static final int MAX_BACKUP_BYTES = 4 * 1024 * 1024;

    static final class Layer {
        final int instrumentId;
        final boolean enabled;
        final String instrumentName;
        final int volume;
        final int decay;
        final int pitchSemitones;
        final int delayTimeMs;
        final boolean delayEnabled;
        final boolean amfxSendEnabled;

        Layer(int instrumentId, boolean enabled, String instrumentName, int volume, int decay,
                int pitchSemitones, int delayTimeMs, boolean delayEnabled,
                boolean amfxSendEnabled) {
            this.instrumentId = instrumentId;
            this.enabled = enabled;
            this.instrumentName = instrumentName;
            this.volume = volume;
            this.decay = decay;
            this.pitchSemitones = pitchSemitones;
            this.delayTimeMs = delayTimeMs;
            this.delayEnabled = delayEnabled;
            this.amfxSendEnabled = amfxSendEnabled;
        }
    }

    static final class Kit {
        final int index;
        final String name;
        final Layer[] bankA;
        final Layer[] bankB;

        Kit(int index, String name, Layer[] bankA, Layer[] bankB) {
            this.index = index;
            this.name = name;
            this.bankA = bankA;
            this.bankB = bankB;
        }
    }

    static final class Backup {
        final String model;
        final String version;
        final ArrayList<Kit> kits;

        Backup(String model, String version, ArrayList<Kit> kits) {
            this.model = model;
            this.version = version;
            this.kits = kits;
        }
    }

    private SPD20ProBackupParser() {}

    static Backup parse(InputStream input) throws IOException {
        byte[] data = readBackup(input);
        int requiredLength = KITS_OFFSET + KIT_COUNT * KIT_SIZE;
        if (data.length < requiredLength) {
            throw new IOException("The SPD-20 backup file is truncated.");
        }
        for (int i = 0; i < MAGIC.length; i++) {
            if (data[i] != MAGIC[i]) {
                throw new IOException("The selected file is not an SPD-20 backup.");
            }
        }

        String model = readAscii(data, MODEL_OFFSET, MODEL_LENGTH);
        if (model == null || !model.startsWith("SPD-20")) {
            throw new IOException("The backup does not contain a supported SPD-20 header.");
        }

        String version = readAscii(data, VERSION_OFFSET, VERSION_LENGTH);
        ArrayList<Kit> kits = new ArrayList<>(KIT_COUNT);
        for (int kitIndex = 0; kitIndex < KIT_COUNT; kitIndex++) {
            int kitOffset = KITS_OFFSET + kitIndex * KIT_SIZE;
            String name = readAscii(data, kitOffset, KIT_NAME_LENGTH);
            if (name == null || name.isEmpty()) name = "Kit " + (kitIndex + 1);
            Layer[] bankA = readBank(data, kitOffset, BANK_A_OFFSET, BANK_A_NAME_OFFSET);
            Layer[] bankB = readBank(data, kitOffset, BANK_B_OFFSET, BANK_B_NAME_OFFSET);
            kits.add(new Kit(kitIndex, name, bankA, bankB));
        }
        return new Backup(model, version == null ? "" : version, kits);
    }

    private static byte[] readBackup(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (count == 0) continue;
            total += count;
            if (total > MAX_BACKUP_BYTES) {
                throw new IOException("The SPD-20 backup file is unexpectedly large.");
            }
            output.write(buffer, 0, count);
        }
        return output.toByteArray();
    }

    private static Layer[] readBank(byte[] data, int kitOffset, int layerOffset,
            int nameOffset) {
        Layer[] layers = new Layer[PAD_COUNT];
        for (int pad = 0; pad < PAD_COUNT; pad++) {
            int layerPosition = kitOffset + layerOffset + pad * LAYER_SIZE;
            int namePosition = kitOffset + nameOffset + pad * LAYER_SIZE + 4;
            int instrumentId = readUnsignedShortLittleEndian(data, layerPosition);
            // The instrument ID may remain selected while this bank's pad layer is OFF.
            boolean enabled = data[layerPosition + LAYER_ENABLED_OFFSET] != 0;
            int volume = unsignedByte(data[layerPosition + 3]);
            int decay = unsignedByte(data[layerPosition + 18]);
            int pitch = data[layerPosition + 19];
            int delayTimeMs = unsignedByte(data[layerPosition + 21]);
            boolean assignedAndEnabled = enabled && instrumentId != 0;
            boolean delayEnabled = assignedAndEnabled && (data[layerPosition + 22] != 0
                    || data[layerPosition + 23] != 0);
            boolean amfxSendEnabled = assignedAndEnabled && data[layerPosition + 23] != 0;
            layers[pad] = new Layer(instrumentId, enabled,
                    readAscii(data, namePosition, KIT_NAME_LENGTH), volume, decay,
                    pitch, delayTimeMs, delayEnabled, amfxSendEnabled);
        }
        return layers;
    }

    private static int readUnsignedShortLittleEndian(byte[] data, int offset) {
        return unsignedByte(data[offset]) | (unsignedByte(data[offset + 1]) << 8);
    }

    private static int unsignedByte(byte value) {
        return value & 0xFF;
    }

    private static String readAscii(byte[] data, int offset, int length) {
        StringBuilder value = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            int character = unsignedByte(data[offset + i]);
            if (character == 0) break;
            if (character < 32 || character > 126) return null;
            value.append((char) character);
        }
        String result = value.toString().trim();
        return result.isEmpty() ? null : result;
    }
}
