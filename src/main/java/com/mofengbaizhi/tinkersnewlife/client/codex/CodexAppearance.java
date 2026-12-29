package com.mofengbaizhi.tinkersnewlife.client.codex;

import com.mofengbaizhi.starall_lib.api.client.HeldBook;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.model.WizardArmorColors;
import com.mofengbaizhi.tinkersnewlife.client.renderer.WizardArmorTextures;
import com.mofengbaizhi.tinkersnewlife.content.codex.CodexItems;
import com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CodexAppearance implements HeldBook.Binding {
    static final String[] PARTS = {"book_cover", "book_pages", "book_spine", "inscription"};
    private static final int[] DEFAULT = {0x8549b6, 0xffedc4, 0xc88642, 0x98eaff};
    private static final ResourceLocation PAPER = TinkersNewlife.prefix("textures/gui/tnl_codex/book_pages.png");
    private final ResourceLocation[] layers = new ResourceLocation[4];
    private final int[] colors = new int[4];

    CodexAppearance(ItemStack stack) {
        for (int index = 0; index < PARTS.length; index++) {
            String path = "gui/tnl_codex/" + PARTS[index];
            String material = WizardArmorTextures.materialIdOf(stack, index);
            String generated = WizardArmorTextures.generatedTexturePath(path, material);
            ResourceLocation texture = generated == null ? null : TinkersNewlife.prefix("textures/" + generated);
            if (texture != null && Minecraft.getInstance().getResourceManager().getResource(texture).isPresent()) {
                layers[index] = texture;
                colors[index] = 0xffffff;
            } else {
                layers[index] = TinkersNewlife.prefix("textures/" + path + ".png");
                colors[index] = color(stack, index);
            }
        }
    }

    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Item event) {
        if (IntegrationLoader.isIronSpells()) event.register(CodexAppearance::color, CodexItems.BOOK.get());
    }

    @SubscribeEvent
    public static void models(ModelEvent.ModifyBakingResult event) {
        if (!IntegrationLoader.isIronSpells()) return;
        var id = new ModelResourceLocation(CodexItems.BOOK.getId(), "inventory");
        event.getModels().computeIfPresent(id, (key, model) -> new CodexModel(model));
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        if (IntegrationLoader.isIronSpells()) event.enqueueWork(CurioRenderer::register);
    }

    private static final class CurioRenderer {
        static void register() {
            top.theillusivec4.curios.api.client.CuriosRendererRegistry.register(CodexItems.BOOK.get(),
                    io.redspace.ironsspellbooks.render.SpellBookCurioRenderer::new);
        }
    }

    private static int color(ItemStack stack, int index) {
        if (index < 0 || index >= PARTS.length) return -1;
        String material = WizardArmorTextures.materialIdOf(stack, index);
        float[] rgb = WizardArmorColors.ofId(material);
        if (rgb == null) return DEFAULT[index];
        return (Math.round(rgb[0] * 255) << 16) | (Math.round(rgb[1] * 255) << 8) | Math.round(rgb[2] * 255);
    }

    @Override
    public void draw(GuiGraphics graphics, int start, boolean leaf) {
        int top = leaf ? 10 : 0;
        int width = leaf ? 151 : 160;
        int height = leaf ? 191 : 224;
        RenderSystem.enableBlend();
        try {
            for (int index = 0; index < layers.length; index++) {
                if (leaf && index != 1 && index != 3) continue;
                int color = colors[index];
                float white = index == 1 ? 0.83f : 0;
                RenderSystem.setShaderColor(channel(color >> 16, white), channel(color >> 8, white), channel(color, white), 1);
                graphics.blit(layers[index], start, top, width, height, start, top, width, height, 320, 224);
                if (index == 1 && !PAPER.equals(layers[index])) {
                    RenderSystem.setShaderColor(1, 1, 1, 0.83f);
                    graphics.blit(PAPER, start, top, width, height, start, top, width, height, 320, 224);
                }
            }
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
        }
    }

    private static float channel(int value, float white) {
        return white + (1 - white) * (value & 255) / 255f;
    }
}
