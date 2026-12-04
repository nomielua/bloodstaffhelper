package ru.bloodstaff.client.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodstaff.client.staff.SanctionModules;
import ru.bloodstaff.client.staff.StaffModules;

/** Preview only locally configured commands; the server retains all permission checks. */
@Mixin(ClientPacketListener.class)
public abstract class StaffCommandPreviewMixin {
    @Inject(method="sendCommand", at=@At("HEAD"), cancellable=true)
    private void bloodstaff$reviewCommand(String command, CallbackInfo callback) {
        if (SanctionModules.interceptChat("/" + command)) callback.cancel();
    }
    /** Both vanilla send branches return after queuing a packet; cancelled HEAD paths do not reach these returns. */
    @Inject(method="sendCommand", at=@At("RETURN"))
    private void bloodstaff$sentCommand(String command, CallbackInfo callback) {
        StaffModules.commandSent("/" + command);
    }
    @Inject(method="sendUnsignedCommand", at=@At("RETURN"), require=0)
    private void bloodstaff$sentUnsigned(String command, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValue()) StaffModules.commandSent("/" + command);
    }
}
