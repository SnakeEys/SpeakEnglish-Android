package com.english.app.data.pronunciation

/** 模型必须齐备的文件清单：与来源实现解耦，内置来源与本地校验共用。 */
object ModelFiles {

    const val ASSET_DIR = "models"
    const val VERSION_FILE = "model_version.txt"

    val REQUIRED: List<String> = listOf(
        "wav2vec2_espeak_int8.onnx",
        "silero_vad.onnx",
        "vocab.json",
        VERSION_FILE,
    )
}
