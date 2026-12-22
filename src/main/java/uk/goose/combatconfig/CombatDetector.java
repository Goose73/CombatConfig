package uk.goose.combatconfig;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

final class CombatDetector {
    static void afterDamage(LivingEntity entity, DamageSource source,float baseDamage,float damage,boolean blocked) {
        Config c=CombatConfigMod.config();
        if(!(entity instanceof ServerPlayer victim)||!(source.getEntity() instanceof ServerPlayer attacker))return;
        DamagePolicy.Kind kind;
        if(source.is(DamageTypes.MAGIC)||source.is(DamageTypes.INDIRECT_MAGIC))kind=DamagePolicy.Kind.POTION;
        else if(source.is(DamageTypeTags.IS_EXPLOSION))kind=DamagePolicy.Kind.EXPLOSION;
        else if(source.is(DamageTypeTags.IS_PROJECTILE))kind=DamagePolicy.Kind.PROJECTILE;
        else if(source.getDirectEntity()==attacker||source.is(DamageTypes.PLAYER_ATTACK)||source.is(DamageTypes.MACE_SMASH)||source.is(DamageTypes.SPEAR))kind=DamagePolicy.Kind.DIRECT;
        else kind=DamagePolicy.Kind.OTHER;
        if(!DamagePolicy.qualifies(c,!attacker.getUUID().equals(victim.getUUID()),baseDamage,damage,blocked,kind))return;
        if(c.debug)CombatConfigMod.LOGGER.info("CombatConfig qualifying PvP damage: classification={}, damage={}, blocked={}",kind,damage,blocked);
        if(c.combat.tagAttacker)CombatConfigMod.tag(attacker,false);
        if(c.combat.tagVictim)CombatConfigMod.tag(victim,false);
    }
}
