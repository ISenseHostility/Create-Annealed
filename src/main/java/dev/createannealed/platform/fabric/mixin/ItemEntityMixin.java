package dev.createannealed.platform.fabric.mixin;

import dev.createannealed.item.HotGlassItem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Forge and NeoForge have an item method for this, Fabric doesn't. */
@Mixin(ItemEntity.class)
abstract class ItemEntityMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void createAnnealed$coolGlass(CallbackInfo info) {
        ItemEntity self = (ItemEntity) (Object) this;
        ItemStack stack = self.getItem();
        if (stack.getItem() instanceof HotGlassItem glass)
            glass.tickOnGround(stack, self);
    }
}
