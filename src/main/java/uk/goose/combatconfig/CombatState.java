package uk.goose.combatconfig;

import java.util.*;

public final class CombatState {
    private record Timer(long expires, long paused) {}
    private final Map<UUID, Timer> timers = new HashMap<>();
    private final Set<UUID> bypass = new HashSet<>();
    private boolean dirty;
    public boolean tag(UUID id, long now, long duration, boolean refresh) {
        boolean newlyTagged = remaining(id, now) == 0;
        if (newlyTagged || refresh) { timers.put(id, new Timer(now + duration, -1)); dirty = true; }
        return newlyTagged;
    }
    public long remaining(UUID id, long now) {
        Timer t=timers.get(id);
        return t==null ? 0 : Math.max(0,t.paused >= 0 ? t.paused : t.expires-now);
    }
    public boolean restrict(UUID id,long now,long cooldown) {
        Timer t=timers.get(id);
        return t!=null && (t.paused >= 0 ? t.paused > 0 : t.expires + cooldown > now);
    }
    public boolean untag(UUID id) { boolean removed=timers.remove(id)!=null; dirty |= removed; return removed; }
    public void pause(UUID id,long now) {
        Timer t=timers.get(id);
        if(t!=null && t.paused < 0 && t.expires>now) { timers.put(id,new Timer(0,t.expires-now)); dirty=true; }
    }
    public void resume(UUID id,long now) {
        Timer t=timers.get(id);
        if(t!=null && t.paused>=0) {timers.put(id,new Timer(now+t.paused,-1)); dirty=true;}
    }
    public void resumeAll(long now) { for(UUID id:List.copyOf(timers.keySet())) resume(id,now); }
    public void pauseOffline(Set<UUID> online,long now){for(UUID id:List.copyOf(timers.keySet()))if(!online.contains(id))pause(id,now);}
    public boolean hasRunningTimers(long now){return timers.values().stream().anyMatch(t->t.paused<0&&t.expires>now);}
    public boolean bypass(UUID id) { return bypass.contains(id); }
    public boolean toggleBypass(UUID id) { dirty=true; if(bypass.remove(id))return false; bypass.add(id);return true; }
    public void prune(long now,long cooldown) {
        boolean removed=timers.entrySet().removeIf(e->e.getValue().paused>=0? e.getValue().paused==0: e.getValue().expires+cooldown<=now);
        dirty |= removed;
    }
    public int count(long now){return (int)timers.keySet().stream().filter(id->remaining(id,now)>0).count();}
    public boolean dirty(){return dirty;}
    public void markClean(){dirty=false;}
    public static final class Snapshot {
        public int schemaVersion=1;
        public Map<String,Long> expiry=new TreeMap<>();
        public Map<String,Long> paused=new TreeMap<>();
        public Set<String> bypass=new TreeSet<>();
    }
    public Snapshot snapshot(long now,boolean pauseOffline,long cooldown) {
        Snapshot s=new Snapshot();
        for(var e:timers.entrySet()) {
            Timer t=e.getValue();
            if(t.paused>=0 && t.paused>0) s.paused.put(e.getKey().toString(),t.paused);
            else if(t.paused<0 && pauseOffline && t.expires>now) s.paused.put(e.getKey().toString(),t.expires-now);
            else if(t.paused<0 && t.expires+cooldown>now) s.expiry.put(e.getKey().toString(),t.expires);
        }
        bypass.forEach(id->s.bypass.add(id.toString())); return s;
    }
    public void restore(Snapshot s,long now,boolean pauseOffline,long cooldown) {
        if(s==null||s.schemaVersion!=1||s.expiry==null||s.paused==null||s.bypass==null) throw new IllegalArgumentException("Invalid combat-state schema");
        Map<UUID,Timer> loaded=new HashMap<>();
        Set<UUID> bypassLoaded=new HashSet<>();
        if((long)s.expiry.size()+s.paused.size()+s.bypass.size()>100000) throw new IllegalArgumentException("Too many state entries");
        s.expiry.forEach((id,v)->{UUID key=UUID.fromString(id);if(v==null||v<0||v>now+90_000_000L)throw new IllegalArgumentException("Invalid expiry");if(v+cooldown>now)loaded.put(key,pauseOffline&&v>now?new Timer(0,v-now):new Timer(v,-1));});
        s.paused.forEach((id,v)->{UUID key=UUID.fromString(id);if(v==null||v<0||v>86_400_000L||loaded.containsKey(key))throw new IllegalArgumentException("Invalid paused timer");if(v>0)loaded.put(key,pauseOffline?new Timer(0,v):new Timer(now+v,-1));});
        s.bypass.forEach(id->bypassLoaded.add(UUID.fromString(id)));
        timers.clear();timers.putAll(loaded);bypass.clear();bypass.addAll(bypassLoaded);dirty=false;
    }
}
