package com.pramod.loopmidi;

import org.junit.Test;

import java.io.FileInputStream;
import java.io.File;
import java.io.IOException;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class SPD20ProInstrumentLookupTest {
    @Test
    public void loadsPackagedLookupAndOffEntry() throws Exception {
        List<SPD20ProInstrumentLookup.Entry> lookup;
        try (FileInputStream input = new FileInputStream(findLookupAsset())) {
            lookup = SPD20ProInstrumentLookup.load(input);
        }

        assertEquals(914, lookup.size());
        assertEquals("OFF", lookup.get(0).proCode);
        assertEquals("BD001", lookup.get(1).proCode);
        assertEquals("NT032", lookup.get(913).proCode);
    }

    private static File findLookupAsset() throws IOException {
        String[] candidates = {
                "src/main/assets/spd20_pro_instrument_lookup.json",
                "app/src/main/assets/spd20_pro_instrument_lookup.json",
                "../app/src/main/assets/spd20_pro_instrument_lookup.json"
        };
        for (String candidate : candidates) {
            File file = new File(candidate);
            if (file.isFile()) return file;
        }
        throw new IOException("SPD20 lookup test asset not found.");
    }
}
