// SPDX-License-Identifier: GPL-3.0-only
// Native typography bridge for the Spectre visual port. Reference: Spectre by 4ldenz.
// See docs/spectre-visual-port.md and resources/licenses/spectre-GPL-3.0.txt.
package dev.donut.client.gui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/** Geist typography used by the Spectre-derived module workspace. */
final class WorkspacePaint {
    private static final FontDescription BODY = resource("workspace");
    private static final FontDescription SEMIBOLD = resource("workspace_semibold");
    private static final FontDescription SMALL = resource("workspace_small");
    private static final FontDescription TITLE = resource("workspace_title");
    private static final TextCache<Integer> BODY_WIDTHS = new TextCache<>();
    private static final TextCache<Integer> SEMIBOLD_WIDTHS = new TextCache<>();
    private static final TextCache<Integer> SMALL_WIDTHS = new TextCache<>();
    private static final TextCache<Integer> TITLE_WIDTHS = new TextCache<>();
    private static final TextCache<Component> BODY_LABELS = new TextCache<>();
    private static final TextCache<Component> SEMIBOLD_LABELS = new TextCache<>();
    private static final TextCache<Component> SMALL_LABELS = new TextCache<>();
    private static final TextCache<Component> TITLE_LABELS = new TextCache<>();
    private static final int MAX_SPLITS = 512;
    private static final Map<String, Map<Integer, List<FormattedCharSequence>>> SPLITS = new HashMap<>();
    private static Font splitFont;
    private static float fontScale = 1;

    private WorkspacePaint() { }

    /** Restore the returned scale in a finally block after rendering the workspace. */
    static float pushScale(float scale) {
        float previous = fontScale;
        fontScale = Float.isFinite(scale) && scale > 0 ? scale : 1;
        return previous;
    }

    static void popScale(float previous) {
        fontScale = previous;
    }

    static void text(GuiGraphics g, Font font, String value, int x, int y, int color) {
        draw(g, font, value, x, y, color, BODY, 16);
    }

    static void strong(GuiGraphics g, Font font, String value, int x, int y, int color) {
        draw(g, font, value, x, y, color, SEMIBOLD, 17);
    }

    static void smallText(GuiGraphics g, Font font, String value, float x, float y, int color) {
        draw(g, font, value, x, y, color, SMALL, 13);
    }

    static void title(GuiGraphics g, Font font, String value, float x, float y, int color) {
        draw(g, font, value, x, y, color, TITLE, 24);
    }

    static int width(Font font, String value) {
        return scaledWidth(font, value, BODY);
    }

    static int strongWidth(Font font, String value) {
        return scaledWidth(font, value, SEMIBOLD);
    }

    static int smallWidth(Font font, String value) {
        return scaledWidth(font, value, SMALL);
    }

    static int titleWidth(Font font, String value) {
        return scaledWidth(font, value, TITLE);
    }

    static void right(GuiGraphics g, Font font, String value, int right, int y, int color) {
        text(g, font, value, right - width(font, value), y, color);
    }

    /** Wrap body text in workspace coordinates and return its consumed line-box height. */
    static int wrapped(GuiGraphics g, Font font, String value, int x, int y, int maxWidth, int color) {
        if (value.isEmpty() || maxWidth <= 0) return 0;
        int unscaledWidth = Math.max(1, (int) Math.floor(maxWidth / fontScale));
        List<FormattedCharSequence> lines = split(font, value, unscaledWidth);
        int faded = UiPaint.withOpacity(color);
        if ((faded >>> 24) >= 4) {
            g.pose().pushMatrix();
            try {
                g.pose().translate(x, y);
                g.pose().scale(fontScale, fontScale);
                g.pose().translate(0, baselineOffset(16));
                for (int i = 0; i < lines.size(); i++) {
                    g.drawString(font, lines.get(i), 0, i * 16, faded, false);
                }
            } finally {
                g.pose().popMatrix();
            }
        }
        return (int) Math.ceil(lines.size() * 16 * fontScale);
    }

    /** Layout is a pure function of text and width, so it survives between frames. */
    private static List<FormattedCharSequence> split(Font font, String value, int unscaledWidth) {
        if (splitFont != font) {
            splitFont = font;
            SPLITS.clear();
        }
        if (SPLITS.size() >= MAX_SPLITS && !SPLITS.containsKey(value)) SPLITS.clear();
        return SPLITS.computeIfAbsent(value, key -> new HashMap<>(2))
                .computeIfAbsent(unscaledWidth, width -> font.split(label(value, BODY), width));
    }

    private static void draw(GuiGraphics g, Font font, String value, float x, float y,
                             int color, FontDescription face, int size) {
        int faded = UiPaint.withOpacity(color);
        // Minecraft interprets nearly transparent text as an unspecified opaque color.
        if (value.isEmpty() || (faded >>> 24) < 4) return;
        float baseline = y + baselineOffset(size);
        // Translation of whole pixels is exactly what the scaled matrix would do,
        // so the common unstretched case can skip the matrix stack entirely.
        if (fontScale == 1 && x == Math.round(x) && baseline == Math.round(baseline)) {
            g.drawString(font, label(value, face), (int) x, (int) baseline, faded, false);
            return;
        }
        g.pose().pushMatrix();
        try {
            g.pose().translate(x, y);
            g.pose().scale(fontScale, fontScale);
            g.pose().translate(0, baselineOffset(size));
            g.drawString(font, label(value, face), 0, 0, faded, false);
        } finally {
            g.pose().popMatrix();
        }
    }

    /** The four faces are local constants, so identity selects the cache bucket. */
    private static int faceSlot(FontDescription face) {
        if (face == SEMIBOLD) return 1;
        if (face == SMALL) return 2;
        if (face == TITLE) return 3;
        return 0;
    }

    private static int scaledWidth(Font font, String value, FontDescription face) {
        TextCache<Integer> widths = switch (faceSlot(face)) {
            case 1 -> SEMIBOLD_WIDTHS;
            case 2 -> SMALL_WIDTHS;
            case 3 -> TITLE_WIDTHS;
            default -> BODY_WIDTHS;
        };
        return (int) Math.ceil(widths.get(value, font, key -> font.width(label(key, face))) * fontScale);
    }

    private static float baselineOffset(int size) {
        // Geist hhea ascender is 1005/1000 em. ImGui positions glyphs below that
        // ascender; Minecraft's TTF glyphs instead use a fixed seven-pixel baseline.
        return (float) Math.ceil(size * 1.005) - 7;
    }

    private static Component label(String value, FontDescription face) {
        TextCache<Component> labels = switch (faceSlot(face)) {
            case 1 -> SEMIBOLD_LABELS;
            case 2 -> SMALL_LABELS;
            case 3 -> TITLE_LABELS;
            default -> BODY_LABELS;
        };
        return labels.get(value, face, key -> Component.literal(key).withStyle(style -> style.withFont(face)));
    }

    private static FontDescription resource(String name) {
        return new FontDescription.Resource(Identifier.fromNamespaceAndPath("donut", name));
    }
}
