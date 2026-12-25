package com.mofengbaizhi.starall_lib.api.recipe;

import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** Typed integration first, public recipe accessors second, structural fallback last. */
public abstract class FluidRecipeReader<T> {
    private static final ClassValue<List<Field>> FIELDS = new ClassValue<>() {
        @Override protected List<Field> computeValue(Class<?> type) { return scanFluidFields(type); }
    };
    private static final ClassValue<List<Method>> METHODS = new ClassValue<>() {
        @Override protected List<Method> computeValue(Class<?> type) { return scanFluidMethods(type); }
    };

    protected abstract T amount(Fluid fluid, int millibuckets);
    protected boolean readSpecial(Recipe<?> recipe, boolean output, List<T> result) { return false; }
    protected final void append(List<T> result, FluidStack fluid) { add(result, fluid, false); }

    public final List<T> read(Recipe<?> recipe, boolean output) {
        List<T> result = new ArrayList<>(2);
        try {
            if (readSpecial(recipe, output, result)) return result;
            Object value = tryInvokeNoArg(recipe, output ? "getFluidResults" : "getFluidIngredients");
            if (value != null) collectFluids(value, result, output);
            if (result.isEmpty()) reflectFluids(recipe, result, output);
        } catch (RuntimeException | LinkageError ignored) {
            // Optional recipe implementations can be unavailable on this side.
        }
        return result;
    }

    private static Object tryInvokeNoArg(Object target, String methodName) {
        try {
            Method m = target.getClass().getMethod(methodName);
            if (!Modifier.isStatic(m.getModifiers())) return m.invoke(target);
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 反射扫描字段与方法，按名字判定投入/产出 */
    private void reflectFluids(Object recipe, List<T> out, boolean wantOutput) {
        Class<?> type = recipe.getClass();
        // 字段
        List<Field> fields = FIELDS.get(type);
        for (Field f : fields) {
            if (!classify(f.getName(), wantOutput)) continue;
            try {
                Object v = f.get(recipe);
                collectFluids(v, out, wantOutput);
            } catch (Throwable ignored) {
            }
        }
        // 方法（无参、非静态、名字含 fluid）
        List<Method> methods = METHODS.get(type);
        for (Method m : methods) {
            if (!classify(m.getName(), wantOutput)) continue;
            try {
                collectFluids(m.invoke(recipe), out, wantOutput);
            } catch (Throwable ignored) {
            }
        }
    }

    /** 名字判定：产出关键词优先；否则含 fluid 却没产出线索 → 视为投入 */
    private static boolean classify(String name, boolean wantOutput) {
        String n = name.toLowerCase(Locale.ROOT);
        boolean outWord = n.contains("result") || n.contains("output") || n.contains("produce");
        boolean inWord = n.contains("input") || n.contains("ingredient") || n.contains("base")
                || n.contains("require") || n.contains("consume") || n.contains("fluid");
        if (wantOutput) return outWord;
        if (outWord) return false;                 // 已判定为产出，就不当投入
        return inWord;
    }

    private static List<Field> scanFluidFields(Class<?> type) {
        List<Field> list = new ArrayList<>();
        Class<?> c = type;
        while (c != null && c != Object.class) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                if (isFluidish(f.getType()) || isFluidish(f.getGenericType().getTypeName())) {
                    try {
                        f.setAccessible(true);
                        list.add(f);
                    } catch (Throwable ignored) {
                    }
                }
            }
            c = c.getSuperclass();
        }
        return list;
    }

    private static List<Method> scanFluidMethods(Class<?> type) {
        List<Method> list = new ArrayList<>();
        Class<?> c = type;
        while (c != null && c != Object.class) {
            for (Method m : c.getDeclaredMethods()) {
                if (Modifier.isStatic(m.getModifiers())) continue;
                if (m.getParameterCount() != 0) continue;
                String n = m.getName().toLowerCase(Locale.ROOT);
                if (!n.contains("fluid")) continue;
                if (!isFluidish(m.getReturnType()) && !isFluidish(m.getGenericReturnType().getTypeName())) continue;
                try {
                    m.setAccessible(true);
                    list.add(m);
                } catch (Throwable ignored) {
                }
            }
            c = c.getSuperclass();
        }
        return list;
    }

    private static boolean isFluidish(Class<?> t) {
        if (t == null) return false;
        String n = t.getName();
        return FluidStack.class.isAssignableFrom(t) || Fluid.class.isAssignableFrom(t)
                || n.contains("FluidIngredient") || n.contains("FluidStack")
                || Collection.class.isAssignableFrom(t) || t.isArray();
    }

    private static boolean isFluidish(String typeName) {
        if (typeName == null) return false;
        return typeName.contains("FluidStack") || typeName.contains("FluidIngredient")
                || typeName.contains("net.minecraft.world.level.material.Fluid");
    }

    /** 把任意对象里"像流体量的东西"收进结果（FluidStack / FluidIngredient / 集合 / 数组） */
    @SuppressWarnings("unchecked")
    private void collectFluids(Object value, List<T> out, boolean output) {
        if (value == null) return;
        try {
            if (value instanceof FluidStack fs) {
                add(out, fs, output);
                return;
            }
            if (value instanceof Fluid fluid) {
                out.add(amount(fluid, 1000));
                return;
            }
            if (value instanceof Collection<?> col) {
                for (Object o : col) collectFluids(o, out, output);
                return;
            }
            if (value.getClass().isArray()) {
                int len = java.lang.reflect.Array.getLength(value);
                for (int i = 0; i < len; i++) collectFluids(java.lang.reflect.Array.get(value, i), out, output);
                return;
            }
            // FluidIngredient（Create）/ 其它包装：试 getFluids() / getMatchingFluidStacks() / 字段
            String cn = value.getClass().getName();
            if (cn.contains("FluidIngredient") || cn.contains("Ingredient")) {
                Object stacks = tryInvokeNoArg(value, "getMatchingFluidStacks");
                if (stacks != null) {
                    collectFluids(stacks, out, output);
                    return;
                }
                Object fluids = tryInvokeNoArg(value, "getFluids");
                if (fluids != null) collectFluids(fluids, out, output);
            }
        } catch (Throwable ignored) {
        }
    }

    private void add(List<T> out, FluidStack fs, boolean output) {
        if (fs == null || fs.isEmpty()) return;
        out.add(amount(fs.getFluid(), Math.max(1, fs.getAmount())));
    }

}
