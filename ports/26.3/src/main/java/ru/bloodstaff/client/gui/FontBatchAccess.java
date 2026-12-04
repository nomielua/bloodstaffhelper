package ru.bloodstaff.client.gui;

import net.minecraft.resources.Identifier;

/** Implemented on GuiGraphicsExtractor by a narrow adapter; no world renderer or vanilla font hook. */
public interface FontBatchAccess {
    void bloodstaff$submitGlyphRun(FontGlyphRun run, Identifier texture,
                                    float x, float y, float size, int color);
}
