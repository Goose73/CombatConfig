package uk.goose.combatconfig;

/** Pure damage qualification, separated so it can be tested without fake Minecraft entities. */
final class DamagePolicy {
    enum Kind { DIRECT, PROJECTILE, EXPLOSION, POTION, OTHER }
    static boolean qualifies(Config c,boolean distinctAttributedPlayers,float baseDamage,float resolved,boolean blocked,Kind kind){
        if(!c.enabled||!distinctAttributedPlayers||!Float.isFinite(resolved)||(blocked&&!c.combat.shieldBlocked))return false;
        float amount=blocked?Math.max(baseDamage,resolved):resolved;
        if(!Float.isFinite(amount)||amount<=0||amount<c.combat.minDamage)return false;
        return switch(kind){
            case DIRECT->c.combat.direct;
            case PROJECTILE->c.combat.projectiles;
            case EXPLOSION->c.combat.explosions;
            case POTION->c.combat.potions;
            case OTHER->c.combat.otherAttributed;
        };
    }
}
