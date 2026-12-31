package dev.createannealed.registry;

import dev.createannealed.CreateAnnealed;
import dev.createannealed.registry.Registrar.Entry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class ModTab {
    private static final List<Entry<? extends Item>> CONTENTS = List.of(
            ModItems.CRUCIBLE, ModItems.BLOWING_MACHINE, ModItems.ANNEALING_TUNNEL,
            ModItems.BOTTLE_MOLD, ModItems.GLOBE_MOLD, ModItems.BRICK_MOLD,
            ModItems.GLASS_GATHER, ModItems.BLOWN_BOTTLE, ModItems.BLOWN_GLOBE, ModItems.BLOWN_BRICK,
            ModItems.GLASS_GLOBE, ModItems.GLOBE_LANTERN, ModItems.GLASS_BRICKS, ModItems.CULLET, ModItems.SLUMPED_GLASS);

    public static final Entry<CreativeModeTab> MAIN = Registrar.add(Registries.CREATIVE_MODE_TAB, "main", () ->
            builder().title(Component.translatable("itemGroup." + CreateAnnealed.ID))
                    .icon(() -> new ItemStack(ModItems.CRUCIBLE.get()))
                    .displayItems((params, out) -> CONTENTS.forEach(item -> out.accept(item.get())))
                    .build());

    private static CreativeModeTab.Builder builder() {
        //? if fabric && >=26 {
        /*return net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab.builder();
        *///?} elif fabric {
        /*return net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup.builder();
        *///?} else {
        return CreativeModeTab.builder();
        //?}
    }

    static void init() {}

    private ModTab() {}
}
