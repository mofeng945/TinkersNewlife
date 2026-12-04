# 模块化魔杖首稿

`modular-staff-v1-views.png` 为正视、右侧、背视和四分之三视角的审查图。
`modular-staff-v1.bbmodel` 为可编辑的 Blockbench 自由模型源档，包含内嵌贴图。
`preview-palette.png` 为本稿使用的示意配色。
`make_preview.py` 生成模型和预览，依赖 Python、Pillow、NumPy 和 Windows 微软雅黑字体。

本稿以长柄法杖设计。青色晶核、黄铜杖冠、深色杖身为首稿选择，最终配色及握持比例待用户审查。沿用现有四部件映射，spell_core 对应晶核，tough_binding 对应套箍和分叉杖冠，tool_handle 对应上段握柄，tough_handle 对应下段杖身。

49 个立方体，四个部件组。预览重新读取导出的模型几何，使用正交投影、定向光和像素配色图集进行离线渲染。正视和背视平视，立体视角水平旋转 32 度、俯视 12 度。源档采用 Blockbench 自由格式，存在超出原版物品模型范围的坐标，游戏资源导出时需按手持比例缩放并核对旋转和渲染路径。第一人称、第三人称及材料动态着色待接入后验证。

## 参考资源

2026-12-05 通过 Sketchfab 搜索取得模型缩略图，查看以下资源的法杖轮廓、晶核包围方式和杖身分段。首稿几何和配色由本项目另行制作。

- Amethyst wizard's Hat and Staff，参考晶核与金属装饰。[查看资源](https://sketchfab.com/3d-models/none-2cab0be9286045f0bbe95b904d5dc19c)
- The magic staff，参考长柄比例与握柄分段。[查看资源](https://sketchfab.com/3d-models/none-0748358e9ea74b989716f4d15dffc015)
- Minecraft 3D Staff，参考分叉杖冠和中心晶核的留空关系。[查看资源](https://sketchfab.com/3d-models/none-ef822424192e4239a447d16b36b050cb)
- Magic staff minecraft，参考简洁长柄剪影。[查看资源](https://sketchfab.com/3d-models/none-6744f7b481a64c3e94575abe5071da37)
- Minecraft Magic Wizard Staff/Wand，参考双叉托架包围晶核的结构。[查看资源](https://sketchfab.com/3d-models/none-fc5d760e6df64842a2f44c331e0a015d)
