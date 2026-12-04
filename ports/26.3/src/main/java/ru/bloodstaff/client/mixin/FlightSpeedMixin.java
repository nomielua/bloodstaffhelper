package ru.bloodstaff.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Abilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodstaff.client.BloodStaffClient;

/** A read-only multiplier: server ability updates and spectator scroll speed remain authoritative. */
@Mixin(Abilities.class)
abstract class FlightSpeedMixin {
    @ModifyReturnValue(method = "getFlyingSpeed", at = @At("RETURN"))
    private float bloodstaff$flightSpeed(float original) {
        var settings = BloodStaffClient.config().flightSpeed;
        if (!settings.enabled) return original;
        var player = Minecraft.getInstance().player;
        if (player == null || player.getAbilities() != (Object)this) return original;
        return original * settings.multiplier(player.isCreative(), player.isSpectator(), player.getAbilities().flying);
    }
}
