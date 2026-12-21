package com.hardcoresmp.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultConfig;
import net.minecraft.world.level.block.entity.vault.VaultServerData;
import net.minecraft.world.level.block.entity.vault.VaultSharedData;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Mixin(VaultBlockEntity.Server.class)
public abstract class VaultBlockEntityMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private static void hardcoresmp$resetVaultPlayers(ServerLevel level, BlockPos pos, BlockState state,
                                                      VaultConfig config, VaultServerData serverData,
                                                      VaultSharedData sharedData, CallbackInfo ci) {
        VaultServerDataAccessor acc = (VaultServerDataAccessor) serverData;
        if (!acc.hardcoresmp$getRewardedPlayers().isEmpty()) {
            acc.hardcoresmp$getRewardedPlayers().clear();
            acc.hardcoresmp$markChanged();
        }
    }

    @Inject(method = "resolveRandomLootTableItems", at = @At("RETURN"), cancellable = true)
    private static void hardcoresmp$replaceVaultLootWithApplesAndArmor(CallbackInfoReturnable<List<ItemStack>> cir) {
        List<ItemStack> customLoot = new ArrayList<>();
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        customLoot.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, rng.nextBoolean() ? 1 : 2));

        if (0.75 > rng.nextDouble()) {
            ItemStack[] armorPool = new ItemStack[]{
                new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE),
                new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.IRON_BOOTS),
                new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE),
                new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS)
            };
            customLoot.add(armorPool[rng.nextInt(armorPool.length)]);
        }
        cir.setReturnValue(customLoot);
    }
}
