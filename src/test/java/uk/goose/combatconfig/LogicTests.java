package uk.goose.combatconfig;
import java.util.UUID;
public final class LogicTests {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] args) throws Exception {
        CombatState s=new CombatState(); UUID id=UUID.randomUUID();
        check(s.tag(id,1000,60000,true),"initial tag");
        check(s.remaining(id,1000)==60000,"60 seconds");
        check(!s.tag(id,2000,60000,true),"refresh is not new entry");
        check(s.remaining(id,2000)==60000,"refresh");
        check(!s.tag(id,3000,60000,false),"no-refresh");
        check(s.remaining(id,3000)==59000,"no refresh duration");
        s.pause(id,9000);check(s.remaining(id,100000)==53000,"offline pause");
        s.resume(id,100000);check(s.remaining(id,101000)==52000,"resume");
        CombatState.Snapshot snap=s.snapshot(101000,false,0);
        CombatState restored=new CombatState();restored.restore(snap,102000,false,0);
        check(restored.remaining(id,102000)==51000,"restart countdown");
        check(!restored.restrict(id,153000,0),"expiry");
        check(restored.restrict(id,153000,2000),"cooldown");
        check(restored.toggleBypass(id)&&restored.bypass(id),"bypass");
        check(restored.untag(id)&&!restored.restrict(id,153000,2000),"untag");
        Config policy=new Config(); policy.validate();
        check(DamagePolicy.qualifies(policy,true,4,4,false,DamagePolicy.Kind.DIRECT),"direct hit");
        check(DamagePolicy.qualifies(policy,true,4,4,false,DamagePolicy.Kind.PROJECTILE),"projectile");
        check(DamagePolicy.qualifies(policy,true,4,4,false,DamagePolicy.Kind.EXPLOSION),"attributed explosion");
        check(!DamagePolicy.qualifies(policy,false,4,4,false,DamagePolicy.Kind.EXPLOSION),"unattributed explosion");
        check(!DamagePolicy.qualifies(policy,false,4,4,false,DamagePolicy.Kind.DIRECT),"mob/environment/self or other non-distinct attribution");
        check(!DamagePolicy.qualifies(policy,true,4,0,true,DamagePolicy.Kind.DIRECT),"blocked attack default");
        check(!DamagePolicy.qualifies(policy,true,4,0,false,DamagePolicy.Kind.DIRECT),"no resolved damage");
        check(!DamagePolicy.qualifies(policy,true,2,2,false,DamagePolicy.Kind.POTION),"potion default off");
        policy.combat.potions=true;check(DamagePolicy.qualifies(policy,true,2,2,false,DamagePolicy.Kind.POTION),"potions opt-in");
        policy.combat.shieldBlocked=true;check(DamagePolicy.qualifies(policy,true,4,0,true,DamagePolicy.Kind.DIRECT),"blocked attacks opt-in");
        policy.combat.projectiles=false;check(!DamagePolicy.qualifies(policy,true,4,4,false,DamagePolicy.Kind.PROJECTILE),"projectile off");
        System.out.println("PASS: damage-policy direct, projectile, attributed/unattributed explosion, self/environment/mob, shield/potion opt-in and no damage");
        Config bad=new Config();bad.combat.durationSeconds=0;boolean refused=false;
        try{bad.validate();}catch(IllegalArgumentException e){refused=true;}check(refused,"invalid config rejected");
        System.out.println("PASS: combat timers, refresh, expiry, pause, restart, cooldown, bypass, validation");
        var dir=java.nio.file.Files.createTempDirectory("combatconfig-test-");
        try {
            ConfigManager cm=new ConfigManager(dir);cm.initialize();
            cm.set("combat.durationSeconds","75","test");
            check(cm.current().combat.durationSeconds==75,"config write");
            String backup=cm.backup();
            cm.set("combat.durationSeconds","90","test");
            cm.restore(backup,"test");check(cm.current().combat.durationSeconds==75,"restore");
            boolean invalid=false;try{cm.set("combat.durationSeconds","0","test");}catch(IllegalArgumentException ex){invalid=true;}
            check(invalid&&cm.current().combat.durationSeconds==75,"invalid config rollback");
            invalid=false;try{cm.restore("../escape.json","test");}catch(IllegalArgumentException ex){invalid=true;}check(invalid,"traversal refused");
            cm.set("reporting.recipient","test@example.invalid","test");
            check(cm.history().stream().noneMatch(line->line.contains("test@example.invalid")),"recipient redacted");
            System.out.println("PASS: config set, validation, backups, restore, traversal, redaction");
            StateStore ss=new StateStore(dir.resolve("state")); CombatState live=new CombatState();
            long now=System.currentTimeMillis(); live.tag(id,now,60000,true);ss.save(live,new Config(),true);
            live.tag(id,now,70000,true);ss.save(live,new Config(),true);
            java.nio.file.Files.writeString(dir.resolve("state/combat-state.json"),"{broken");
            CombatState recovered=new CombatState();ss.load(recovered,new Config());check(recovered.remaining(id,System.currentTimeMillis())>0,"corrupted state recovery");
            System.out.println("PASS: persistent-state atomic writes and corrupt-primary recovery");
        } finally {
            try(var paths=java.nio.file.Files.walk(dir)){for(var p:paths.sorted(java.util.Comparator.reverseOrder()).toList())java.nio.file.Files.deleteIfExists(p);}
        }
        var sent=new java.util.concurrent.CountDownLatch(1);
        var reporter=new ReportService(message->{sent.countDown();});
        Config rc=new Config();
        check(reporter.submit(rc,ReportService.Category.MANUAL,"mock").contains("disabled"),"report default disabled");
        rc.reporting.enabled=true;rc.reporting.recipient="test@example.invalid";rc.reporting.apiEndpoint="https://example.invalid/send";rc.validate();
        check(reporter.submit(rc,ReportService.Category.MANUAL,"mock").contains("queued"),"mock queued");
        check(reporter.submit(rc,ReportService.Category.MANUAL,"mock").contains("rate limit"),"rate limiting");
        check(sent.await(3,java.util.concurrent.TimeUnit.SECONDS),"mock delivered");reporter.close();
        var attempts=new java.util.concurrent.CountDownLatch(2);var retry=new ReportService(message->{attempts.countDown();throw new java.io.IOException("mock failure");});
        rc.reporting.retryLimit=1;retry.submit(rc,ReportService.Category.MANUAL,"mock failure");
        check(attempts.await(4,java.util.concurrent.TimeUnit.SECONDS),"bounded retry");retry.close();
        System.out.println("PASS: mock reporting, disabled reporting, rate limiting, bounded failure retry; no network performed");
    }
}
