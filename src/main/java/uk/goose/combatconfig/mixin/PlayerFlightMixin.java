package uk.goose.combatconfig.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uk.goose.combatconfig.CombatConfigMod;

@Mixin(Player.class)
public abstract class PlayerFlightMixin {
    @Inject(method="tryToStartFallFlying", at=@At("HEAD"), cancellable=true)
    private void combatconfig$denyAttempt(CallbackInfoReturnable<Boolean> ci) {
        if((Object)this instanceof ServerPlayer p && CombatConfigMod.blockNewFlight(p)) ci.setReturnValue(false);
    }
    @Inject(method="startFallFlying", at=@At("HEAD"), cancellable=true)
    private void combatconfig$denyDirectStart(CallbackInfo ci) {
        if((Object)this instanceof ServerPlayer p && CombatConfigMod.blockNewFlight(p)) ci.cancel();
    }
}
