package agent.neoforge

import agent.HuHoBot
import agent.QClient
import agent.adapter.config.YamlConfig
import agent.provider.*
import agent.tools.Cancelable
import com.mojang.brigadier.CommandDispatcher
import net.minecraft.commands.CommandSource
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.world.phys.Vec2
import net.minecraft.world.phys.Vec3
import net.neoforged.fml.ModList
import java.io.File
import java.util.concurrent.CompletableFuture

/**
 * NeoForge 1.21.1 适配器：把 [HuHoBot] 的平台原语映射到 Forge 的 API。
 *
 * NeoForge 的 EVENT_BUS（入口见 KajiuliNeoForge.java），
 * 配置仍然走 `config/kajiulibot/config.yml`。
 */
class NeoForgeAdapter : HuHoBot {

    private lateinit var config: YamlConfig
    private val scheduler = NeoForgeScheduler()
    var server: MinecraftServer? = null
        private set

    fun onServerStarted(srv: MinecraftServer) {
        server = srv
        config = YamlConfig(File(net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().toFile(), "kajiulibot/config.yml"), 25565, ::log_warning)
        config.initialize { javaClass.classLoader.getResourceAsStream("config.yml") }
        initializeRuntime()
        log_info("KajiuliBot NeoForge 已加载")
    }

    fun onServerStopping() {
        scheduler.stop()
        shutdownRuntime()
        server = null
    }

    fun onTick() = scheduler.onTick()

    fun onChat(playerName: String, message: String) {
        QClient.broadcastGameMessage(playerName, message)
    }

    fun onPlayerJoin(playerName: String) {
        QClient.broadcastPlayerJoin(playerName)
    }

    fun onPlayerQuit(playerName: String) {
        QClient.broadcastPlayerQuit(playerName)
    }

    /** `/kajiuli` 与别名 `/kb`。 */
    fun registerCommands(dispatcher: CommandDispatcher<CommandSourceStack>) {
        val root = Commands.literal("kajiuli")
            .requires { it.hasPermission(2) }
            .executes { ctx ->
                ctx.source.sendSuccess({ Component.literal("/kajiuli reload - 重载配置文件") }, false)
                ctx.source.sendSuccess({ Component.literal("/kajiuli info - 查看适配器信息") }, false)
                1
            }
            .then(
                Commands.literal("reload").executes { ctx ->
                    reloadPluginConfig()
                    ctx.source.sendSuccess({ Component.literal("已重载配置文件。") }, false)
                    1
                }
            )
            .then(
                Commands.literal("info").executes { ctx ->
                    ctx.source.sendSuccess({ Component.literal("平台: ${getPlatform()}") }, false)
                    ctx.source.sendSuccess({ Component.literal("版本: ${getPluginVersion()}") }, false)
                    1
                }
            )
        dispatcher.register(root)
        dispatcher.register(Commands.literal("kb").requires { it.hasPermission(2) }.redirect(root.build()))
    }

    // ── HuHoBot 平台原语 ──────────────────────────────────────────────────

    override fun reloadPluginConfig() {
        config.reload()
        reloadRuntimeConfig()
    }

    override fun createCommandExecutor(): HExecution = NeoForgeExecution(this)

    override fun broadcastMessage(msg: String) {
        server?.playerList?.broadcastSystemMessage(Component.literal(msg), false)
    }

    override fun submit(task: Runnable): Cancelable = scheduler.submit(task)
    override fun submitLater(delay: Long, task: Runnable): Cancelable = scheduler.submitLater(delay, task)
    override fun submitTimer(delay: Long, period: Long, task: Runnable): Cancelable =
        scheduler.submitTimer(delay, period, task)

    override fun getOnlineList(): List<String> =
        server?.playerList?.players?.map { it.gameProfile.name } ?: emptyList()

    override fun getConfigFile(): File = config.file
    override fun getBotAppId(): String = config.botAppId()
    override fun getBotSecret(): String = config.botSecret()
    override fun getChatFormat(): ChatFormat = config.chatFormat()
    override fun getPlayerEventFormat(): PlayerEventFormat = config.playerEventFormat()
    override fun getMarkdownFiles(): Map<String, String> = config.markdownFiles()
    override fun getMotd(): Motd = config.motd()
    override fun getWhiteList(): WhiteList = config.whiteList()
    override fun getFilterRegexList(): List<String> = config.filterRegexList()
    override fun getAdminMode(): AdminMode = config.adminMode()
    override fun getAdminList(): List<String> = config.adminOpenIds()
    override fun getGroupOpenIdList(): List<String> = config.groupOpenIds()
    override fun shouldSuppressQqBotConsoleOutput(): Boolean = config.suppressQqBotConsoleOutput()
    override fun getFullAmount(): Boolean = config.fullForwardingByDefault()
    override fun getCommandList(): Map<String, Boolean> = config.commandSwitches()
    override fun getAuditBaseUrl(): String? = config.auditBaseUrl()
    override fun getAuditApiKey(): String? = config.auditApiKey()
    override fun getAuditModel(): String? = config.auditModel()
    override fun getCustomCommands(): List<CustomCommandDetail> = config.customCommands()
    override fun getBotName(): String = config.botName()
    override fun getServerName(): String = config.serverName()
    override fun getPlatform(): String = "NeoForge"

