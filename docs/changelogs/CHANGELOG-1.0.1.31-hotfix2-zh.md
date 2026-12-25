# Tinkers Newlife 1.0.1.31-hotfix2

- **启动兼容性。** 修复未安装铁魔法时，针对其 `AbstractSpell` 的可选 Mixin 仍可能因目标类缺失而阻止游戏启动的问题。铁魔法现在保持可选前置，未安装时只跳过对应联动。
