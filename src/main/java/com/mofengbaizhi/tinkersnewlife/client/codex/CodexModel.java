package com.mofengbaizhi.tinkersnewlife.client.codex;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.renderer.WizardArmorTextures;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class CodexModel extends BakedModelWrapper<BakedModel> {
    private final Map<List<String>, BakedModel> cache = new LinkedHashMap<>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<List<String>, BakedModel> eldest) {
            return size() > 128;
        }
    };

    private final ItemOverrides overrides = new ItemOverrides() {
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, ClientLevel level, LivingEntity entity, int seed) {
            List<String> materials = java.util.stream.IntStream.range(0, 4)
                    .mapToObj(index -> WizardArmorTextures.materialIdOf(stack, index)).toList();
            return cache.computeIfAbsent(materials, CodexModel.this::bake);
        }
    };

    private final BakedModel icon;

    CodexModel(BakedModel held, BakedModel icon) {
        super(held);
        this.icon = icon;
    }

    @Override public ItemOverrides getOverrides() { return overrides; }

    private BakedModel bake(List<String> materials) {
        BakedModel flat = retextureModel(icon, materials, "item/tool/tinkers_spellbook/diamond/");
        BakedModel solid = retextureModel(originalModel, materials, "item/tool/tinkers_codex/");
        return new BakedModelWrapper<BakedModel>(solid) {
            @Override
            public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean left) {
                BakedModel selected = context == ItemDisplayContext.GUI ? flat : solid;
                return selected.applyTransform(context, pose, left);
            }
        };
    }

    private static BakedModel retextureModel(BakedModel model, List<String> materials, String folder) {
        TextureAtlasSprite[] sprites = new TextureAtlasSprite[4];
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        for (int index = 0; index < sprites.length; index++) {
            if (materials.get(index) == null) continue;
            String base = folder + CodexAppearance.PARTS[index];
            String path = WizardArmorTextures.generatedTexturePath(base, materials.get(index));
            if (path == null) continue;
            TextureAtlasSprite sprite = atlas.apply(TinkersNewlife.prefix(path.substring(0, path.length() - 4)));
            if (!sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) sprites[index] = sprite;
        }
        List<BakedQuad> faces = model.getQuads(null, null, RandomSource.create(42), ModelData.EMPTY, null)
                .stream().map(face -> retexture(face, sprites)).toList();
        return new BakedModelWrapper<BakedModel>(model) {
            @Override public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) { return List.of(this); }
            @Override public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean left) {
                originalModel.applyTransform(context, pose, left);
                return this;
            }
            @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
                return side == null ? faces : List.of();
            }
            @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random,
                                                      ModelData data, RenderType type) {
                return side == null ? faces : List.of();
            }
        };
    }

    private static BakedQuad retexture(BakedQuad face, TextureAtlasSprite[] sprites) {
        int index = face.getTintIndex();
        if (index < 0 || index >= sprites.length || sprites[index] == null) return face;
        TextureAtlasSprite source = face.getSprite();
        TextureAtlasSprite target = sprites[index];
        int[] vertices = face.getVertices().clone();
        for (int offset = 0; offset < vertices.length; offset += vertices.length / 4) {
            float u = source.getUOffset(Float.intBitsToFloat(vertices[offset + 4]));
            float v = source.getVOffset(Float.intBitsToFloat(vertices[offset + 5]));
            vertices[offset + 4] = Float.floatToRawIntBits(target.getU(u));
            vertices[offset + 5] = Float.floatToRawIntBits(target.getV(v));
        }
        return new BakedQuad(vertices, -1, face.getDirection(), target, face.isShade(), face.hasAmbientOcclusion());
    }
}
