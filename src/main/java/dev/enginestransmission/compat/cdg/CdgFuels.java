package dev.enginestransmission.compat.cdg;

import com.jesz.createdieselgenerators.CDGRegistries;
import com.jesz.createdieselgenerators.fuel_type.FuelType;
import com.jesz.createdieselgenerators.fuel_type.FuelType.PerEngineProperties;
import dev.enginestransmission.fuel.EngineFuel;
import net.minecraft.core.HolderLookup.RegistryLookup;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

/** The fuel types of Create: Diesel Generators. The only class that knows that mod: touch it only when the mod is there. */
public final class CdgFuels {
    private CdgFuels() {
    }

    @Nullable
    public static EngineFuel of(Level level, Fluid fluid) {
        FuelType type = level.registryAccess()
            .lookup(CDGRegistries.FUEL_TYPE)
            .map(reg -> FuelType.getTypeFor((RegistryLookup<FuelType>)reg, fluid))
            .orElse(null);
        PerEngineProperties p = type == null || type == FuelType.EMPTY ? null : type.modular();
        return p == null ? null : new EngineFuel(p.speed(), p.strength(), p.burn());
    }
}
