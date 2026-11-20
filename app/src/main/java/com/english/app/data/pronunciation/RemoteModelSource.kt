package com.english.app.data.pronunciation

import java.io.File

/**
 * 服务端模型来源（占位）。
 *
 * 正式产品从这里下载模型；前置验证阶段只明确声明"未实现"，
 * 由调用方决定提示方式，**不**回退到 assets 与 [AssetModelSource] 混用。
 */
class RemoteModelSource : ModelSource {

    override suspend fun obtain(targetDir: File): ModelInstall = ModelInstall.NotImplemented
}
