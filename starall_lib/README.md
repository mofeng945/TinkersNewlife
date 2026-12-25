# starall_lib 1.0.0

面向 Minecraft 1.20.1、Forge 47 和 Java 17。库仅使用 Forge、Minecraft 和 Java 的公共端类型。包名为 `com.mofengbaizhi.starall_lib.api`。

## 在其他模组中使用

在本仓库根目录运行 `gradlew :starall_lib:publishToMavenLocal`，或用 `gradlew :starall_lib:build` 生成 `starall_lib/build/libs/starall_lib-1.0.0.jar`。消费方的 ForgeGradle 配置如下。

```groovy
repositories { mavenLocal() }
dependencies { implementation fg.deobf('com.mofengbaizhi:starall_lib:1.0.0') }
```

在消费方 `META-INF/mods.toml` 声明依赖，将 `examplemod` 替换为实际模组 ID。

```toml
[[dependencies.examplemod]]
modId="starall_lib"
mandatory=true
versionRange="[1.0.0,2.0.0)"
ordering="AFTER"
side="BOTH"
```

独立安装时将库放进客户端和服务端的 mods 目录。Tinkers Newlife 已配置 Forge JarJar 内嵌分发，使用主包时无需另装。根项目 `gradlew verifyStarall` 检查内嵌 JAR 与独立产物是否逐字节相同。

## API 与调用约定

| API | 用法 | 主模组调用点 |
|---|---|---|
| `SafeRegistry` | 查询物品、方块、流体、实体类型、音效。缺项及空气、空流体返回 `null` | `util.SafeRegistry` |
| `MeleeRecovery` | `ready` 查询主手攻击恢复，`begin` 检查通过后设置冷却 | `util.MeleeRecovery` |
| `NestingGuard` | 每条业务链持有独立实例，`enter` 和 `exit` 必须在同一线程配对 | `DamagePipeline` |
| `RecentKeys<K>` | `mark` 刷新有效期，`contains` 只查询，按真实经过时间计时 | `BossBarRegistry` |
| `PlayerData` | `read` 在缺项时返回临时空标签，写入用 `getOrCreate`。在游戏线程操作，键名使用各模组的命名空间 | 活炉、储罐、手稿、驯龙进度 |
| `ProjectileWeapons` | `remember` 保存发射栈，`resolve` 依次查快照、通过谓词的投射物物品、主副手 | `ArrowBowHandler`、`ProjectileWeaponHelper` |
| `PacketRegistrar` | 每个 SimpleChannel 创建一个实例，双方按相同顺序调用 `toServer`、`toClient`，废弃编号用 `reserve` 占位 | `ModPackets` |

```java
private static final NestingGuard DAMAGE = new NestingGuard();

public static void applyOnce(Runnable damage) {
    if (DAMAGE.active()) return;
    DAMAGE.enter();
    try {
        damage.run();
    } finally {
        DAMAGE.exit();
    }
}
```

## 结构审计（2026-12-25）

迁移前扫描主模组 1134 个 Java 文件。内容层 644 个、客户端 212 个、Mixin 110 个、网络 84 个、联动 50 个。按文件统计，内容层有 163 个文件引用 util，71 个引用 integration，41 个引用 network。联动层也有 32 个文件引用内容层。统计依据是源码中的包名引用，包含全限定名和注释。

- **依赖方向**　库只提供机制。主模组负责注册内容、选择匠魂工具谓词、定义存档键、网络协议和业务规则。沿用旧工具类入口，跨模组共享代码直接引用库的 API。
- **联机**　协议表从主入口迁至 `network/ModPackets.java`。43 个上行、56 个下行，编号 8 保留。新增包追加在末尾，注册顺序不受可选模组是否安装影响。
- **客户端边界**　44 个网络文件和 10 个内容文件引用客户端包。逐个判断是否已有物理端隔离后再移动，避免将客户端类型带进通用库。此处仅统计引用，不能据此认定专服崩溃。
- **高耦合逻辑**　`ConstructTechnique`、`MomoMerchant`、`TruePierce` 是按字节最大的三个源文件。它们分别依赖蓝本、商人状态和伤害规则，业务状态及事件注册继续由主模组持有。后续拆分优先按存档、同步和结算职责进行。
