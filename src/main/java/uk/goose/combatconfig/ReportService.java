package uk.goose.combatconfig;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Opt-in HTTPS email-API transport. No credentials or player details are stored. */
final class ReportService {
    enum Category { MANUAL, VERSION, CONFIG, LIFECYCLE, ERROR, DEPENDENCY, UPDATE, DAILY }
    record Message(String endpoint,String to,String subject,String body,int timeout,int retries) {}
    interface Transport { void send(Message message) throws Exception; }
    private final Transport transport;
    private final ThreadPoolExecutor worker;
    private final Map<Category,Long> lastSubmitted=new EnumMap<>(Category.class);
    private long lastUpdate;
    private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
    ReportService(){this(null);}
    ReportService(Transport custom){
        worker=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(64),r->{Thread t=new Thread(r,"combatconfig-report");t.setDaemon(true);return t;},new ThreadPoolExecutor.AbortPolicy());
        transport=custom==null?this::deliver:custom;
    }
    private boolean allowed(Config.Reporting c,Category cat){
        return c.enabled&&switch(cat){
            case MANUAL->true;case VERSION->c.reportVersion;case CONFIG->c.reportConfigChanges;case LIFECYCLE->c.reportLifecycle;
            case ERROR->c.reportErrors;case DEPENDENCY->c.reportDependencies;case UPDATE->c.reportUpdates;case DAILY->c.dailyStatistics;};
    }
    synchronized String submit(Config c,Category cat,String body){
        Config.Reporting r=c.reporting;
        if(!allowed(r,cat))return "Reporting or this category is disabled.";
        long now=System.currentTimeMillis();
        if(now-lastSubmitted.getOrDefault(cat,0L)<1000L*r.rateLimitSeconds)return "Report rate limit reached.";
        if(worker.getQueue().size()>=r.maxQueued)return "Report queue is full.";
        Message message=new Message(r.apiEndpoint,r.recipient,"CombatConfig "+cat.name(),body,r.timeoutSeconds,r.retryLimit);
        try{worker.execute(()->retry(message));lastSubmitted.put(cat,now);return "Report queued for asynchronous delivery.";}
        catch(RejectedExecutionException ex){return "Reporting worker unavailable.";}
    }
    private void retry(Message m){
        for(int n=0;n<=m.retries;n++){
            try{transport.send(m);return;}
            catch(InterruptedException e){Thread.currentThread().interrupt();return;}
            catch(Exception e){
                if(n==m.retries){CombatConfigMod.LOGGER.warn("CombatConfig report delivery failed after {} attempt(s): {}",n+1,e.getClass().getSimpleName());return;}
                try{Thread.sleep(Math.min(8000,1000L<<n));}catch(InterruptedException ex){Thread.currentThread().interrupt();return;}
            }
        }
    }
    private void deliver(Message m)throws Exception{
        String token=System.getenv("COMBATCONFIG_REPORT_TOKEN");
        if(token==null||token.isBlank())throw new IllegalStateException("Reporting token not configured");
        JsonObject body=new JsonObject();body.addProperty("to",m.to);body.addProperty("subject",m.subject);body.addProperty("body",m.body);
        HttpRequest request=HttpRequest.newBuilder(URI.create(m.endpoint)).timeout(Duration.ofSeconds(m.timeout))
            .header("Authorization","Bearer "+token).header("Content-Type","application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString(),StandardCharsets.UTF_8)).build();
        HttpResponse<Void> response=client.send(request,HttpResponse.BodyHandlers.discarding());
        if(response.statusCode()<200||response.statusCode()>=300)throw new IllegalStateException("Email API rejected request");
    }
    synchronized String checkUpdates(Config config,Consumer<String> callback){
        Config.Reporting c=config.reporting;
        if(!c.updatesEnabled)return "Update checking is disabled.";
        long now=System.currentTimeMillis();
        if(now-lastUpdate<c.updateIntervalMinutes*60_000L)return "Update check rate limit reached.";
        if(worker.getQueue().size()>=c.maxQueued)return "Background queue is full.";
        String endpoint=c.updatesEndpoint;int timeout=c.timeoutSeconds;
        try {
            worker.execute(()->{
                try{
                    javax.net.ssl.HttpsURLConnection connection=(javax.net.ssl.HttpsURLConnection)URI.create(endpoint).toURL().openConnection();
                    connection.setConnectTimeout(timeout*1000);connection.setReadTimeout(timeout*1000);connection.setInstanceFollowRedirects(false);
                    try(InputStream in=connection.getInputStream()){
                        if(connection.getResponseCode()!=200)throw new IllegalStateException("Unexpected HTTP status");
                        byte[] bytes=in.readNBytes(16385);if(bytes.length>16384)throw new IllegalArgumentException("Update response too large");
                        String version=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject().get("version").getAsString();
                        if(!version.matches("[0-9]+\\.[0-9]+\\.[0-9]+([+.-][A-Za-z0-9.\\-]+)?"))throw new IllegalArgumentException("Invalid version response");
                        boolean newer=compare(version,CombatConfigMod.VERSION)>0;
                        String result=newer?"Update available: "+version:"No newer release reported.";
                        callback.accept(result);
                        if(newer)submit(config,Category.UPDATE,result);
                    }finally{connection.disconnect();}
                }catch(Exception e){callback.accept("Update check failed; verify your trusted HTTPS endpoint.");}
            });
            lastUpdate=now;return "Update check queued.";
        }catch(RejectedExecutionException e){return "Background worker unavailable.";}
    }
    private static int compare(String a,String b){
        String[] x=a.split("[+\\-]",2)[0].split("\\."),y=b.split("[+\\-]",2)[0].split("\\.");
        for(int i=0;i<3;i++){int c=new java.math.BigInteger(x[i]).compareTo(new java.math.BigInteger(y[i]));if(c!=0)return c;}return 0;
    }
    void close(){worker.shutdown();try{if(!worker.awaitTermination(2,TimeUnit.SECONDS))worker.shutdownNow();}catch(InterruptedException e){Thread.currentThread().interrupt();worker.shutdownNow();}}
}
