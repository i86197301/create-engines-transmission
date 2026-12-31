package dev.enginestransmission.registry;

import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.magnet.MagnetizingRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ETRecipes {
    private static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, EnginesTransmission.ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, EnginesTransmission.ID);
    public static final DeferredHolder<RecipeType<?>, RecipeType<MagnetizingRecipe>> MAGNETIZING = TYPES.register("magnetizing", id -> RecipeType.simple(id));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MagnetizingRecipe>> MAGNETIZING_SERIALIZER = SERIALIZERS.register(
        "magnetizing", () -> new MagnetizingRecipe.Serializer()
    );

    private ETRecipes() {
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        SERIALIZERS.register(bus);
    }
}
