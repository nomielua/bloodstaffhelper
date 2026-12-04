package ru.bloodstaff.client.mixin;

import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodstaff.client.staff.NicknameCopyModule;
@Mixin(ChatScreen.class)
public abstract class StaffChatScreenMixin {
    @Inject(method="init",at=@At("TAIL"))
    private void bloodstaff$refresh(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        ((ru.bloodstaff.client.modules.StaffChatRefresh)net.minecraft.client.Minecraft.getInstance().gui.hud.getChat()).bloodstaff$refreshNicknames();
    }
    @Inject(method="handleComponentClicked",at=@At("HEAD"),cancellable=true)
    private void bloodstaff$nickname(Style style,boolean insertion,CallbackInfoReturnable<Boolean> ci){
        if(NicknameCopyModule.clicked(style,insertion))ci.setReturnValue(true);
    }
}
