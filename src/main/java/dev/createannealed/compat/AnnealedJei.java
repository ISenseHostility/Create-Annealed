package dev.createannealed.compat;

import com.simibubi.create.AllBlocks;
import dev.createannealed.AnnealedLang;
import dev.createannealed.CreateAnnealed;
import dev.createannealed.compat.GlassProcesses.Annealing;
import dev.createannealed.compat.GlassProcesses.Blowing;
import dev.createannealed.compat.GlassProcesses.Melting;
import dev.createannealed.heat.GlassTuning;
import dev.createannealed.heat.WallThickness;
import dev.createannealed.registry.ModBlocks;
import dev.createannealed.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.List;

/** Shows in JEI what the machines do. Only JEI itself loads this class, so the mod works without it. */
@JeiPlugin
public class AnnealedJei implements IModPlugin {
    private static final RecipeType<Melting> MELTING = RecipeType.create(CreateAnnealed.ID, "melting", Melting.class);
    private static final RecipeType<Blowing> BLOWING = RecipeType.create(CreateAnnealed.ID, "blowing", Blowing.class);
    private static final RecipeType<Annealing> ANNEALING = RecipeType.create(CreateAnnealed.ID, "annealing", Annealing.class);

    @Override
    public ResourceLocation getPluginUid() {
        return CreateAnnealed.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new MeltingCategory(gui), new BlowingCategory(gui), new AnnealingCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(MELTING, GlassProcesses.melting());
        registration.addRecipes(BLOWING, GlassProcesses.blowing());
        registration.addRecipes(ANNEALING, GlassProcesses.annealing());
        registration.addIngredientInfo(ModItems.CULLET.get(), AnnealedLang.translate("jei.cullet"));
        registration.addIngredientInfo(ModItems.SLUMPED_GLASS.get(), AnnealedLang.translate("jei.slumped_glass"));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(MELTING, ModBlocks.CRUCIBLE.get(), AllBlocks.BLAZE_BURNER);
        registration.addRecipeCatalysts(BLOWING, ModBlocks.BLOWING_MACHINE.get());
        registration.addRecipeCatalysts(ANNEALING, ModBlocks.ANNEALING_TUNNEL.get());
    }

    /** What goes in on the left, what comes out on the right, and below that what it takes. */
    private abstract static class Category<T> extends AbstractRecipeCategory<T> {
        private static final int WIDTH = 170;
        private static final int TEXT_TOP = 30;
        private static final int TEXT_HEIGHT = 56;
        private static final int TEXT_COLOR = 0xFF505050;

        private Category(RecipeType<T> type, String name, IGuiHelper gui, ItemLike icon) {
            super(type, AnnealedLang.translate("jei." + name), gui.createDrawableItemLike(icon), WIDTH, TEXT_TOP + TEXT_HEIGHT);
        }

        /** The numbers can be changed in the settings, so this is asked again whenever a page opens. */
        protected abstract List<FormattedText> text(T recipe);

        protected abstract ItemStack output(T recipe);

        protected abstract void addInputs(IRecipeLayoutBuilder layout, T recipe);

        @Override
        public final void setRecipe(IRecipeLayoutBuilder layout, T recipe, IFocusGroup focuses) {
            addInputs(layout, recipe);
            layout.addOutputSlot(118, 6).setOutputSlotBackground().addItemStack(output(recipe));
        }

        @Override
        public final void createRecipeExtras(IRecipeExtrasBuilder extras, T recipe, IFocusGroup focuses) {
            extras.addRecipeArrow().setPosition(78, 6);
            // JEI puts hyphens where it breaks a line, which looks wrong in languages without spaces. The game doesn't
            List<FormattedText> lines = text(recipe).stream().flatMap(line ->
                    Minecraft.getInstance().font.getSplitter().splitLines(line, WIDTH, Style.EMPTY).stream()).toList();
            extras.addText(lines, WIDTH, TEXT_HEIGHT).setColor(TEXT_COLOR).setPosition(0, TEXT_TOP);
        }

        protected static void input(IRecipeLayoutBuilder layout, int x, List<ItemStack> stacks) {
            layout.addInputSlot(x, 6).setStandardSlotBackground().addItemStacks(stacks);
        }

        protected static Component degrees(float celsius) {
            return Component.literal(Math.round(celsius) + "°C");
        }
    }

    private static final class MeltingCategory extends Category<Melting> {
        private MeltingCategory(IGuiHelper gui) {
            super(MELTING, "melting", gui, ModBlocks.CRUCIBLE.get());
        }

        @Override
        protected void addInputs(IRecipeLayoutBuilder layout, Melting recipe) {
            input(layout, 48, recipe.inputs());
        }

        @Override
        protected ItemStack output(Melting recipe) {
            return new ItemStack(ModItems.GLASS_GATHER.get());
        }

        @Override
        protected List<FormattedText> text(Melting recipe) {
            return List.of(AnnealedLang.translate("jei.melting.heat", degrees(GlassTuning.furnaceMelting)));
        }
    }

    private static final class BlowingCategory extends Category<Blowing> {
        private BlowingCategory(IGuiHelper gui) {
            super(BLOWING, "blowing", gui, ModBlocks.BLOWING_MACHINE.get());
        }

        @Override
        protected void addInputs(IRecipeLayoutBuilder layout, Blowing recipe) {
            input(layout, 26, List.of(new ItemStack(ModItems.GLASS_GATHER.get())));
            input(layout, 48, List.of(new ItemStack(recipe.mold())));
        }

        @Override
        protected ItemStack output(Blowing recipe) {
            return recipe.output();
        }

        @Override
        protected List<FormattedText> text(Blowing recipe) {
            WallThickness wall = recipe.wall();
            Component speed = wall == WallThickness.THICK
                    ? AnnealedLang.translate("jei.blowing.below", WallThickness.NORMAL_RPM)
                    : AnnealedLang.translate("jei.blowing.from", wall == WallThickness.THIN ? WallThickness.THIN_RPM : WallThickness.NORMAL_RPM);
            return List.of(AnnealedLang.translate("wall." + wall.getSerializedName(), wall.yield), speed,
                    AnnealedLang.translate("jei.blowing.heat", degrees(wall.minBlowingTemperature()), degrees(GlassTuning.maxBlow)));
        }
    }

    private static final class AnnealingCategory extends Category<Annealing> {
        private AnnealingCategory(IGuiHelper gui) {
            super(ANNEALING, "annealing", gui, ModBlocks.ANNEALING_TUNNEL.get());
        }

        @Override
        protected void addInputs(IRecipeLayoutBuilder layout, Annealing recipe) {
            input(layout, 48, List.of(new ItemStack(recipe.glass())));
        }

        @Override
        protected ItemStack output(Annealing recipe) {
            return recipe.glass().finished(1);
        }

        @Override
        protected List<FormattedText> text(Annealing recipe) {
            return List.of(AnnealedLang.translate("jei.annealing.heat", degrees(GlassTuning.strainTop), degrees(GlassTuning.strainBottom)),
                    AnnealedLang.translate("jei.annealing.otherwise"));
        }
    }
}
