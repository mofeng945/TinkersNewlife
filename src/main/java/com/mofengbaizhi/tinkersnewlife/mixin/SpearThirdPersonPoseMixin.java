package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.client.renderer.SpearChargeAnimation;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * <b>长矛蓄力：第三人称手臂姿势</b>（§848）。
 *
 * <h2>问题（用户实测 ✓）</h2>
 * 「**手持时正常，蓄力时（第三人称）矛尖朝后**」✗ —— 原因是 1.20.1 把 {@code UseAnim.SPEAR}
 * 映射成了**三叉戟那套"预备投掷"姿势**（{@code ArmPose.THROW_TRIDENT} ✗ 矛尖朝后/朝上 ✗），
 * 与物品模型无关（所以平时手持正常 ✓）。
 *
 * <h2>做法</h2>
 * 右键蓄力/收回时，让手臂沿头部的瞄准方向前伸；左键保留原来的刺击姿势
 * （{@link SpearChargeAnimation#thirdPersonArm}）。
 * <ul>
 *   <li>注入点选 {@code setupAnim} 的 <b>TAIL</b> ✓ —— vanilla 先把 {@code THROW_TRIDENT} 摆好 ✓，
 *       我们在最后**改掉手臂三个旋转** ✓ ⇒ 一定生效 ✓（{@code RenderPlayerEvent.Pre} 那种太早的钩子会被覆盖 ✗
 *       这正是 §845 踩过的坑 ✓）；</li>
 *   <li>只对"**正在使用我们的长矛**"的角色生效 ✓ 其它人类模型/其它物品一概不动 ✓。</li>
 * </ul>
 *
 * <h2>⚠ 双份注解（本仓惯例 ✓ 因为没有 Mixin 注解处理器 ✗ 不生成 refmap）</h2>
 * named（开发用 ✓）＋ SRG 字面量 {@code remap = false}（生产用 ✓）。
 * SRG 名来源：{@code setupAnim (LivingEntity;FFFFF)V → m_6973_} ✓
 * （Mojang official → obf → {@code obf_to_srg} 两步查得 ✓ 与 §837 验证 {@code aiStep} 时同一套流程 ✓）。
 * 本仓 {@code defaultRequire = 0} ⇒ 万一没注入上也**不会崩** ✓ 只是姿势恢复原样 ✓。
 */
@Mixin(HumanoidModel.class)
public abstract class SpearThirdPersonPoseMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void tinkersnewlife$spearChargePose(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                                float ageInTicks, float netHeadYaw, float headPitch,
                                                CallbackInfo ci) {
        tinkersnewlife$applySpearPose(entity, ageInTicks - entity.tickCount, ageInTicks != 0.0F);
    }

    @Inject(method = "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", remap = false, at = @At("TAIL"))
    private void tinkersnewlife$spearChargePoseSrg(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                                   float ageInTicks, float netHeadYaw, float headPitch,
                                                   CallbackInfo ci) {
        tinkersnewlife$applySpearPose(entity, ageInTicks - entity.tickCount, ageInTicks != 0.0F);
    }

    private void tinkersnewlife$applySpearPose(LivingEntity entity, float partialTick, boolean hasRenderAge) {
        float partial = Mth.clamp(partialTick, 0.0F, 1.0F);
        float chargeTime = SpearChargeAnimation.visualTime(entity, partial);
        float time = chargeTime > 0.0F ? chargeTime : SpearChargeAnimation.ATTACK_END * SpearChargeAnimation.jab(entity, partial);
        if (time <= 0.0F) return;

        HumanoidModel<?> self = (HumanoidModel<?>) (Object) this;
        boolean rightArm = entity.getMainArm() == HumanoidArm.RIGHT;
        int invert = rightArm ? 1 : -1;
        ModelPart arm = rightArm ? self.rightArm : self.leftArm;
        float weight = SpearChargeAnimation.visualWeight(time);
        // PlayerRenderer.renderHand calls setupAnim with age=0; keep its existing pose path.
        if (hasRenderAge && chargeTime > 0.0F) {
            // ModelPart applies Rz * Ry * Rx. The arm runs along local +Y, while the head
            // looks along local -Z. Rx(-pi/2) maps +Y to -Z before applying head pitch/yaw.
            float targetPitch = self.head.xRot - Mth.HALF_PI;
            if (weight >= 1.0F) {
                arm.xRot = targetPitch;
                arm.yRot = self.head.yRot;
                arm.zRot = 0.0F;
            } else {
                // Interpolate the actual orientations, not individual Euler angles across their wrap.
                var start = new org.joml.Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot);
                var aim = new org.joml.Quaternionf().rotationZYX(0.0F, self.head.yRot, targetPitch);
                var angles = start.slerp(aim, weight).getEulerAnglesZYX(new org.joml.Vector3f());
                arm.xRot = angles.x;
                arm.yRot = angles.y;
                arm.zRot = angles.z;
            }
            return;
        }

        // ★ §923：**优先播动画文件里的 `arm` 轨道** ✓
        //   （用户口径：「**第三人称重画动画**」✓ —— 他在 Blockbench 里把手臂骨骼命名为 `arm` ✓
        //    导出的同一个 json 里带上 arm 的 rotation ✓ 这里就按**有效时间**取那一帧 ✓
        //    有效时间 = 蓄力时用已蓄 tick ✓ 松手后倒着走 ✓ 和第一人称同一套口径 ✓）
        // ★ §928 修正：动画文件里的 `arm` 是**增量** ✓ 叠在下面那套「端矛」基准姿势上 ✓
        //   ⚠ §927 我错误地让它**整个替换**基准 ✗ ⇒ 用户实测「**你怎么侧向旋转了，我是说手向前伸
        //     然后矛尖指向前方**」✗ —— 因为第一人称那条是 Z 轴**侧滚** ✗，而第三人称要的是
        //     **手臂前伸＋矛尖朝前**的基准姿势 ✓（= §912 从原版 1.21.11 搬来的 `thirdPersonArm` ✓）。
        //   ⇒ 基准**永远**由 `thirdPersonArm` 给 ✓，文件里的 arm 只作为**增量**相加 ✓（没给就是纯基准 ✓）。
        float[] xRot = new float[1];
        float[] yRot = new float[1];
        float[] zRot = new float[1];
        SpearChargeAnimation.thirdPersonArm(xRot, yRot, zRot, rightArm,
                self.head.xRot, self.head.yRot, time);

        com.mofengbaizhi.tinkersnewlife.client.anim.AnimationClip clip =
                com.mofengbaizhi.tinkersnewlife.client.anim.AnimationClip.spearAnimation();
        if (clip != null) {
            float[] d = clip.armRot(time);
            if (d != null) {
                xRot[0] += d[0];
                yRot[0] += (invert == 1 ? d[1] : -d[1]);   // 左手镜像 ✓
                zRot[0] += (invert == 1 ? d[2] : -d[2]);
            }
        }

        arm.xRot = Mth.lerp(weight, arm.xRot, xRot[0]);
        arm.yRot = Mth.lerp(weight, arm.yRot, yRot[0]);
        arm.zRot = Mth.lerp(weight, arm.zRot, zRot[0]);
    }
}
