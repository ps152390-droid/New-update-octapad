package com.pramod.loopmidi;

import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SPD20ProInstrumentLookupOrderTest {
    @Test
    public void completesSeriesByNumericCountBeyondIntegerCache() {
        Map<String, Integer> counts = new HashMap<>();
        counts.put("IN", Integer.valueOf(139));

        assertTrue(SPD20ProInstrumentLookup.isSeriesComplete("IN", counts));
    }

    @Test
    public void doesNotCompleteSeriesForMissingOrWrongCount() {
        Map<String, Integer> counts = new HashMap<>();
        counts.put("IN", Integer.valueOf(138));

        assertFalse(SPD20ProInstrumentLookup.isSeriesComplete("IN", counts));
        assertFalse(SPD20ProInstrumentLookup.isSeriesComplete(
                "IN", Collections.emptyMap()));
    }
}
