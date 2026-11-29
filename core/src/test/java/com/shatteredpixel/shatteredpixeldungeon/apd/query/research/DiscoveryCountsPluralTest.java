package com.shatteredpixel.shatteredpixeldungeon.apd.query.research;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class DiscoveryCountsPluralTest {
    @Test public void singularAndPlural(){
        assertEquals("1 usable finished run; 1 excluded row; 1 comparison checked. 1 entry left out to fit the screen. Nothing is shown when there isn't enough data.",
            ResearchDocument.discoveryCounts(1,1,1,1));
        assertEquals("2 usable finished runs; 0 excluded rows; 3 comparisons checked. 0 entries left out to fit the screen. Nothing is shown when there isn't enough data.",
            ResearchDocument.discoveryCounts(2,0,3,0));
    }
}
