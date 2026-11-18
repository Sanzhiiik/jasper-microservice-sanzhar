package com.example.jaspertable;

import com.fasterxml.jackson.databind.ObjectMapper;
import net.sf.jasperreports.engine.*;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Renders the four dynamic total templates to PDF the SAME way the backend does at runtime —
 * via {@link JRMapCollectionDataSource} over the JSON fixture parsed into Maps/Lists (NOT a JSON
 * data adapter). This is the faithful "preview": it exercises the dynamic final_selection block
 * (and every other nested jr:list, e.g. psy_zerd_attempts). Jasper Studio's JSON Data Adapter
 * cannot do this because it cannot map a nested array to a java.util.Collection field.
 *
 * Output PDFs land in target/<key>.pdf.
 */
class TotalRenderTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @SuppressWarnings("unchecked")
    private void render(String key) throws Exception {
        JasperReport report;
        try (InputStream is = getClass().getClassLoader()
                .getResourceAsStream("reports/report/" + key + ".jrxml")) {
            assertNotNull(is, "template not found: " + key);
            report = JasperCompileManager.compileReport(is);
        }

        // .json fixtures are not packaged onto the classpath (see pom <resources>), so read from source.
        Path fixture = Path.of("src", "main", "resources", "reports", "json", key + ".json");
        assertTrue(Files.exists(fixture), "fixture not found: " + fixture);
        Map<String, Object> root = MAPPER.readValue(Files.readAllBytes(fixture), Map.class);

        Object records = root.get(key);
        assertTrue(records instanceof List, key + ": fixture must hold a list under \"" + key + "\"");
        List<Map<String, ?>> rows = new ArrayList<>((List<Map<String, ?>>) records);

        JasperPrint print = JasperFillManager.fillReport(
                report, new HashMap<>(), new JRMapCollectionDataSource(rows));
        byte[] pdf = JasperExportManager.exportReportToPdf(print);
        assertTrue(pdf.length > 0, key + ": empty pdf");
        Files.write(Path.of("target", key + ".pdf"), pdf);
    }

    @Test
    void rendersAllDynamicTotals() throws Exception {
        for (String key : new String[]{"total_full", "total_partial", "total_local", "total_onb_full"}) {
            render(key);
        }
    }
}