    override fun getPluginVersion(): String =
        ModList.get().getModContainerById("kajiulibot")
            .map { it.modInfo.version.toString() }
            .orElse("unknown")

    override fun log_info(msg: String) = println("[KajiuliBot] $msg")
    override fun log_warning(msg: String) = println("[KajiuliBot] [警告] $msg")
    override fun log_error(msg: String) = System.err.println("[KajiuliBot] [错误] $msg")

    /** 执行命令用的命令源：把回执和报错全部收进 buffer。 */
    internal fun captureSource(buffer: StringBuilder): CommandSourceStack {
        val srv = server ?: throw IllegalStateException("服务器尚未启动")
        val source = object : CommandSource {
            override fun sendSystemMessage(component: Component) {
                val line = component.string
                if (line.isNotBlank()) buffer.append(line).append('\n')
            }

            override fun acceptsSuccess(): Boolean = true
            override fun acceptsFailure(): Boolean = true
            override fun shouldInformAdmins(): Boolean = false
        }
        return CommandSourceStack(
            source,
            Vec3.ZERO,
            Vec2.ZERO,
            srv.overworld(),
            4,
            "KajiuliBot",
            Component.literal("KajiuliBot"),
            srv,
            null
        )
    }
}

private class NeoForgeExecution(private val plugin: NeoForgeAdapter) : HExecution {
    private val buffer = StringBuilder()
    private var receipt: String = ""

    override fun getRawString(): String = receipt

    override fun execute(command: String): CompletableFuture<HExecution> {
        val future = CompletableFuture<HExecution>()
        val cleaned = command.removePrefix("/").trim()
        plugin.submit {
            try {
                buffer.setLength(0)
                val srv = plugin.server ?: throw IllegalStateException("服务器尚未启动")
                val result = srv.commands.performPrefixedCommand(plugin.captureSource(buffer), cleaned)

                val lines = buffer.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
                val failure = lines.firstOrNull { line -> FAILURE_PATTERNS.any { it.containsMatchIn(line) } }
                receipt = when {
                    failure != null -> "执行失败：$failure（命令：/$cleaned）"
                    result <= 0 && lines.isEmpty() -> "执行失败：命令未执行（不存在或没有权限）（命令：/$cleaned）"
                    else -> {
                        val extra = lines.joinToString(" ").take(200)
                        if (extra.isBlank()) "执行成功：/$cleaned" else "执行成功：/$cleaned\n$extra"
                    }
                }
                future.complete(this)
            } catch (error: Throwable) {
                receipt = "执行失败：${error.message ?: error.javaClass.simpleName}（命令：/$cleaned）"
                future.complete(this)
            }
        }
        return future
    }

    private companion object {
        val FAILURE_PATTERNS = listOf(
            Regex("unknown or incomplete command", RegexOption.IGNORE_CASE),
            Regex("unknown command", RegexOption.IGNORE_CASE),
            Regex("incorrect argument", RegexOption.IGNORE_CASE),
            Regex("player .* not found", RegexOption.IGNORE_CASE),
            Regex("no player was found", RegexOption.IGNORE_CASE),
            Regex("that player does not exist", RegexOption.IGNORE_CASE),
            Regex("usage:", RegexOption.IGNORE_CASE),
            Regex("you do not have permission", RegexOption.IGNORE_CASE),
            Regex("未知", RegexOption.IGNORE_CASE),
            Regex("不存在", RegexOption.IGNORE_CASE),
            Regex("不在线", RegexOption.IGNORE_CASE),
            Regex("无法", RegexOption.IGNORE_CASE),
            Regex("失败", RegexOption.IGNORE_CASE),
            Regex("参数", RegexOption.IGNORE_CASE),
            Regex("用法", RegexOption.IGNORE_CASE),
            Regex("没有权限", RegexOption.IGNORE_CASE)
        )
    }
}
