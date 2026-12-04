package ru.bloodstaff.client.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import ru.bloodstaff.client.staff.*;
@Mixin(ChatComponent.class)
public abstract class StaffChatMixin implements ru.bloodstaff.client.modules.StaffChatRefresh {
    @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final private java.util.List<net.minecraft.client.multiplayer.chat.GuiMessage> allMessages;
    @org.spongepowered.asm.mixin.Shadow protected abstract void refreshTrimmedMessages();
    @Override public void bloodstaff$refreshNicknames(){
        if(net.minecraft.client.Minecraft.getInstance().getConnection()==null)return;
        boolean changed=false;
        for(int i=0;i<allMessages.size();i++){
            var old=allMessages.get(i);var display=StaffModules.decorateNicknames(old.content());
            if(display!=old.content()){
                allMessages.set(i,new net.minecraft.client.multiplayer.chat.GuiMessage(old.addedTime(),display,old.signature(),old.source(),old.tag()));changed=true;
            }
        }
        if(changed)refreshTrimmedMessages();
    }
    @ModifyVariable(method="addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private Component bloodstaff$decorate(Component original,Component ignored,MessageSignature signature,net.minecraft.client.multiplayer.chat.GuiMessageSource source,GuiMessageTag tag){
        return StaffUtilityModules.display(StaffModules.receiveForDisplay(original,signature));
    }
}
