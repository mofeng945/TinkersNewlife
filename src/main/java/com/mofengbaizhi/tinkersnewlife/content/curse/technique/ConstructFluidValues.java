package com.mofengbaizhi.tinkersnewlife.content.curse.technique;

import com.mofengbaizhi.starall_lib.api.recipe.FluidRecipeReader;
import com.mofengbaizhi.starall_lib.api.recipe.RecipeValuation;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 构筑造价 · 流体价值支撑层（P3 桶/标签代理 + P4 软依赖适配器）。
 *
 * <h3>为什么需要它</h3>
 * 很多模组的"高价值链"其实跑在<b>流体</b>上（例：Iron's Spells 的墨水流体链
 * {@code common_ink → uncommon_ink → … → legendary_ink}），而原版/Forge <b>没有</b>
 * "从配方里读流体投入/产出"的通用接口 —— 这部分价值以前完全丢失。
 *
 * <h3>做法（三层，逐层降级，读不到就不报错）</h3>
 * <ol>
 *   <li><b>桶代理</b>：{@code Fluid#getBucket()} 拿到桶物品 → {@code 桶物品价值 / 1000} = 每 mB 价值。
 *       这是"有价可算"的地板价。</li>
 *   <li><b>流标签表</b>：配置 {@code fluid_tag_values}（如 {@code "#forge:inks=15"}）直接给流体系加成。</li>
 *   <li><b>软依赖适配器</b>：按已知 API 优先（TCon {@code MaterialFluidRecipe#getFluids}、
 *       Create {@code getFluidIngredients()/getFluidResults()}、Mekanism/Thermal/IE 的 FluidStack 字段），
 *       再退化为<b>通用反射扫描</b>：遍历配方的字段与方法，凡是 {@code FluidStack} /
 *       {@code FluidIngredient} / 其集合类型就按名字判断是"投入"还是"产出"。
 *       任何一步失败只降级、不抛异常。</li>
 * </ol>
 */
public final class ConstructFluidValues {

    /** 一份流体的投入/产出量 */
    public record FluidAmount(Fluid fluid, int mb) implements RecipeValuation.FluidInput {}

    private ConstructFluidValues() {}

    // ============================================================
    //  桶代理 / 标签
    // ============================================================

    /** 桶代理：流体每 mB 价值 = 桶物品价值 / 1000（取不到桶 → 0） */
    public static double bucketProxy(Fluid fluid, java.util.function.ToDoubleFunction<Item> valueOf) {
        try {
            Item bucket = fluid.getBucket();
            if (bucket == null || bucket == Items.AIR) return 0.0;
            double v = valueOf.applyAsDouble(bucket);
            return Math.max(0.0, v / 1000.0);
        } catch (Throwable t) {
            return 0.0;
        }
    }

    /** 流标签表加成（每 mB）：{@code fluid_tag_values = ["#forge:inks=15"]} → 15/1000 每 mB */
    public static double tagProxy(Fluid fluid) {
        try {
            var list = com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_FLUID_TAG_VALUES.get();
            if (list == null || list.isEmpty()) return 0.0;
            double best = 0;
            for (String raw : list) {
                if (raw == null) continue;
                String e = raw.trim();
                int i = e.indexOf('=');
                if (i <= 0) continue;
                String key = e.substring(0, i).trim();
                if (!key.startsWith("#")) continue;
                double per1000;
                try {
                    per1000 = Double.parseDouble(e.substring(i + 1).trim());
                } catch (Throwable t) {
                    continue;
                }
                ResourceLocation tagId = ResourceLocation.tryParse(key.substring(1));
                if (tagId == null) continue;
                TagKey<Fluid> tag = TagKey.create(net.minecraft.core.registries.Registries.FLUID, tagId);
                if (fluid.builtInRegistryHolder().is(tag) && per1000 > best) best = per1000;
            }
            return best / 1000.0;
        } catch (Throwable t) {
            return 0.0;
        }
    }

    // ============================================================
    //  从配方抽取流体投入 / 产出
    // ============================================================

    /** 每条配方的流体描述缓存（按配方类缓存反射结果，避免重复扫描） */
    private static final FluidRecipeReader<FluidAmount> READER = new FluidRecipeReader<>() {
        @Override protected FluidAmount amount(Fluid fluid, int mb) { return new FluidAmount(fluid, mb); }

        @Override protected boolean readSpecial(Recipe<?> recipe, boolean output, List<FluidAmount> result) {
            if (output || !(recipe instanceof slimeknights.tconstruct.library.recipe.casting.material.MaterialFluidRecipe material)) {
                return false;
            }
            for (FluidStack stack : material.getFluids()) append(result, stack);
            return true;
        }
    };

    public static List<FluidAmount> inputsOf(Recipe<?> recipe) { return READER.read(recipe, false); }
    public static List<FluidAmount> outputsOf(Recipe<?> recipe) { return READER.read(recipe, true); }

    /** 流体 id 字符串（调试/日志用） */
    public static String idOf(Fluid fluid) {
        ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fluid);
        return id == null ? String.valueOf(fluid) : id.toString();
    }

    /** 空物品栈保护（供外部快速判断） */
    public static boolean isEmpty(ItemStack stack) {
        return stack == null || stack.isEmpty() || stack.getItem() == Items.AIR;
    }

    /** 是否整体启用（配置关闭则流体项一律为 0） */
    public static boolean enabled() {
        try {
            return com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_FLUID_VALUE_ENABLED.get();
        } catch (Throwable t) {
            return true;
        }
    }

    /** 流体每 mB 价值上限（防炸） */
    public static double perMbCap() {
        try {
            double cap = com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_FLUID_VALUE_CAP.get();
            return Math.max(0.0, cap) / 1000.0;
        } catch (Throwable t) {
            return 0.5;   // 默认单桶价值上限 500 分 → 0.5 每 mB
        }
    }

    static {
        TinkersNewlife.LOGGER.debug("[构筑/流体] 流体价值层已就绪（桶代理 + 标签表 + 软依赖反射适配器）");
    }
}
