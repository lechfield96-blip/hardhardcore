package com.hardcoresmp.event;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.PlayerTeam;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class WitherGauntletManager {

    private static boolean active = false;
    private static final Set<UUID> PARTICIPANTS = new HashSet<>();
    private static final int totalWithersToSpawn = 100;
    private static int withersSpawned = 0;
    private static int withersKilled = 0;
    private static int cleanupCountdown = -1;

    private static final BlockPos ARENA_CENTER = new BlockPos(250000, 120, 250000);
    private static final ServerBossEvent UNIFIED_BAR = new ServerBossEvent(
            UUID.randomUUID(),
            Component.literal("§f§lWither Gauntlet"),
            BossEvent.BossBarColor.WHITE,
            BossEvent.BossBarOverlay.PROGRESS
    );

    public static boolean isGauntletActive() {
        return active;
    }

    public static void startGauntlet(MinecraftServer server, PlayerTeam team, List<ServerPlayer> online) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) end = server.overworld();

        active = true;
        PARTICIPANTS.clear();
        withersSpawned = 0;
        withersKilled = 0;
        cleanupCountdown = -1;

        buildSelfRepairingArena(end);

        server.getPlayerList().broadcastSystemMessage(
                Component.literal("§4§l[25-LIFE CURSE] §cTeam §e" + team.getName() + " §creached 25+ combined lives and has been dragged into the §f§l100-WITHER GAUNTLET§c!"),
                false
        );

        for (ServerPlayer p : online) {
            if (p.isSpectator()) continue;
            PARTICIPANTS.add(p.getUUID());
            p.addTag("hardcoresmp_in_gauntlet");
            p.teleportTo(end, ARENA_CENTER.getX() + 0.5, ARENA_CENTER.getY() + 2.0, ARENA_CENTER.getZ() + 0.5, Set.of(), 0, 0, false);
            UNIFIED_BAR.addPlayer(p);
        }
    }

    private static void buildSelfRepairingArena(ServerLevel level) {
        int r = 24;
        int h = 18;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = 0; dy <= h; dy++) {
                    BlockPos pos = ARENA_CENTER.offset(dx, dy, dz);
                    boolean wall = Math.abs(dx) == r || Math.abs(dz) == r || dy == 0 || dy == h;
                    level.setBlockAndUpdate(pos, wall ? Blocks.BEDROCK.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
    }
    public static void tickGauntlet(MinecraftServer server, long tick) {
        if (!active) return;
        ServerLevel level = server.getLevel(Level.END);
        if (level == null) level = server.overworld();

        if (cleanupCountdown > 0) {
            cleanupCountdown--;
            if (cleanupCountdown == 0) {
                closeArena(server, level, true);
            }
            return;
        }

        if (tick % 100 == 0) {
            buildSelfRepairingArena(level);
        }

        AABB box = new AABB(ARENA_CENTER).inflate(30.0);
        List<WitherBoss> alive = level.getEntitiesOfClass(WitherBoss.class, box, WitherBoss::isAlive);

        if (totalWithersToSpawn > withersSpawned && 15 > alive.size() && tick % 20 == 0) {
            spawnGauntletWither(level);
        }

        long livingPlayers = PARTICIPANTS.stream()
                .map(id -> server.getPlayerList().getPlayer(id))
                .filter(p -> p != null && p.isAlive() && !p.isSpectator() && p.blockPosition().closerThan(ARENA_CENTER, 40.0))
                .count();

        if (livingPlayers == 0) {
            server.getPlayerList().broadcastSystemMessage(
                    Component.literal("§4§l[WITHER GAUNTLET] §cThe team was wiped out! Their arena has collapsed and all their items are lost forever!"),
                    false
            );
            closeArena(server, level, false);
        } else if (withersKilled >= totalWithersToSpawn && alive.isEmpty()) {
            server.getPlayerList().broadcastSystemMessage(
                    Component.literal("§6§l[WITHER GAUNTLET] §aIMPOSSIBLE VICTORY! All 100 Withers defeated! Collect your Nether Stars—arena closes in 30 seconds!"),
                    false
            );
            cleanupCountdown = 600;
        }
    }

    private static void spawnGauntletWither(ServerLevel level) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        var type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("wither"));
        Entity created = type.create(level, EntitySpawnReason.EVENT);
        if (!(created instanceof WitherBoss wither)) return;

        BlockPos pos = ARENA_CENTER.offset(rng.nextInt(-14, 15), 5, rng.nextInt(-14, 15));
        wither.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        wither.addTag("hardcoresmp_gauntlet_wither");
        wither.addTag("hardcoresmp_boss");

        AttributeInstance hp = wither.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.setBaseValue(3000.0);
            wither.setHealth(3000.0f);
        }
        AttributeInstance dmg = wither.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) {
            dmg.setBaseValue(dmg.getBaseValue() + 6.0);
        }

        level.addFreshEntity(wither);
        withersSpawned++;
    }

    public static void onEntityDeath(LivingEntity entity, ServerLevel level) {
        if (!active || !entity.entityTags().contains("hardcoresmp_gauntlet_wither")) return;
        withersKilled++;
        if (0.50 > ThreadLocalRandom.current().nextDouble()) {
            level.addFreshEntity(new ItemEntity(level, entity.getX(), entity.getY(), entity.getZ(), new ItemStack(Items.NETHER_STAR)));
        }
    }

    public static void onPlayerDeathInGauntlet(ServerPlayer player, ServerLevel level) {
        if (!active || !PARTICIPANTS.contains(player.getUUID())) return;
        AABB box = new AABB(ARENA_CENTER).inflate(30.0);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
            item.discard();
        }
    }

    public static void updateUnifiedBossBar(MinecraftServer server) {
        if (!active) {
            UNIFIED_BAR.removeAllPlayers();
            return;
        }
        ServerLevel level = server.getLevel(Level.END);
        if (level == null) level = server.overworld();

        AABB box = new AABB(ARENA_CENTER).inflate(30.0);
        List<WitherBoss> alive = level.getEntitiesOfClass(WitherBoss.class, box, WitherBoss::isAlive);

        double activeHp = alive.stream().mapToDouble(LivingEntity::getHealth).sum();
        double unspawnedHp = (totalWithersToSpawn - withersSpawned) * 3000.0;
        double totalRemainingHp = activeHp + unspawnedHp;
        double totalMaxHp = totalWithersToSpawn * 3000.0;

        UNIFIED_BAR.setName(Component.literal("§f§lWither Gauntlet §7(" + (totalWithersToSpawn - withersKilled) + "/100 Remaining)"));
        UNIFIED_BAR.setProgress((float) Math.max(0.0, Math.min(1.0, totalRemainingHp / totalMaxHp)));
    }

    private static void closeArena(MinecraftServer server, ServerLevel level, boolean victory) {
        active = false;
        UNIFIED_BAR.removeAllPlayers();

        AABB box = new AABB(ARENA_CENTER).inflate(32.0);
        for (Entity e : level.getEntitiesOfClass(Entity.class, box, e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }

        int r = 24;
        int h = 18;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = 0; dy <= h; dy++) {
                    level.setBlockAndUpdate(ARENA_CENTER.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
                }
            }
        }

        BlockPos worldSpawn = server.overworld().getRespawnData().pos();
        for (UUID id : PARTICIPANTS) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) {
                p.removeTag("hardcoresmp_in_gauntlet");
                if (victory && p.isAlive()) {
                    p.teleportTo(server.overworld(), worldSpawn.getX() + 0.5, worldSpawn.getY() + 1.0, worldSpawn.getZ() + 0.5, Set.of(), 0, 0, false);
                }
            }
        }
        PARTICIPANTS.clear();
    }
}
