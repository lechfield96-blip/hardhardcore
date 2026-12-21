package com.hardcoresmp.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class BastionBruteManager {

    public static void tickBastionSpawns(MinecraftServer server, long tick) {
        if (tick % 600 != 0) return;
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (nether == null) return;

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (ServerPlayer player : nether.players()) {
            if (player.isSpectator()) continue;
            BlockPos pos = player.blockPosition();

            var structureRegistry = nether.registryAccess().lookupOrThrow(Registries.STRUCTURE);
            var bastionHolder = structureRegistry.get(BuiltinStructures.BASTION_REMNANT);
            if (bastionHolder.isEmpty()) continue;

            StructureStart start = nether.structureManager().getStructureWithPieceAt(pos, bastionHolder.get());
            if (start == null || !start.isValid()) continue;

            var box = start.getBoundingBox();
            AABB bastionArea = new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1);
            List<PiglinBrute> existing = nether.getEntitiesOfClass(PiglinBrute.class, bastionArea,
                    b -> b.isAlive() && b.entityTags().contains("hardcoresmp_bastion_brute"));

            if (existing.isEmpty() && 0.45 > rng.nextDouble()) {
                BlockPos spawnPos = pos.offset(rng.nextInt(-10, 11), 0, rng.nextInt(-10, 11));
                if (nether.getBlockState(spawnPos).isAir() && nether.getBlockState(spawnPos.above()).isAir()) {
                    spawnBastionBrute(nether, spawnPos);
                }
            }
        }
    }

    public static PiglinBrute spawnBastionBrute(ServerLevel level, BlockPos pos) {
        var type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("piglin_brute"));
        Entity created = type.create(level, EntitySpawnReason.EVENT);
        if (!(created instanceof PiglinBrute brute)) return null;

        brute.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        brute.addTag("hardcoresmp_miniboss");
        brute.addTag("hardcoresmp_bastion_brute");
        brute.setCustomName(Component.literal("Bastion Warlord Brute"));
        brute.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_AXE));
        brute.setImmuneToZombification(true);

        AttributeInstance hp = brute.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.setBaseValue(500.0);
            brute.setHealth(500.0f);
        }
        AttributeInstance armor = brute.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.setBaseValue(10.0);
        }

        level.addFreshEntity(brute);
        return brute;
    }
}
