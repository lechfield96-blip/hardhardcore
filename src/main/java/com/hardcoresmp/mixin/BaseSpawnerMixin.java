package com.hardcoresmp.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.BaseSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BaseSpawner.class)
public abstract class BaseSpawnerMixin {

    @Shadow private int minSpawnDelay;
    @Shadow private int maxSpawnDelay;
    @Shadow private int spawnCount;
    @Shadow private int maxNearbyEntities;

    @Inject(method = "serverTick", at = @At("HEAD"))
    private void hardcoresmp$adjustSpawnerRates(ServerLevel level, BlockPos pos, CallbackInfo ci) {
        this.minSpawnDelay = 100;
        this.maxSpawnDelay = 100;

        int nearbyPlayers = level.getPlayers(p -> !p.isSpectator() && p.blockPosition().closerThan(pos, 16.0)).size();
        int scale = Math.max(1, nearbyPlayers);
        this.spawnCount = 2 * scale;
        this.maxNearbyEntities = 6 * scale;
    }

    @ModifyArg(
        method = "serverTick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z")
    )
    private Entity hardcoresmp$buffSpawnerMob(Entity entity) {
        if (entity instanceof LivingEntity living) {
            living.addTag("hardcoresmp_miniboss");
            AttributeInstance maxHp = living.getAttribute(Attributes.MAX_HEALTH);
            if (maxHp != null) {
                maxHp.setBaseValue(maxHp.getBaseValue() * 2.0);
                living.setHealth(living.getMaxHealth());
            }
        }
        return entity;
    }
}
