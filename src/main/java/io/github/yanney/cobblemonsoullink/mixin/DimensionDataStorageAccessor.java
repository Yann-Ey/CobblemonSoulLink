package io.github.yanney.cobblemonsoullink.mixin;

import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.io.File;
import java.util.Map;

/** Les données gardées par un monde, pour enregistrer celles du mod sans les autres. */
@Mixin(DimensionDataStorage.class)
public interface DimensionDataStorageAccessor {
    @Accessor("cache")
    Map<String, SavedData> cobblemonsoullink$cache();

    @Accessor("dataFolder")
    File cobblemonsoullink$dataFolder();
}
