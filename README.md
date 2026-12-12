# KajiuliBot-NeoForge-Server

KajiuliBot 的 **NeoForge** 适配分支（Minecraft 1.21.1 / NeoForge 21.1.x）。

QQ 群与服务器互通的机器人插件：群消息进游戏、游戏聊天进群、群内执行服务器命令、状态查询等。

## 构建

需要 JDK 21 与 Gradle 8.10（wrapper 已内置）：

```bash
./gradlew :server-NeoForge:fatJar
```

产物：`server/NeoForge/build/libs/KajiuliBot-NeoForge-0.1.7.jar`，丢进 `mods/` 即可。

首次构建需要能访问 `https://maven.neoforged.net/releases`（NeoGradle 与 NeoForge 构件只在该仓库发布）。

## 代码结构

- `server/NeoForge/src/main/java/agent/neoforge/KajiuliNeoForge.java` — `@Mod` 入口，只做事件转发
- `server/NeoForge/src/main/kotlin/agent/neoforge/NeoForgeAdapter.kt` — 平台原语实现（命令执行、广播、调度、配置）
- `server/NeoForge/src/main/kotlin/agent/neoforge/NeoForgeScheduler.kt` — 基于 tick 的调度器
- `common/`、`server/AdapterCommon/` — 与加载器无关的共享核心代码

## 其他系列

Bukkit / Nukkit / Allay / Fabric / Forge / NeoForge 各一个独立仓库，Proxy 单独一个仓库。

## License

AGPL-3.0
