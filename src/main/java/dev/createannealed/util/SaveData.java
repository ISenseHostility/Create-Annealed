package dev.createannealed.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
//? if >=1.21 {
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.NbtOps;
//?}
//? if fly {
/*import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
*///?}

/** Block entities are saved differently in every version of Minecraft. This hides that. */
public final class SaveData {
    private SaveData() {}

    //? if fly {
    /*public record Out(ValueOutput data) {
        public void put(String key, float value) { data.putFloat(key, value); }
        public void put(String key, int value) { data.putInt(key, value); }
        public void put(String key, boolean value) { data.putBoolean(key, value); }
        public void put(String key, ItemStack value) { data.store(key, ItemStack.OPTIONAL_CODEC, value); }
    }

    public record In(ValueInput data) {
        public float getFloat(String key) { return data.getFloatOr(key, 0); }
        public int getInt(String key) { return data.getIntOr(key, 0); }
        public boolean getBoolean(String key) { return data.getBooleanOr(key, false); }
        public ItemStack getStack(String key) { return data.read(key, ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY); }
    }
    *///?} elif >=1.21 {
    public record Out(CompoundTag data, HolderLookup.Provider registries) {
        public void put(String key, float value) { data.putFloat(key, value); }
        public void put(String key, int value) { data.putInt(key, value); }
        public void put(String key, boolean value) { data.putBoolean(key, value); }
        public void put(String key, ItemStack value) {
            data.put(key, ItemStack.OPTIONAL_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), value).getOrThrow());
        }
    }

    public record In(CompoundTag data, HolderLookup.Provider registries) {
        //? if >=1.21.5 {
        /*public float getFloat(String key) { return data.getFloatOr(key, 0); }
        public int getInt(String key) { return data.getIntOr(key, 0); }
        public boolean getBoolean(String key) { return data.getBooleanOr(key, false); }
        *///?} else {
        public float getFloat(String key) { return data.getFloat(key); }
        public int getInt(String key) { return data.getInt(key); }
        public boolean getBoolean(String key) { return data.getBoolean(key); }
        //?}
        public ItemStack getStack(String key) {
            return data.contains(key) ? ItemStack.OPTIONAL_CODEC
                    .parse(registries.createSerializationContext(NbtOps.INSTANCE), data.get(key)).result().orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        }
    }
    //?} else {
    /*public record Out(CompoundTag data) {
        public void put(String key, float value) { data.putFloat(key, value); }
        public void put(String key, int value) { data.putInt(key, value); }
        public void put(String key, boolean value) { data.putBoolean(key, value); }
        public void put(String key, ItemStack value) { data.put(key, value.save(new CompoundTag())); }
    }

    public record In(CompoundTag data) {
        public float getFloat(String key) { return data.getFloat(key); }
        public int getInt(String key) { return data.getInt(key); }
        public boolean getBoolean(String key) { return data.getBoolean(key); }
        public ItemStack getStack(String key) { return ItemStack.of(data.getCompound(key)); }
    }
    *///?}
}
