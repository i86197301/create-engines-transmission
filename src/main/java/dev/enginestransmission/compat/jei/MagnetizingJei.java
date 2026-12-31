package dev.enginestransmission.compat.jei;

import com.george_vi.electroenergetics.CEEBlocks;
import com.simibubi.create.AllBlocks;
import dev.enginestransmission.EnginesTransmission;
import dev.enginestransmission.magnet.MagnetizingRecipe;
import dev.enginestransmission.registry.ETBlocks;
import dev.enginestransmission.registry.ETRecipes;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/** Loaded by JEI alone. */
@JeiPlugin
public class MagnetizingJei implements IModPlugin {
    private static final RecipeType<RecipeHolder<MagnetizingRecipe>> KIND = RecipeType.createRecipeHolderType(EnginesTransmission.rl("magnetizing"));

    @Override
    public ResourceLocation getPluginUid() {
        return EnginesTransmission.rl("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration reg) {
        reg.addRecipeCategories(new Category(reg.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration reg) {
        if (Minecraft.getInstance().level != null) {
            reg.addRecipes(KIND, Minecraft.getInstance().level.getRecipeManager().getAllRecipesFor(ETRecipes.MAGNETIZING.get()));
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration reg) {
        reg.addRecipeCatalyst(new ItemStack(ETBlocks.MAGNETIZER.get()), KIND);
        reg.addRecipeCatalyst(new ItemStack(CEEBlocks.HV_CAPACITOR.get()), KIND);
        reg.addRecipeCatalyst(new ItemStack(AllBlocks.DEPOT.get()), KIND);
    }

    private static class Category implements IRecipeCategory<RecipeHolder<MagnetizingRecipe>> {
        private final IDrawable icon;

        Category(IGuiHelper gui) {
            this.icon = gui.createDrawableItemStack(new ItemStack(ETBlocks.MAGNETIZER.get()));
        }

        @Override
        public RecipeType<RecipeHolder<MagnetizingRecipe>> getRecipeType() {
            return KIND;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("create_engines_transmission.magnetizer.jei");
        }

        @Override
        public int getWidth() {
            return 150;
        }

        @Override
        public int getHeight() {
            return 52;
        }

        @Override
        public IDrawable getIcon() {
            return this.icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<MagnetizingRecipe> recipe, IFocusGroup focuses) {
            builder.addInputSlot(36, 5).setStandardSlotBackground().addIngredients(recipe.value().ingredient());
            builder.addOutputSlot(98, 5).setOutputSlotBackground().addItemStack(recipe.value().result());
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder builder, RecipeHolder<MagnetizingRecipe> recipe, IFocusGroup focuses) {
            builder.addRecipeArrowWidget().setPosition(63, 5);
            List<FormattedText> text = List.of(
                Component.translatable("create_engines_transmission.magnetizer.jei_energy", String.format("%.0f", recipe.value().energy() / 1000.0))
            );
            builder.addText(text, 150, 22).setPosition(0, 30);
        }
    }
}
