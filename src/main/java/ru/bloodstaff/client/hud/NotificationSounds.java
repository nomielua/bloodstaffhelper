package ru.bloodstaff.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import ru.bloodstaff.client.config.NotificationSoundSettings;
public final class NotificationSounds {
    public static void play(Minecraft mc,NotificationSoundSettings.Event event,float pitch,float variation){
        if(ru.bloodstaff.client.BloodStaffClient.config().sounds&&mc.getSoundManager()!=null)
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(),Math.max(.5f,pitch),.35f));
    }
}
