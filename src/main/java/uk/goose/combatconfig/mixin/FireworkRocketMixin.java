package uk.goose.combatconfig.mixin;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uk.goose.combatconfig.CombatConfigMod;

@Mixin(FireworkRocketItem.class)
public abstract class FireworkRocketMixin {
    @Inject(method="use",at=@At("HEAD"),cancellable=true)
    private void combatconfig$restrictRocket(Level level,Player player,InteractionHand hand,CallbackInfoReturnable<InteractionResult> ci){
        if(player instanceof ServerPlayer p && CombatConfigMod.blockFirework(p))ci.setReturnValue(InteractionResult.FAIL);
    }
}
