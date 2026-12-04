package ru.bloodstaff.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.client.gui.render.state.BlitRenderState;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import ru.bloodstaff.client.gui.FontBatchAccess;
import ru.bloodstaff.client.gui.FontGlyphBatchState;
import ru.bloodstaff.client.gui.FontGlyphRun;

/**
 * Uses native blit setup once to capture the current texture, copied transform,
 * intersected scissor and bounds. All other GuiGraphics calls remain untouched.
 */
@Mixin(GuiGraphics.class)
public abstract class FontGlyphBatchMixin implements FontBatchAccess {
    @Unique private FontGlyphRun bloodstaff$pendingGlyphs;
    @Unique private float bloodstaff$fontX, bloodstaff$fontY, bloodstaff$fontSize;

    @Override public void bloodstaff$submitGlyphRun(FontGlyphRun run, Identifier texture,
                                                    float x, float y, float size, int color) {
        if (bloodstaff$pendingGlyphs != null) throw new IllegalStateException("Nested custom font submission");
        int left = run.left(x, size), top = run.top(y, size);
        int width = run.right(x, size) - left, height = run.bottom(y, size) - top;
        if (width <= 0 || height <= 0) return;
        bloodstaff$pendingGlyphs = run;
        bloodstaff$fontX = x; bloodstaff$fontY = y; bloodstaff$fontSize = size;
        try {
            var atlas = Minecraft.getInstance().getTextureManager().getTexture(texture);
            bloodstaff$invokeSubmitBlit(RenderPipelines.GUI_TEXTURED, atlas.getTextureView(), atlas.getSampler(),
                    left, top, left + width, top + height, 0, 1, 0, 1, color);
        } finally {
            bloodstaff$pendingGlyphs = null;
        }
    }

    @Invoker("submitBlit")
    public abstract void bloodstaff$invokeSubmitBlit(RenderPipeline pipeline, GpuTextureView texture, GpuSampler sampler,
                                                     int x0, int y0, int x1, int y1,
                                                     float u0, float u1, float v0, float v1, int color);

    @ModifyArg(method = "submitBlit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/render/state/GuiRenderState;submitGuiElement(Lnet/minecraft/client/gui/render/state/GuiElementRenderState;)V"), index = 0)
    private GuiElementRenderState bloodstaff$batchOwnGlyphs(GuiElementRenderState original) {
        if (bloodstaff$pendingGlyphs == null) return original;
        if (!(original instanceof BlitRenderState blit))
            throw new IllegalStateException("Unexpected custom-font blit context");
        return new FontGlyphBatchState(blit, bloodstaff$pendingGlyphs,
                bloodstaff$fontX, bloodstaff$fontY, bloodstaff$fontSize);
    }
}
