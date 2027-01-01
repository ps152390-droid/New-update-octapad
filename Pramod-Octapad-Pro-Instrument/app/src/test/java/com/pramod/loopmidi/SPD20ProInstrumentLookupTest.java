package com.pramod.loopmidi;

import org.junit.Test;

import java.io.FileInputStream;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class SPD20ProInstrumentLookupTest {
    @Test
    public void loadsPackagedLookupAndOffEntry() throws Exception {
        List<SPD20ProInstrumentLookup.Entry> lookup;
        try (FileInputStream input = new FileInputStream(
                "src/main/assets/spd20_pro_instrument_lookup.json")) {
            lookup = SPD20ProInstrumentLookup.load(input);
        }

        assertEquals(914, lookup.size());
        assertEquals("OFF", lookup.get(0).proCode);
        assertEquals("BD001", lookup.get(1).proCode);
        assertEquals("NT032", lookup.get(913).proCode);
    }
}
