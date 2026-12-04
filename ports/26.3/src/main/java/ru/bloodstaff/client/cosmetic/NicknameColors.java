package ru.bloodstaff.client.cosmetic;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import ru.bloodstaff.client.BloodStaffClient;

/** Reads only the existing BloodHelper cache when the companion mod is installed. */
public final class NicknameColors {
    private static final boolean COMPANION = FabricLoader.getInstance().isModLoaded("bloodhelper");
    private static java.lang.reflect.Method companionPalette;
    private static boolean bridgeResolved;
    private NicknameColors() {}

    public static Optional<NicknamePalette> palette(UUID uuid, String name) {
        if (!COMPANION || !BloodStaffClient.config().nicknameColors || BloodStaffClient.config().hideChat) {
            return Optional.empty();
        }
        return fromCompanion(uuid, name);
    }

    private static Optional<NicknamePalette> fromCompanion(UUID uuid,String name){
        try{
            if(!bridgeResolved){
                bridgeResolved=true;
                companionPalette=Class.forName("ru.bloodhelper.client.cosmetic.CosmeticNames").getMethod("palette",UUID.class,String.class,boolean.class);
            }
            if(companionPalette==null)return Optional.empty();
            Optional<?> result=(Optional<?>)companionPalette.invoke(null,uuid,name,false);
            if(result.isEmpty())return Optional.empty();
            Object p=result.get();Class<?> type=p.getClass();
            @SuppressWarnings("unchecked") var colors=(List<Integer>)type.getMethod("colors").invoke(p);
            return Optional.of(new NicknamePalette(colors,(boolean)type.getMethod("animated").invoke(p),(boolean)type.getMethod("stepped").invoke(p),(int)type.getMethod("periodMs").invoke(p),(boolean)type.getMethod("leftToRight").invoke(p)));
        }catch(ReflectiveOperationException|RuntimeException unavailable){return Optional.empty();}
    }
}
