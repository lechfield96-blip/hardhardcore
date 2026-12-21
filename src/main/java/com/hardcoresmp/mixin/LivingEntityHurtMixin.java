package com.hardcoresmp.mixin;

import com.hardcoresmp.mob.CombatScalingHandler;
import com.hardcoresmp.mob.GolemAndWolfManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityHurtMixin {

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float hardcoresmp$scaleIncomingDamage(float amount, ServerLevel level, DamageSource source) {
        LivingEntity victim = (LivingEntity) (Object) this;
        float modified = CombatScalingHandler.modifyMeleeAndRangedDamage(victim, source, amount);
        if (source.getEntity() instanceof Wolf wolf && wolf.isTame()) {
            modified += GolemAndWolfManager.getWolfBonusDamage(wolf);
        }
        return modified;
    }
}
