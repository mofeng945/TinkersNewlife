package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.client.model.ContextModel;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

/**
 * <b>给长矛接上"按场景切模型"</b>（§938 建 ✓ §939 改成"默认＝物品栏、手持可选"）——
 * 引用 §937 查到的匠魂做法（`applyTransform` 按场景切 ✓）。
 *
 * <p>时机：{@code ModelEvent.ModifyBakingResult} ✓（**MOD 总线** ✓ 烘焙完成后能改那张
 * {@code ResourceLocation → BakedModel} 表 ✓）。
 *
 * <h2>口径（§939）</h2>
 * - <b>默认模型</b> = {@code tinkersnewlife:item/spear} ✓ ＝ **物品栏那一套** ✓（用户口径 ✓）；
 * - <b>手持</b>走 {@code tinkersnewlife:item/spear_held} ✓ —— **这个文件是可选的** ✓：
 *   没写 ⇒ 手持也用默认 ✓（= 完全等于没切换 ✓ 不报错不崩 ✓ 只是进 log 说一句 ✓）。
 *
 * <p>⚠ 匠魂工具是按栈 overrides 解析模型的 ✓ 所以 {@link ContextModel} 里连 overrides 一起包了 ✓
 * （见那边的注释 ✓ 不然会被绕过 ✗）。
 */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ContextModelHandler {

    private static final org.slf4j.Logger LOG =
            org.slf4j.LoggerFactory.getLogger("TinkersNewlife/Model");

    /** 默认（物品栏那一套） */
    public static final ResourceLocation SPEAR_BASE = new ResourceLocation(TinkersNewlife.MOD_ID, "item/spear");
    /** 手持那一套（**可选** ✓ 不写就沿用默认 ✓） */
    public static final ResourceLocation SPEAR_HELD = new ResourceLocation(TinkersNewlife.MOD_ID, "item/spear_held");

    private ContextModelHandler() {}

    @SubscribeEvent
    public static void registerAdditional(ModelEvent.RegisterAdditional event) {
        event.register(SPEAR_HELD);
    }

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        long __t0 = System.nanoTime();
        try {
            Map<ResourceLocation, BakedModel> models = event.getModels();
            BakedModel held = models.get(SPEAR_HELD);
            if (held == null) {
                LOG.warn("Missing baked spear hand model {}", SPEAR_HELD);
                return;
            }
            var inventory = new net.minecraft.client.resources.model.ModelResourceLocation(
                    TinkersNewlife.prefix("spear"), "inventory");
            models.computeIfPresent(inventory, (key, base) -> new ContextModel(base, held));
            models.computeIfPresent(SPEAR_BASE, (key, base) -> new ContextModel(base, held));
        } catch (Throwable t) {
            LOG.warn("[模型] 接按场景切模型时出错（已忽略）：{}", t.toString());
        }
        TinkersNewlife.LOGGER.info("[烘焙耗时] 按场景切模型 took {} ms", (System.nanoTime() - __t0) / 1_000_000L);
    }
}
