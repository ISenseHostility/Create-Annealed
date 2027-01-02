package dev.createannealed.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.createannealed.CreateAnnealed;
import dev.createannealed.util.SaveData;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** What the tests need and what is different in every version of Minecraft. */
final class TestSupport {
    private TestSupport() {}

    static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition)
            //? if >=1.21.5 {
            /*throw new GameTestAssertException(net.minecraft.network.chat.Component.literal(message), (int) helper.getTick());
            *///?} else
            throw new GameTestAssertException(message);
    }

    static ResourceLocation id(String namespace, String path) {
        //? if >=1.21 {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
        //?} else {
        /*return new ResourceLocation(namespace, path);
        *///?}
    }

    /** All texts of one language. */
    static JsonObject language(String code) {
        try (var file = TestSupport.class.getResourceAsStream("/assets/" + CreateAnnealed.ID + "/lang/" + code + ".json")) {
            if (file == null)
                throw new IllegalStateException("There are no texts for " + code);
            return JsonParser.parseReader(new InputStreamReader(file, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Whether there is a recipe for the item that can really be made. */
    static boolean isCraftable(ServerLevel level, ResourceLocation id, Item item) {
        //? if >=1.21.2 {
        /*Recipe<?> recipe = level.recipeAccess()
                .byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, id)).orElseThrow().value();
        var context = net.minecraft.world.item.crafting.display.SlotDisplayContext.fromLevel(level);
        return recipe.display().stream().anyMatch(d -> d.result().resolveForFirstStack(context).is(item))
                && !recipe.placementInfo().isImpossibleToPlace()
                && recipe.placementInfo().ingredients().stream().noneMatch(i -> i.items().findAny().isEmpty());
        *///?} else {
        Recipe<?> recipe = level.getRecipeManager().byKey(id).orElseThrow()/*? if >=1.21 {*/.value()/*?}*/;
        return recipe.getResultItem(level.registryAccess()).is(item)
                && recipe.getIngredients().stream().allMatch(i -> i.isEmpty() || i.getItems().length > 0
                && !i.getItems()[0].is(net.minecraft.world.item.Items.BARRIER));
        //?}
    }

    /** Sets a field of one of Create's classes, where the ports don't agree on a way to do it. */
    static void set(Class<?> type, Object object, String name, Object value) {
        try {
            var field = type.getDeclaredField(name);
            field.setAccessible(true);
            field.set(object, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot set " + name, e);
        }
    }

    /** Sends a stack through the same code that block entities use for saving. */
    static ItemStack saveAndLoad(ServerLevel level, ItemStack stack) {
        //? if fly {
        /*var problems = net.minecraft.util.ProblemReporter.DISCARDING;
        var output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(problems, level.registryAccess());
        new SaveData.Out(output).put("Stack", stack);
        return new SaveData.In(net.minecraft.world.level.storage.TagValueInput.create(problems, level.registryAccess(), output.buildResult())).getStack("Stack");
        *///?} else {
        CompoundTag tag = new CompoundTag();
        HolderLookup.Provider registries = level.registryAccess();
        new SaveData.Out(tag/*? if >=1.21 {*/, registries/*?}*/).put("Stack", stack);
        return new SaveData.In(tag/*? if >=1.21 {*/, registries/*?}*/).getStack("Stack");
        //?}
    }
}
