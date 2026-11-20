package com.english.app.domain.pronunciation

/** GOP → 0–100 分与三档评级，与 `pipeline.py::_gop_to_100` 及判定阈值一致。 */
object PhoneScorer {

    fun to100(gop: Double): Double {
        val v = (gop - PronunciationConstants.GOP_MIN) /
            (PronunciationConstants.GOP_MAX - PronunciationConstants.GOP_MIN) * 100.0
        return v.coerceIn(0.0, 100.0)
    }

    fun score(gop: Double): Int = HalfEven.roundInt(to100(gop))

    fun label(gop: Double): String = when {
        gop >= PronunciationConstants.GOP_OK -> "correct"
        gop >= PronunciationConstants.GOP_OKISH -> "ok-ish"
        else -> "wrong"
    }
}
