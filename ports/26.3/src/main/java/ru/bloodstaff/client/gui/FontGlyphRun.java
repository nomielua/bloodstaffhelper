package ru.bloodstaff.client.gui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3x2fc;

/** Immutable, cached quads in em units for one consecutive atlas-page run. */
public final class FontGlyphRun {
    private static final int STRIDE = 8;
    private final float[] quads;
    private final float left, top, right, bottom;

    FontGlyphRun(float[] quads) {
        if (quads.length == 0 || quads.length % STRIDE != 0) throw new IllegalArgumentException("quads");
        this.quads = quads.clone();
        float minX = Float.POSITIVE_INFINITY, minY = minX;
        float maxX = Float.NEGATIVE_INFINITY, maxY = maxX;
        for (int i = 0; i < quads.length; i += STRIDE) {
            for (int j = 0; j < STRIDE; j++)
                if (!Float.isFinite(quads[i + j])) throw new IllegalArgumentException("Non-finite glyph");
            minX = Math.min(minX, quads[i]); minY = Math.min(minY, quads[i + 1]);
            maxX = Math.max(maxX, quads[i + 2]); maxY = Math.max(maxY, quads[i + 3]);
        }
        left = minX; top = minY; right = maxX; bottom = maxY;
    }

    public int glyphCount() { return quads.length / STRIDE; }
    /** Same cached glyphs on a world billboard, with native depth testing. */
    public void buildWorld(VertexConsumer output, org.joml.Matrix4fc pose, float x, float y, int color) {
        for(int i=0;i<quads.length;i+=STRIDE) {
            float x0=x+quads[i],y0=y+quads[i+1],x1=x+quads[i+2],y1=y+quads[i+3];
            output.addVertex(pose,x0,y0,0).setUv(quads[i+4],quads[i+5]).setColor(color);
            output.addVertex(pose,x0,y1,0).setUv(quads[i+4],quads[i+7]).setColor(color);
            output.addVertex(pose,x1,y1,0).setUv(quads[i+6],quads[i+7]).setColor(color);
            output.addVertex(pose,x1,y0,0).setUv(quads[i+6],quads[i+5]).setColor(color);
        }
    }
    public int left(float x, float size) { return (int)Math.floor(x + left * size); }
    public int top(float y, float size) { return (int)Math.floor(y + top * size); }
    public int right(float x, float size) { return (int)Math.ceil(x + right * size); }
    public int bottom(float y, float size) { return (int)Math.ceil(y + bottom * size); }

    void build(VertexConsumer output, Matrix3x2fc pose, float x, float y, float size, int color) {
        for (int i = 0; i < quads.length; i += STRIDE) {
            float x0 = x + quads[i] * size, y0 = y + quads[i + 1] * size;
            float x1 = x + quads[i + 2] * size, y1 = y + quads[i + 3] * size;
            float u0 = quads[i + 4], v0 = quads[i + 5], u1 = quads[i + 6], v1 = quads[i + 7];
            // Same winding, UVs and alpha blending as Minecraft's BlitRenderState.
            output.addVertexWith2DPose(pose, x0, y0).setUv(u0, v0).setColor(color);
            output.addVertexWith2DPose(pose, x0, y1).setUv(u0, v1).setColor(color);
            output.addVertexWith2DPose(pose, x1, y1).setUv(u1, v1).setColor(color);
            output.addVertexWith2DPose(pose, x1, y0).setUv(u1, v0).setColor(color);
        }
    }
}
