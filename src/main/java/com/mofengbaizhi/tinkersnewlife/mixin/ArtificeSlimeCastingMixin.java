package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import com.mofengbaizhi.tinkersnewlife.content.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.recipe.casting.ICastingRecipe;
import slimeknights.tconstruct.smeltery.block.entity.CastingBlockEntity;

@Mixin(value = CastingBlockEntity.class, remap = false)
public abstract class ArtificeSlimeCastingMixin {
    @Unique private static final ResourceLocation TNL_SLIME_RECIPE = TinkersNewlife.prefix("casting/artifice_slime");
    @Unique private static final ResourceLocation TNL_SEARED_BASIN = new ResourceLocation("tconstruct", "seared_basin");
    @Shadow private ICastingRecipe currentRecipe;
    @Unique private static final String TNL_HATCH = "tnl_hatch_artifice_slime";

    @Inject(method = "findCastingRecipe", at = @At("RETURN"), cancellable = true, require = 1)
    private void tnl$restrictSlimeBasin(CallbackInfoReturnable<ICastingRecipe> cir) {
        var recipe = cir.getReturnValue();
        if (recipe != null && TNL_SLIME_RECIPE.equals(recipe.getId())
                && !tnl$isSearedBasin()) cir.setReturnValue(null);
    }

    @Inject(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/smeltery/block/entity/CastingBlockEntity;reset()V"), require = 1)
    private void tnl$markSlimeCasting(Level level, BlockPos pos, CallbackInfo ci) {
        if (currentRecipe == null || !TNL_SLIME_RECIPE.equals(currentRecipe.getId()) || !tnl$isSearedBasin()) return;
        var basin = (CastingBlockEntity) (Object) this;
        tnl$markSlime(basin.getItem(CastingBlockEntity.OUTPUT));
        tnl$markSlime(basin.getItem(CastingBlockEntity.INPUT));
    }

    @Unique private void tnl$markSlime(ItemStack stack) {
        if (stack.is(ModItems.ARTIFICE_SLIME.get())) stack.getOrCreateTag().putBoolean(TNL_HATCH, true);
    }

    @Inject(method = "serverTick", at = @At("RETURN"), require = 1)
    private void tnl$releaseSlime(Level level, BlockPos pos, CallbackInfo ci) {
        if (!(level instanceof ServerLevel server) || !tnl$isSearedBasin()) return;
        var basin = (CastingBlockEntity) (Object) this;
        if (!tnl$tryHatch(server, pos, basin, CastingBlockEntity.OUTPUT)) {
            tnl$tryHatch(server, pos, basin, CastingBlockEntity.INPUT);
        }
    }

    @Unique private boolean tnl$tryHatch(ServerLevel server, BlockPos pos, CastingBlockEntity basin, int slot) {
        ItemStack stack = basin.getItem(slot);
        if (!stack.is(ModItems.ARTIFICE_SLIME.get()) || !stack.hasTag() || !stack.getTag().getBoolean(TNL_HATCH)) return false;
        var slime = ModEntities.ARTIFICE_SLIME.get().create(server);
        if (slime == null) return true;
        slime.setPos(pos.getX() + .5, pos.getY() + .25, pos.getZ() + .5);
        if (server.noCollision(slime) && server.isUnobstructed(slime) && server.addFreshEntity(slime)) {
            basin.setItem(slot, ItemStack.EMPTY);
            slime.setDeltaMovement(0, .42, 0);
        }
        return true;
    }

    @Unique private boolean tnl$isSearedBasin() {
        var basin = (BlockEntity) (Object) this;
        var id = ForgeRegistries.BLOCKS.getKey(basin.getBlockState().getBlock());
        return TNL_SEARED_BASIN.equals(id);
    }
}
