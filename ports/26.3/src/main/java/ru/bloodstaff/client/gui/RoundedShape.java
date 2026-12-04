package ru.bloodstaff.client.gui;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** One GUI submission per rounded surface, with edge coverage at physical pixel resolution. */
final class RoundedShape {
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath("bloodstaff", "textures/gui/shape.png");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("bloodstaff", "pipeline/rounded_shape"))
            .withVertexShader(Identifier.fromNamespaceAndPath("bloodstaff", "core/rounded_shape"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("bloodstaff", "core/rounded_shape"))
            .withBindGroupLayout(com.mojang.renderpearl.api.pipeline.BindGroupLayout.builder().withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER).build())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR).withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(java.util.Optional.empty())
            .withCull(false).build();

    private RoundedShape() {}

    static void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int radius, int color, boolean outline) {
        if (width <= 0 || height <= 0 || color >>> 24 == 0) return;
        int r = Math.clamp(radius, 0, Math.min(2047, Math.min(width, height) / 2));
        if (width >= 4096 || height >= 4096) {
            // GUI-scale values cannot normally reach this. Avoid lossy packed dimensions.
            if (outline) {
                graphics.fill(x,y,x+width,y+1,color); graphics.fill(x,y+height-1,x+width,y+height,color);
                graphics.fill(x,y+1,x+1,y+height-1,color); graphics.fill(x+width-1,y+1,x+width,y+height-1,color);
            } else graphics.fill(x,y,x+width,y+height,color);
            return;
        }
        // Sign gives each corner's local position. Integers fit exactly in the UV float mantissa.
        // Reusing one texture/pipeline lets Minecraft batch adjacent shapes; pose/scissor stay native.
        int packedX = width + r * 4096;
        int packedY = height + (outline ? 4096 : 0);
        graphics.blit(PIPELINE, WHITE, x, y, -packedX, -packedY, width, height,
                packedX * 2, packedY * 2, 1, 1, color);
    }
}
