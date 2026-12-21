package com.hardcoresmp.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TrialSpawner.class)
public abstract class TrialSpawnerMixin {

    @Inject(method = "getTargetCooldownLength", at = @At("RETURN"), cancellable = true)
    private void hardcoresmp$infiniteTrialCooldown(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(100);
    }

    @ModifyArg(
        method = "spawnMob",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z")
    )
    private Entity hardcoresmp$promoteTrialMobToMiniboss(Entity entity) {
        if (entity instanceof LivingEntity living) {
            living.addTag("hardcoresmp_miniboss");
            living.addTag("hardcoresmp_trial_miniboss");
            AttributeInstance maxHp = living.getAttribute(Attributes.MAX_HEALTH);
            if (maxHp != null) {
                maxHp.setBaseValue(maxHp.getBaseValue() * 2.0);
                living.setHealth(living.getMaxHealth());
            }
        }
        return entity;
    }
}
