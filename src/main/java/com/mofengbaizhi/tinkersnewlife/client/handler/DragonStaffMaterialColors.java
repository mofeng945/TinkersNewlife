package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import com.google.gson.JsonParseException;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.ForgeFaceData;
import net.minecraftforge.client.model.geometry.IGeometryBakingContext;
import net.minecraftforge.client.model.geometry.IUnbakedGeometry;
import net.minecraftforge.client.model.geometry.UnbakedGeometryHelper;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.library.client.model.tools.MaterialModel;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;

import java.util.*;
import java.util.function.Function;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DragonStaffMaterialColors {
    private DragonStaffMaterialColors() {}

    @SubscribeEvent
    public static void register(ModelEvent.RegisterGeometryLoaders event) {
        event.register("dragon_staff_materials", (net.minecraftforge.client.model.geometry.IGeometryLoader<Geometry>) (json, context) -> {
            var vanilla = json.deepCopy();
            vanilla.remove("loader");
            return new Geometry(List.copyOf(context.<BlockModel>deserialize(vanilla, BlockModel.class).getElements()));
        });
    }

    private record Geometry(List<BlockElement> elements) implements IUnbakedGeometry<Geometry> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker,
                Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides ignored, ResourceLocation location) {
            var base = context.getMaterial("staff");
            var particle = sprites.apply(base);
            class Variants extends ItemOverrides {
                private final Map<List<MaterialVariantId>, BakedModel> cache = new LinkedHashMap<>(16, .75f, true) {
                    @Override protected boolean removeEldestEntry(Map.Entry<List<MaterialVariantId>, BakedModel> entry) {
                        return size() > 96;
                    }
                };
                BakedModel make(List<MaterialVariantId> ids, ItemOverrides overrides) {
                    var materials = ids.stream().map(id -> MaterialModel.getMaterialSprite(sprites, base, id)).toList();
                    var model = new SimpleBakedModel.Builder(context.useAmbientOcclusion(), context.useBlockLight(), true,
                            context.getTransforms(), overrides).particle(particle);
                    for (var element : elements) for (var side : element.faces.entrySet()) {
                        var face = side.getValue();
                        if (face.tintIndex < 0 || face.tintIndex >= 3) throw new JsonParseException("Expected dragon staff material slot 0–2");
                        var material = materials.get(face.tintIndex);
                        int emissivity = material.emissivity();
                        var colored = new BlockElementFace(null, -1, face.texture, face.uv,
                                new ForgeFaceData(material.color(), emissivity, emissivity, false));
                        model.addUnculledFace(UnbakedGeometryHelper.bakeElementFace(element, colored, material.sprite(), side.getKey(), state, location));
                    }
                    return model.build();
                }
                @Override public BakedModel resolve(BakedModel original, ItemStack stack, ClientLevel level, LivingEntity entity, int seed) {
                    if (stack.getTag() == null) return original;
                    var tool = ToolHelper.getToolStack(stack);
                    if (tool == null || tool.getMaterials().size() < 3) return original;
                    var ids = List.of(tool.getMaterial(0).getVariant(), tool.getMaterial(1).getVariant(), tool.getMaterial(2).getVariant());
                    return cache.computeIfAbsent(ids, id -> make(id, ItemOverrides.EMPTY));
                }
            }
            var variants = new Variants();
            var unknown = MaterialVariantId.parse("tconstruct:unknown");
            return variants.make(List.of(unknown, unknown, unknown), variants);
        }
    }
}
