# NL Optimizer 0.4.7

修复独立 JAR 缺少资源包元数据时 Forge 报出的 ResourcePackInfo 加载警告。

跨对话维护时，先查阅版本基线、代码入口、实验结果和待查问题。 [维护备忘录](<维护备忘录.md>)

JEI 15.75 的标准化物品条目共享内容相同的私有 NBT 快照。生成物品栈时仍复制 NBT。JVM 参数 `-Dnloptimizer.disableJeiTagDedup=true` 可关闭去重。Oculus 全屏四边形完成上传后释放一次性顶点暂存内存。

拔刀剑常见 OBJ 面定义使用快速校验，其他输入交由原解析器处理。用 JVM 参数 `-Dnloptimizer.disableObjFastPath=true` 可关闭快速校验。

启动期也过滤 Forge 自动事件订阅和 Mixin 逐项应用的指定 DEBUG 输出。首次绘制主菜单后恢复输出。可通过 `-Dnloptimizer.keepLoaderStartupDebug=true` 保留这些日志。

启动期间过滤 Registrate 逐项注册的 DEBUG 日志，首次绘制主菜单后恢复。需要保留这类启动日志时，可传入 JVM 参数 `-Dnloptimizer.keepRegistrateStartupDebug=true`。

客户端扫描资源时，以逐字符检查实现原版路径片段规则，减少每次校验的正则匹配器分配。

加载检查点会限频重绘原有加载界面，包括 Forge 界面渲染事件。`redrawLoadingScreen = false` 可退回仅处理窗口消息。等待循环与 JEI 配方之间会触发重绘，单次长任务内部仍可能暂停画面。`bufferMaidVoiceFiles` 控制车万女仆松散 Vorbis 文件的预读缓冲，默认开启，解码和语音内容沿用原逻辑。

`ambientParticleDistance` 默认设为 24 格，仅限制远处的灰烬、孢子、菌丝和水下环境粒子。超出范围的粒子在创建前跳过。改为 `0` 可关闭。连续游玩一分钟后，日志中的 `Client sample` 会记录平均 FPS、p95/p99 帧时间、JVM 当前堆用量和跳过的环境粒子数量。可以在同一地点、相同视角及设置下用 `0` 与 `24` 对照测试。

每分钟的 `Server sample` 增加在线人数、总 tick 数和 MSPT 的 p50、p95、p99。分位数显示 `250+` 时，用同一行的最大值查看尖峰。对照测试可在相同在线人数和活动路线下，比较开启动态模拟距离前后的 p95、p99 和慢 tick 占比。

专服至少两人在线时，慢 tick 持续超过 250 毫秒会记录服务端线程堆栈，最多每 10 秒一次。搜 `Dedicated server tick still running` 可查看当时正在执行的代码。这项采样和动态模拟距离独立，可用 `metrics = false` 关闭。

`keepLoadingWindowResponsive` 在原版读取世界的等待循环及 JEI 逐条注册配方之间处理窗口事件。`fastPonderZipLookup` 通过 ZIP 目录排除缺少 `pack.json` 的资源包。这两个选项默认开启，可在 `config/nloptimizer-common.toml` 里单独关闭。窗口事件处理改善加载期间的响应性，实际加载时长按日志里程碑测量。

独立的 Minecraft 1.20.1 / Forge 47 模组。运行 `gradlew :optimization:build` 后，在 `optimization/build/libs` 找到发行包。退出游戏后将 JAR 放入实例的 `mods` 目录。移出 JAR 即可卸载。预生成完成的区块会保留在存档中。

## JEI

JEI 15.75 对应的提示文本搜索钩子默认跳过 tooltip 索引的文本提取，减少进世界时的物品提示文本分配。物品名称搜索和配方注册仍由 JEI 处理。`$` 搜索和普通搜索中的提示文本匹配会失效，物品悬浮提示依然显示。需要恢复这两种搜索时，将 `config/nloptimizer-common.toml` 的 `skipJeiTooltipIndex` 设为 `false`，再启动游戏。

## 区块

单人存档开作弊或服务端拥有权限等级 2 后，可在常走路线或探索区域执行 `/nlopt pregen 8`。参数是区块半径，范围 1–32。命令处理当前维度、以当前位置为中心的正方形区域。每服一次只派发一个区块请求，至少间隔 5 tick，服务器有空余 tick 时间时才派发。用 `/nlopt status` 查看进度，`/nlopt stop` 停止派发，已开始的一个请求可能继续收尾。建议在出发前执行。已经生成的地形仍需在游玩时读取并渲染。

## 多人专用服务器

在专服安装同一版本的 JAR。`config/nloptimizer-common.toml` 中的 `multiplayerSimulationFloor` 默认是 `0`。如果愿意用远处实体和机器的活动范围换取更低的 MSPT，可以设为 `4` 或 `5`。至少两人在线时，连续 10 次采样达到 55 MSPT 后每次下调一格，最低到配置值。连续 30 次采样低于或等于 38 MSPT 后逐步恢复。每 20 个服务器 tick 采样一次。视距独立于模拟距离。存档中的实体和机器仍保留，远处的机器、农场和生物可能暂停活动。改回 `0` 可关闭。如果基础模拟距离已低于设定值，模组以现有距离为上限。

## 测量

客户端超过 2 秒没有渲染新帧时，最多每 5 秒记录一次渲染线程调用栈。搜索 `Frame gap` 可定位模组构造后的启动、读取存档和加入世界期间的长阻塞。这项功能用于诊断，启动和进世界是否更快需要用实际日志比较。

日志中搜索 `[NL Optimizer]`。模组记录首次主菜单渲染、服务端就绪、登录回调后首个渲染 tick，以及服务端每分钟 GC 计数、收集器报告时间、堆占用、区块加载次数和慢 tick。收集器报告时间与 JFR 的停顿时间口径不同。`metrics = false` 可关闭采集。比较 JEI 耗时请使用同一个存档和同样设置，并对照 `Starting JEI took`。比较区块预生成效果时应区分第一次生成和反复经过同一区域。
