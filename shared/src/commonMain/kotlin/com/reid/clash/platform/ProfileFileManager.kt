package com.reid.clash.platform

/**
 * 配置文件信息。
 *
 * commonMain 不使用 java.io.File。
 */
data class ProfileFileInfo(
    val name: String,
    val filePath: String,
    val lastModified: Long
)

/**
 * 配置文件管理接口。
 *
 * 具体文件操作由各平台 actual 实现。
 */
expect object ProfileFileManager {

    /**
     * 获取 corecfg/profiles 中的配置文件。
     */
    fun listProfiles(): List<ProfileFileInfo>

    /**
     * 导入本地配置文件。
     *
     * sourcePath：外部文件路径。
     */
    fun importLocal(sourcePath: String): ProfileFileInfo

    /**
     * 下载远程配置文件。
     */
    suspend fun downloadRemote(
        name: String,
        url: String
    ): ProfileFileInfo

    /**
     * 激活配置文件，将其复制到 corecfg/config.yaml。
     */
    fun activateProfile(filePath: String)

    /**
     * 删除配置文件。
     */
    fun deleteProfile(filePath: String)

    /**
     * 删除当前生效的 config.yaml。
     */
    fun deleteActiveConfig()

    /**
     * 读取 YAML 文件。
     */
    fun readText(filePath: String): String

    /**
     * 读取当前生效的 corecfg/config.yaml。
     */
    fun readActiveConfig(): String

    fun readProxySelections(): String
    fun writeProxySelections(content: String)

    /**
     * 保存 YAML 文件。
     */
    fun writeText(
        filePath: String,
        content: String
    )

    /**
     * 重命名配置文件，或者使用另一个本地文件替换配置。
     */
    fun updateProfile(
        oldPath: String,
        newName: String,
        replacementPath: String?
    ): ProfileFileInfo
}