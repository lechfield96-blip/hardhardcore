package com.hardcoresmp.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class GolemAndWolfManager {

    public static void onGolemLoad(IronGolem golem, ServerLevel level) {
        if (golem.entityTags().contains("hardcoresmp_golem_checked")) return;
        golem.addTag("hardcoresmp_golem_checked");

        if (golem.isPlayerCreated() || golem.entityTags().contains("hardcoresmp_miniboss_golem")) {
            promoteToMinibossGolem(golem);
            return;
        }

        if (golem.entityTags().contains("hardcoresmp_boss_golem") || isLargeVillage(level, golem.blockPosition())) {
            promoteToBossGolem(golem);
        }
    }

    public static void promoteToMinibossGolem(IronGolem golem) {
        golem.addTag("hardcoresmp_miniboss");
        golem.addTag("hardcoresmp_miniboss_golem");
        AttributeInstance hp = golem.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.setBaseValue(250.0);
            golem.setHealth(250.0f);
        }
        AttributeInstance armor = golem.getAttribute(Attributes.ARMOR);
        if (armor != null) armor.setBaseValue(15.0);

        AttributeInstance dmg = golem.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) dmg.setBaseValue(dmg.getBaseValue() + 3.0);
    }

    public static void promoteToBossGolem(IronGolem golem) {
        golem.addTag("hardcoresmp_boss");
        golem.addTag("hardcoresmp_boss_golem");
        golem.setCustomName(Component.literal("Village Guardian Golem"));
        AttributeInstance hp = golem.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.setBaseValue(1000.0);
            golem.setHealth(1000.0f);
        }
        AttributeInstance armor = golem.getAttribute(Attributes.ARMOR);
        if (armor != null) armor.setBaseValue(20.0);

        AttributeInstance dmg = golem.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) dmg.setBaseValue(dmg.getBaseValue() + 10.0);
    }
    private static boolean isLargeVillage(ServerLevel level, BlockPos center) {
        AABB scanBox = new AABB(center).inflate(48.0, 16.0, 48.0);
        List<Villager> villagers = level.getEntitiesOfClass(Villager.class, scanBox);
        if (4 > villagers.size()) return false;

        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
        double minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (Villager v : villagers) {
            minX = Math.min(minX, v.getX());
            maxX = Math.max(maxX, v.getX());
            minZ = Math.min(minZ, v.getZ());
            maxZ = Math.max(maxZ, v.getZ());
        }
        return (maxX - minX) > 32.0 || (maxZ - minZ) > 32.0;
    }

    public static void tickGolemRegen(MinecraftServer server, long tick) {
        if (tick % 80 != 0) return;
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof IronGolem golem && golem.isAlive() && golem.getMaxHealth() > golem.getHealth()) {
                    if (golem.entityTags().contains("hardcoresmp_boss_golem")) {
                        golem.heal(5.0f);
                    } else if (golem.entityTags().contains("hardcoresmp_miniboss_golem")) {
                        golem.heal(2.0f);
                    }
                }
            }
        }
    }

    public static void onWolfLoad(Wolf wolf) {
        if (!wolf.isTame() || wolf.entityTags().contains("hardcoresmp_wolf_buffed")) return;
        wolf.addTag("hardcoresmp_wolf_buffed");

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double bonusHp = 5.0 + rng.nextInt(1, 6);
        int bonusDmg = 1 + rng.nextInt(1, 7);

        AttributeInstance maxHp = wolf.getAttribute(Attributes.MAX_HEALTH);
        if (maxHp != null) {
            maxHp.setBaseValue(maxHp.getBaseValue() + bonusHp);
            wolf.setHealth(wolf.getMaxHealth());
        }
        wolf.addTag("hardcoresmp_wolf_dmg_" + bonusDmg);
    }

    public static float getWolfBonusDamage(Wolf wolf) {
        if (!wolf.entityTags().contains("hardcoresmp_wolf_buffed")) {
            onWolfLoad(wolf);
        }
        for (String tag : wolf.entityTags()) {
            if (tag.startsWith("hardcoresmp_wolf_dmg_")) {
                try {
                    return Float.parseFloat(tag.substring("hardcoresmp_wolf_dmg_".length()));
                } catch (NumberFormatException ignored) {}
            }
        }
        return 0.0f;
    }
}
