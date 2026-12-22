package uk.goose.combatconfig;

import java.util.Set;

public final class Config {
    public int schemaVersion = 1;
    public boolean enabled = true;
    public boolean debug = false;
    public Combat combat = new Combat();
    public Elytra elytra = new Elytra();
    public Persistence persistence = new Persistence();
    public Notifications notifications = new Notifications();
    public Permissions permissions = new Permissions();
    public Reporting reporting = new Reporting();
    public Performance performance = new Performance();

    public static final class Combat {
        public int durationSeconds = 60;
        public boolean refreshOnHit = true;
        public boolean tagAttacker = true;
        public boolean tagVictim = true;
        public double minDamage = 0.01;
        public boolean direct = true;
        public boolean projectiles = true;
        public boolean explosions = true;
        public boolean potions = false;
        public boolean shieldBlocked = false;
        public boolean otherAttributed = false;
    }
    public static final class Elytra {
        public boolean enabled = true;
        public boolean cancelExisting = true;
        public boolean preventNew = true;
        public int cooldownSeconds = 0;
        public boolean restrictFireworks = false;
    }
    public static final class Persistence {
        public boolean enabled = true;
        public boolean pauseOffline = false;
        public int saveIntervalSeconds = 15;
        public int backupRetention = 20;
    }
    public static final class Notifications {
        public boolean actionBarCountdown = true;
        public boolean entry = true;
        public boolean exit = true;
        public boolean flightBlocked = true;
        public boolean sounds = false;
        public String countdownText = "In combat: {seconds}s";
        public String enterText = "Entered combat!";
        public String exitText = "Combat ended.";
        public String blockedText = "Elytra flight is disabled during combat.";
        public String colour = "RED";
        public int intervalTicks = 20;
    }
    public static final class Permissions {
        public boolean operatorOnly = true;
        public boolean enableBypass = true;
        public boolean autoOperatorBypass = false;
    }
    public static final class Reporting {
        public boolean enabled = false;
        public String recipient = "";
        public String apiEndpoint = "";
        public boolean updatesEnabled = false;
        public String updatesEndpoint = "";
        public boolean reportVersion = true;
        public boolean reportConfigChanges = true;
        public boolean reportLifecycle = true;
        public boolean reportErrors = true;
        public boolean reportDependencies = true;
        public boolean reportUpdates = true;
        public boolean dailyStatistics = false;
        public int rateLimitSeconds = 60;
        public int retryLimit = 2;
        public int timeoutSeconds = 10;
        public int maxQueued = 32;
        public int updateIntervalMinutes = 60;
    }
    public static final class Performance {
        public int tickInterval = 5;
        public int historyRetention = 500;
    }
    public void validate() {
        require(schemaVersion == 1, "Unsupported configuration schema");
        require(combat != null && elytra != null && persistence != null && notifications != null
                && permissions != null && reporting != null && performance != null, "Configuration sections cannot be null");
        require(combat.durationSeconds >= 1 && combat.durationSeconds <= 86400, "combat.durationSeconds must be 1-86400");
        require(Double.isFinite(combat.minDamage) && combat.minDamage >= 0 && combat.minDamage <= 10000, "combat.minDamage must be 0-10000");
        require(elytra.cooldownSeconds >= 0 && elytra.cooldownSeconds <= 3600, "elytra.cooldownSeconds must be 0-3600");
        require(persistence.saveIntervalSeconds >= 5 && persistence.saveIntervalSeconds <= 3600, "persistence.saveIntervalSeconds must be 5-3600");
        require(persistence.backupRetention >= 1 && persistence.backupRetention <= 100, "persistence.backupRetention must be 1-100");
        require(notifications.intervalTicks >= 10 && notifications.intervalTicks <= 1200, "notifications.intervalTicks must be 10-1200");
        require(Set.of("BLACK","DARK_BLUE","DARK_GREEN","DARK_AQUA","DARK_RED","DARK_PURPLE","GOLD","GRAY","DARK_GRAY","BLUE","GREEN","AQUA","RED","LIGHT_PURPLE","YELLOW","WHITE").contains(notifications.colour), "Invalid notifications.colour");
        for(String text : new String[]{notifications.countdownText,notifications.enterText,notifications.exitText,notifications.blockedText}) require(text != null && text.length() <= 256, "Notification text must be 0-256 characters");
        require(performance.tickInterval >= 1 && performance.tickInterval <= 100, "performance.tickInterval must be 1-100");
        require(performance.historyRetention >= 10 && performance.historyRetention <= 10000, "performance.historyRetention must be 10-10000");
        require(reporting.recipient != null && reporting.recipient.length() <= 254 && !reporting.recipient.contains("\n") && !reporting.recipient.contains("\r"), "Invalid recipient");
        require(reporting.apiEndpoint != null && reporting.updatesEndpoint != null, "Endpoints cannot be null");
        require(reporting.rateLimitSeconds >= 10 && reporting.rateLimitSeconds <= 86400, "reporting.rateLimitSeconds must be 10-86400");
        require(reporting.retryLimit >= 0 && reporting.retryLimit <= 3, "reporting.retryLimit must be 0-3");
        require(reporting.timeoutSeconds >= 1 && reporting.timeoutSeconds <= 30, "reporting.timeoutSeconds must be 1-30");
        require(reporting.maxQueued >= 1 && reporting.maxQueued <= 64, "reporting.maxQueued must be 1-64");
        require(reporting.updateIntervalMinutes >= 1 && reporting.updateIntervalMinutes <= 1440, "reporting.updateIntervalMinutes must be 1-1440");
        if(!reporting.apiEndpoint.isEmpty()) validateHttps(reporting.apiEndpoint);
        if(!reporting.updatesEndpoint.isEmpty()) validateHttps(reporting.updatesEndpoint);
        if(reporting.enabled) {
            require(reporting.recipient.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"), "Reporting requires a valid recipient");
            require(!reporting.apiEndpoint.isEmpty(), "Reporting requires an explicit HTTPS API endpoint");
        }
        if(reporting.updatesEnabled) require(!reporting.updatesEndpoint.isEmpty(), "Updates require an explicit HTTPS endpoint");
    }
    private static void validateHttps(String endpoint) {
        require(endpoint.length()<=2048,"Endpoint too long");
        java.net.URI uri=java.net.URI.create(endpoint);
        require("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost()!=null && uri.getUserInfo()==null && uri.getFragment()==null && uri.getQuery()==null,"Endpoint must be HTTPS without credentials, query, or fragment");
    }
    private static void require(boolean valid, String message) { if (!valid) throw new IllegalArgumentException(message); }
}
