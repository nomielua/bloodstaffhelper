package ru.bloodstaff.client.gui;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

/** One native GUI ordering/bounds entry for all glyphs in a consecutive atlas-page run. */
public final class FontGlyphBatchState implements GuiElementRenderState {
    private static long submittedRuns, submittedGlyphs;
    private final BlitRenderState context;
    private final FontGlyphRun run;
    private final float x, y, size;

    public FontGlyphBatchState(BlitRenderState context, FontGlyphRun run, float x, float y, float size) {
        this.context = context;
        this.run = run;
        this.x = x; this.y = y; this.size = size;
        submittedRuns++;
        submittedGlyphs += run.glyphCount();
    }
    /** Native smoke/profiler counters: number of GUI submissions versus contained glyphs. */
    public static long submittedRuns() { return submittedRuns; }
    public static long submittedGlyphs() { return submittedGlyphs; }
    @Override public void buildVertices(VertexConsumer output) {
        run.build(output, context.pose(), x, y, size, context.color());
    }
    @Override public RenderPipeline pipeline() { return context.pipeline(); }
    @Override public TextureSetup textureSetup() { return context.textureSetup(); }
    @Override public ScreenRectangle scissorArea() { return context.scissorArea(); }
    @Override public ScreenRectangle bounds() { return context.bounds(); }
}
