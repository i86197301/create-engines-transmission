package dev.enginestransmission.fuel;

import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.compat.cdg.CdgFuels;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.jetbrains.annotations.Nullable;

/**
 * What the engines burn. The fuel types of Diesel Generators come first when that mod is there. Everything else is in the mod's own list,
 * data/create_engines_transmission/data_maps/fluid/engine_fuels.json, which goes by common tags, so the fuels of Petrochem and of other mods fit too.
 */
public final class Fuels {
    private static final boolean CDG = ModList.get().isLoaded("createdieselgenerators");
    public static final DataMapType<Fluid, EngineFuel> LIST = DataMapType.builder(EnginesTransmission.rl("engine_fuels"), Registries.FLUID, EngineFuel.CODEC)
        .synced(EngineFuel.CODEC, false)
        .build();

    private Fuels() {
    }

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(LIST);
    }

    /** null = this does not burn. */
    @Nullable
    public static EngineFuel of(Level level, Fluid fluid) {
        EngineFuel fuel = CDG ? CdgFuels.of(level, fluid) : null;
        return fuel != null ? fuel : listed(fluid);
    }

    /** Is there anything to burn at all? Without a mod that makes fuel there is not. */
    public static boolean any() {
        return CDG || BuiltInRegistries.FLUID.stream().anyMatch(f -> listed(f) != null);
    }

    @Nullable
    private static EngineFuel listed(Fluid fluid) {
        return BuiltInRegistries.FLUID.wrapAsHolder(fluid).getData(LIST);
    }
}
