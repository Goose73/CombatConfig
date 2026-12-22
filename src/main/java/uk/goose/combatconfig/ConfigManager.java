package uk.goose.combatconfig;

import com.google.gson.*;
import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import static java.nio.file.StandardOpenOption.*;

final class ConfigManager {
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Gson COMPACT = new GsonBuilder().disableHtmlEscaping().create();
    private final Path path, root, backups, history;
    private Config current = new Config();
    ConfigManager(Path configDir) {
        path=configDir.resolve("combatconfig.json"); root=configDir.resolve("combatconfig");
        backups=root.resolve("backups");history=root.resolve("history.jsonl");
    }
    Path root(){return root;}
    synchronized Config current(){return current;}
    synchronized void initialize() throws IOException {
        if(!Files.exists(path)){current.validate();AtomicFiles.write(path,GSON.toJson(current));return;}
        try{current=read(path);}catch(IOException|RuntimeException ex){
            // Keep the broken source for owner's repair and use safe defaults without overwriting.
            CombatConfigMod.LOGGER.error("CombatConfig rejected configuration; using defaults: {}",ex.getMessage());
            current=new Config();current.validate();
        }
    }
    private static JsonObject readJson(Path file) throws IOException {
        if(Files.size(file)>262144)throw new IllegalArgumentException("Configuration file exceeds size limit");
        JsonElement e=JsonParser.parseString(Files.readString(file));
        if(!e.isJsonObject())throw new IllegalArgumentException("Expected JSON object");
        return e.getAsJsonObject();
    }
    private static Config read(Path file)throws IOException{return decode(readJson(file));}
    private static Config decode(JsonObject json) {
        JsonObject schema=GSON.toJsonTree(new Config()).getAsJsonObject();
        // Missing fields are migrated through default initialisers; unsupported schema is rejected.
        checkShape(json,schema,"");
        Config c=GSON.fromJson(json,Config.class);
        c.validate();return c;
    }
    private static void checkShape(JsonObject data,JsonObject schema,String prefix) {
        for(var e:data.entrySet()){
            String k=e.getKey(),name=prefix+k;
            if(!schema.has(k))throw new IllegalArgumentException("Unknown setting: "+name);
            JsonElement v=e.getValue(),r=schema.get(k);
            if(v==null||v.isJsonNull())throw new IllegalArgumentException("Null setting: "+name);
            if(r.isJsonObject()){
                if(!v.isJsonObject())throw new IllegalArgumentException("Expected object: "+name);
                checkShape(v.getAsJsonObject(),r.getAsJsonObject(),name+".");
            }else{
                if(!v.isJsonPrimitive())throw new IllegalArgumentException("Expected scalar: "+name);
                JsonPrimitive vp=v.getAsJsonPrimitive(),rp=r.getAsJsonPrimitive();
                if(vp.isBoolean()!=rp.isBoolean()||vp.isString()!=rp.isString()||vp.isNumber()!=rp.isNumber())
                    throw new IllegalArgumentException("Invalid type: "+name);
                if(rp.isNumber() && !name.equals("combat.minDamage")) {
                    try{vp.getAsBigDecimal().intValueExact();}catch(ArithmeticException invalidNumber){throw new IllegalArgumentException("Expected bounded integer: "+name);}
                }
            }
        }
    }
    private synchronized JsonObject tree(){return GSON.toJsonTree(current).getAsJsonObject();}
    synchronized List<String> keys(){List<String> keys=new ArrayList<>();collect(tree(),"",keys);return keys;}
    private void collect(JsonObject o,String prefix,List<String> output){
        o.entrySet().forEach(e->{if(e.getValue().isJsonObject())collect(e.getValue().getAsJsonObject(),prefix+e.getKey()+".",output);else output.add(prefix+e.getKey());});
    }
    private static JsonObject container(JsonObject root,String key){
        String[] pieces=key.split("\\.",-1);JsonObject cursor=root;
        for(int i=0;i<pieces.length-1;i++){if(!cursor.has(pieces[i])||!cursor.get(pieces[i]).isJsonObject())throw new IllegalArgumentException("Unknown setting: "+key);cursor=cursor.getAsJsonObject(pieces[i]);}
        return cursor;
    }
    private static String leaf(String key){return key.substring(key.lastIndexOf('.')+1);}
    synchronized String get(String key){
        JsonObject parent=container(tree(),key);JsonElement v=parent.get(leaf(key));
        if(v==null||!v.isJsonPrimitive())throw new IllegalArgumentException("Unknown scalar setting: "+key);
        return redacted(key,v);
    }
    private static String redacted(String key,JsonElement value) {
        if(key.equals("reporting.recipient")||key.endsWith("Endpoint"))return value.getAsString().isEmpty()?"(not set)":"(configured)";
        return value.toString();
    }
    synchronized void set(String key,String raw,String actor)throws IOException {
        if(key.equals("schemaVersion"))throw new IllegalArgumentException("Schema version cannot be changed manually");
        JsonObject candidate=tree(),parent=container(candidate,key);JsonElement previous=parent.get(leaf(key));
        if(previous==null||!previous.isJsonPrimitive())throw new IllegalArgumentException("Unknown scalar setting: "+key);
        JsonPrimitive p=previous.getAsJsonPrimitive();
        JsonElement v=p.isString()?new JsonPrimitive(raw):JsonParser.parseString(raw);
        parent.add(leaf(key),v);
        commit(decode(candidate),actor,"set "+key,true);
    }
    synchronized void reload(String actor)throws IOException{commit(read(path),actor,"reload",false);}
    synchronized String backup()throws IOException{
        Files.createDirectories(backups);String filename="backup-"+System.currentTimeMillis()+"-"+UUID.randomUUID().toString().substring(0,8)+".json";
        AtomicFiles.write(backups.resolve(filename),GSON.toJson(current));pruneBackups(current.persistence.backupRetention);return filename;
    }
    synchronized List<String> backupNames()throws IOException{
        if(!Files.isDirectory(backups))return List.of();
        try(var s=Files.list(backups)){return s.filter(p->p.getFileName().toString().matches("backup-[0-9]+-[a-f0-9]{8}\\.json")).sorted(Comparator.reverseOrder()).map(p->p.getFileName().toString()).toList();}
    }
    synchronized void restore(String name,String actor)throws IOException{
        if(!name.matches("backup-[0-9]+-[a-f0-9]{8}\\.json"))throw new IllegalArgumentException("Invalid backup name");
        Path chosen=backups.resolve(name).normalize();
        if(!chosen.getParent().equals(backups.normalize())||!Files.isRegularFile(chosen,LinkOption.NOFOLLOW_LINKS))throw new IllegalArgumentException("Backup not found");
        commit(read(chosen),actor,"restore "+name,true);
    }
    private void pruneBackups(int max)throws IOException{List<String> names=backupNames();for(int i=max;i<names.size();i++)Files.deleteIfExists(backups.resolve(names.get(i)));}
    private synchronized void commit(Config next,String actor,String action,boolean write)throws IOException{
        next.validate();Config old=current;
        String diff=diff(GSON.toJsonTree(old).getAsJsonObject(),GSON.toJsonTree(next).getAsJsonObject(),"");
        if(diff.isEmpty())return;
        backup();
        if(write)AtomicFiles.write(path,GSON.toJson(next));
        current=next;
        try{record(actor,action,diff);pruneBackups(next.persistence.backupRetention);}
        catch(IOException e){CombatConfigMod.LOGGER.error("CombatConfig applied configuration but audit/retention failed: {}",e.getMessage());}
        CombatConfigMod.onConfigChanged(old,next,action,diff);
    }
    private String diff(JsonObject a,JsonObject b,String prefix){
        List<String> changes=new ArrayList<>();
        for(String k:a.keySet()){
            JsonElement av=a.get(k),bv=b.get(k);String key=prefix+k;
            if(!av.equals(bv)){
                if(av.isJsonObject())changes.add(diff(av.getAsJsonObject(),bv.getAsJsonObject(),key+"."));
                else changes.add(key+": "+redacted(key,av)+" -> "+redacted(key,bv));
            }
        }return String.join("; ",changes);
    }
    private void record(String actor,String action,String diff)throws IOException{
        Files.createDirectories(root);
        JsonObject log=new JsonObject();log.addProperty("time",Instant.now().toString());log.addProperty("actor",actor);log.addProperty("action",action);log.addProperty("changes",diff);
        Files.writeString(history,COMPACT.toJson(log)+"\n",CREATE,APPEND);
        if(Files.size(history)>8_388_608L){
            // Keep a bounded latest audit record on exceptional oversized history.
            AtomicFiles.write(history,COMPACT.toJson(log)+"\n");return;
        }
        List<String> lines=Files.readAllLines(history);
        if(lines.size()>current.performance.historyRetention){int from=lines.size()-current.performance.historyRetention;AtomicFiles.write(history,String.join("\n",lines.subList(from,lines.size()))+"\n");}
    }
    synchronized List<String> history()throws IOException{
        if(!Files.exists(history))return List.of();
        if(Files.size(history)>8_388_608L)throw new IOException("History exceeds safe read limit");
        List<String> x=Files.readAllLines(history);
        return x.subList(Math.max(0,x.size()-10),x.size());
    }
}
