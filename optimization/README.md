# NL Optimizer 0.1.0

独立的 Minecraft 1.20.1 / Forge 47 模组。运行 `gradlew :optimization:build` 后，在 `optimization/build/libs` 找到发行包。退出游戏后将 JAR 放入实例的 `mods` 目录。移出 JAR 即可卸载。预生成完成的区块会保留在存档中。

## JEI

JEI 15.75 对应的提示文本搜索钩子默认跳过 tooltip 索引的文本提取，减少进世界时的物品提示文本分配。物品名称搜索和配方注册仍由 JEI 处理。`$` 搜索和普通搜索中的提示文本匹配会失效，物品悬浮提示依然显示。需要恢复这两种搜索时，将 `config/nloptimizer-common.toml` 的 `skipJeiTooltipIndex` 设为 `false`，再启动游戏。

## 区块

单人存档开作弊或服务端拥有权限等级 2 后，可在常走路线或探索区域执行 `/nlopt pregen 8`。参数是区块半径，范围 1–32。命令处理当前维度、以当前位置为中心的正方形区域。每服一次只派发一个区块请求，至少间隔 5 tick，服务器有空余 tick 时间时才派发。用 `/nlopt status` 查看进度，`/nlopt stop` 停止派发，已开始的一个请求可能继续收尾。建议在出发前执行。已经生成的地形仍需在游玩时读取并渲染。

## 测量

日志中搜索 `[NL Optimizer]`。模组记录首次主菜单渲染、服务端就绪、登录回调后首个渲染 tick，以及服务端每分钟 GC 计数、收集器报告时间、堆占用、区块加载次数和慢 tick。收集器报告时间与 JFR 的停顿时间口径不同。`metrics = false` 可关闭采集。比较 JEI 耗时请使用同一个存档和同样设置，并对照 `Starting JEI took`。比较区块预生成效果时应区分第一次生成和反复经过同一区域。
