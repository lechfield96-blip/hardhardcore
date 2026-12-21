package com.hardcoresmp;

import com.hardcoresmp.command.SmpCommands;
import com.hardcoresmp.event.WitherGauntletManager;
import com.hardcoresmp.event.WorldEventTicker;
import com.hardcoresmp.life.BeaconRevivalHandler;
import com.hardcoresmp.life.LifeManager;
import com.hardcoresmp.mob.BastionBruteManager;
import com.hardcoresmp.mob.BossBarTracker;
import com.hardcoresmp.mob.CombatScalingHandler;
import com.hardcoresmp.mob.GolemAndWolfManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.wolf.Wolf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HardcoreSmpMod implements ModInitializer {
    public static final String MOD_ID = "hardcoresmp";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing Hardcore SMP Overhaul (26.4.1)...");

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                SmpCommands.register(dispatcher)
        );

        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (!(world instanceof ServerLevel serverLevel)) return;
            if (entity instanceof IronGolem golem) {
                GolemAndWolfManager.onGolemLoad(golem, serverLevel);
            } else if (entity instanceof Wolf wolf) {
                GolemAndWolfManager.onWolfLoad(wolf);
            } else if (entity instanceof LivingEntity living) {
                CombatScalingHandler.onLivingEntityLoad(living);
            }
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (!(entity.level() instanceof ServerLevel serverLevel)) return;
            if (entity instanceof ServerPlayer deadPlayer) {
                LifeManager.onPlayerDeath(deadPlayer, serverLevel);
                WitherGauntletManager.onPlayerDeathInGauntlet(deadPlayer, serverLevel);
            } else {
                CombatScalingHandler.onMobDeath(entity, serverLevel);
                WitherGauntletManager.onEntityDeath(entity, serverLevel);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                LifeManager.syncPlayerState(handler.getPlayer())
        );

        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (!world.isClientSide() && player instanceof ServerPlayer serverPlayer) {
                if (LifeManager.tryConsumeLifeItem(serverPlayer, hand)) {
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (!world.isClientSide() && player instanceof ServerPlayer serverPlayer) {
                if (BeaconRevivalHandler.tryBeaconRevive(serverPlayer, (ServerLevel) world, hitResult.getBlockPos(), hand)) {
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            long tick = server.getTickCount();
            CombatScalingHandler.tickBlazeAura(server, tick);
            GolemAndWolfManager.tickGolemRegen(server, tick);
            BastionBruteManager.tickBastionSpawns(server, tick);
            BossBarTracker.tickBossBars(server, tick);
            WorldEventTicker.tickEvents(server, tick);
            WitherGauntletManager.tickGauntlet(server, tick);
        });
    }
}
