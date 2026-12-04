package dev.buildpali.core.platform.fabric.v1_21_1.client;

import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;

/**
 * Fabric data generation entry point listed in {@code fabric.mod.json}; it generates nothing because the mod needs no data.
 */
public class BuildPaliCoreFabricModDataGenerator implements DataGeneratorEntrypoint {

    @Override
    public void onInitializeDataGenerator(FabricDataGenerator fabricDataGenerator) {
        // Data generation is not required for this mod
    }
}

