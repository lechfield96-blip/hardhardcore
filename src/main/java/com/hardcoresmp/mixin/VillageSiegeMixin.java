package com.hardcoresmp.mixin;

import com.hardcoresmp.event.WorldEventTicker;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.VillageSiege;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VillageSiege.class)
public abstract class VillageSiegeMixin {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void hardcoresmp$overrideVanillaSiege(ServerLevel level, boolean spawnHostiles, CallbackInfo ci) {
        WorldEventTicker.tryTriggerCustomZombieSiege(level);
        ci.cancel();
    }
}
