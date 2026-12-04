package ru.bloodstaff.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodstaff.client.BloodStaffClient;

/** Vanilla adjusts and stores the base speed when scrolling; never feed our multiplier back into it. */
@Mixin(MouseHandler.class)
abstract class FlightScrollMixin {
    @ModifyExpressionValue(method = "onScroll", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Abilities;getFlyingSpeed()F"))
    private float bloodstaff$baseScrollSpeed(float effective) {
        var settings = BloodStaffClient.config().flightSpeed;
        if (!settings.enabled) return effective;
        var player = Minecraft.getInstance().player;
        if (player == null) return effective;
        return effective / settings.multiplier(player.isCreative(), player.isSpectator(), player.getAbilities().flying);
    }
}
