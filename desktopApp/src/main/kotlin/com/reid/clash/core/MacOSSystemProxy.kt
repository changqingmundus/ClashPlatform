
package com.reid.clash.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Properties
import java.util.concurrent.TimeUnit

/**
 * macOS 系統代理管理器。
 *
 * 支援：
 * 1. HTTP Proxy
 * 2. HTTPS Proxy
 * 3. SOCKS Proxy
 *
 * 功能：
 * - 自動識別實體網路服務
 * - 支援 VPN / utun 虛擬網卡
 * - 開啟前備份原始代理設定
 * - 關閉時恢復原始代理設定
 * - 設定失敗自動回滾
 * - 一次操作只請求一次 macOS 管理員授權
 * - 不保存管理員密碼
 */
object MacOSSystemProxy {

    private const val DEFAULT_PROXY_HOST = "127.0.0.1"
    private const val DEFAULT_PROXY_PORT = "7890"

    private const val COMMAND_TIMEOUT_SECONDS = 120L

    private const val BACKUP_DIRECTORY = ".myproxyclient"
    private const val BACKUP_FILE = "mac-system-proxy.properties"

    private val backupFile: File
        get() = File(
            File(System.getProperty("user.home"), BACKUP_DIRECTORY),
            BACKUP_FILE
        )

    private data class CommandResult(
        val exitCode: Int,
        val output: String
    )

    private data class ProxySettings(
        val enabled: Boolean,
        val server: String,
        val port: String
    )

    private data class NetworkService(
        val name: String,
        val device: String
    )

    private data class ProxyCommand(
        val setCommand: String,
        val stateCommand: String,
        val type: String
    )

    private val proxyCommands = listOf(
        ProxyCommand(
            "-setwebproxy",
            "-setwebproxystate",
            "web"
        ),
        ProxyCommand(
            "-setsecurewebproxy",
            "-setsecurewebproxystate",
            "secure"
        ),
        ProxyCommand(
            "-setsocksfirewallproxy",
            "-setsocksfirewallproxystate",
            "socks"
        )
    )

    /**
     * 設定或關閉 macOS 系統代理。
     */
    suspend fun setEnabled(
        enabled: Boolean,
        proxyServer: String = "127.0.0.1:7890"
    ): Result<Unit> = withContext(Dispatchers.IO) {

        try {
            if (!isMacOS()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "MacOSSystemProxy 只能在 macOS 上使用"
                    )
                )
            }

