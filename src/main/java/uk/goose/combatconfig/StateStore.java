package uk.goose.combatconfig;
import java.io.IOException;
import java.nio.file.*;
final class StateStore {
    private final Path file,backup;
    StateStore(Path root){file=root.resolve("combat-state.json");backup=root.resolve("combat-state.json.bak");}
    void load(CombatState state,Config c){
        if(!c.persistence.enabled)return;
        for(Path p:new Path[]{file,backup}){
            if(!Files.exists(p))continue;
            try{
                if(Files.size(p)>8_388_608)throw new IOException("State file exceeds limit");
                CombatState.Snapshot snapshot=ConfigManager.GSON.fromJson(Files.readString(p),CombatState.Snapshot.class);
                state.restore(snapshot,System.currentTimeMillis(),c.persistence.pauseOffline,c.elytra.cooldownSeconds*1000L);
                if(p.equals(backup))CombatConfigMod.LOGGER.warn("CombatConfig recovered timers from backup");
                return;
            }catch(IOException|RuntimeException e){CombatConfigMod.LOGGER.warn("CombatConfig could not read {}: {}",p.getFileName(),e.getClass().getSimpleName());CombatConfigMod.reportError("Persistent combat state file could not be read; attempting recovery.");}
        }
    }
    void save(CombatState state,Config c,boolean force) {
        if(!c.persistence.enabled || (!force&&!state.dirty()&&!(c.persistence.pauseOffline&&state.hasRunningTimers(System.currentTimeMillis()))))return;
        try{
            if(Files.isRegularFile(file)&&Files.size(file)<=8_388_608){
                String old=Files.readString(file);
                try { CombatState check=new CombatState();
                    check.restore(ConfigManager.GSON.fromJson(old,CombatState.Snapshot.class),System.currentTimeMillis(),c.persistence.pauseOffline,c.elytra.cooldownSeconds*1000L);
                    AtomicFiles.write(backup,old);
                }catch(RuntimeException ignored){/* Never replace a recovery file with malformed state. */}
            }
            AtomicFiles.write(file,ConfigManager.GSON.toJson(state.snapshot(System.currentTimeMillis(),c.persistence.pauseOffline,c.elytra.cooldownSeconds*1000L)));
            state.markClean();
        }catch(IOException|RuntimeException e){CombatConfigMod.LOGGER.error("CombatConfig state save failed: {}",e.getClass().getSimpleName());CombatConfigMod.reportError("Persistent combat state could not be saved.");}
    }
}
