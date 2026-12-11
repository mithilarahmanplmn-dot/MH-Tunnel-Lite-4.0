
package com.mhtunnel.lite;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class XrayConfigUnitTest {

    @Test
    public void allXrayConfigCombinationsPass() throws Exception {

        String result = XrayConfigTest.runAll();

        assertEquals(
            "PASS: 18/18 Xray configuration checks passed",
            result
        );
    }
}
