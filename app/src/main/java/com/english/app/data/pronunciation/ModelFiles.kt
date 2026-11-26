package com.english.app.data.pronunciation

/** 模型必须齐备的文件清单：与来源实现解耦，内置来源与本地校验共用。 */
object ModelFiles {

    const val ASSET_DIR = "models"
    const val VERSION_FILE = "model_version.txt"

    /** 模型包内必须存在的文件；版本文件单独下发，由下载通道在解压后写入。 */
    val PAYLOAD: List<String> = listOf(
        "wav2vec2_espeak_int8.onnx",
        "silero_vad.onnx",
        "vocab.json",
    )

    val REQUIRED: List<String> = PAYLOAD + VERSION_FILE
}
