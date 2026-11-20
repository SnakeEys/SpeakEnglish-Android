package com.english.app.domain.pronunciation

/**
 * 评测链路常量，全部来自 `resources/scripts/pipeline.py`（参考实现），
 * 修改前必须同步核对，否则端侧结果会与基准漂移。
 */
object PronunciationConstants {

    const val SAMPLE_RATE = 16_000

    /** wav2vec2 约 20 ms/帧；silero-vad 帧长 512 样本（32 ms）。 */
    const val VAD_FRAME_SAMPLES = 512
    const val VAD_CONTEXT_SAMPLES = 64
    const val VAD_FRAME_SECONDS = 0.032
    const val VAD_THRESHOLD = 0.5f

    /** 首尾各留 200 ms 余量，避免裁掉音素起止。 */
    const val VAD_PAD_SAMPLES = 3200

    /** 有效语音下限：低于该时长直接判无效，不做打分。 */
    const val MIN_SPEECH_SECONDS = 0.15

    /** vocab.json 中 `<pad>` 的下标即 CTC blank。 */
    const val CTC_BLANK = 0

    /** GOP 阈值（由 speechocean762 校准）。 */
    const val GOP_OK = -2.2
    const val GOP_OKISH = -4.5

    /** 0–100 线性映射区间。 */
    const val GOP_MIN = -4.0
    const val GOP_MAX = 0.0

    /** 对齐后没分到任何帧的音素按此 GOP 记分。 */
    const val EMPTY_FRAMES_GOP = -4.0

    /** DP 中音素状态的每帧时长惩罚（秒级先验，远小于正常后验差）。 */
    const val PHONE_EPS = 1e-3

    /** DP 的负无穷；判断"不可达"用其一半。 */
    const val NEG = -1e18
}
