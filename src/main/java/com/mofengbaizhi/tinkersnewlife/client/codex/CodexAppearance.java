package com.mofengbaizhi.tinkersnewlife.client.codex;

import com.mofengbaizhi.starall_lib.api.client.HeldBook;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.model.WizardArmorColors;
import com.mofengbaizhi.tinkersnewlife.client.renderer.WizardArmorTextures;
import com.mofengbaizhi.tinkersnewlife.content.codex.CodexItems;
import com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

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

    private static final ResourceLocation HELD = TinkersNewlife.prefix("item/tinkers_spellbook_held");
    private static final ResourceLocation ICON = TinkersNewlife.prefix("item/tinkers_spellbook_gilded");

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        if (!IntegrationLoader.isIronSpells()) return;
        event.register(HELD);
        event.register(ICON);
    }

    @SubscribeEvent
    public static void models(ModelEvent.ModifyBakingResult event) {
        if (!IntegrationLoader.isIronSpells()) return;
        var id = new ModelResourceLocation(CodexItems.BOOK.getId(), "inventory");
        var models = event.getModels();
        var icon = models.get(ICON);
        var held = models.get(HELD);
        if (icon != null && held != null) models.put(id, new CodexModel(held, icon));
    }

    @SubscribeEvent
    public static void playerLayers(net.minecraftforge.client.event.EntityRenderersEvent.AddLayers event) {
        if (!IntegrationLoader.isIronSpells()) return;
        for (String skin : event.getSkins()) {
            if (event.getPlayerSkin(skin) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer renderer) {
                CodexDisplay.BOOK.addPlayerLayer(renderer, CodexInput::reading);
            }
        }
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        if (IntegrationLoader.isIronSpells()) event.enqueueWork(CurioRenderer::register);
    }

    private static final class CurioRenderer implements ICurioRenderer {
        static void register() {
            top.theillusivec4.curios.api.client.CuriosRendererRegistry.register(CodexItems.BOOK.get(),
                    CurioRenderer::new);
        }

        @Override
        public <T extends LivingEntity, M extends EntityModel<T>> void render(
                ItemStack stack, SlotContext slot, PoseStack pose, RenderLayerParent<T, M> parent,
                MultiBufferSource buffers, int light, float swing, float swingAmount, float partialTicks,
                float age, float yaw, float pitch) {
            if (!(parent.getModel() instanceof HumanoidModel<?> model)) return;
            LivingEntity wearer = slot.entity();
            if (CodexInput.reading(wearer)) return;
            pose.pushPose();
            try {
                model.body.translateAndRotate(pose);
                pose.translate(-4.86016 / 16, 12.5 / 16, 0.04688 / 16);
                pose.mulPose(Axis.YP.rotationDegrees(-90));
                pose.mulPose(Axis.ZP.rotationDegrees(90));
                pose.scale(0.44f, 0.44f, 0.44f);
                Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE, light,
                        OverlayTexture.NO_OVERLAY, pose, buffers, wearer.level(), wearer.getId());
            } finally {
                pose.popPose();
            }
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
