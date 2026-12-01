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
import java.util.function.Supplier;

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

    public static final ResourceLocation STUDY_MODEL = TinkersNewlife.prefix("item/dragon_staff_clothbound");

    @SubscribeEvent
    public static void registerStudyModel(ModelEvent.RegisterAdditional event) {
        event.register(STUDY_MODEL);
    }

    private static final ResourceLocation FLAT = TinkersNewlife.prefix("item/dragon_staff_inventory");
    private static final ResourceLocation FLAT_BROKEN = TinkersNewlife.prefix("item/tool/dragon_staff/broken");

    /** Exact untransformed, wood-textured geometry for the three manual assembly slots. */
    public static List<BakedModel> woodenAssembly(BakedModel model) {
        return model instanceof AssemblyModel assembly ? assembly.wooden.get() : List.of();
    }

    public record SkullParts(BakedModel skull, BakedModel jaw) {}

    public static SkullParts skullParts(BakedModel model) {
        return model instanceof AssemblyModel assembly ? assembly.skull.get() : null;
    }

    private static final class AssemblyModel extends net.minecraftforge.client.model.BakedModelWrapper<BakedModel> {
        private final Supplier<List<BakedModel>> wooden;
        private final Supplier<SkullParts> skull;

        private AssemblyModel(BakedModel base, Supplier<List<BakedModel>> wooden, Supplier<SkullParts> skull) {
            super(base);
            this.wooden = wooden;
            this.skull = skull;
        }
    }

    private record Geometry(List<BlockElement> elements) implements IUnbakedGeometry<Geometry> {
        @Override
        public void resolveParents(Function<ResourceLocation, UnbakedModel> models, IGeometryBakingContext context) {
            models.apply(FLAT).resolveParents(models);
            models.apply(FLAT_BROKEN).resolveParents(models);
        }
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker,
                Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides ignored, ResourceLocation location) {
            var base = context.getMaterial("staff");
            var particle = sprites.apply(base);
            var flat = baker.bake(FLAT, BlockModelRotation.X0_Y0, sprites);
            var broken = baker.bake(FLAT_BROKEN, BlockModelRotation.X0_Y0, sprites);
            class Variants extends ItemOverrides {
                private final Map<List<MaterialVariantId>, BakedModel> cache = new LinkedHashMap<>(16, .75f, true) {
                    @Override protected boolean removeEldestEntry(Map.Entry<List<MaterialVariantId>, BakedModel> entry) {
                        return size() > 96;
                    }
                };
                private List<BakedModel> wooden;
                private SkullParts skull;

                SkullParts skull() {
                    if (skull == null) {
                        var bone = MaterialVariantId.parse("tinkersnewlife:dragonbone");
                        var ids = List.of(bone, bone, bone);
                        // The lower jaw and its teeth are separate cuboids in the staff model.
                        skull = new SkullParts(make(ids, ItemOverrides.EMPTY, 0, index -> !isLowerJaw(index)),
                                make(ids, ItemOverrides.EMPTY, 0, Variants::isLowerJaw));
                    }
                    return skull;
                }

                private static boolean isLowerJaw(int index) {
                    return index >= 36 && index <= 44 || index >= 53 && index <= 56;
                }

                List<BakedModel> wooden() {
                    if (wooden == null) {
                        var wood = MaterialVariantId.parse("tconstruct:wood");
                        var ids = List.of(MaterialVariantId.parse("tinkersnewlife:dragonbone"), wood,
                                MaterialVariantId.parse("tconstruct:iron"));
                        wooden = java.util.stream.IntStream.range(0, 3)
                                .mapToObj(slot -> make(ids, ItemOverrides.EMPTY, slot)).toList();
                    }
                    return wooden;
                }

                BakedModel make(List<MaterialVariantId> ids, ItemOverrides overrides) {
                    return make(ids, overrides, -1);
                }

                BakedModel make(List<MaterialVariantId> ids, ItemOverrides overrides, int slot) {
                    return make(ids, overrides, slot, index -> true);
                }

                BakedModel make(List<MaterialVariantId> ids, ItemOverrides overrides, int slot, java.util.function.IntPredicate include) {
                    var materials = ids.stream().map(id -> MaterialModel.getMaterialSprite(sprites, base, id)).toList();
                    var model = new SimpleBakedModel.Builder(context.useAmbientOcclusion(), context.useBlockLight(), true,
                            context.getTransforms(), overrides).particle(particle);
                    for (int index = 0; index < elements.size(); index++) {
                        if (!include.test(index)) continue;
                        var element = elements.get(index);
                        for (var side : element.faces.entrySet()) {
                            var face = side.getValue();
                            if (face.tintIndex < 0 || face.tintIndex >= 3) throw new JsonParseException("Expected dragon staff material slot 0–2");
                            if (slot >= 0 && face.tintIndex != slot) continue;
                            var material = materials.get(face.tintIndex);
                            int emissivity = material.emissivity();
                            var colored = new BlockElementFace(null, -1, face.texture, face.uv,
                                    new ForgeFaceData(material.color(), emissivity, emissivity, false));
                            model.addUnculledFace(UnbakedGeometryHelper.bakeElementFace(element, colored, material.sprite(), side.getKey(), state, location));
                        }
                    }
                    return model.build();
                }
                @Override public BakedModel resolve(BakedModel original, ItemStack stack, ClientLevel level, LivingEntity entity, int seed) {
                    if (stack.getTag() == null) return original;
                    var tool = ToolHelper.getToolStack(stack);
                    if (tool == null || tool.getMaterials().size() < 3) return original;
                    var ids = List.of(tool.getMaterial(0).getVariant(), tool.getMaterial(1).getVariant(), tool.getMaterial(2).getVariant());
                    var flatBase = tool.isBroken() ? broken : flat;
                    if (flatBase == null) return cache.computeIfAbsent(ids, id -> make(id, ItemOverrides.EMPTY));
                    var icon = flatBase.getOverrides().resolve(flatBase, stack, level, entity, seed);
                    return new net.minecraftforge.client.model.BakedModelWrapper<BakedModel>(original) {
                        @Override public BakedModel applyTransform(net.minecraft.world.item.ItemDisplayContext view,
                                com.mojang.blaze3d.vertex.PoseStack pose, boolean left) {
                            if (view == net.minecraft.world.item.ItemDisplayContext.GUI && icon != null)
                                return icon.applyTransform(view, pose, left);
                            return cache.computeIfAbsent(ids, id -> make(id, ItemOverrides.EMPTY)).applyTransform(view, pose, left);
                        }
                    };
                }
            }
            var variants = new Variants();
            var unknown = MaterialVariantId.parse("tconstruct:unknown");
            return new AssemblyModel(variants.make(List.of(unknown, unknown, unknown), variants), variants::wooden, variants::skull);
        }
    }
}
