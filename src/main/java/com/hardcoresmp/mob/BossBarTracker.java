package com.hardcoresmp.mob;

import com.hardcoresmp.event.WitherGauntletManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;

import java.util.*;

public class BossBarTracker {

    private static final Map<UUID, ServerBossEvent> TRACKED_BARS = new HashMap<>();

    public static void tickBossBars(MinecraftServer server, long tick) {
        if (tick % 10 != 0) return;

        Set<UUID> activeIds = new HashSet<>();

        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof LivingEntity living) || !living.isAlive()) continue;

                if (living instanceof IronGolem) continue;
                if (living.entityTags().contains("hardcoresmp_gauntlet_wither")) continue;
                if (living.entityTags().contains("hardcoresmp_warden_raid")) continue;
                if (living.entityTags().contains("hardcoresmp_siege_zombie")) continue;

                boolean boss = CombatScalingHandler.isBoss(living);
                boolean miniboss = CombatScalingHandler.isMiniboss(living);
                if (!boss && !miniboss) continue;

                activeIds.add(living.getUUID());
                ServerBossEvent bar = TRACKED_BARS.computeIfAbsent(living.getUUID(), id -> {
                    BossEvent.BossBarColor color = boss ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.PURPLE;
                    Component title = living.getDisplayName();
                    return new ServerBossEvent(UUID.randomUUID(), title, color, BossEvent.BossBarOverlay.PROGRESS);
                });

                bar.setName(living.getDisplayName());
                bar.setProgress(Math.max(0.0f, Math.min(1.0f, living.getHealth() / living.getMaxHealth())));

                double range = boss ? 64.0 : 40.0;
                for (ServerPlayer player : level.players()) {
                    if (range >= player.distanceTo(living)) {
                        bar.addPlayer(player);
                    } else {
                        bar.removePlayer(player);
                    }
                }
            }
        }

        Iterator<Map.Entry<UUID, ServerBossEvent>> it = TRACKED_BARS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ServerBossEvent> entry = it.next();
            if (!activeIds.contains(entry.getKey())) {
                entry.getValue().removeAllPlayers();
                it.remove();
            }
        }

        WitherGauntletManager.updateUnifiedBossBar(server);
    }
}
