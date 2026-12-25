package com.mofengbaizhi.starall_lib.api.recipe;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.material.Fluid;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Bounded iterative valuation of item and fluid recipes. The consumer supplies pricing and fluid adapters. */
public abstract class RecipeValuation {
    public interface FluidInput {
        Fluid fluid();
        int mb();
    }

    private final int passes;
    private final int candidateLimit;
    private final double cap;

    protected RecipeValuation(int passes, int candidateLimit, double cap) {
        if (passes < 1 || candidateLimit < 1 || !(cap > 0)) throw new IllegalArgumentException("Invalid valuation limits");
        this.passes = passes;
        this.candidateLimit = candidateLimit;
        this.cap = cap;
    }

    protected abstract double intrinsicScore(Item item);
    protected boolean fluidsEnabled() { return false; }
    protected List<? extends FluidInput> fluidInputs(Recipe<?> recipe) { return List.of(); }
    protected double fluidFloor(Fluid fluid, Map<Item, Double> values) { return 0; }

    private record RecipeCost(Item resultItem, int outputCount, List<Item[]> ingredients,
                              List<? extends FluidInput> fluidsIn) {}

    private static final ClassValue<List<Field>> FIELDS = new ClassValue<>() {
        @Override protected List<Field> computeValue(Class<?> type) {
            return scanIngredientFields(type);
        }
    };

