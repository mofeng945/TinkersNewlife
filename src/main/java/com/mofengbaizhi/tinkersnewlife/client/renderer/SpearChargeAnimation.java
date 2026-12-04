package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * <b>长矛蓄力/冲刺动画</b>（§844）—— 照搬 MC 1.21.11 原版 {@code SpearAnimations} 的数学 ✓。
 *
 * <h2>来源（官方未混淆客户端反编译 ✓）</h2>
 * 原版在 {@code net.minecraft.client.model.effects.SpearAnimations} 里做这件事 ✓：
 * <ul>
 *   <li>{@code UseParams.fromKineticWeapon(kineticWeapon, time)}：把**按住时长**映射成
 *       raise / sway / lower / raiseBack 四段进度 ✓（阶段时刻＝
 *       {@code delayTicks}、{@code delay+dismountMax}、{@code delay+knockbackMax}、{@code delay+damageMax} ✓）；</li>
 *   <li>{@code firstPersonUse}：第一人称的位移/旋转（本类 {@link #firstPersonUse} ✓ 逐行照抄 ✓）；</li>
 *   <li>{@code thirdPersonHandUse}：第三人称的手臂姿势（本类 {@link #thirdPersonArm} ✓）。</li>
 * </ul>
 * ⚠ 1.20.1 没有 {@code Ease} 这个工具类 ✗ 也没有 kinetic_weapon 组件 ✗ ⇒
 * 缓和函数按 easings.net 的标准式**自己实现**（{@link Ease} ✓ 与 MC 的 Ease 同源 ✓），
 * 阶段时刻改用**我们自己的常量**（下面那组 ✓ 与原版铁矛的推导完全一致 ✓ 见 §842/§844 ✓）。
 */
public final class SpearChargeAnimation {

    // ============================================================
    //  阶段时刻（tick ✓）—— 照原版对"铁矛那一档"的推导 ✓
    //    原版：finishRaising = delayTicks
    //          finishSwaying = delay + dismountMax      (12 + 50  = 62)
    //          startSwaying  = finishSwaying − 20       (42)
    //          finishLowering = delay + knockbackMax    (12 + 135 = 147)
    //          startLowering  = finishLowering − 40     (107)
    //          finishRaisingBack = delay + damageMax    (12 + 225 = 237)  start = −5
    // ============================================================

    // §911 用户口径：「**右键蓄力并刺出，松手收回**」✓ ⇒ 时间轴按这个重排（单位 tick ✓）：
    //   0 ~ RAISE_END    蓄力（把矛端起来 ✓）
    //   RAISE_END ~ THRUST_END  刺出（矛往前送 ✓ 新增 thrust 项 ✓）
    //   > THRUST_END     保持刺出（按住不放就一直端着 ✓ —— 原版那套 42~237 的 sway/lower 全不用了 ✗）
    // 松手后的"收回"由 §911 的短冷却驱动（retractProgress ✓ 见下面两个入口 ✓）
    public static final float RAISE_END = 8.0F;      // 蓄力结束（把矛端起来 ✓）
    public static final float ATTACK_END = 12.0F;    // 刺出结束（8~12 这 4 tick 就是"一戳" ✓ 之后保持 ✓）

    /** 兼容旧名（收回那套用的仍是这个"时间轴末端"✓） */
    public static final float THRUST_END = ATTACK_END;

    // §912 刺出的参数 —— **移植自诡厄遗物** `SpearPose.applyFirstPersonAttack` ✓
    //   （反编译取的三段进度窗与量级 ✓ 见备忘录 §911/§912 ✓）
    //   ⚠ 方向/幅度不对就改这几个数 ✓（这类朝向只能实机定 ✗）
    private static final float ATTACK_FORWARD = 0.65F;   // 往前送多远（-Z ✓）
    private static final float ATTACK_SIDE = 0.10F;      // 往持矛那侧偏多少（按左右手取符号 ✓）
    private static final float ATTACK_DOWN = 0.075F;     // 下压多少
    private static final float ATTACK_PITCH = -70.0F;    // 绕 XP 转多少度 ✓

    private static final Map<LivingEntity, VisualUse> VISUAL_USES = new WeakHashMap<>();

    private static final class VisualUse {
        final Item item;
        float held;
        int lastUseTick;

        VisualUse(Item item) {
            this.item = item;
        }
    }

    private SpearChargeAnimation() {}

    private record Jab(int start, float duration) {}
    private static final Map<LivingEntity, Jab> JABS = new WeakHashMap<>();

    public static void beginLocalJab(net.minecraft.client.player.LocalPlayer player) {
        if (player.getMainArm() == HumanoidArm.RIGHT) {
            JABS.put(player, new Jab(player.tickCount, Math.max(1, player.getCurrentItemAttackStrengthDelay())));
        }
    }

    /** Extend quickly, then retract over the same attack-speed interval as the indicator. */
    public static float jabProgress(LivingEntity entity, float partial) {
        if (!(entity instanceof net.minecraft.world.entity.player.Player player) || !holdingSpear(entity)
                || entity.isUsingItem() || entity.getMainArm() == HumanoidArm.LEFT) {
            JABS.remove(entity);
            return 0;
        }
        Jab jab = JABS.get(entity);
        if (entity.swinging && entity.swingingArm == net.minecraft.world.InteractionHand.MAIN_HAND
                && entity.swingTime <= 1 && (jab == null || entity.tickCount - jab.start() >= jab.duration())) {
            jab = new Jab(entity.tickCount - Math.max(0, entity.swingTime), Math.max(1, player.getCurrentItemAttackStrengthDelay()));
            JABS.put(entity, jab);
        }
        if (jab == null) return 0;
        return Mth.clamp((entity.tickCount - jab.start() + partial) / jab.duration(), 0, 1);
    }

    public static float jab(LivingEntity entity, float partial) {
        float p = jabProgress(entity, partial);
        return p < .30f ? Ease.outCubic(p / .30f) : 1 - Ease.outCubic((p - .30f) / .70f);
    }

    // 1.21.11 SpearAnimations.firstPersonAttack: evaluated after the hand anchor.
    public static void nativeFirstPersonJab(PoseStack pose, float p, HumanoidArm arm) {
        if (p <= 0 || p >= 1) return;
        float draw = (float)((1 - Math.cos(Math.PI * progress(p, 0, .05f))) / 2);
        float t = progress(p, .05f, .20f) - 1;
        float thrust = 1 + 2.70158f * t * t * t + 1.70158f * t * t;
        float r = progress(p, .40f, 1);
        float back = r == 0 || r == 1 ? r : (float)(r < .5f ? Math.pow(2, 20 * r - 10) / 2
                : (2 - Math.pow(2, -20 * r + 10)) / 2);
        int sign = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(sign * .1f * (draw - thrust), -.075f * (draw - back), .65f * (draw - thrust));
        pose.mulPose(Axis.XP.rotationDegrees(-70 * (draw - back)));
        pose.translate(0, 0, -.25 * (back - thrust));
    }

    public static float thirdPersonTime(LivingEntity entity, float partial) {
        float charge = visualTime(entity, partial);
        return charge > 0 ? charge : ATTACK_END * jab(entity, partial);
    }

    /** Render-only clock shared by the first-person item, third-person arm, and third-person item. */
    public static float visualTime(LivingEntity entity, float partialTick) {
        if (!holdingSpear(entity)) {
            VISUAL_USES.remove(entity);
            return 0.0F;
        }
        Item item = entity.getMainHandItem().getItem();
        VisualUse state = VISUAL_USES.get(entity);
        if (state != null && state.item != item) {
            VISUAL_USES.remove(entity);
            state = null;
        }
        if (usingSpear(entity)) {
            if (state == null) {
                state = new VisualUse(item);
                VISUAL_USES.put(entity, state);
            }
            state.held = Math.min(ATTACK_END, entity.getTicksUsingItem() + partialTick);
            state.lastUseTick = entity.tickCount;
            return state.held;
        }
        if (state == null) return 0.0F;

        float remaining;
        if (entity instanceof net.minecraft.client.player.LocalPlayer player) {
            // Cooldown is a remaining fraction: 1 at release, 0 at the end.
            remaining = player.getCooldowns().getCooldownPercent(item, partialTick);
        } else {
            // Observers don't receive another player's item cooldowns. Only unwind a use we saw.
            int elapsed = Math.max(0, entity.tickCount - state.lastUseTick - 1);
            remaining = 1.0F - (elapsed + partialTick)
                    / com.mofengbaizhi.tinkersnewlife.content.item.SpearItem.RETRACT_TICKS;
        }
        if (remaining <= 0.0F) {
            VISUAL_USES.remove(entity);
            return 0.0F;
        }
        // Early release unwinds the last visible pose, not the fully extended pose.
        return state.held * remaining;
    }

    /** Ease the switch between the vanilla grip and the authored pose without changing phase times. */
    public static float visualWeight(float time) {
        float p = Mth.clamp(time / (RAISE_END * 0.5F), 0.0F, 1.0F);
        return p * p * (3.0F - 2.0F * p);
    }

    /** Interpolate translations, rotations and scale separately so the model doesn't shear. */
    public static Matrix4f blendTransform(Matrix4f from, Matrix4f to, float weight) {
        if (weight <= 0.0F) return new Matrix4f(from);
        if (weight >= 1.0F) return new Matrix4f(to);
        Vector3f position = from.getTranslation(new Vector3f()).lerp(to.getTranslation(new Vector3f()), weight);
        Quaternionf rotation = from.getUnnormalizedRotation(new Quaternionf())
                .slerp(to.getUnnormalizedRotation(new Quaternionf()), weight);
        Vector3f scale = from.getScale(new Vector3f()).lerp(to.getScale(new Vector3f()), weight);
        return new Matrix4f().translationRotateScale(position, rotation, scale);
    }

    /** Additional forward stroke in camera space; authored model-space angles remain untouched. */
    public static void firstPersonStroke(PoseStack pose, float time) {
        float p = progress(time, RAISE_END, ATTACK_END);
        pose.translate(0.0D, 0.0D, -0.16D * p * p * (3.0F - 2.0F * p));
    }

    public static void applyTransform(PoseStack pose, Matrix4f transform) {
        pose.last().pose().mul(transform);
        org.joml.Matrix3f normal = new org.joml.Matrix3f().set(transform);
        if (Math.abs(normal.determinant()) > 1.0E-6F) {
            pose.last().normal().mul(normal.invert().transpose());
        }
    }

    // ============================================================
    //  进度与缓和（照原版语义 ✓）
    // ============================================================

    private static float progress(float time, float start, float end) {
        return Mth.clamp(Mth.inverseLerp(time, start, end), 0.0F, 1.0F);
    }

    /** 原版 {@code net.minecraft.util.Ease} 的子集 ✓（公式取自 easings.net ✓ 与 MC 同源 ✓） */
    private static final class Ease {
        static float inQuad(float t) { return t * t; }

        static float outQuart(float t) { float u = 1.0F - t; return 1.0F - u * u * u * u; }

        static float outCirc(float t) { float u = t - 1.0F; return (float) Math.sqrt(Math.max(0.0D, 1.0D - u * u)); }

        static float inCirc(float t) { return 1.0F - (float) Math.sqrt(Math.max(0.0D, 1.0D - t * t)); }

        static float inOutSine(float t) { return (float) (-(Math.cos(Math.PI * t) - 1.0D) / 2.0D); }

        static float inOutExpo(float t) {
            if (t <= 0.0F) return 0.0F;
            if (t >= 1.0F) return 1.0F;
            return t < 0.5F
                    ? (float) (Math.pow(2.0D, 20.0D * t - 10.0D) / 2.0D)
                    : (float) ((2.0D - Math.pow(2.0D, -20.0D * t + 10.0D)) / 2.0D);
        }

        static float outCubic(float t) { float u = 1.0F - t; return 1.0F - u * u * u; }

        static float outBack(float t) {
            float c1 = 1.70158F;
            float c3 = c1 + 1.0F;
            float u = t - 1.0F;
            return 1.0F + c3 * u * u * u + c1 * u * u;
        }

        static float inOutBack(float t) {
            float c1 = 1.70158F;
            float c2 = c1 * 1.525F;
            if (t < 0.5F) {
                float u = 2.0F * t;
                return u * u * ((c2 + 1.0F) * u - c2) / 2.0F;
            }
            float u = 2.0F * t - 2.0F;
            return (u * u * ((c2 + 1.0F) * u + c2) + 2.0F) / 2.0F;
        }

        static float inOutElastic(float t) {
            float c5 = (float) (2.0D * Math.PI / 3.0D);
            if (t <= 0.0F) return 0.0F;
            if (t >= 1.0F) return 1.0F;
            return t < 0.5F
                    ? (float) (-(Math.pow(2.0D, 20.0D * t - 10.0D) * Math.sin((20.0D * t - 11.125D) * c5)) / 2.0D)
                    : (float) (Math.pow(2.0D, -20.0D * t + 10.0D) * Math.sin((20.0D * t - 11.125D) * c5) / 2.0D + 1.0D);
        }
    }

    /** 原版 {@code UseParams} ✓ —— 只留我们需要的几项 ✓ */
    private record UseParams(float raiseProgress, float raiseProgressStart, float raiseProgressMiddle,
                             float raiseProgressEnd, float swayProgress, float lowerProgress,
                             float raiseBackProgress, float swayIntensity,
                             float swayScaleSlow, float swayScaleFast, float thrustProgress) {

        static UseParams at(float time) {
            float raiseProgress = progress(time, 0.0F, RAISE_END);
            float raiseProgressStart = progress(raiseProgress, 0.0F, 0.5F);
            float raiseProgressMiddle = progress(raiseProgress, 0.5F, 0.8F);
            float raiseProgressEnd = progress(raiseProgress, 0.8F, 1.0F);
            // §912：刺出进度（0→1 ✓ 就 8~12 这 4 tick ✓；之后保持 1 ✓ 收回时随有效时间回落 ✓）
            float thrustProgress = progress(time, RAISE_END, ATTACK_END);
            float swayProgress = 0.0F;
            float lowerProgress = 0.0F;
            float raiseBackProgress = 0.0F;
            float swayIntensity = 0.0F;
            float swayScaleSlow = 0.0F;
            float swayScaleFast = 0.0F;
            return new UseParams(raiseProgress, raiseProgressStart, raiseProgressMiddle, raiseProgressEnd,
                    swayProgress, lowerProgress, raiseBackProgress, swayIntensity, swayScaleSlow, swayScaleFast,
                    thrustProgress);
        }
    }

    /** 原版 {@code hitFeedbackAmount}（命中反馈的抖动 ✓ 我们暂用 0 ＝ 不抖 ✓） */
    private static float hitFeedbackAmount(float ticksSinceFeedback) {
        return 0.4F * (Ease.outQuart(progress(ticksSinceFeedback, 1.0F, 3.0F))
                - Ease.inOutSine(progress(ticksSinceFeedback, 3.0F, 10.0F)));
    }

    // ============================================================
    //  第一人称（原版 {@code firstPersonUse} 逐行照抄 ✓）
    // ============================================================

    public static void firstPersonUse(PoseStack poseStack, float time, HumanoidArm arm, float feedbackAge) {
        // The reference is the 1.21.11 iron spear: delay 12, then 50/135/225 tick windows.
        // Loop the held sway without replaying the raise or returning to idle.
        float raise = progress(time, 0F, 12F);
        float sway = progress(time, 42F, 107F);
        float lower = Ease.outCubic(Ease.inOutElastic(progress(time - 20F, 107F, 147F)));
        float raiseBack = 0F;
        float intensity = 2F * Ease.outCirc(sway);
        UseParams p = new UseParams(raise, progress(raise, 0F, .5F), progress(raise, .5F, .8F),
                progress(raise, .8F, 1F), sway, lower, raiseBack, intensity,
                Mth.sin(time * 19F * Mth.DEG_TO_RAD) * intensity,
                Mth.sin(time * 30F * Mth.DEG_TO_RAD) * intensity, 0F);
        int invert = arm == HumanoidArm.RIGHT ? 1 : -1;

        poseStack.translate(
                (double) ((float) invert * (p.raiseProgress() * 0.15F + p.raiseProgressEnd() * -0.05F
                        + p.swayProgress() * -0.1F + p.swayScaleSlow() * 0.005F)),
                (double) (p.raiseProgress() * -0.075F + p.raiseProgressMiddle() * 0.075F + p.swayScaleFast() * 0.01F),
                (double) p.raiseProgressStart() * 0.05D + (double) p.raiseProgressEnd() * -0.05D
                        + (double) (p.swayScaleSlow() * 0.005F));
        poseStack.rotateAround(Axis.XP.rotationDegrees(-65.0F * Ease.inOutBack(p.raiseProgress())
                        - 35.0F * p.lowerProgress() + 100.0F * p.raiseBackProgress() - 0.5F * p.swayScaleFast()),
                0.0F, 0.1F, 0.0F);
        poseStack.rotateAround(Axis.YN.rotationDegrees((float) invert * (-90.0F * progress(p.raiseProgress(), 0.5F, 0.55F)
                        + 90.0F * p.swayProgress() + 2.0F * p.swayScaleSlow())),
                (float) invert * 0.15F, 0.0F, 0.0F);
        poseStack.translate(0F, -hitFeedbackAmount(feedbackAge), 0F);

    }

    // ============================================================
    //  第三人称手臂姿势（原版 {@code thirdPersonHandUse} 的简化版 ✓）
    // ============================================================

    /**
     * §930/§931 第三人称「**矛尖前转**」的额外幅度（度 ✓）。
     *
     * ⚠ **§931 归零** ✗ —— 用户口径：「**我不是让你转item吗，怎么把arm转了**」✓
     * ⇒ 手臂不该被我动 ✗；"矛尖朝前"应该靠 **item（物品本身）的第三人称旋转** ✓
     * （= `models/item/spear.json` 的 `thirdperson_righthand` ✓）。
     * ⇒ 这个量保留成 0 = **完全恢复 §912 原来那套手臂基准** ✓（留着是为了以后想微调手臂时有个现成旋钮 ✓）。
     */
    private static final float THIRD_PERSON_FORWARD_DEG = 0.0F;

    /**
     * 让手臂摆成"端矛"的样子 ✓（原版还叠了 sway/raise 的细微抖动 ✓ 我们保留同一套公式 ✓）。
     *
     * @param armRotX 手臂 xRot（弧度 ✓ 用 float[] 传出，调用方写回模型 ✓）
     */
    public static void thirdPersonArm(float[] armRotX, float[] armRotY, float[] armRotZ,
                                      boolean rightArm, float headRotX, float headRotY,
                                      float timeHeld) {
        int invert = rightArm ? 1 : -1;
        float yRot = -0.1F * (float) invert + headRotY;
        float xRot = -1.5707964F + headRotX + 0.8F;
        yRot = (float) Math.PI / 180.0F * Mth.clamp(57.295776F * yRot, -60.0F, 60.0F);
        xRot = (float) Math.PI / 180.0F * Mth.clamp(57.295776F * xRot, -120.0F, 30.0F);
        // ★ §930：把矛尖再往**前**压 ✓（用户口径：「**把第三人称的矛尖前转幅度再写大一点**」✓）
        //   ⚠ 放在 clamp **之后** ✓ —— 否则会被上面 −120° 的上限吃掉 ✗（那样写多大都没用 ✗）。
        //   负值 = 手臂再往前抬/往前压（实体模型里 xRot 负 = 往身前抬 ✓）⇒ 矛尖跟着往前 ✓。
        xRot -= (float) Math.PI / 180.0F * THIRD_PERSON_FORWARD_DEG;
        if (timeHeld > 0.0F) {
            UseParams p = UseParams.at(timeHeld);
            yRot += (float) (-invert) * p.swayScaleFast() * ((float) Math.PI / 180.0F) * p.swayIntensity();
            float zRot = (float) (-invert) * p.swayScaleSlow() * ((float) Math.PI / 180.0F) * p.swayIntensity() * 0.5F;
            xRot += (float) Math.PI / 180.0F * (-40.0F * p.raiseProgressStart() + 30.0F * p.raiseProgressMiddle()
                    - 20.0F * p.raiseProgressEnd() + 20.0F * p.lowerProgress() + 10.0F * p.raiseBackProgress()
                    + 0.6F * p.swayScaleSlow() * p.swayIntensity());
            armRotZ[0] = zRot;
        }
        // §912 刺出：**移植诡厄遗物 `applyThirdPersonStab`** ✓（替换 §911 那 -18° ✗）
        float attack = UseParams.at(timeHeld).thrustProgress();
        if (attack > 0.0F) {
            xRot += thirdPersonStab(attack);
        }
        armRotX[0] = xRot;
        armRotY[0] = yRot;
    }

    /** §911 手里拿着长矛（不管在不在使用中 ✓ 收回阶段也用它 ✓） */
    public static boolean holdingSpear(LivingEntity entity) {
        return entity != null
                && entity.getMainHandItem().getItem() instanceof com.mofengbaizhi.tinkersnewlife.content.item.SpearItem;
    }

    // ============================================================
    //  §913 第一人称：**保守限幅**姿势（先保证看得见 ✓）
    //    背景（用户实测两轮）：§912 把"原版横举姿势"与"移植来的刺出姿势"叠加之后，
    //    矛被甩出画面 ⇒ 「**完全看不见第一人称了**」✗。
    //    ⇒ 第一人称不再用那套叠加 ✗，改成下面这组**每一项都限幅**的简单姿势 ✓
    //       （第三人称仍然用原版那套 ✓ 那边没出问题 ✓）
    //    ⚠ 只有两个旋钮需要实机定：FORWARD_YAW(朝向 ✓ 反了就取反) 与 ATTACK_FORWARD(前送 ✓)
    // ============================================================

    /** 举起来时的侧偏（格 ✓ 很小 ✓ 保证不挡住视线也不出画面 ✓） */
    private static final float FP_SIDE = 0.06F;
    /** 举起来时往下压多少（格 ✓） */
    private static final float FP_DOWN = 0.05F;
    /** 举起/刺出时往前送多少（格 ✓ 限幅 ✓ 这是"看得见"的关键 ✓） */
    private static final float FP_FORWARD = 0.30F;
    /** 绕 Y 的朝向修正（度 ✓）：把"横在眼前、矛尖朝左"转成"矛尖朝前"✓ 反了改成 +90 ✓ */
    public static final float FP_FORWARD_YAW = -90.0F;
    /** 刺出时绕 XP 的附加抬/压（度 ✓ 小值 ✓） */
    private static final float FP_ATTACK_PITCH = -18.0F;

    /**
     * 第一人称的姿势（§913 ✓ 取代原来那套叠加 ✗）。
     *
     * @param charge 蓄力进度 0~1 ✓（= 举起进度 ✓）
     * @param attack 刺出进度 0~1 ✓（= 那一戳 ✓ 之后保持 1 ✓）
     * @param retract 收回进度 0~1 ✓（松手后从 1 走到 0 ✓）
     */
    public static void firstPersonSimple(PoseStack poseStack, HumanoidArm arm,
                                         float charge, float attack) {
        int invert = arm == HumanoidArm.RIGHT ? 1 : -1;
        float c = Mth.clamp(charge, 0.0F, 1.0F);
        float a = Mth.clamp(attack, 0.0F, 1.0F);

        // 侧偏 + 下压 + 前送（都限幅 ✓ 前送只到 FP_FORWARD ✓ 绝不会把矛送出画面 ✓）
        poseStack.translate((double) ((float) invert * FP_SIDE * c),
                (double) (-FP_DOWN * c),
                (double) (-FP_FORWARD * Math.max(c, a)));
        // 朝向：横着的矛转成朝前 ✓（只在举起/刺出时转 ✓ 平时不动 ✓）
        if (c > 0.0F) {
            poseStack.mulPose(Axis.YP.rotationDegrees(FP_FORWARD_YAW * c));
        }
        // 刺出：往前再送一小段 + 一点点角度 ✓（叠加在上面那个限幅之内 ✓）
        if (a > 0.0F) {
            poseStack.translate(0.0D, 0.0D, (double) (-FP_FORWARD * 0.5F * Ease.outCubic(a)));
            poseStack.mulPose(Axis.XP.rotationDegrees(FP_ATTACK_PITCH * a));
        }
    }

    /**
     * <b>第一人称"刺出"</b>（§912 移植自诡厄遗物 {@code SpearPose.applyFirstPersonAttack} ✓）。
     *
     * <p>它的结构（反编译读出来的 ✓）：三段进度窗
     * {@code progress(t,0,0.05)}→{@code inOutSine} ✓、{@code progress(t,0.05,0.2)}→{@code outBack} ✓、
     * {@code progress(t,0.4,1.0)}→{@code inOutExpo} ✓ —— 也就是"**先猛地捅出去（带一点过冲 ✓），
     * 再缓缓收回身前**"✓；位移量级 {@code 0.65f}(前) / {@code 0.1f}(侧) / {@code -0.075f}(下) ✓、
     * 旋转 {@code XP -70.0f} ✓，左右手按 {@code invert} 取符号 ✓。
     *
     * <p>⚠ 精确表达式是从字节码片段**重建**的 ✓（那几段汇编拼不出完整括号 ✗）⇒ 方向/幅度不对就改
     * 类顶部那几个 {@code ATTACK_*} 常量 ✓，不用动这里 ✓。
     */
    private static void firstPersonAttack(PoseStack poseStack, int invert, float t) {
        float push = Ease.outBack(progress(t, 0.05F, 0.20F));       // 主推力（带过冲 ✓）
        float settle = Ease.inOutExpo(progress(t, 0.40F, 1.0F));    // 末端回收 ✓
        float side = Ease.inOutSine(progress(t, 0.0F, 0.05F));      // 起手那一下的侧偏 ✓

        poseStack.translate(
                (double) ((float) invert * (side * ATTACK_SIDE - push * ATTACK_SIDE * 0.5F)),
                (double) (-push * ATTACK_DOWN - settle * ATTACK_DOWN),
                (double) (-push * ATTACK_FORWARD + settle * ATTACK_FORWARD * 0.35F));
        poseStack.mulPose(Axis.XP.rotationDegrees(ATTACK_PITCH * push));
    }

    /**
     * <b>第三人称"刺出"</b>（§912 移植自 {@code SpearPose.applyThirdPersonStab} ✓）——
     * 它直接改手臂的 {@code xRot} ✓（同一套进度窗，量级 {@code 90f / 120f / 30f} ✓）。
     * <p>⚠ 同样是从字节码片段重建 ✓ ⇒ 幅度不对就改 {@link #STAB_DEG} ✓。
     */
    private static final float STAB_DEG = -55.0F;

    private static float thirdPersonStab(float attackProgress) {
        float push = Ease.inQuad(progress(attackProgress, 0.05F, 0.20F));
        float settle = Ease.inOutExpo(progress(attackProgress, 0.40F, 1.0F));
        return (float) Math.PI / 180.0F * (STAB_DEG * push - STAB_DEG * 0.4F * settle);
    }

    /** 这个生物手上"正在使用"的是不是我们的长矛 ✓ */
    public static boolean usingSpear(LivingEntity entity) {
        ItemStack use = entity.getUseItem();
        return entity.isUsingItem() && entity.getUsedItemHand() == InteractionHand.MAIN_HAND
                && use.getItem() instanceof com.mofengbaizhi.tinkersnewlife.content.item.SpearItem;
    }
}
