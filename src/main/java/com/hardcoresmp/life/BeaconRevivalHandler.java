package com.hardcoresmp.life;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.scores.PlayerTeam;

import java.util.Set;

public class BeaconRevivalHandler {

    public static boolean tryBeaconRevive(ServerPlayer reviver, ServerLevel level, BlockPos pos, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return false;
        if (!level.getBlockState(pos).is(Blocks.BEACON)) return false;

        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof BeaconBlockEntity)) return false;

        if (!isTier4Beacon(level, pos)) return false;

        PlayerTeam team = reviver.getTeam();
        if (team == null) return false;

        ServerPlayer targetTeammate = null;
        for (ServerPlayer member : LifeManager.getOnlineTeamMembers(level.getServer(), team)) {
            if (!member.getUUID().equals(reviver.getUUID()) && -5 >= LifeManager.getLives(member.getUUID())) {
                targetTeammate = member;
                break;
            }
        }

        if (targetTeammate == null) return false;

        if (!consumeOneArmorPiece(reviver)) {
            reviver.sendSystemMessage(Component.literal("§cTier 4 Beacon detected a dead teammate (§e" + targetTeammate.getName().getString() + "§c), but you must wear or hold at least 1 piece of Iron, Diamond, or Netherite armor to sacrifice!"));
            return true;
        }

        LifeManager.setLives(targetTeammate, 1);
        targetTeammate.teleportTo(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, Set.of(), targetTeammate.getYRot(), targetTeammate.getXRot(), false);

        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5f, 1.0f);
        level.playSound(null, pos, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0f, 1.0f);

        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.literal("§6§l[REVIVAL] §e" + reviver.getName().getString() + " §asacrificed their armor at a Tier 4 Beacon to revive §e" + targetTeammate.getName().getString() + "§a!"),
                false
        );
        return true;
    }

    private static boolean isTier4Beacon(ServerLevel level, BlockPos beaconPos) {
        for (int layer = 1; 4 >= layer; layer++) {
            int y = beaconPos.getY() - layer;
            for (int dx = -layer; layer >= dx; dx++) {
                for (int dz = -layer; layer >= dz; dz++) {
                    var state = level.getBlockState(new BlockPos(beaconPos.getX() + dx, y, beaconPos.getZ() + dz));
                    if (!state.is(Blocks.IRON_BLOCK) && !state.is(Blocks.GOLD_BLOCK)
                            && !state.is(Blocks.EMERALD_BLOCK) && !state.is(Blocks.DIAMOND_BLOCK)
                            && !state.is(Blocks.NETHERITE_BLOCK)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean consumeOneArmorPiece(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        if (isValidSacrificeArmor(held.getItem())) {
            held.shrink(1);
            return true;
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.FEET, EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.CHEST}) {
            ItemStack equipped = player.getItemBySlot(slot);
            if (isValidSacrificeArmor(equipped.getItem())) {
                player.setItemSlot(slot, ItemStack.EMPTY);
                return true;
            }
        }
        return false;
    }

    private static boolean isValidSacrificeArmor(Item item) {
        return item == Items.IRON_HELMET || item == Items.IRON_CHESTPLATE || item == Items.IRON_LEGGINGS || item == Items.IRON_BOOTS
                || item == Items.DIAMOND_HELMET || item == Items.DIAMOND_CHESTPLATE || item == Items.DIAMOND_LEGGINGS || item == Items.DIAMOND_BOOTS
                || item == Items.NETHERITE_HELMET || item == Items.NETHERITE_CHESTPLATE || item == Items.NETHERITE_LEGGINGS || item == Items.NETHERITE_BOOTS;
    }
}
