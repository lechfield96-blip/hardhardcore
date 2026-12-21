package com.hardcoresmp.life;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.PlayerTeam;

import java.util.*;

public class LifeManager {

    private static final Map<UUID, Integer> LIVES = new HashMap<>();
    private static final Map<UUID, Long> LAST_LIFE_DROP_MS = new HashMap<>();
    private static final Map<UUID, Integer> CACHED_ENDER_LIVES = new HashMap<>();
    private static final long DROP_COOLDOWN_MS = 10 * 60 * 1000L;

    public static int getLives(UUID uuid) {
        return LIVES.getOrDefault(uuid, 3);
    }

    public static void setLives(ServerPlayer player, int value) {
        int clamped = Math.max(-5, value);
        LIVES.put(player.getUUID(), clamped);
        syncPlayerState(player);
    }

    public static void setLivesByUuid(UUID uuid, int value) {
        LIVES.put(uuid, Math.max(-5, value));
    }

    public static void syncPlayerState(ServerPlayer player) {
        int lives = getLives(player.getUUID());
        if (-5 >= lives) {
            if (player.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) {
                player.setGameMode(GameType.SPECTATOR);
                player.sendSystemMessage(Component.literal("§cYou have dropped to -5 lives and are eliminated until revived at a Tier 4 Beacon!"));
            }
        } else if (player.gameMode.getGameModeForPlayer() == GameType.SPECTATOR && !player.isCreative()) {
            player.setGameMode(GameType.SURVIVAL);
        }
        updateEnderCache(player);
    }

    public static ItemStack createLifeItem(int count) {
        ItemStack stack = new ItemStack(Items.TOTEM_OF_UNDYING, count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("§6§lExtra Life"));
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("hardcoresmp_life", true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    public static boolean isLifeItem(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != Items.TOTEM_OF_UNDYING) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean("hardcoresmp_life").orElse(false);
    }
    public static boolean tryConsumeLifeItem(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isLifeItem(stack)) return false;

        int newLives = getLives(player.getUUID()) + 1;
        setLives(player, newLives);
        stack.shrink(1);

        player.level().playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 1.3f);
        player.sendSystemMessage(Component.literal("§aConsumed an Extra Life! Current Lives: §e" + newLives));
        return true;
    }

    public static void onPlayerDeath(ServerPlayer player, ServerLevel level) {
        UUID id = player.getUUID();
        int current = getLives(id);
        if (-5 >= current) return;

        long now = System.currentTimeMillis();
        long lastDrop = LAST_LIFE_DROP_MS.getOrDefault(id, 0L);

        if (DROP_COOLDOWN_MS > now - lastDrop) {
            long secLeft = (DROP_COOLDOWN_MS - (now - lastDrop)) / 1000L;
            player.sendSystemMessage(Component.literal("§eLife protection active! No life lost (" + secLeft + "s cooldown remaining)."));
            return;
        }

        LAST_LIFE_DROP_MS.put(id, now);
        int updated = Math.max(-5, current - 1);
        LIVES.put(id, updated);

        if (!player.entityTags().contains("hardcoresmp_in_gauntlet")) {
            level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY(), player.getZ(), createLifeItem(1)));
        }

        player.sendSystemMessage(Component.literal("§cYou lost 1 life! Remaining Lives: §e" + updated));
    }

    public static void updateEnderCache(ServerPlayer player) {
        int enderCount = countLifeItemsInContainer(player.getEnderChestInventory().getItems());
        CACHED_ENDER_LIVES.put(player.getUUID(), enderCount);
    }


    public static int countLifeItemsInContainer(Iterable<ItemStack> items) {
        int total = 0;
        for (ItemStack stack : items) {
            if (stack.isEmpty()) continue;
            if (isLifeItem(stack)) {
                total += stack.getCount();
            } else {
                ItemContainerContents container = stack.get(DataComponents.CONTAINER);
                if (container != null) {
                    total += countLifeItemsInContainer(container.nonEmptyItemCopyStream().toList());
                }
            }
        }
        return total;
    }

    public static int getPlayerTotalContribution(MinecraftServer server, UUID uuid) {
        int baseLives = getLives(uuid);
        ServerPlayer online = server.getPlayerList().getPlayer(uuid);
        if (online != null) {
            updateEnderCache(online);
            int invLives = countLifeItemsInContainer(online.getInventory().getNonEquipmentItems());
            int enderLives = CACHED_ENDER_LIVES.getOrDefault(uuid, 0);
            return baseLives + invLives + enderLives;
        }
        return baseLives + CACHED_ENDER_LIVES.getOrDefault(uuid, 0);
    }

    public static int getTeamCombinedLives(MinecraftServer server, PlayerTeam team) {
        int sum = 0;
        for (String memberName : team.getPlayers()) {
            ServerPlayer online = server.getPlayerList().getPlayerByName(memberName);
            if (online != null) {
                sum += getPlayerTotalContribution(server, online.getUUID());
            }
        }
        return sum;
    }

    public static List<ServerPlayer> getOnlineTeamMembers(MinecraftServer server, PlayerTeam team) {
        List<ServerPlayer> list = new ArrayList<>();
        for (String name : team.getPlayers()) {
            ServerPlayer p = server.getPlayerList().getPlayerByName(name);
            if (p != null) list.add(p);
        }
        return list;
    }
}
