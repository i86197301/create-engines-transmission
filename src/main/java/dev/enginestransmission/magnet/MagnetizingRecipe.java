package dev.enginestransmission.magnet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.enginestransmission.registry.ETRecipes;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/** What one impulse of the magnetizer makes of an item. The energy is in joules, for one item. */
public record MagnetizingRecipe(Ingredient ingredient, ItemStack result, double energy) implements Recipe<SingleRecipeInput> {
    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return this.ingredient.test(input.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, Provider registries) {
        return this.result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(Provider registries) {
        return this.result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, this.ingredient);
    }

    /** Not for the recipe book. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ETRecipes.MAGNETIZING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ETRecipes.MAGNETIZING.get();
    }

    public static class Serializer implements RecipeSerializer<MagnetizingRecipe> {
        private static final MapCodec<MagnetizingRecipe> CODEC = RecordCodecBuilder.mapCodec(
            i -> i.group(
                    Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(MagnetizingRecipe::ingredient),
                    ItemStack.STRICT_CODEC.fieldOf("result").forGetter(MagnetizingRecipe::result),
                    Codec.doubleRange(1.0, 1.0E12).fieldOf("energy").forGetter(MagnetizingRecipe::energy)
                )
                .apply(i, MagnetizingRecipe::new)
        );
        private static final StreamCodec<RegistryFriendlyByteBuf, MagnetizingRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC,
            MagnetizingRecipe::ingredient,
            ItemStack.STREAM_CODEC,
            MagnetizingRecipe::result,
            ByteBufCodecs.DOUBLE,
            MagnetizingRecipe::energy,
            MagnetizingRecipe::new
        );

        @Override
        public MapCodec<MagnetizingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, MagnetizingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
