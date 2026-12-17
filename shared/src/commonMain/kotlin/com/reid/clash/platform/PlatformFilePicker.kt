package com.reid.clash.platform

/**
 * 跨平台 YAML 文件选择器。
 *
 * 返回所选文件的完整路径。
 */
expect suspend fun pickYamlFileFromSystem(
    dialogTitle: String
): String?