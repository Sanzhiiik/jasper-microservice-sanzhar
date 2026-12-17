package com.example.jaspertable;

import com.fasterxml.jackson.databind.ObjectMapper;
import net.sf.jasperreports.engine.*;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guards the ФИО/IP watermark on every total_* and rel_* template against the one way it can
 * silently break: the watermark lives in each template's {@code <background>} band, and at runtime
 * these portrait templates are NOT filled directly — {@link com.example.jaspertable.service.JReportService}
 * wraps each as a subreport inside master.jrxml. A subreport's background band must fit within
 * (pageHeight - 2*margin) of the master page context, otherwise filling fails with a
 * "background section ... does not fit" validation error. This test fills every watermarked
 * template through that exact master/subreport path, so a too-tall band or a missing
 * user_fio/user_ip field declaration is caught here. total_full's PDF is also written to
 * target/wm_master.pdf for manual eyeballing.
 */
class WatermarkVerifyTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String[] WATERMARKED = {
            "total_full", "total_partial", "total_local", "total_onb_full", "total_primary",
            "rel_full", "rel_partial", "rel_primary"
    };

    @SuppressWarnings("unchecked")
    private List<Map<String, ?>> rows(String key) throws Exception {
        // rel_* templates have no dedicated fixture; their sample data lives under "rel_full"
        // in total_full.json. Fields the template does not find simply resolve to null.
        Path fixture = Path.of("src", "main", "resources", "reports", "json", key + ".json");
        String fileKey = key;
        if (!Files.exists(fixture)) {
            fixture = Path.of("src", "main", "resources", "reports", "json", "total_full.json");
            fileKey = "rel_full";
        }
        Map<String, Object> root = MAPPER.readValue(Files.readAllBytes(fixture), Map.class);
        Object records = root.get(fileKey);
        return new ArrayList<>((List<Map<String, ?>>) records);
    }

    private JasperReport compile(String key) throws Exception {
        try (InputStream is = getClass().getClassLoader()
                .getResourceAsStream("reports/report/" + key + ".jrxml")) {
            assertNotNull(is, "template not found: " + key);
            return JasperCompileManager.compileReport(is);
        }
    }

    private byte[] fillViaMaster(JasperReport master, String key) throws Exception {
        JasperReport sub = compile(key);
        Map<String, Object> params = new HashMap<>();
        params.put("SubreportSources", List.of(sub));
        params.put("SubreportDataSources", List.of(new JRMapCollectionDataSource(rows(key))));

        JasperPrint print = JasperFillManager.fillReport(master, params, new JREmptyDataSource(1));
        assertFalse(print.getPages().isEmpty(), key + ": no pages were produced");
        byte[] pdf = JasperExportManager.exportReportToPdf(print);
        assertTrue(pdf.length > 0, key + ": empty pdf");
        return pdf;
    }

    @Test
    void everyWatermarkedTemplateFillsThroughMasterSubreportPath() throws Exception {
        JasperReport master = compile("master");
        Files.createDirectories(Path.of("target"));
        for (String key : WATERMARKED) {
            byte[] pdf = fillViaMaster(master, key);
            if ("total_full".equals(key)) {
                Files.write(Path.of("target", "wm_master.pdf"), pdf);
                try (PDDocument doc = PDDocument.load(pdf)) {
                    BufferedImage img = new PDFRenderer(doc).renderImageWithDPI(0, 110);
                    ImageIO.write(img, "png", Path.of("target", "wm_master_p1.png").toFile());
                }
            }
        }
    }
}
