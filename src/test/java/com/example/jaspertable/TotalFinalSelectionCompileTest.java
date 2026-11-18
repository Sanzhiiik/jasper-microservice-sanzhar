package com.example.jaspertable;

import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperReport;
import org.junit.jupiter.api.Test;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Compiles the four total templates whose "Окончательный отбор" block was made dynamic
 * (driven by the final_selection collection + final_selection_ds subDataset via a vertical jr:list).
 * total_primary is intentionally excluded — its block stays hardcoded.
 */
class TotalFinalSelectionCompileTest {

    private JasperReport compile(String key) throws Exception {
        try (InputStream is = getClass().getClassLoader()
                .getResourceAsStream("reports/report/" + key + ".jrxml")) {
            assertNotNull(is, "template not found on classpath: " + key);
            return JasperCompileManager.compileReport(is);
        }
    }

    @Test
    void totalTemplatesCompile() throws Exception {
        for (String key : new String[]{"total_full", "total_partial", "total_local", "total_onb_full"}) {
            assertNotNull(compile(key), key + " failed to compile");
        }
    }
}
