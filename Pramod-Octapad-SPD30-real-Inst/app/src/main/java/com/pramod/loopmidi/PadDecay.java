package com.pramod.loopmidi;

final class PadDecay {
    static final int NORMAL_PERCENT = 50;

    private PadDecay() {}

    static int fromBackupValue(int rawValue) {
        int raw = Math.max(0, Math.min(127, rawValue));
        if (raw <= 100) return Math.round(raw / 2f);
        return 50 + Math.round((raw - 100) * (50f / 27f));
    }

    static float releaseMillis(float percent) {
        return Math.max(1f, Math.max(0f, Math.min(100f, percent)) * 10f);
    }

    static float migrateLegacyValue(float value) {
        if (value <= 0f) return NORMAL_PERCENT;
        if (value <= 127f) return fromBackupValue(Math.round(value));
        return Math.min(100f, 50f + Math.round(value / 10f));
    }
}
