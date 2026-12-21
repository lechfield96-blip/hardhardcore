package com.hardcoresmp.mob;

import com.hardcoresmp.life.LifeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.monster.breeze.*;
import net.minecraft.world.entity.monster.ender.*;
import net.minecraft.world.entity.monster.illager.*;
import net.minecraft.world.entity.monster.skeleton.*;
import net.minecraft.world.entity.monster.slime.*;
import net.minecraft.world.entity.monster.spider.*;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.zombie.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;

import java.util.concurrent.ThreadLocalRandom;

public class CombatScalingHandler {

    public static boolean isBoss(LivingEntity entity) {
        return entity instanceof EnderDragon
                || entity instanceof WitherBoss
                || entity instanceof ElderGuardian
                || entity instanceof Warden
                || entity instanceof Ravager
                || entity.entityTags().contains("hardcoresmp_boss");
    }

    public static boolean isMiniboss(LivingEntity entity) {
        return entity.entityTags().contains("hardcoresmp_miniboss");
    }

    public static int getHighestArmorTier(LivingEntity entity) {
        int maxTier = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            Item item = entity.getItemBySlot(slot).getItem();
            int tier = getItemArmorTier(item);
            if (tier > maxTier) {
                maxTier = tier;
            }
        }
        return maxTier;
    }

    private static int getItemArmorTier(Item item) {
        if (item == Items.LEATHER_HELMET || item == Items.LEATHER_CHESTPLATE || item == Items.LEATHER_LEGGINGS || item == Items.LEATHER_BOOTS) return 1;
        if (item == Items.GOLDEN_HELMET || item == Items.GOLDEN_CHESTPLATE || item == Items.GOLDEN_LEGGINGS || item == Items.GOLDEN_BOOTS
                || item == Items.CHAINMAIL_HELMET || item == Items.CHAINMAIL_CHESTPLATE || item == Items.CHAINMAIL_LEGGINGS || item == Items.CHAINMAIL_BOOTS) return 2;
        if (item == Items.IRON_HELMET || item == Items.IRON_CHESTPLATE || item == Items.IRON_LEGGINGS || item == Items.IRON_BOOTS) return 3;
        if (item == Items.DIAMOND_HELMET || item == Items.DIAMOND_CHESTPLATE || item == Items.DIAMOND_LEGGINGS || item == Items.DIAMOND_BOOTS) return 4;
        if (item == Items.NETHERITE_HELMET || item == Items.NETHERITE_CHESTPLATE || item == Items.NETHERITE_LEGGINGS || item == Items.NETHERITE_BOOTS) return 5;
        return 0;
    }
    public static void onLivingEntityLoad(LivingEntity entity) {
        if (entity instanceof ServerPlayer) return;
        if (entity.entityTags().contains("hardcoresmp_scaled")) return;
        entity.addTag("hardcoresmp_scaled");

        ThreadLocalRandom rng = ThreadLocalRandom.current();

        AttributeInstance reinforcements = entity.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        if (reinforcements != null) {
            reinforcements.setBaseValue(0.0);
        }

        if (isBoss(entity) && !entity.entityTags().contains("hardcoresmp_boss_golem")) {
            entity.addTag("hardcoresmp_boss");
            AttributeInstance maxHp = entity.getAttribute(Attributes.MAX_HEALTH);
            if (maxHp != null) {
                maxHp.setBaseValue(maxHp.getBaseValue() * 10.0);
                entity.setHealth(entity.getMaxHealth());
            }
        }

        if (entity instanceof Skeleton && !(entity instanceof WitherSkeleton) && !(entity instanceof Stray) && !(entity instanceof Bogged)) {
            if (0.10 > rng.nextDouble()) {
                ItemStack bow = new ItemStack(Items.BOW);
                entity.registryAccess().lookup(Registries.ENCHANTMENT).ifPresent(reg ->
                        reg.get(Enchantments.POWER).ifPresent(power -> bow.enchant(power, 5))
                );
                entity.setItemSlot(EquipmentSlot.MAINHAND, bow);
            }
        } else if (entity instanceof Pillager) {
            if (0.15 > rng.nextDouble()) {
                ItemStack crossbow = new ItemStack(Items.CROSSBOW);
                entity.registryAccess().lookup(Registries.ENCHANTMENT).ifPresent(reg -> {
                    if (rng.nextBoolean()) {
                        reg.get(Enchantments.MULTISHOT).ifPresent(m -> crossbow.enchant(m, 1));
                    } else {
                        reg.get(Enchantments.QUICK_CHARGE).ifPresent(q -> crossbow.enchant(q, 2));
                    }
                });
                entity.setItemSlot(EquipmentSlot.MAINHAND, crossbow);
            }
        } else if (entity instanceof Zombie && !(entity instanceof ZombifiedPiglin) && !(entity instanceof Drowned)) {
            if (0.10 > rng.nextDouble()) {
                entity.addEffect(new MobEffectInstance(MobEffects.SPEED, Integer.MAX_VALUE, 0, false, false));
            }
        } else if (entity instanceof Drowned && entity.getMainHandItem().is(Items.TRIDENT)) {
            if (0.10 > rng.nextDouble()) {
                ItemStack trident = new ItemStack(Items.TRIDENT);
                entity.registryAccess().lookup(Registries.ENCHANTMENT).ifPresent(reg ->
                        reg.get(Enchantments.IMPALING).ifPresent(imp -> trident.enchant(imp, 3))
                );
                entity.setItemSlot(EquipmentSlot.MAINHAND, trident);
            }
        }
    }

    public static float modifyMeleeAndRangedDamage(LivingEntity victim, DamageSource source, float baseAmount) {
        Entity attacker = source.getEntity();
        Entity direct = source.getDirectEntity();
        if (!(attacker instanceof LivingEntity livingAttacker) || attacker instanceof ServerPlayer) {
            return baseAmount;
        }

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int armorTier = getHighestArmorTier(victim);
        boolean isProjectile = direct instanceof Projectile;

        if (isProjectile) {
            if (livingAttacker instanceof Stray && 0.15 > rng.nextDouble()) {
                victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 160, 3));
                victim.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 160, 0));
            } else if (livingAttacker instanceof Bogged) {
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1));
            } else if (livingAttacker instanceof Breeze) {
                victim.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, 0));
            }
            return baseAmount;
        }

        if (livingAttacker instanceof Slime slime && slime.isTiny()) {
            return baseAmount;
        }

        float bonus = armorTier * 1.0f;

        if (livingAttacker instanceof Spider && 0.10 > rng.nextDouble()) {
            BlockPos pos = victim.blockPosition();
            if (victim.level().getBlockState(pos).isAir()) {
                victim.level().setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
            }
        } else if (livingAttacker instanceof Phantom && 0.15 > rng.nextDouble()) {
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
        } else if (livingAttacker instanceof EnderMan && 0.15 > rng.nextDouble()) {
            double rx = victim.getX() + (rng.nextDouble() - 0.5) * 10.0;
            double rz = victim.getZ() + (rng.nextDouble() - 0.5) * 10.0;
            victim.randomTeleport(rx, victim.getY(), rz, false);
        }

        return baseAmount + bonus;
    }
