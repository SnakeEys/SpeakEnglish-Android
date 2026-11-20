package com.english.app.data.pronunciation

import java.io.File

/**
 * 只读资产来源，便于把模型搬迁逻辑与 `AssetManager` 解耦：运行时用
 * [AndroidAssetProvider]，JVM 单元测试用临时目录实现。
 */
interface AssetProvider {

    fun list(dir: String): List<String>

    fun readText(path: String): String

    /** 流式复制；返回时目标文件已落盘完整。 */
    fun copyTo(path: String, target: File)
}
