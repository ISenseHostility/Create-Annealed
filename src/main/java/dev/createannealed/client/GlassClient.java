package dev.createannealed.client;

import com.simibubi.create.content.equipment.goggles.GogglesItem;
import dev.createannealed.AnnealedLang;
import dev.createannealed.heat.GlassColor;
import dev.createannealed.heat.GlassHeat;
import dev.createannealed.heat.GlassTuning;
import dev.createannealed.item.GlassGatherItem;
import dev.createannealed.item.HeatData;
import dev.createannealed.item.HotGlassItem;
import dev.createannealed.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

//? if fly {
/*import com.zurrtum.create.client.catnip.lang.FontHelper;
import com.zurrtum.create.client.foundation.item.ItemDescription;
import com.zurrtum.create.client.foundation.item.KineticStats;
import com.zurrtum.create.client.foundation.item.TooltipModifier;
*///?} else {
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.TooltipModifier;
import net.createmod.catnip.lang.FontHelper;
//?}

/** How hot glass looks in the inventory. The client entry points of the loaders hook this up. */
public final class GlassClient {
    private GlassClient() {}

    public static Item[] hotItems() {
        return new Item[]{ModItems.GLASS_GATHER.get(), ModItems.BLOWN_BOTTLE.get(), ModItems.BLOWN_GLOBE.get(), ModItems.BLOWN_BRICK.get()};
    }

    @Nullable
    private static GlassHeat heatNow(ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? null : HotGlassItem.heatOf(stack, mc.level.getGameTime());
    }

    /** Opaque ARGB. */
    public static int tint(ItemStack stack) {
        GlassHeat heat = heatNow(stack);
        return heat == null ? -1 : GlassColor.of(heat.temperature());
    }

    public static boolean isGlowing(ItemStack stack) {
        GlassHeat heat = heatNow(stack);
        return heat != null && heat.temperature() > GlassHeat.GLOWING;
    }

    /** Adds the "Hold [Shift] for Summary" texts that all of Create's machines have. */
    public static void registerDescriptions() {
        for (Item item : List.of(ModItems.CRUCIBLE.get(), ModItems.BLOWING_MACHINE.get(), ModItems.ANNEALING_TUNNEL.get()))
            TooltipModifier.REGISTRY.register(item, new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE)
                    .andThen(TooltipModifier.mapNull(KineticStats.create(item))));
    }

    /** Anyone can feel the heat, but only goggles show the hidden stress. */
    public static void addHeatTooltip(ItemStack stack, List<Component> tooltip) {
        GlassHeat heat = heatNow(stack);
        if (heat == null)
            return;
        boolean gather = stack.getItem() instanceof GlassGatherItem;
        tooltip.add(Component.empty().append(AnnealedLang.temperature(heat.temperature())).append(" ")
                .append(AnnealedLang.translate("heat." + stage(heat, gather)).withStyle(ChatFormatting.GRAY)));
        // Glass from a menu or a recipe viewer was never blown, so it has no walls and no stress yet
        if (gather || HeatData.get(stack) == null)
            return;

        tooltip.add(AnnealedLang.translate("wall." + heat.wall().getSerializedName(), heat.wall().yield)
                .withStyle(ChatFormatting.DARK_GRAY));
        if (Minecraft.getInstance().player != null && GogglesItem.isWearingGoggles(Minecraft.getInstance().player))
            tooltip.add(AnnealedLang.label("goggles.stress", AnnealedLang.stress(heat)));
    }

    private static String stage(GlassHeat heat, boolean gather) {
        float t = heat.temperature();
        if (heat.isCold())
            return "cold";
        if (gather) {
            if (t > GlassTuning.maxBlow)
                return "too_runny";
            return t >= GlassTuning.minBlowThick ? "workable" : "too_stiff";
        }
        if (t > GlassTuning.strainTop)
            return "soft";
        return t > GlassTuning.strainBottom ? "straining" : "set";
    }
}
