# 模块化魔杖第三稿

按用户要求增加月弧与圆环细节，让后续圆环浮动旋转时能辨认运动。月弧设五处双面宝石镶座和四组刻纹。圆环增加深色刻纹板、三处尺寸及颜色不同的宝石和两组珠饰，采用不等角间隔布置。

模型共 160 个方块，圆环与附属装饰占 61 个方块。四个材料部件组沿用既有定义，圆环位于 tough_binding 下的 orbit_mount / floating_ring 两级组。orbit_mount 以晶核附近的 [0, 54, 0] 为原点，固定倾斜 -20 度并驱动上下浮动，floating_ring 绕局部 Y 轴自转，装饰随圆环一起运动。

## 审查文件

- `modular-staff-v3-views.png` 为正、右侧、背三视图及四分之三视角。
- `ring-floating-preview.gif` 为 720×570、48 帧、4.8 秒的循环动画，采用固定机位和定向光。
- `ring-details-phases.png` 展示 0、90、180、270 度的宝石位置变化。
- `modular-staff-v3.bbmodel` 为内嵌图集和 idle 动画的 Blockbench 自由模型源档。
- `preview-palette.png` 为本稿图集。
- `make_preview.py` 复用前两稿脚本生成源档及预览，依赖 Python、Pillow、NumPy 和 Windows 微软雅黑字体。

动画初稿自定转速为 4.8 秒一圈，浮动为 2.4 秒一周期、上下各 0.45 模型单位。旋转和浮动均按源档线性关键帧计算，GIF 每帧 100 毫秒。素材导出后重读模型检查所有元素分组引用唯一、完整，核对 GIF 48 帧，并检查四个旋转角度的离线图。源档中的动画仍需在 Blockbench 编辑器内核验，游戏内控制器和动态材料渲染待接入后验证。
