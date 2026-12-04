package ru.bloodstaff.client.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodstaff.client.gui.CustomFont;

/** Eviction must happen after the deferred GUI renderer has drawn its queue. */
@Mixin(GameRenderer.class)
public abstract class FontAtlasLifecycleMixin {
    @Inject(method = "render", at = @At("RETURN"))
    private void bloodstaff$finishFontFrame(DeltaTracker delta, boolean renderLevel, CallbackInfo ci) {
        CustomFont.endFrame();
    }
}
