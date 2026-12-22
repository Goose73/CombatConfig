package uk.goose.combatconfig;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.util.*;

public final class CombatConfigMod implements ModInitializer {
    static final Logger LOGGER=LoggerFactory.getLogger("CombatConfig");
    static final String VERSION="1.0.0+mc26.2-dev";
    static ConfigManager manager;
    static final CombatState STATE=new CombatState();
    static StateStore store;
    static ReportService reports;
    private static final Set<UUID> notified=new HashSet<>();
    private static final Set<UUID> online=new HashSet<>();
    private static final Map<UUID,Long> blockedMessage=new HashMap<>();
    private static long ticks;
    private static long lastSave;
    private static long combatEvents,blockedFlights;
    private static long lastDaily=System.currentTimeMillis(),dailyEntries,dailyBlocked,lastUpdatePoll;
    public static Config config(){return manager==null?new Config():manager.current();}
    @Override public void onInitialize(){
        manager=new ConfigManager(FabricLoader.getInstance().getConfigDir());
        try{manager.initialize();}catch(IOException e){LOGGER.error("CombatConfig configuration initialization failed: {}",e.getMessage());}
        store=new StateStore(manager.root());
        reports=new ReportService();
        ServerLifecycleEvents.SERVER_STARTED.register(server->{store.load(STATE,config());lastSave=System.currentTimeMillis();LOGGER.info("CombatConfig {} started; independent combat detection enabled={}",VERSION,config().enabled);
            reports.submit(config(),ReportService.Category.VERSION,"CombatConfig version "+VERSION);
            reports.submit(config(),ReportService.Category.LIFECYCLE,"CombatConfig started");
            FabricLoader.getInstance().getModContainer("combatpersistence").ifPresent(mod->{
                String v=mod.getMetadata().getVersion().getFriendlyString();
                if(!v.equals("1.10.0+26.2"))reports.submit(config(),ReportService.Category.DEPENDENCY,"CombatPersistence version not verified by CombatConfig: "+v);
            });
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server->{store.save(STATE,config(),true);reports.submit(config(),ReportService.Category.LIFECYCLE,"CombatConfig server stopping");LOGGER.info("CombatConfig stopped");});
        ServerLifecycleEvents.SERVER_STOPPED.register(server->reports.close());
        ServerLivingEntityEvents.AFTER_DAMAGE.register(CombatDetector::afterDamage);
        ServerTickEvents.END_SERVER_TICK.register(CombatConfigMod::tick);
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->{ServerPlayer p=handler.getPlayer();online.add(p.getUUID());STATE.resume(p.getUUID(),System.currentTimeMillis());applyExistingRestriction(p);});
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{UUID id=handler.getPlayer().getUUID();online.remove(id);if(config().persistence.pauseOffline)STATE.pause(id,System.currentTimeMillis());notified.remove(id);blockedMessage.remove(id);});
        CommandRegistrationCallback.EVENT.register((d,ctx,selection)->CommandRegistrar.register(d));
    }
    static boolean isBypass(ServerPlayer player) {
        Config.Permissions p=config().permissions;
        return p.enableBypass && (STATE.bypass(player.getUUID()) || (p.autoOperatorBypass && Commands.LEVEL_GAMEMASTERS.check(player.permissions())));
    }
    static boolean restricted(ServerPlayer p){Config c=config();return c.enabled&&c.elytra.enabled&&!isBypass(p)&&STATE.restrict(p.getUUID(),System.currentTimeMillis(),c.elytra.cooldownSeconds*1000L);}
    public static boolean blockNewFlight(ServerPlayer p) {
        if(!config().elytra.preventNew||!restricted(p))return false;
        blockedNotice(p);return true;
    }
    public static boolean blockFirework(ServerPlayer p){
        if(!config().elytra.restrictFireworks||!restricted(p))return false;
        blockedNotice(p);return true;
    }
    private static void blockedNotice(ServerPlayer p){
        long now=System.currentTimeMillis();long prior=blockedMessage.getOrDefault(p.getUUID(),0L);
        if(now-prior>=1000L){blockedFlights++;dailyBlocked++;blockedMessage.put(p.getUUID(),now);if(config().notifications.flightBlocked)notice(p,config().notifications.blockedText);}
    }
    static void applyExistingRestriction(ServerPlayer p) {
        if(config().elytra.cancelExisting&&restricted(p)&&p.isFallFlying())p.stopFallFlying();
    }
    static boolean tag(ServerPlayer p,boolean force){
        if(!force&&(!config().enabled||isBypass(p)))return false;
        Config c=config();boolean entry=STATE.tag(p.getUUID(),System.currentTimeMillis(),c.combat.durationSeconds*1000L,force||c.combat.refreshOnHit);
        if(entry){combatEvents++;dailyEntries++;notified.add(p.getUUID());if(c.notifications.entry)notice(p,c.notifications.enterText);}
        applyExistingRestriction(p);
        return entry;
    }
    static void untag(ServerPlayer p){
        STATE.untag(p.getUUID());notified.remove(p.getUUID());if(config().notifications.exit)notice(p,config().notifications.exitText);
    }
    private static void notice(ServerPlayer p,String s){
        notify(p,s);
        if(config().notifications.sounds)p.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(),0.5F,1.0F);
    }
    private static void notify(ServerPlayer p,String s){
        if(!s.isEmpty())p.sendSystemMessage(Component.literal(s).withStyle(ChatFormatting.valueOf(config().notifications.colour)),true);
    }
    private static void tick(MinecraftServer server) {
        Config c=config();long now=System.currentTimeMillis();ticks++;
        if(ticks%c.performance.tickInterval!=0)return;
        for(ServerPlayer p:server.getPlayerList().getPlayers()){
            UUID id=p.getUUID();long left=STATE.remaining(id,now);
            // Restrictions also apply during the post-combat cooldown.
            applyExistingRestriction(p);
            if(c.enabled && !isBypass(p) && left>0){
                notified.add(id);
                if(c.notifications.actionBarCountdown&&ticks%c.notifications.intervalTicks<c.performance.tickInterval)
                    notify(p,c.notifications.countdownText.replace("{seconds}",Long.toString((left+999)/1000)));
            }else if(notified.remove(id)&&c.enabled&&c.notifications.exit){notice(p,c.notifications.exitText);}
        }
        STATE.prune(now,c.elytra.cooldownSeconds*1000L);
        if(now-lastSave>=c.persistence.saveIntervalSeconds*1000L){lastSave=now;store.save(STATE,c,false);}
        if(c.reporting.updatesEnabled&&now-lastUpdatePoll>=c.reporting.updateIntervalMinutes*60_000L){
            lastUpdatePoll=now;reports.checkUpdates(c,result->LOGGER.info("CombatConfig update check: {}",result));
        }
        if(now-lastDaily>=86_400_000L){
            if(c.reporting.dailyStatistics)reports.submit(c,ReportService.Category.DAILY,"Daily totals: combat entries="+dailyEntries+", blocked flight attempts="+dailyBlocked);
            dailyEntries=dailyBlocked=0;lastDaily=now;
        }
    }
    static void onConfigChanged(Config old,Config next,String action,String redactedChanges){
        if(old.persistence.pauseOffline&&!next.persistence.pauseOffline)STATE.resumeAll(System.currentTimeMillis());
        if(!old.persistence.pauseOffline&&next.persistence.pauseOffline)STATE.pauseOffline(online,System.currentTimeMillis());
        LOGGER.info("CombatConfig configuration changed: {}",action);
        if(reports!=null)reports.submit(next,ReportService.Category.CONFIG,"Configuration changed: "+action+"; "+redactedChanges);
    }
    static void reportError(String summary){if(reports!=null)reports.submit(config(),ReportService.Category.ERROR,summary);}
    static String manualReportBody(){return "CombatConfig "+VERSION+" | enabled="+config().enabled+" | schema="+config().schemaVersion+(config().reporting.dailyStatistics?" | entries="+combatEvents+" | blocked flights="+blockedFlights:"");}
    static String status(){return "CombatConfig "+VERSION+" | enabled="+config().enabled+" | tagged="+STATE.count(System.currentTimeMillis())+" | entry events="+combatEvents+" | blocked flight attempts="+blockedFlights;}
}
