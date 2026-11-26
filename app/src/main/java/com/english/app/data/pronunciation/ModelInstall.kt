package com.english.app.data.pronunciation

import java.io.File

/** 模型搬迁结果。失败用具体类型表达，不使用 `null` 或空字符串。 */
sealed interface ModelInstall {

    /** 目标目录已具备该版本模型，可直接加载。 */
    data class Ready(val dir: File, val version: String) : ModelInstall

    /** 来源缺少必需文件，目标目录未被写入。 */
    data class Missing(val missing: List<String>) : ModelInstall

    /** 拷贝/校验失败；已清理本次写入的半成品。 */
    data class Failed(val message: String) : ModelInstall

    /** 来源尚未实现（服务端下载）。 */
    data object NotImplemented : ModelInstall

    /** 正在下载：目标目录尚未写入，下载完成后需重新 obtain。 */
    data object Downloading : ModelInstall
}
