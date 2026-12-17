package com.example.jaspertable.util;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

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
    private static final int FONT_SIZE = 12;
    /** Opacity of the watermark, 0f (invisible) .. 1f (opaque). */
    private static final float OPACITY = 0.22f;
    /** Ink color of the labels (before opacity is applied). */
    private static final Color INK = new Color(90, 90, 90);
    /** Horizontal gap added after each label before the next one starts. */
    private static final int GAP_X = 55;
    /** Vertical distance between rows of labels. */
    private static final int STEP_Y = 64;

    private WatermarkUtil() {
    }

    /**
     * Creates a transparent {@code width x height} image tiled with the watermark text.
     *
     * @param fio   full name of the user (may be {@code null})
     * @param ip    IP address of the user (may be {@code null})
     * @param width image width in pixels (use the report's printable width)
     * @param height image height in pixels (use the report's printable height)
     * @return a transparent ARGB image with the tiled diagonal watermark, or an empty
     *         transparent image when there is nothing to show
     */
    public static BufferedImage create(String fio, String ip, int width, int height) {
        if (width <= 0) {
            width = 555;
        }
        if (height <= 0) {
            height = 802;
        }

        String label = buildLabel(fio, ip);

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
                    g.drawString(label, x, y);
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
