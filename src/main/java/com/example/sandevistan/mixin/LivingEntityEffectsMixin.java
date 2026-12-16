package com.example.sandevistan.mixin;

import com.example.sandevistan.AfterimageManager;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityEffectsMixin {
    @Inject(method = "tickEffects", at = @At("HEAD"), cancellable = true)
    private void sandevistan$replaceSpeedParticles(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!self.level().isClientSide()) {
            return;
        }
        if (self instanceof Player player && player.hasEffect(MobEffects.SPEED)) {
            AfterimageManager.recordPlayer(player);
            // Отменяем спавн стандартных пузырьков эффекта зелья у игрока под Скоростью
            ci.cancel();
        }
    }
}