            if (enabled) {
                enableProxy(proxyServer)
            } else {
                disableProxy()
            }

        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    /**
     * 開啟系統代理。
     *
     * 所有網路服務的代理設定合併成一批命令，
     * 只呼叫一次 macOS 管理員授權。
     */
    private fun enableProxy(
        proxyServer: String
    ): Result<Unit> {

        println("[MacOSSystemProxy] ===== Enable proxy started =====")

        val parsed = parseProxyServer(proxyServer)
            ?: return Result.failure(
                IllegalArgumentException("無效的代理地址：$proxyServer")
            )

        val (host, port) = parsed

        println("[MacOSSystemProxy] Proxy target: $host:$port")

        val services = findDefaultNetworkServices()

        if (services.isEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "無法找到有效的 macOS 實體網路服務，" +
                        "請檢查 Wi-Fi 或 Ethernet 是否已連線。"
                )
            )
        }

        println(
            "[MacOSSystemProxy] Selected services: " +
                services.joinToString()
        )

        // 第一次開啟時備份原始代理設定。
        if (!backupFile.exists()) {

            println("[MacOSSystemProxy] Saving original settings...")

            val backupResult = saveOriginalSettings(services)

            if (backupResult.isFailure) {
                return backupResult
            }

        } else {
            println(
                "[MacOSSystemProxy] Existing backup found: " +
                    backupFile.absolutePath
            )
        }

        // 建立所有服務的設定命令。
        val commands = mutableListOf<List<String>>()

        for (service in services) {

            println(
                "[MacOSSystemProxy] Preparing service: $service"
            )

            for (proxy in proxyCommands) {

                // 設定代理地址和端口。
                // 最後的 off 是關閉代理認證，不是關閉代理。
                commands.add(
                    listOf(
                        proxy.setCommand,
                        service,
                        host,
                        port,
                        "off"
                    )
                )

                // 獨立開啟代理。
                commands.add(
                    listOf(
                        proxy.stateCommand,
                        service,
                        "on"
                    )
                )
            }
        }

        println(
            "[MacOSSystemProxy] Prepared ${commands.size} commands"
        )

        // 核心修改：
        // 所有命令一次交給 osascript，只請求一次管理員授權。
        val result = runNetworkSetupBatch(commands)

        if (result.exitCode != 0) {

            println(
                "[MacOSSystemProxy] Batch configuration failed. " +
                    "Starting rollback..."
            )

            val rollbackResult = restoreServices(services)

            val rollbackMessage = if (rollbackResult.isSuccess) {
                "原始代理設定已回滾。"
            } else {
                "自動回滾未完全成功，請檢查備份檔並手動恢復。" +
                    "\n${rollbackResult.exceptionOrNull()?.message}"
            }

            return Result.failure(
                IllegalStateException(
                    "設定 macOS 系統代理失敗。\n" +
                        "執行結果：${result.output}\n" +
                        rollbackMessage
                )
            )
        }

        println(
            "[MacOSSystemProxy] Proxy enabled: $host:$port, " +
                "services=${services.joinToString()}"
        )

        println("[MacOSSystemProxy] ===== Enable proxy completed =====")

        return Result.success(Unit)
    }

    /**
     * 關閉代理並恢復原始設定。
     *
     * 所有服務的恢復命令合併成一次管理員授權。
     */
    private fun disableProxy(): Result<Unit> {

        println("[MacOSSystemProxy] ===== Disable proxy started =====")

        if (!backupFile.exists()) {
            println("[MacOSSystemProxy] No proxy backup found")
            return Result.success(Unit)
        }

        val properties = Properties()

        try {
            backupFile.inputStream().use {
                properties.load(it)
            }
        } catch (e: Exception) {
            return Result.failure(
                IllegalStateException(
                    "讀取代理備份失敗：${e.message}"
                )
            )
        }

        val serviceCount = properties.getProperty(
            "service.count"
        )?.toIntOrNull() ?: 0

        if (serviceCount <= 0) {
            return Result.failure(
                IllegalStateException(
                    "代理備份中沒有有效的網路服務資料"
                )
            )
        }

        println(
            "[MacOSSystemProxy] Restoring $serviceCount network services"
        )

        val commands = mutableListOf<List<String>>()
        val warnings = mutableListOf<String>()

        for (index in 0 until serviceCount) {

            val service = properties.getProperty(
                "service.$index.name"
            ) ?: continue

            println(
                "[MacOSSystemProxy] Preparing restore: $service"
            )

            commands.addAll(
                buildRestoreCommands(
                    properties = properties,
                    index = index,
                    service = service,
                    warnings = warnings
                )
            )
        }

        if (commands.isEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "沒有可執行的代理恢復命令"
                )
            )
        }

        if (warnings.isNotEmpty()) {
            println(
                "[MacOSSystemProxy] Restore warnings: " +
                    warnings.joinToString(" | ")
            )
        }

        // 一次授權恢復所有服務。
        val result = runNetworkSetupBatch(commands)

        if (result.exitCode != 0) {
            return Result.failure(
                IllegalStateException(
                    "恢復 macOS 原始代理設定失敗。\n" +
                        "輸出：${result.output}\n" +
                        "原始備份仍然保留：${backupFile.absolutePath}"
                )
            )
        }

        if (!backupFile.delete()) {
            println(
                "[MacOSSystemProxy] Warning: unable to delete backup file"
            )
        }

        println(
            "[MacOSSystemProxy] Original proxy settings restored"
        )

        println("[MacOSSystemProxy] ===== Disable proxy completed =====")

        return Result.success(Unit)
    }

    /**
     * 保存原始代理設定。
     */
    private fun saveOriginalSettings(
        services: List<String>
    ): Result<Unit> {

        println(
            "[MacOSSystemProxy] Starting backup of original proxy settings"
        )

        val properties = Properties()

        properties.setProperty(
            "service.count",
            services.size.toString()
        )

        for ((index, service) in services.withIndex()) {

            println(
                "[MacOSSystemProxy] Backing up service: $service"
            )

            properties.setProperty(
                "service.$index.name",
                service
            )

            val web = getProxySettings("-getwebproxy", service)
                ?: return Result.failure(
                    IllegalStateException(
                        "讀取 HTTP 代理設定失敗：$service"
                    )
                )

            val secure = getProxySettings("-getsecurewebproxy", service)
                ?: return Result.failure(
                    IllegalStateException(
                        "讀取 HTTPS 代理設定失敗：$service"
                    )
                )

            val socks = getProxySettings("-getsocksfirewallproxy", service)
                ?: return Result.failure(
                    IllegalStateException(
                        "讀取 SOCKS 代理設定失敗：$service"
                    )
                )

            saveProxySettings(properties, index, "web", web)
            saveProxySettings(properties, index, "secure", secure)
            saveProxySettings(properties, index, "socks", socks)

            println(
                "[MacOSSystemProxy] Service backup completed: $service"
            )
        }

        return try {

            backupFile.parentFile?.mkdirs()

            backupFile.outputStream().use {
                properties.store(
                    it,
                    "MyProxyClient macOS proxy backup"
                )
            }

            println(
                "[MacOSSystemProxy] Backup saved: ${backupFile.absolutePath}"
            )

            Result.success(Unit)

        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "保存代理備份失敗：${e.message}"
                )
            )
        }
    }

    private fun saveProxySettings(
        properties: Properties,
        index: Int,
        type: String,
        settings: ProxySettings
    ) {

        val prefix = "service.$index.$type."

        properties.setProperty(
            prefix + "enabled",
            settings.enabled.toString()
        )

        properties.setProperty(
            prefix + "server",
            settings.server
        )

        properties.setProperty(
            prefix + "port",
            settings.port
        )
    }

    /**
     * 讀取指定網路服務的代理設定。
     *
     * 使用水平空白，避免正則表達式跨行匹配。
     */
    private fun getProxySettings(
        command: String,
        service: String
    ): ProxySettings? {

        println(
            "[MacOSSystemProxy] Reading proxy settings: $command $service"
        )

        val result = runNetworkSetup(
            listOf(command, service)
        )

        if (result.exitCode != 0) {
            println(
                "[MacOSSystemProxy] Read proxy failed: " +
                    "$service, command=$command, output=${result.output}"
            )
            return null
        }

        val output = result.output

        val enabled = Regex(
            """(?im)^[ \t]*Enabled[ \t]*:[ \t]*(Yes|No)[ \t]*$"""
        ).find(output)
            ?.groupValues
            ?.getOrNull(1)
            ?.equals("Yes", ignoreCase = true)
            ?: return null

        val server = Regex(
            """(?im)^[ \t]*Server[ \t]*:[ \t]*([^\r\n]*)"""
        ).find(output)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()

        val port = Regex(
            """(?im)^[ \t]*Port[ \t]*:[ \t]*([^\r\n]*)"""
        ).find(output)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()

        println(
            "[MacOSSystemProxy] Read completed: " +
                "$command, enabled=$enabled, server='$server', port='$port'"
        )

        return ProxySettings(
            enabled = enabled,
            server = server,
            port = port
        )
    }

    /**
     * 建立一個網路服務的原始代理恢復命令。
     */
    private fun buildRestoreCommands(
        properties: Properties,
        index: Int,
        service: String,
        warnings: MutableList<String>
    ): List<List<String>> {

        val commands = mutableListOf<List<String>>()

        for (proxy in proxyCommands) {

            val prefix = "service.$index.${proxy.type}."

            val originalEnabled = properties.getProperty(
                prefix + "enabled",
                "false"
            ).toBoolean()

            val server = properties.getProperty(
                prefix + "server",
                ""
            ).trim()

            val port = properties.getProperty(
                prefix + "port",
                ""
            ).trim()

            val portNumber = port.toIntOrNull()

            val hasValidEndpoint = server.isNotBlank() &&
                portNumber != null &&
                portNumber in 1..65535 &&
                !server.startsWith("Port:", ignoreCase = true)

            val shouldEnable = originalEnabled && hasValidEndpoint

            if (originalEnabled && !hasValidEndpoint) {
                warnings.add(
                    "$service (${proxy.type}): 原始代理已啟用，" +
                        "但備份中的 Server / Port 無效，將恢復為關閉狀態"
                )
            }

            // macOS 設定命令要求提供地址與端口。
            // 無效時使用佔位值，但保持代理關閉。
            val restoreHost = if (hasValidEndpoint) {
                server
            } else {
                DEFAULT_PROXY_HOST
            }

            val restorePort = if (hasValidEndpoint) {
                port
            } else {
                DEFAULT_PROXY_PORT
            }

            // 恢復代理地址。
            // off 代表關閉代理認證。
            commands.add(
                listOf(
                    proxy.setCommand,
                    service,
                    restoreHost,
                    restorePort,
                    "off"
                )
            )

            // 恢復原始啟用狀態。
            commands.add(
                listOf(
                    proxy.stateCommand,
                    service,
                    if (shouldEnable) "on" else "off"
                )
            )
        }

        return commands
    }

    /**
     * 恢復已經修改過的服務。
     *
     * 回滾也只請求一次管理員授權。
     */
    private fun restoreServices(
        services: List<String>
    ): Result<Unit> {

        if (!backupFile.exists()) {
            return Result.success(Unit)
        }

        val properties = Properties()

        try {
            backupFile.inputStream().use {
                properties.load(it)
            }
        } catch (e: Exception) {
            return Result.failure(
                IllegalStateException(
                    "讀取回滾備份失敗：${e.message}"
                )
            )
        }

        val serviceCount = properties.getProperty(
            "service.count",
            "0"
        ).toIntOrNull() ?: 0

        val commands = mutableListOf<List<String>>()
        val warnings = mutableListOf<String>()

        for (index in 0 until serviceCount) {

            val service = properties.getProperty(
                "service.$index.name"
            ) ?: continue

            if (service in services) {
                commands.addAll(
                    buildRestoreCommands(
                        properties,
                        index,
                        service,
                        warnings
                    )
                )
            }
        }

        if (commands.isEmpty()) {
            return Result.failure(
                IllegalStateException("沒有可執行的回滾命令")
            )
        }

        val result = runNetworkSetupBatch(commands)

        if (result.exitCode != 0) {
            println(
                "[MacOSSystemProxy] Rollback failed: ${result.output}"
            )

            return Result.failure(
                IllegalStateException(result.output)
            )
        }

        if (!backupFile.delete()) {
            println(
                "[MacOSSystemProxy] Warning: unable to delete backup after rollback"
            )
        }

        println("[MacOSSystemProxy] Rollback completed")

        return Result.success(Unit)
    }

    /**
     * 查找目前可用的 macOS 實體網路服務。
     *
     * 不依賴預設路由必須是 en0 / en1。
     * 如果預設路由是 utun 虛擬網卡，
     * 會繼續檢查所有實體網路服務。
     */
    private fun findDefaultNetworkServices(): List<String> {

        val routeResult = runCommand(
            listOf(
                "/sbin/route",
                "-n",
                "get",
                "default"
            )
        )

        val defaultInterface = Regex(
            """(?m)^[ \t]*interface:[ \t]*(\S+)"""
        ).find(routeResult.output)
            ?.groupValues
            ?.getOrNull(1)

        val orderResult = runNetworkSetup(
            listOf("-listnetworkserviceorder")
        )

        if (orderResult.exitCode != 0) {
            println(
                "[MacOSSystemProxy] Cannot list service order: " +
                    orderResult.output
            )
            return emptyList()
        }

        val allServices = mutableListOf<NetworkService>()

        var currentService: String? = null

        for (line in orderResult.output.lines()) {

            val serviceMatch = Regex(
                """^\((\d+)\)\s+(.+)$"""
            ).find(line.trim())

            if (serviceMatch != null) {
                currentService = serviceMatch.groupValues[2]
                    .trim()
                    .removeSuffix("*")
                    .trim()
                continue
            }

            val deviceMatch = Regex(
                """Device:\s*([^,)]+)"""
            ).find(line)

            if (deviceMatch != null && currentService != null) {

                val device = deviceMatch.groupValues[1].trim()

                allServices.add(
                    NetworkService(
                        name = currentService,
                        device = device
                    )
                )

                currentService = null
            }
        }

        println(
            "[MacOSSystemProxy] Default interface=$defaultInterface"
        )

        for (service in allServices) {
            println(
                "[MacOSSystemProxy] Service mapping: " +
                    "${service.name} -> ${service.device}"
            )
        }

        // 優先檢查預設路由對應的實體網路服務。
        if (!defaultInterface.isNullOrBlank()) {

            val defaultServices = allServices.filter {
                it.device == defaultInterface &&
                    it.device.matches(Regex("""en\d+"""))
            }

            for (service in defaultServices) {
                if (hasValidIPv4(service.name)) {
                    println(
                        "[MacOSSystemProxy] Using default service: " +
                            "${service.name} (${service.device})"
                    )
                    return listOf(service.name)
                }
            }
        }

        // 預設路由是 utun 或其他虛擬網卡時，
        // 搜尋所有實體網卡。
        val physicalServices = allServices.filter {
            it.device.matches(Regex("""en\d+"""))
        }

        val activeServices = mutableListOf<String>()

        for (service in physicalServices) {

            if (hasValidIPv4(service.name)) {

                activeServices.add(service.name)

                println(
                    "[MacOSSystemProxy] Active physical network: " +
                        "${service.name}, device=${service.device}"
                )
            }
        }

        if (activeServices.isNotEmpty()) {
            println(
                "[MacOSSystemProxy] Selected physical services: " +
                    activeServices.joinToString()
            )
            return activeServices
        }

        println(
            "[MacOSSystemProxy] Service mapping unavailable, " +
                "trying listallnetworkservices fallback"
        )

        val fallbackServices = findServicesByIPv4()

        println(
            "[MacOSSystemProxy] Fallback services: " +
                fallbackServices.joinToString()
        )

        return fallbackServices
    }

    /**
     * 檢查指定網路服務是否具有有效 IPv4 地址。
     */
    private fun hasValidIPv4(
        service: String
    ): Boolean {

        val result = runNetworkSetup(
            listOf("-getinfo", service)
        )

        if (result.exitCode != 0) {
            println(
                "[MacOSSystemProxy] getinfo failed: " +
                    "$service, ${result.output}"
            )
            return false
        }

        val ipAddress = Regex(
            """(?im)^[ \t]*IP address:[ \t]*(\S+)"""
        ).find(result.output)
            ?.groupValues
            ?.getOrNull(1)
            ?: return false

        val valid = ipAddress != "0.0.0.0" &&
            ipAddress != "127.0.0.1" &&
            !ipAddress.startsWith("169.254.")

        println(
            "[MacOSSystemProxy] Service IP: " +
                "$service = $ipAddress, valid=$valid"
        )

        return valid
    }

    /**
     * 備用方式：直接遍歷所有網路服務。
     */
    private fun findServicesByIPv4(): List<String> {

        val result = runNetworkSetup(
            listOf("-listallnetworkservices")
        )

        if (result.exitCode != 0) {
            return emptyList()
        }

        val services = result.output.lines()
            .drop(1)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .filter { !it.startsWith("*") }

        val activeServices = mutableListOf<String>()

        for (service in services) {

            if (
                service.equals("Surge", ignoreCase = true) ||
                service.equals("Shadowrocket", ignoreCase = true)
            ) {
                continue
            }

            if (hasValidIPv4(service)) {
                activeServices.add(service)
            }
        }

        return activeServices
    }

    /**
     * 執行 networksetup。
     *
     * 讀取操作：直接執行。
     * 修改操作：使用批次管理員授權。
     */
    private fun runNetworkSetup(
        args: List<String>
    ): CommandResult {

        val command = listOf("/usr/sbin/networksetup") + args

        val requiresAdmin = args.firstOrNull()
            ?.startsWith("-set") == true

        return if (requiresAdmin) {
            runNetworkSetupBatch(listOf(args))
        } else {
            runCommand(command)
        }
    }

    /**
     * 批次執行多條 networksetup 命令。
     *
     * 重要：
     * - 整個批次只呼叫一次 osascript。
     * - macOS 只需要彈出一次管理員授權視窗。
     * - 使用 && 連接命令。
     * - 前一條命令失敗時，不再執行後續命令。
     */
    private fun runNetworkSetupBatch(
        commands: List<List<String>>
    ): CommandResult {

        if (commands.isEmpty()) {
            return CommandResult(
                exitCode = 0,
                output = ""
            )
        }

        val shellCommands = commands.map { args ->

            val command = listOf("/usr/sbin/networksetup") + args

            command.joinToString(" ") {
                shellQuote(it)
            }
        }

        val shellCommand = shellCommands.joinToString(" && ")

        println(
            "[MacOSSystemProxy] ===== Batch execution started ====="
        )

        println(
            "[MacOSSystemProxy] Batch command count: ${commands.size}"
        )

        for ((index, args) in commands.withIndex()) {
            println(
                "[MacOSSystemProxy] Batch ${index + 1}: " +
                    args.joinToString(" ")
            )
        }

        println(
            "[MacOSSystemProxy] Requesting one administrator authorization"
        )

        val result = runCommandWithAdmin(shellCommand)

        if (result.exitCode == 0) {
            println(
                "[MacOSSystemProxy] Batch execution completed successfully"
            )
        } else {
            println(
                "[MacOSSystemProxy] Batch execution failed: ${result.output}"
            )
        }

        println(
            "[MacOSSystemProxy] ===== Batch execution finished ====="
        )

        return result
    }

    /**
     * 使用 macOS 原生管理員授權視窗執行整批命令。
     *
     * 不需要自行取得或保存密碼。
     * 密碼輸入由 macOS 系統負責。
     */
    private fun runCommandWithAdmin(
        shellCommand: String
    ): CommandResult {

        val escapedCommand = shellCommand
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")

        val appleScript =
            "do shell script \"$escapedCommand\" with administrator privileges"

        println(
            "[MacOSSystemProxy] Requesting macOS administrator authorization"
        )

        return runCommand(
            listOf(
                "/usr/bin/osascript",
                "-e",
                appleScript
            )
        )
    }

    /**
     * Shell 單引號安全轉義。
     */
    private fun shellQuote(
        value: String
    ): String {

        return "'" + value.replace(
            "'",
            "'\\''"
        ) + "'"
    }

    /**
     * 執行系統命令。
     */
    private fun runCommand(
        command: List<String>
    ): CommandResult {

        val commandText = command.joinToString(" ")
        val startTime = System.currentTimeMillis()

        println(
            "[MacOSSystemProxy] Executing: $commandText"
        )

        var process: Process? = null
        var tempOutputFile: File? = null

        return try {

            val outputFile = File.createTempFile(
                "myproxyclient-command-",
                ".log"
            )

            tempOutputFile = outputFile

            process = ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(outputFile)
                .start()

            val completed = process.waitFor(
                COMMAND_TIMEOUT_SECONDS,
                TimeUnit.SECONDS
            )

            if (!completed) {

                println(
                    "[MacOSSystemProxy] COMMAND TIMEOUT: $commandText"
                )

                process.destroyForcibly()

                process.waitFor(2, TimeUnit.SECONDS)

                val output = if (outputFile.exists()) {
                    outputFile.readText()
                } else {
                    ""
                }

                return CommandResult(
                    exitCode = -1,
                    output = "Command timed out after " +
                        "$COMMAND_TIMEOUT_SECONDS seconds.\n$output"
                )
            }

            val exitCode = process.exitValue()

            val output = if (outputFile.exists()) {
                outputFile.readText().trim()
            } else {
                ""
            }

            val elapsed = System.currentTimeMillis() - startTime

            println(
                "[MacOSSystemProxy] Command completed: " +
                    "$commandText, exitCode=$exitCode, time=${elapsed}ms"
            )

            if (output.isNotBlank()) {
                println(
                    "[MacOSSystemProxy] Command output: $output"
                )
            }

            // 特別識別 AppleScript 使用者取消授權。
            if (
                exitCode != 0 &&
                output.contains("User cancelled", ignoreCase = true)
            ) {
                println(
                    "[MacOSSystemProxy] Administrator authorization cancelled by user"
                )
            }

            CommandResult(
                exitCode = exitCode,
                output = output
            )

        } catch (e: InterruptedException) {

            process?.destroyForcibly()

            Thread.currentThread().interrupt()

            println(
                "[MacOSSystemProxy] Command interrupted: $commandText"
            )

            CommandResult(
                exitCode = -1,
                output = "Command interrupted: ${e.message}"
            )

        } catch (e: Exception) {

            process?.destroyForcibly()

            println(
                "[MacOSSystemProxy] Command exception: " +
                    "$commandText, ${e.message}"
            )

            CommandResult(
                exitCode = -1,
                output = e.message ?: "Unknown command error"
            )

        } finally {

            try {
                tempOutputFile?.delete()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * 解析代理地址。
     *
     * 支援：
     * 127.0.0.1:7890
     * localhost:7890
     */
    private fun parseProxyServer(
        proxyServer: String
    ): Pair<String, String>? {

        val value = proxyServer.trim()

        val separator = value.lastIndexOf(':')

        if (
            separator <= 0 ||
            separator >= value.length - 1
        ) {
            return null
        }

        val host = value.substring(
            0,
            separator
        ).trim()

        val port = value.substring(
            separator + 1
        ).trim()

        if (host.isBlank()) return null

        val portNumber = port.toIntOrNull()
            ?: return null

        if (portNumber !in 1..65535) return null

        return host to port
    }

    private fun isMacOS(): Boolean {

        return System.getProperty("os.name")
            .lowercase()
            .contains("mac")
    }
}
