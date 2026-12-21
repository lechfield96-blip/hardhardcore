package com.hardcoresmp.event;

import com.hardcoresmp.life.LifeManager;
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
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.PlayerTeam;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class WorldEventTicker {

    private static final Map<String, Long> TEAM_WARDEN_COOLDOWN_MS = new HashMap<>();
    private static final long WARDEN_COOLDOWN_MS = 30 * 60 * 1000L;
    private static long lastSiegeDay = -1;

    private static class ActiveSiege {
        final ServerLevel level;
        final BlockPos center;
        int wavesRemaining;
        int ticksUntilNextWave;

        ActiveSiege(ServerLevel level, BlockPos center, int waves) {
            this.level = level;
            this.center = center;
            this.wavesRemaining = waves;
            this.ticksUntilNextWave = 20;
        }
    }

    private static final List<ActiveSiege> ACTIVE_SIEGES = new ArrayList<>();

    public static void tickEvents(MinecraftServer server, long tick) {
        Iterator<ActiveSiege> it = ACTIVE_SIEGES.iterator();
        while (it.hasNext()) {
            ActiveSiege siege = it.next();
            siege.ticksUntilNextWave--;
            if (0 >= siege.ticksUntilNextWave) {
                spawnZombieSiegeWave(siege.level, siege.center, 4 - siege.wavesRemaining);
                siege.wavesRemaining--;
                if (0 >= siege.wavesRemaining) {
                    it.remove();
                } else {
                    siege.ticksUntilNextWave = 900;
                }
            }
        }

        if (tick % 100 != 0) return;

        for (PlayerTeam team : server.getScoreboard().getPlayerTeams()) {
            List<ServerPlayer> online = LifeManager.getOnlineTeamMembers(server, team);
            if (online.isEmpty()) continue;

            int totalLives = LifeManager.getTeamCombinedLives(server, team);

            if (totalLives >= 25 && !WitherGauntletManager.isGauntletActive()) {
                WitherGauntletManager.startGauntlet(server, team, online);
                return;
            }

            if (totalLives >= 20) {
                long now = System.currentTimeMillis();
                long last = TEAM_WARDEN_COOLDOWN_MS.getOrDefault(team.getName(), 0L);
                if (now - last >= WARDEN_COOLDOWN_MS) {
                    TEAM_WARDEN_COOLDOWN_MS.put(team.getName(), now);
                    triggerWardenWave(server, team, online);
                }
            }
        }
    }
    public static void triggerWardenWave(MinecraftServer server, PlayerTeam team, List<ServerPlayer> online) {
        server.getPlayerList().broadcastSystemMessage(
                Component.literal("§4§l[WARDEN RAID] §cTeam §e" + team.getName() + " §choarded 20+ lives! Wardens are hunting them down!"),
                false
        );

        ServerPlayer anchor = online.get(0);
        boolean allGrouped = online.stream().allMatch(p -> p.level() == anchor.level() && 40.0 >= p.distanceTo(anchor));

        List<ServerPlayer> targets = allGrouped ? List.of(anchor) : online;
        var wardenType = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("warden"));

        for (ServerPlayer target : targets) {
            if (target.isSpectator()) continue;
            ServerLevel level = (ServerLevel) target.level();
            Entity created = wardenType.create(level, EntitySpawnReason.EVENT);
            if (created instanceof Warden warden) {
                BlockPos spawnPos = target.blockPosition().offset(6, 0, 6);
                warden.snapTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, 0, 0);
                warden.addTag("hardcoresmp_boss");
                warden.addTag("hardcoresmp_warden_raid");
                warden.setCustomName(Component.literal("§4Life-Hunter Warden"));
                level.addFreshEntity(warden);
                warden.increaseAngerAt(target, 150, true);
            }
        }
    }

    public static void tryTriggerCustomZombieSiege(ServerLevel level) {
        long gameTime = level.getGameTime();
        long dayTime = gameTime % 24000L;
        long dayNumber = gameTime / 24000L;
        if (17500L > dayTime || dayTime > 18500L || dayNumber == lastSiegeDay) return;

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        if (rng.nextDouble() > 0.35) return;

        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            List<Villager> villagers = level.getEntitiesOfClass(Villager.class, new AABB(player.blockPosition()).inflate(48.0));
            if (villagers.size() >= 3) {
                lastSiegeDay = dayNumber;
                startZombieSiege(level, villagers.get(0).blockPosition());
                break;
            }
        }
    }

    public static void startZombieSiege(ServerLevel level, BlockPos center) {
        ACTIVE_SIEGES.add(new ActiveSiege(level, center, 3));
        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.literal("§c§l[ZOMBIE SIEGE] §eArmored undead hordes are besieging a nearby village!"),
                false
        );
    }

    private static void spawnZombieSiegeWave(ServerLevel level, BlockPos center, int waveNumber) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int count = 6 + (waveNumber * 2);
        var enchReg = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var zombieType = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("zombie"));

        for (int i = 0; count > i; i++) {
            Entity created = zombieType.create(level, EntitySpawnReason.EVENT);
            if (!(created instanceof Zombie zombie)) continue;

            double angle = (2 * Math.PI * i) / count;
            BlockPos pos = center.offset((int) (Math.cos(angle) * 18), 0, (int) (Math.sin(angle) * 18));
            zombie.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
            zombie.addTag("hardcoresmp_siege_zombie");

            AttributeInstance reinforcements = zombie.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
            if (reinforcements != null) reinforcements.setBaseValue(0.0);

            AttributeInstance follow = zombie.getAttribute(Attributes.FOLLOW_RANGE);
            if (follow != null) follow.setBaseValue(64.0);

            if (i % 3 == 0) {
                zombie.addTag("hardcoresmp_miniboss");
                zombie.setCustomName(Component.literal("§5Siege Dreadnought"));
                AttributeInstance hp = zombie.getAttribute(Attributes.MAX_HEALTH);
                if (hp != null) {
                    hp.setBaseValue(hp.getBaseValue() * 2.0);
                    zombie.setHealth(zombie.getMaxHealth());
                }

                ItemStack[] helmets = {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.GOLDEN_HELMET), new ItemStack(Items.CHAINMAIL_HELMET)};
                ItemStack[] chests = {new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.GOLDEN_CHESTPLATE), new ItemStack(Items.CHAINMAIL_CHESTPLATE)};
                ItemStack[] legs = {new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.GOLDEN_LEGGINGS), new ItemStack(Items.CHAINMAIL_LEGGINGS)};
                ItemStack[] boots = {new ItemStack(Items.IRON_BOOTS), new ItemStack(Items.GOLDEN_BOOTS), new ItemStack(Items.CHAINMAIL_BOOTS)};

                ItemStack h = helmets[rng.nextInt(3)];
                ItemStack c = chests[rng.nextInt(3)];
                ItemStack l = legs[rng.nextInt(3)];
                ItemStack b = boots[rng.nextInt(3)];

                enchReg.get(Enchantments.PROTECTION).ifPresent(prot -> {
                    if (0.50 > rng.nextDouble()) h.enchant(prot, 4);
                    if (0.50 > rng.nextDouble()) c.enchant(prot, 4);
                    if (0.50 > rng.nextDouble()) l.enchant(prot, 4);
                    if (0.50 > rng.nextDouble()) b.enchant(prot, 4);
                });

                zombie.setItemSlot(EquipmentSlot.HEAD, h);
                zombie.setItemSlot(EquipmentSlot.CHEST, c);
                zombie.setItemSlot(EquipmentSlot.LEGS, l);
                zombie.setItemSlot(EquipmentSlot.FEET, b);
                zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            }

            level.addFreshEntity(zombie);
        }
    }
}
