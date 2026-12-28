package dev.createannealed.registry;

//? if >=1.21 {
import dev.createannealed.heat.GlassHeat;
import dev.createannealed.registry.Registrar.Entry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
//?}

/** Item data. Minecraft 1.20.1 has no components, see {@link dev.createannealed.item.HeatData}. */
public final class ModComponents {
    //? if >=1.21 {
    public static final Entry<DataComponentType<GlassHeat>> GLASS_HEAT =
            Registrar.add(Registries.DATA_COMPONENT_TYPE, "glass_heat", () -> DataComponentType.<GlassHeat>builder()
                    .persistent(GlassHeat.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(GlassHeat.CODEC))
                    .build());
    //?}

    static void init() {}

    private ModComponents() {}
}
