package io.github.yanney.cobblemonsoullink.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Lifecycle;
import io.github.yanney.cobblemonsoullink.CobblemonSoulLink;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Minecraft juge « expérimental » tout monde qui a une dimension en plus, et le redemande à chaque ouverture. Celle du stade
 * est vide et sans génération : elle ne compte pas. Les dimensions des autres mods gardent leur avertissement.
 */
@Mixin(WorldDimensions.class)
public abstract class WorldDimensionsMixin {
    @Inject(method = "checkStability", at = @At("HEAD"), cancellable = true)
    private static void soullink$stadiumIsStable(ResourceKey<LevelStem> key, LevelStem stem, CallbackInfoReturnable<Lifecycle> cir) {
        if (key.location().getNamespace().equals(CobblemonSoulLink.MOD_ID)) cir.setReturnValue(Lifecycle.stable());
    }

    /** « Expérimental » dès qu'il y a plus de trois dimensions : on s'en remet au jugement de chacune, ci-dessus. */
    @ModifyExpressionValue(method = "bake", at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Lifecycle;experimental()Lcom/mojang/serialization/Lifecycle;", remap = false))
    private Lifecycle soullink$judgeEachDimension(Lifecycle original) {
        return Lifecycle.stable();
    }
}