    private RecipeCost describeRecipe(Recipe<?> recipe,
                                             RegistryAccess access) {
        try {
            ItemStack out = recipe.getResultItem(access);
            if (out.isEmpty() || out.getItem() == Items.AIR) return null;
            List<Ingredient> raw = new ArrayList<>();
            try {
                raw.addAll(recipe.getIngredients());
                if (raw.isEmpty()) raw.addAll(reflectIngredients(recipe));   // 兜底
            } catch (Throwable ignored) {
                raw.addAll(reflectIngredients(recipe));
            }
            List<Item[]> ingredients = new ArrayList<>();
            for (Ingredient ingredient : raw) {
                if (ingredient == null || ingredient.isEmpty()) continue;
                ItemStack[] cands = ingredient.getItems();
                if (cands == null || cands.length == 0) continue;
                int limit = Math.min(cands.length, candidateLimit);
                Item[] items = new Item[limit];
                for (int i = 0; i < limit; i++) items[i] = cands[i].getItem();
                ingredients.add(items);
            }
            var fluids = fluidsEnabled()
                    ? fluidInputs(recipe)
                    : List.<FluidInput>of();
            return new RecipeCost(out.getItem(), Math.max(1, out.getCount()), ingredients, fluids);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 一条配方的<b>单位产出</b>成本 = 总投入 ÷ 产出数量（多产物配方必须除，否则单个产物被算成整批的价） */
    private double unitCostOf(RecipeCost cost, Map<Item, Double> itemValues, Map<Fluid, Double> fluidValues) {
        return costOf(cost, itemValues, fluidValues) / Math.max(1, cost.outputCount());
    }

    /** 反射兜底取原料：类里所有 Ingredient 类型的字段（含 Ingredient[]、List&lt;Ingredient&gt;） */
    private static List<Ingredient> reflectIngredients(
            Recipe<?> recipe) {
        List<Ingredient> out = new ArrayList<>();
        try {
            var fields = FIELDS.get(recipe.getClass());
            for (var f : fields) {
                Object v = f.get(recipe);
                if (v instanceof Ingredient ing) {
                    out.add(ing);
                } else if (v instanceof Ingredient[] arr) {
                    for (var ing : arr) out.add(ing);
                } else if (v instanceof Collection<?> col) {
                    for (Object o : col) {
                        if (o instanceof Ingredient ing) out.add(ing);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** 扫描类层次里所有"像原料"的字段（Ingredient / Ingredient[] / List&lt;Ingredient&gt;） */
    private static List<Field> scanIngredientFields(Class<?> type) {
        List<Field> list = new ArrayList<>();
        Class<?> c = type;
        while (c != null && c != Object.class) {
            for (var f : c.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                Class<?> ft = f.getType();
                boolean ok = Ingredient.class.isAssignableFrom(ft)
                        || ft == Ingredient[].class
                        || (Collection.class.isAssignableFrom(ft)
                        && f.getGenericType().getTypeName().contains("Ingredient"));
                if (!ok) continue;
                try {
                    f.setAccessible(true);
                    list.add(f);
                } catch (Throwable ignored) {
                }
            }
            c = c.getSuperclass();
        }
        return list;
    }

    /** 一条配方的投入总价值 = Σ(物品原料，候选取平均) + Σ(流体投入 mB × 每 mB 价值) */
    private double costOf(RecipeCost cost, Map<Item, Double> itemValues, Map<Fluid, Double> fluidValues) {
        double total = 0;
        for (Item[] cands : cost.ingredients()) {
            double sum = 0;
            for (Item it : cands) {
                Double v = itemValues.get(it);
                sum += v != null ? v : intrinsicScore(it);
            }
            total += sum / cands.length;
        }
        if (!cost.fluidsIn().isEmpty()) {
            for (var fa : cost.fluidsIn()) {
                double perMb = fluidValues.getOrDefault(fa.fluid(), 0.0);
                total += fa.mb() / 1000.0 * perMb;
            }
        }
        return total;
    }

    public Map<Item, Double> evaluate(Collection<Recipe<?>> all, RegistryAccess access, Map<Item, ItemStack> samples) {
        Map<Fluid, List<RecipeCost>> fluidProducers = new HashMap<>();
        Map<Item, List<RecipeCost>> itemProducers = new HashMap<>();
        for (Recipe<?> r : all) {
            RecipeCost cost = describeRecipe(r, access);
            if (cost == null) continue;
            for (FluidInput fa : cost.fluidsIn()) {
                fluidProducers.computeIfAbsent(fa.fluid(), k -> new ArrayList<>()).add(cost);
            }
            ItemStack out = samples.get(cost.resultItem());
            if (out != null) {
                itemProducers.computeIfAbsent(cost.resultItem(), k -> new ArrayList<>()).add(cost);
            }
        }

        Map<Fluid, Double> fluidValues = new HashMap<>();
        Map<Item, Double> itemValues = new HashMap<>();
        // 初值：物品取自身分；流体取"桶代理 / 标签表"地板价
        for (Map.Entry<Item, List<RecipeCost>> e : itemProducers.entrySet()) {
            itemValues.put(e.getKey(), intrinsicScore(e.getKey()));
        }
        if (fluidsEnabled()) {
            for (Fluid f : fluidProducers.keySet()) {
                fluidValues.put(f, fluidFloor(f, itemValues));
            }
        }
        for (int pass = 0; pass < passes; pass++) {
            // 流体：先把桶/标签地板价夹住，再用产出它的配方的投入成本抬升
            for (Map.Entry<Fluid, List<RecipeCost>> e : fluidProducers.entrySet()) {
                double sum = 0;
                for (RecipeCost c : e.getValue()) sum += unitCostOf(c, itemValues, fluidValues);
                double avg = sum / e.getValue().size();
                double floor = fluidFloor(e.getKey(), itemValues);
                double v = Math.max(floor, Math.min(cap, avg));
                fluidValues.put(e.getKey(), Math.max(fluidValues.getOrDefault(e.getKey(), 0.0), v));
            }
            // 物品：自身分与"配方投入成本"取大（同样被上限夹住）
            for (Map.Entry<Item, List<RecipeCost>> e : itemProducers.entrySet()) {
                double sum = 0;
                for (RecipeCost c : e.getValue()) sum += unitCostOf(c, itemValues, fluidValues);
                double avg = sum / e.getValue().size();
                double v = Math.max(intrinsicScore(e.getKey()), Math.min(cap, avg));
                itemValues.put(e.getKey(), Math.max(itemValues.getOrDefault(e.getKey(), 0.0), v));
            }
        }
        Map<Item, Double> terms = new HashMap<>();
        for (Map.Entry<Item, List<RecipeCost>> e : itemProducers.entrySet()) {
            double sum = 0;
            for (RecipeCost c : e.getValue()) sum += unitCostOf(c, itemValues, fluidValues);
            terms.put(e.getKey(), sum / e.getValue().size());
        }
        return terms;
    }
}
