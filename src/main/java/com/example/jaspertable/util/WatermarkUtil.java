package com.example.jaspertable.util;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Builds a repeating, diagonal, semi-transparent watermark image (ФИО + IP of the
 * user who generated the report) that is layered behind the report content.
 *
 * <p>The returned {@link BufferedImage} is fully transparent except for the many small
 * tiled text labels, so it can be dropped behind existing content without hiding it.
 * It is used both from the JRXML templates (as an {@code <imageExpression>} in a band)
 * and can be reused for PDF-level post-processing.
 */
public final class WatermarkUtil {

    /** Rotation of the tiled text, in degrees. Negative = bottom-left to top-right ("наискосок"). */
    private static final double ANGLE_DEGREES = -30d;
    /** Font size of each watermark label (the user asked for a small 10–12pt). */
    private static final int FONT_SIZE = 11;
    /** Opacity of the watermark, 0f (invisible) .. 1f (opaque). */
    private static final float OPACITY = 0.20f;
    /** Ink color of the labels (before opacity is applied). */
    private static final Color INK = new Color(90, 90, 90);
    /** Horizontal gap added after each label before the next one starts. */
    private static final int GAP_X = 55;
    /** Vertical distance between rows of labels (two lines per row: ФИО•IP + время). */
    private static final int STEP_Y = 74;
    /** Time zone used for the "generated at" time shown on the second line. */
    private static final ZoneId TIME_ZONE = ZoneId.of("Asia/Almaty");
    /** Format of the time line: hours:minutes:seconds, 24h. */
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private WatermarkUtil() {
    }

    /**
     * Creates a transparent {@code width x height} image tiled with the watermark text.
     *
     * @param fio   full name of the user (may be {@code null})
     * @param ip    IP address of the user (may be {@code null})
     * @param timeArg generated-at time (HH:mm:ss) supplied by the backend; when {@code null}
     *        or blank the time is generated here (Almaty time)
     * @param width image width in pixels (use the report's printable width)
     * @param height image height in pixels (use the report's printable height)
     * @return a transparent ARGB image with the tiled diagonal watermark, or an empty
     *         transparent image when there is nothing to show
     */
    public static BufferedImage create(String fio, String ip, String timeArg, int width, int height) {
        if (width <= 0) {
            width = 555;
        }
        if (height <= 0) {
            height = 802;
        }

        String label = buildLabel(fio, ip);
        // Time the report was generated (= when the user opened it), HH:mm:ss.
        // Preferred source: the value passed from the backend; if absent, generate it here (Almaty time).
        String time = (timeArg == null || timeArg.trim().isEmpty())
                ? LocalTime.now(TIME_ZONE).format(TIME_FORMAT)
                : timeArg.trim();

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            if (label.isEmpty()) {
                return image; // nothing to watermark with -> stay fully transparent
            }

            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, OPACITY));
            g.setColor(INK);

            Font font = new Font(Font.SANS_SERIF, Font.PLAIN, FONT_SIZE);
            g.setFont(font);

            FontRenderContext frc = g.getFontRenderContext();
            Rectangle2D bounds = font.getStringBounds(label, frc);
            int labelWidth = (int) Math.ceil(bounds.getWidth());
            int stepX = labelWidth + GAP_X;
            // Height of one text line, used to stack the time right under the ФИО•IP line.
            int lineHeight = (int) Math.ceil(bounds.getHeight());
            // Horizontal shift to center the (shorter) time line under the ФИО•IP line.
            int timeWidth = (int) Math.ceil(font.getStringBounds(time, frc).getWidth());
            int timeOffsetX = (labelWidth - timeWidth) / 2;

            // Rotate the whole plane around the center, then over-scan well beyond the
            // image bounds so the rotated grid still covers every corner of the page.
            g.rotate(Math.toRadians(ANGLE_DEGREES), width / 2.0, height / 2.0);

            int startX = -width;
            int endX = width * 2;
            int startY = -height;
            int endY = height * 2;

            boolean stagger = false;
            for (int y = startY; y < endY; y += STEP_Y) {
                int offset = stagger ? stepX / 2 : 0; // brick-lay the rows so columns don't align
                for (int x = startX - offset; x < endX; x += stepX) {
                    g.drawString(label, x, y);                            // строка 1: ФИО • IP
                    g.drawString(time, x + timeOffsetX, y + lineHeight);  // строка 2: ЧЧ:ММ:СС, по центру
                }
                stagger = !stagger;
            }
        } finally {
            g.dispose();
        }
        return image;
    }

    private static String buildLabel(String fio, String ip) {
        String f = fio == null ? "" : fio.trim();
        String i = ip == null ? "" : ip.trim();
        if (!f.isEmpty() && !i.isEmpty()) {
            return f + "  •  " + i;
        }
        return (f + " " + i).trim();
    }
}
