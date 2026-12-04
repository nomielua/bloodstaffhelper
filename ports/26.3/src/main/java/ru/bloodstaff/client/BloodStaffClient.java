package ru.bloodstaff.client;

import java.nio.file.*;
import java.io.IOException;
import com.google.gson.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.fabricmc.fabric.api.client.command.v2.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.platform.InputConstants;
import org.slf4j.LoggerFactory;
import ru.bloodstaff.client.config.ClientConfig;
import ru.bloodstaff.client.staff.*;
import ru.bloodstaff.client.hud.*;
public final class BloodStaffClient implements ClientModInitializer {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("BloodStaffHelper");
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    private static ClientConfig config=new ClientConfig();
    private static Path configFile;
    private static boolean openRequested;
    public static ClientConfig config(){return config;}
    public static void saveConfig(){
        config.sanitize();if(configFile==null)return;
        try{Files.createDirectories(configFile.getParent());Path tmp=configFile.resolveSibling("client.json.tmp");
            Files.writeString(tmp,GSON.toJson(config));
            try{Files.move(tmp,configFile,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException unsupported){Files.move(tmp,configFile,StandardCopyOption.REPLACE_EXISTING);}
        }catch(IOException failure){LOG.error("Could not save local settings",failure);}
    }
    private static void load(Path dir){
        configFile=dir.resolve("bloodstaff/client.json");
        if(Files.isRegularFile(configFile))try{
            if(Files.size(configFile)>512_000)throw new IOException("Settings too large");
            var loaded=GSON.fromJson(Files.readString(configFile),ClientConfig.class);
            if(loaded!=null)config=loaded;
        }catch(Exception invalid){
            LOG.warn("Invalid settings; preserving file and using defaults",invalid);
            try{Files.copy(configFile,configFile.resolveSibling("client-invalid-"+System.currentTimeMillis()+".json"));}
            catch(IOException copyFailure){LOG.warn("Could not back up invalid settings",copyFailure);}
            config=new ClientConfig();
        }
        config.sanitize();
    }
    public static void open(){var mc=Minecraft.getInstance();mc.gui.setScreen(new ru.bloodstaff.client.gui.StaffMenuScreen(mc.gui.screen()));}
    @Override public void onInitializeClient(){
        Path directory=FabricLoader.getInstance().getConfigDir();load(directory);
        StaffModules.register(directory);SanctionModules.register(directory);StaffUtilityModules.register(directory);
        var category=KeyMapping.Category.register(Identifier.fromNamespaceAndPath("bloodstaff","main"));
        var menu=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.bloodstaff.open",InputConstants.Type.KEYBOARD,InputConstants.KEY_F8,category));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher,access)->{
            dispatcher.register(ClientCommands.literal("bloodstaffhelper").executes(ctx->{openRequested=true;return 1;}));
            dispatcher.register(ClientCommands.literal("bloodstaff").executes(ctx->{
            // ChatScreen closes after dispatch; open on the next client tick.
            openRequested=true;return 1;
        }));});
        ClientCommandRegistrationCallback.EVENT.register((dispatcher,access)->dispatcher.register(
                ClientCommands.literal("bloodstaff").then(ClientCommands.literal("timer")
                        .then(ClientCommands.literal("stop").executes(ctx->{StaffModules.stopTimer();return 1;})))));
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            while(menu.consumeClick())open();
            if(openRequested){openRequested=false;open();}
            StaffModules.tick(mc);SanctionModules.tick(mc);StaffUtilityModules.tick(mc);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->{
            openRequested=false;
            StaffModules.disconnected();SanctionModules.disconnected();StaffUtilityModules.disconnected();FeatureAlerts.clear();HudRenderer.clear();
        });
        HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT,Identifier.fromNamespaceAndPath("bloodstaff","staff_hud"),(g,delta)->{
            var mc=Minecraft.getInstance();HudRenderer.clear();
            if(mc.player==null||mc.gui.hud.isHidden()||config.hideChat)return;
            if(config.spectatorTimer.enabled)StaffWidgets.timer(g,config,false);
            if(config.staffStats.enabled)StaffWidgets.stats(g,config,false);
            StaffWidgets.status(g,config,false);StaffUtilityModules.renderChecks(g);FeatureAlerts.render(g);
        });
        ScreenEvents.AFTER_INIT.register((mc,screen,width,height)->{
            if(screen instanceof ChatScreen)ScreenMouseEvents.allowMouseClick(screen).register((s,e)->!StaffWidgets.clickTimer(e.x(),e.y(),e.button()));
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc->{saveConfig();StaffModules.close();SanctionModules.close();StaffUtilityModules.close();});
        LOG.info("Standalone staff tools initialized; local config: {}",configFile);
    }
}
