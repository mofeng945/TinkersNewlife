package com.mofengbaizhi.tinkersnewlife.mixin;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.client.model.FluidContainerModel;

@Mixin(value = FluidContainerModel.class, remap = false)
abstract class OptionalBucketMixin {
    @Inject(method = "deserialize", at = @At("HEAD"), cancellable = true)
    private static void tnl$emptyOptionalBucket(JsonObject json, JsonDeserializationContext context,
            CallbackInfoReturnable<FluidContainerModel> result) {
        var value = json.get("fluid");
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) return;
        ResourceLocation fluid = ResourceLocation.tryParse(value.getAsString());
        if (fluid == null || !TinkersNewlife.MOD_ID.equals(fluid.getNamespace())
                || !fluid.getPath().endsWith("_still") || ForgeRegistries.FLUIDS.containsKey(fluid)) return;
        String path = fluid.getPath();
        var bucket = TinkersNewlife.prefix(path.substring(0, path.length() - 6) + "_bucket");
        if (!ForgeRegistries.ITEMS.containsKey(bucket)) {
            result.setReturnValue(new FluidContainerModel(FluidStack.EMPTY, false));
        }
    }
}
