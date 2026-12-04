package ru.bloodstaff.audit;

import java.util.*;
import java.nio.file.*;
import java.lang.reflect.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import ru.bloodstaff.client.BloodStaffClient;
import ru.bloodstaff.client.staff.*;
import ru.bloodstaff.client.gui.*;

/** Runs only in a disposable local world, loaded as an external test mod. */
public final class BloodStaffAudit implements ClientModInitializer {
    private record Step(String name,Runnable action){}
    private final ArrayDeque<Step> steps=new ArrayDeque<>();
    private long started=System.nanoTime(),last,frames,previous;private int checks,phase;
    public void onInitializeClient(){
        ScreenEvents.AFTER_INIT.register((mc,s,w,h)->ScreenEvents.afterExtract(s).register((screen,g,x,y,d)->frames++));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("bloodstaff_audit","frames"),(g,d)->{if(Minecraft.getInstance().gui.screen()==null)frames++;});
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            try{
                if(System.nanoTime()-started>300_000_000_000L)throw new AssertionError("Audit timeout");
                if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
                if(phase==0){if(!(mc.gui.screen() instanceof TitleScreen))return;prepare(mc);phase=1;}
                if(phase==2){if(mc.player==null||mc.getConnection()==null||mc.gui.screen()!=null)return;worldSteps(mc);phase=3;}
                if(frames-previous<5||System.nanoTime()-last<350_000_000L)return;
                previous=frames;last=System.nanoTime();
                var step=steps.poll();
                if(step==null){if(phase==1)return;System.out.println("[STAFF_AUDIT] PASS checks="+checks);mc.stop();return;}
                step.action.run();checks++;System.out.println("[STAFF_AUDIT] "+step.name);
            }catch(Throwable failure){failure.printStackTrace();System.out.println("[STAFF_AUDIT] FAIL");mc.stop();}
        });
    }
    private void add(String name,Runnable action){steps.add(new Step(name,action));}
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private void shot(Minecraft mc,String name){net.minecraft.client.Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,text->{});}
    private static void clickIndex(Screen screen,int index){
        try{
            Field f=ru.bloodstaff.client.modules.ModuleDetailScreen.class.getDeclaredField("actions");f.setAccessible(true);
            var action=((List<?>)f.get(screen)).get(index);Method m=action.getClass().getDeclaredMethod("click");m.setAccessible(true);((Runnable)m.invoke(action)).run();
        }catch(Exception e){throw new AssertionError(e);}
    }
    private static void menuClick(Minecraft mc,int x,int y){
        double scale=Math.max(.1,Math.min(1,Math.min((mc.gui.screen().width-24d)/800,(mc.gui.screen().height-24d)/500)));
        double ox=(mc.gui.screen().width-800*scale)/2,oy=(mc.gui.screen().height-500*scale)/2;
        mc.gui.screen().mouseClicked(new net.minecraft.client.input.MouseButtonEvent(ox+x*scale,oy+y*scale,new net.minecraft.client.input.MouseButtonInfo(0,0)),false);
    }
    private static void scrollBottom(Screen screen){screen.mouseScrolled(screen.width/2d,screen.height/2d,0,-100);}
    private void prepare(Minecraft mc){
        check(mc.gameDirectory.toPath().toAbsolutePath().toString().contains("BloodStaff/qa/"),"isolated run required");
        check(FabricLoader.getInstance().isModLoaded("bloodstaff"),"standalone mod not loaded");
        check(FabricLoader.getInstance().isModLoaded("bloodhelper")==Boolean.getBoolean("bloodstaff.audit.coexist"),"Unexpected BloodHelper presence");
        mc.options.pauseOnLostFocus=false;mc.options.guiScale().set(2);mc.resizeGui();
        add("open branded menu",()->mc.gui.setScreen(new StaffMenuScreen(new TitleScreen())));
        add("menu screenshot",()->shot(mc,"01-staff-menu"));
        add("bundled font and batched glyphs",()->{check(CustomFont.regular().sourceName().contains("SF Pro"),"wrong menu font");check(FontGlyphBatchState.submittedRuns()>0,"font batching inactive");});
        add("resize menu to GUI scale 3",()->{mc.options.guiScale().set(3);mc.resizeGui();});
        add("compact menu screenshot",()->shot(mc,"12-menu-compact"));
        add("main card toggle with real mouse",()->{menuClick(mc,442,136);check(BloodStaffClient.config().staffWorkspace.journal,"main card toggle failed");});
        add("restore GUI scale 2",()->{mc.options.guiScale().set(2);mc.resizeGui();});
        add("toggle back and open appearance",()->{menuClick(mc,442,136);check(!BloodStaffClient.config().staffWorkspace.journal,"main card toggle off failed");menuClick(mc,90,158);});
        add("appearance screenshot",()->shot(mc,"10-appearance"));
        add("change accent with real mouse",()->{menuClick(mc,275,167);check(BloodStaffClient.config().accent==0xFF9C8BF4,"accent click failed");});
        add("return to modules",()->{menuClick(mc,90,120);});
        add("filter modules from real text input",()->{
            menuClick(mc,640,29);
            for(int cp:"журнал".codePoints().toArray())mc.gui.screen().charTyped(new net.minecraft.client.input.CharacterEvent(cp));
        });
        add("filtered screenshot",()->shot(mc,"11-search"));
        add("open filtered card via real mouse",()->{menuClick(mc,250,193);check(mc.gui.screen() instanceof StaffWorkspaceScreen,"filtered card did not open");});
        add("settings",()->mc.gui.setScreen(new StaffSettingsScreen(null)));
        add("toggle timer via rendered control",()->{clickIndex(mc.gui.screen(),1);check(BloodStaffClient.config().spectatorTimer.enabled,"toggle failed");});
        add("settings screenshot",()->shot(mc,"02-staff-settings"));
        add("settings scroll",()->scrollBottom(mc.gui.screen()));
        add("settings bottom",()->shot(mc,"03-staff-settings-bottom"));
        add("workspace",()->mc.gui.setScreen(new StaffWorkspaceScreen(null)));
        add("workspace shift tab",()->clickIndex(mc.gui.screen(),2));
        add("workspace players tab",()->clickIndex(mc.gui.screen(),3));
        add("workspace options tab",()->clickIndex(mc.gui.screen(),4));
        add("workspace settings screenshot",()->shot(mc,"04-workspace"));
        add("punishment builder",()->mc.gui.setScreen(new SanctionScreen(null)));
        add("builder templates",()->clickIndex(mc.gui.screen(),2));
        add("builder options",()->clickIndex(mc.gui.screen(),3));
        add("builder options bottom",()->scrollBottom(mc.gui.screen()));
        add("staff chat",()->mc.gui.setScreen(new StaffChatScreen(null)));
        add("staff chat options",()->clickIndex(mc.gui.screen(),2));
        add("check assistant",()->mc.gui.setScreen(new StaffCheckScreen(null)));
        add("check options",()->scrollBottom(mc.gui.screen()));
        add("rulebook",()->mc.gui.setScreen(new StaffRulebookScreen(null)));
        add("HUD editor",()->mc.gui.setScreen(new StaffHudEditor(null)));
        add("HUD screenshot",()->shot(mc,"05-hud-editor"));
        add("config roundtrip",()->{
            var c=BloodStaffClient.config();c.nicknameCopy=true;c.staffStats.enabled=true;c.staffChat.enabled=true;c.staffChat.reportKeywords="жалоб";c.staffWorkspace.journal=true;c.staffWorkspace.shifts=true;c.staffWorkspace.status=true;c.sanctions.enabled=true;c.staffChecks.enabled=true;c.staffChecks.showTimer=true;c.staffChecks.callCommand="/say %nick%";c.staffChecks.timerSeconds=60;
            c.sanctions.commands.put("BAN","/ban %nick% %duration% %reason%");c.sanctions.previewBan=true;c.sanctions.commandResults=true;
            BloodStaffClient.saveConfig();
            try{var json=new com.google.gson.Gson().fromJson(Files.readString(mc.gameDirectory.toPath().resolve("config/bloodstaff/client.json")),ru.bloodstaff.client.config.ClientConfig.class);
                check(json.nicknameCopy&&json.staffStats.enabled&&json.sanctions.enabled,"settings did not persist");
                if(!Boolean.getBoolean("bloodstaff.audit.coexist"))check(!Files.exists(mc.gameDirectory.toPath().resolve("config/bloodhelper")),"BloodHelper config created");
            }catch(Exception e){throw new AssertionError(e);}
        });
        add("create disposable world",()->{
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);mc.options.renderDistance().set(3);mc.options.simulationDistance().set(5);
            var s=new LevelSettings("BloodStaff audit",GameType.CREATIVE,new LevelSettings.DifficultySettings(Difficulty.PEACEFUL,false,false),true,WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("bloodstaff-audit-"+UUID.randomUUID().toString().substring(0,8),s,new WorldOptions(136L,false,false),registries -> registries.lookupOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),new TitleScreen());phase=2;
        });
    }
    private void worldSteps(Minecraft mc){
        add("open command in actual chat",()->mc.gui.setScreen(new ChatScreen("/bloodstaffhelper",false)));
        add("submit client command from chat",()->mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN,0,0)));
        add("client command survives chat close",()->{check(mc.gui.screen() instanceof StaffMenuScreen,"client command menu was closed by chat");mc.gui.setScreen(null);});
        add("registered F8 binding",()->net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_F8)));
        add("F8 opens menu",()->{check(mc.gui.screen() instanceof StaffMenuScreen,"F8 binding failed");mc.gui.setScreen(null);});
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("bloodhelper")) {
            add("standalone has no nickname roster", () -> {
                check(ru.bloodstaff.client.cosmetic.NicknameColors.palette(mc.player.getUUID(), mc.player.getGameProfile().name()).isEmpty(),
                      "standalone nickname lookup should return an empty palette");
            });
        }
        add("nickname disable option",()->{
            BloodStaffClient.config().nicknameColors=false;
            check(ru.bloodstaff.client.cosmetic.NicknameColors.palette(mc.player.getUUID(),mc.player.getGameProfile().name()).isEmpty(),"nickname toggle ignored");
            BloodStaffClient.config().nicknameColors=true;
        });
        add("show nickname gradient in menu",()->mc.gui.setScreen(new StaffMenuScreen(null)));
        add("nickname gradient screenshot",()->shot(mc,"13-nickname-gradient"));
        add("close nickname preview",()->mc.gui.setScreen(null));
        add("start local staff shift",()->check(StaffModules.startShift(),"shift did not start"));
        add("receive report through real Fabric events",()->{
            StaffModules.commandSent("/reports close 136");
            String text="BLOODSTONE » "+mc.getUser().getName()+" закрыл жалобу #136 на Target с вердиктом: Ложно.";
            Component message=Component.literal(text);ClientReceiveMessageEvents.GAME.invoker().onReceiveGameMessage(message,false);mc.gui.hud.getChat().addServerSystemMessage(message);
            check(StaffModules.counters().reports==1,"report counter");check(StaffModules.journal().search(StaffModules.scope(),"",0,Long.MAX_VALUE).size()==1,"journal");
            check(StaffUtilityModules.reports().search("",true).size()==1,"report buffer");
        });
        add("punishment command preview from chat",()->{
            mc.gui.setScreen(new ChatScreen("/ban Target 1h audit", false));
            mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
        });
        add("command preview remains open",()->check(mc.gui.screen() instanceof SanctionPreviewScreen,"preview missing"));
        add("preview screenshot",()->shot(mc,"06-command-preview"));
        add("enter spectator mode",()->{
            mc.gui.setScreen(null);var server=mc.getSingleplayerServer();var id=mc.player.getUUID();server.execute(()->server.getPlayerList().getPlayer(id).setGameMode(GameType.SPECTATOR));
        });
        add("spectator clock sees live mode",()->check(mc.player.isSpectator()&&StaffModules.clock().running(),"spectator clock did not start"));
        add("spectator clock advances",()->check(StaffModules.clock().millis()>0,"spectator clock stuck"));
        add("leave spectator mode",()->{var server=mc.getSingleplayerServer();var id=mc.player.getUUID();server.execute(()->server.getPlayerList().getPlayer(id).setGameMode(GameType.CREATIVE));});
        add("world HUD",()->mc.gui.setScreen(null));
        add("world screenshot",()->shot(mc,"07-world-hud"));
        add("nickname copy integration",()->{
            Component decorated=StaffModules.decorateNicknames(Component.literal(mc.getUser().getName()));
            final Style[] style={null};decorated.visit((s,t)->{if(s.getClickEvent()!=null)style[0]=s;return Optional.empty();},Style.EMPTY);
            check(style[0]!=null&&NicknameCopyModule.clicked(style[0],false),"nickname click not handled");
            check(mc.keyboardHandler.getClipboard().equals(mc.getUser().getName()),"nickname not copied");
        });
        add("quick sanction opens local draft",()->{
            BloodStaffClient.config().sanctions.quickSanction=true;SanctionModules.openQuick(null,"Target");check(mc.gui.screen() instanceof SanctionScreen,"quick sanction draft missing");
        });
        add("local check timer with configured command",()->{
            var plan=StaffUtilityModules.prepare(mc.getUser().getName(),true);StaffUtilityModules.start(plan);check(StaffUtilityModules.checks().active().isPresent(),"check missing");
            StaffUtilityModules.finish("Audit complete");check(StaffUtilityModules.checks().active().isEmpty(),"check did not finish");
        });
        add("shift pause and resume",()->{StaffModules.pauseShift(true);check(StaffModules.shift().paused(),"pause");StaffModules.pauseShift(false);check(!StaffModules.shift().paused(),"resume");});
        add("finish shift and view journal",()->{check(StaffModules.finishShift()!=null,"shift summary");mc.gui.setScreen(new StaffWorkspaceScreen(null));});
        add("live journal screenshot",()->shot(mc,"08-live-journal"));
        add("rulebook local save",()->{try{StaffUtilityModules.rules().replace(List.of(new StaffRulebook.Rule("1. Аудит","Локальное правило","Пример")));}catch(java.io.IOException e){throw new AssertionError(e);}check(StaffUtilityModules.rules().search("аудит").size()==1,"rules");mc.gui.setScreen(new StaffRulebookScreen(null));});
        add("live rulebook screenshot",()->shot(mc,"09-rules"));
        add("streamer suppression",()->{BloodStaffClient.config().hideChat=true;check(ru.bloodstaff.client.modules.StreamerMode.hideChat(),"hide mode");check(!ru.bloodstaff.client.hud.FeatureAlerts.push("x","x","x","x","x"),"hidden notice");BloodStaffClient.config().hideChat=false;});
        add("disconnect cleanup",()->{StaffModules.disconnected();StaffUtilityModules.disconnected();check(StaffUtilityModules.reports().search("",false).isEmpty(),"report leak");check(StaffUtilityModules.checks().active().isEmpty(),"check leak");});
    }
}
