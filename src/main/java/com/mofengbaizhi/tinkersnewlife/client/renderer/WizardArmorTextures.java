package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 巫师套装的<b>贴图解析器</b>：决定"这件甲、这一组部件"到底用哪张贴图。
 *
 * <h2>它要解决的两种贴图来源（对应"接匠魂生成器"的两条路）</h2>
 * <ol>
 *   <li><b>匠魂生成器产出的按材料贴图</b>（首选 ✓）——
 *       命名沿匠魂盔甲惯例：{@code <prefix><材料>armor.png}（腿部层是 {@code ...leggings.png}）。
 *       匠魂本体那批是构建期生成的 ✗；我们这侧可以由游戏内指令
 *       （{@code /tconstruct generate_part_textures}，见 {@code tinkering/generator_part_textures.json} 的登记 ✓）
 *       或 {@code tools/gen-wizard-armor-materials.ps1} 产出 ✓；</li>
 *   <li><b>兜底的灰阶底图</b>（现在在用 ✓）——{@code all_grey.png}，
 *       颜色由 {@code WizardArmorModel} 的<b>顶点着色</b>按材料槽染 ✓。</li>
 * </ol>
 *
 * <h2>为什么单独一个类</h2>
 * 现在渲染走 {@code Item#getArmorTexture}（整件只能给**一张**贴图 ✗），
 * 而"每个部件组各用自己材料的那张图"必须在<b>渲染层</b>里逐组取图 ✓ ——
 * 所以把"材料 → 贴图路径"的判断独立出来 ✓，渲染层接上时直接调 {@link #materialArmorTexture} 即可 ✓。
 *
 * <p>结果有缓存（材质包重载后调 {@link #clearCache()} ✓），避免每次渲染都查资源管理器 ✗。
 */
public final class WizardArmorTextures {

    private WizardArmorTextures() {}

    /** 兜底灰阶底图（配合顶点着色 ✓） */
    public static final ResourceLocation GREY = tex("armor/wizard/grey.png");

    /** 各组的贴图前缀（与匠魂盔甲惯例一致：<prefix><材料>armor.png / ...leggings.png ✓） */
    public static final String PREFIX_HAT = "armor/wizard/hat";
    public static final String PREFIX_ROBE = "armor/wizard/robe";
    public static final String PREFIX_LEGGINGS = "armor/wizard/mage_leggings";
    public static final String PREFIX_BOOTS = "armor/wizard/mage_boots";

    /** 按组前缀与完整材料 ID 缓存最终贴图；未命中也缓存，直到资源重载。 */
    private static final Map<String, Map<String, Optional<ResourceLocation>>> RESOLVED = new HashMap<>();

    private static ResourceLocation tex(String path) {
        return new ResourceLocation(TinkersNewlife.MOD_ID, "textures/" + path);
    }

    /** 渲染层是否正常工作（正常 ⇒ 本模组自己画、原版层画透明图避免重复 ✓；异常 ⇒ 回退原版层画灰图 ✓） */
    private static volatile boolean layerOk = false;
    /** 懒烘焙的自绘模型（渲染层用 ✓） */
    private static com.mofengbaizhi.tinkersnewlife.client.model.WizardArmorModel model;

    public static boolean isLayerOk() { return layerOk; }
    public static void setLayerOk(boolean ok) { layerOk = ok; }

    /** 透明贴图（渲染层接手时用，避免原版层重复绘制 ✓；由 tools 脚本生成 ✓） */
    public static final ResourceLocation TRANSPARENT = tex("armor/wizard/transparent.png");

    /** 懒烘焙自绘模型（失败返回 null ⇒ 渲染层直接跳过，外观由原版层兜底 ✓） */
    public static com.mofengbaizhi.tinkersnewlife.client.model.WizardArmorModel model() {
        try {
            if (model == null) {
                model = new com.mofengbaizhi.tinkersnewlife.client.model.WizardArmorModel(
                        net.minecraft.client.Minecraft.getInstance().getEntityModels()
                                .bakeLayer(com.mofengbaizhi.tinkersnewlife.client.model.WizardArmorModel.LAYER));
            }
            return model;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 材质包/资源重载后清缓存 ✓ */
    public static void clearCache() {
        RESOLVED.clear();
    }

    /**
     * 某一组的材料贴图（生成器命名 ✓）——
     * 不存在时返回 {@code null} ⇒ 调用方退回 {@link #GREY} + 顶点着色 ✓。
     *
     * <p>命名照抄匠魂 {@code MaterialPartTextureGenerator#outputPath}：
     * {@code 部件路径 + "_" + 材料贴图命名空间 + "_" + 材料贴图路径} ✓。
     * ⚠ 材料贴图 id 必须取匠魂的渲染信息（{@code MaterialRenderInfo#texture} ✓）而**不能写死成我们的命名空间** ✗：
     * 铜那种匠魂本体材料生成出来的是 {@code robe_tconstruct_copper.png} ✗，写死 {@code tinkersnewlife} 就永远找不到 ✗。
     *
     * @param prefix     组的贴图前缀（见上面的常量 ✓）
     * @param materialId 完整材料 id（如 {@code tconstruct:copper} ✓）
     * @param leggings   是否取腿部层（{@code ...leggings.png} ✓）
     */
    public static ResourceLocation materialArmorTexture(String prefix, String materialId, boolean leggings) {
        if (materialId == null || materialId.isEmpty()) return null;
        Map<String, Optional<ResourceLocation>> materials = RESOLVED.computeIfAbsent(prefix, ignored -> new HashMap<>());
        Optional<ResourceLocation> cached = materials.get(materialId);
        if (cached != null) return cached.orElse(null);

        String path = generatedTexturePath(prefix, materialId);
        try {
            ResourceLocation location = path == null ? null : tex(path);
            Optional<ResourceLocation> resolved = location != null
                    && Minecraft.getInstance().getResourceManager().getResource(location).isPresent()
                    ? Optional.of(location) : Optional.empty();
            materials.put(materialId, resolved);
            return resolved.orElse(null);
        } catch (Throwable ignored) {
            // 资源管理器暂不可用时只回退，不把异常当作确定缺失。
            return null;
        }
    }

    /**
     * 生成器会产出的那张图的路径（相对 {@code textures/} ✓）；
     * 材料在匠魂里查不到渲染信息时退回"我们自己的命名空间 + 材料路径"（老行为 ✓）。
     */
    @javax.annotation.Nullable
    public static String generatedTexturePath(String prefix, String materialId) {
        try {
            slimeknights.tconstruct.library.materials.definition.MaterialVariantId id =
                    slimeknights.tconstruct.library.materials.definition.MaterialVariantId.parse(materialId);
            java.util.Optional<slimeknights.tconstruct.library.client.materials.MaterialRenderInfo> info =
                    slimeknights.tconstruct.library.client.materials.MaterialRenderInfoLoader.INSTANCE.getRenderInfo(id);
            if (info.isPresent() && info.get().texture() != null) {
                ResourceLocation t = info.get().texture();
                return prefix + "_" + t.getNamespace() + "_" + t.getPath() + ".png";
            }
        } catch (Throwable ignored) {
            // 落到下面的兜底命名 ✓
        }
        String p = com.mofengbaizhi.tinkersnewlife.client.model.WizardArmorColors.pathOf(materialId);
        return p == null ? null : prefix + "_" + TinkersNewlife.MOD_ID + "_" + p + ".png";
    }

    /** 按装备槽取"这一件的组的贴图前缀" ✓ */
    public static String prefixFor(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> PREFIX_HAT;
            case CHEST -> PREFIX_ROBE;
            case LEGS -> PREFIX_LEGGINGS;
            default -> PREFIX_BOOTS;
        };
    }

    /**
     * 读匠魂工具 NBT 里第 index 个材料（照抄匠魂 {@code MaterialArmorTextureSupplier.Material#getMaterial} ✓）。
     *
     * @return **完整**材料 id（如 {@code tconstruct:copper}、{@code tconstruct:wood#oak} ✓）；读不到返回 {@code null} ✓
     */
    @javax.annotation.Nullable
    public static String materialIdOf(net.minecraft.world.item.ItemStack stack, int index) {
        try {
            if (stack == null || stack.isEmpty()) return null;
            net.minecraft.nbt.CompoundTag tag = stack.getTag();
            if (tag == null) return null;
            String key = slimeknights.tconstruct.library.tools.nbt.ToolStack.TAG_MATERIALS;
            if (!tag.contains(key, net.minecraft.nbt.Tag.TAG_LIST)) return null;
            net.minecraft.nbt.ListTag list = tag.getList(key, net.minecraft.nbt.Tag.TAG_STRING);
            if (index < 0 || index >= list.size()) return null;
            String s = list.getString(index);
            return (s == null || s.isEmpty()) ? null : s;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * @return 材料 id 的**路径**部分（{@code tconstruct:copper} → {@code copper} ✓）；读不到返回 {@code null} ✓
     */
    @javax.annotation.Nullable
    public static String materialPathOf(net.minecraft.world.item.ItemStack stack, int index) {
        return com.mofengbaizhi.tinkersnewlife.client.model.WizardArmorColors.pathOf(materialIdOf(stack, index));
    }

    /**
     * ⭐ 给"本模组渲染层不管的实体"（僵尸、其它 mod 的假人…）用的兜底贴图路径字符串 ✓
     * （{@code Item#getArmorTexture} 只能返回一个字符串 ✓）：
     * 优先用该物品**镶板槽材料**生成的那张图（存在时 ✓，颜色就跟材料走了 ✓），否则用灰阶图 ✓。
     */
    public static String fallbackArmorTexture(net.minecraft.world.item.ItemStack stack, EquipmentSlot slot) {
        try {
            String mat = materialIdOf(stack, 0);
            if (mat != null) {
                ResourceLocation rl = materialArmorTexture(prefixFor(slot), mat, usesLeggingsLayer(slot));
                if (rl != null) return rl.getNamespace() + ":" + rl.getPath();
            }
        } catch (Throwable ignored) {
            // 兜底到灰阶图 ✓
        }
        return GREY.getNamespace() + ":" + GREY.getPath();
    }

    /**
     * ⭐ 本模组的**自绘路径**会不会画这个实体 ✓ —— 决定 {@code getArmorTexture} 要不要给透明图 ✓。
     *
     * <p>为什么必须逐实体判断 ✗：以前玩家/盔甲架看全局标志 {@link #isLayerOk()}、其余一律给真贴图 ✗
     * ⇒ 仆从 / 模组人形身上，原版盔甲层会拿**原版模型 + 我们的图集**再画一遍 ✗
     * （用户实测："裤子在身上额外渲染一条、衣服在腿上额外渲染一件" ✓）。
     *
     * <p>规则与本模组渲染路径**一一对应** ✓：
     * <ul>
     *   <li>玩家 / 盔甲架 ⇒ {@code WizardArmorLayer} 画 ✓（受 layerOk 控制 ✓）；</li>
     *   <li>其余实体 ⇒ 只要它的渲染器模型是 {@code HumanoidModel} ✓，
     *       就会由 {@code WizardArmorRenderHandler}（RenderLivingEvent.Post ✓）补画 ✓ ⇒ 同样给透明图 ✓。</li>
     * </ul>
     */
    public static boolean drawsWizardLayer(net.minecraft.world.entity.Entity entity) {
        if (!(entity instanceof net.minecraft.world.entity.LivingEntity living)) return false;
        if (living instanceof net.minecraft.world.entity.player.Player
                || living instanceof net.minecraft.world.entity.decoration.ArmorStand) {
            return isLayerOk();
        }
        try {
            net.minecraft.client.renderer.entity.EntityRenderer<?> renderer =
                    net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(living);
            if (!(renderer instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?> ler)) return false;
            if (!(ler.getModel() instanceof net.minecraft.client.model.HumanoidModel<?>)) return false;
            // ⚠ 只接管**原版模型**的人形 ✗→✓：模组渲染器（Goety 仆从那类）常在自己模型外面套一层翻转/缩放 ✗，
            //   而 RenderLivingEvent.Post 的姿势栈**不保证**等于模型自己的姿势 ✗ ⇒ 我们的甲会整件上下翻转 ✗
            //   （用户实测 ✓）。交给原版盔甲层反而正常 ✓（形状是原版甲、贴图仍是我们的 ✓）。
            return ler.getModel().getClass().getName().startsWith("net.minecraft.");
        } catch (Throwable ignored) {
            return false;   // 拿不到渲染器 ⇒ 交给原版层兜底 ✓
        }
    }

    /** 腿部层判定：护腿与靴子这两件会取 {@code ...leggings.png} ✓ */
    public static boolean usesLeggingsLayer(EquipmentSlot slot) {
        return slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
    }
}
