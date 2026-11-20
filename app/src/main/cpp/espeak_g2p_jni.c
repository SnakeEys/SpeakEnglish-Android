/*
 * eSpeak-NG 的 JNI 桥：只做四件事——加载数据目录、选择语音、取音素、释放字符串。
 *
 * 使用 eSpeak-NG 的 legacy API（espeak_Initialize / espeak_TextToPhonemes），
 * 与 resources/scripts/build_lexicon.py 走的 phonemizer 路径输出的音素一致：
 * phonememode = IPA(0x02) | 分隔符 '_'(0x5F << 8)。
 */
#include <jni.h>
#include <stddef.h>
#include <android/log.h>
#include <espeak-ng/espeak_ng.h>
#include <espeak-ng/speak_lib.h>

#define TAG "EspeakBridge"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

/** 与 build_lexicon.py 一致：IPA 输出 + '_' 作为音素分隔符。 */
static const int PHONEME_MODE = 0x0002 | (0x5F << 8);

JNIEXPORT jint JNICALL
Java_com_english_app_data_pronunciation_EspeakBridge_initialize(
        JNIEnv *env, jobject thiz, jstring data_parent_dir) {
    const char *dir = (*env)->GetStringUTFChars(env, data_parent_dir, NULL);
    if (dir == NULL) {
        return -1;
    }

    espeak_ng_InitializePath(dir);
    int rate = espeak_Initialize(AUDIO_OUTPUT_SYNCHRONOUS, 0, dir, 0);
    if (rate < 0) {
        /* 部分构建把 path 解释为 espeak-ng-data 的父目录之外的位置，
           退回使用 espeak_ng_InitializePath 设定的全局路径。 */
        rate = espeak_Initialize(AUDIO_OUTPUT_SYNCHRONOUS, 0, NULL, 0);
    }

    LOGI("initialize(%s) -> %d", dir, rate);
    (*env)->ReleaseStringUTFChars(env, data_parent_dir, dir);
    return (jint) rate;
}

JNIEXPORT jint JNICALL
Java_com_english_app_data_pronunciation_EspeakBridge_setVoice(
        JNIEnv *env, jobject thiz, jstring voice_name) {
    const char *voice = (*env)->GetStringUTFChars(env, voice_name, NULL);
    if (voice == NULL) {
        return -1;
    }
    espeak_ERROR rc = espeak_SetVoiceByName(voice);
    (*env)->ReleaseStringUTFChars(env, voice_name, voice);
    return (jint) rc;
}

JNIEXPORT jstring JNICALL
Java_com_english_app_data_pronunciation_EspeakBridge_textToPhonemes(
        JNIEnv *env, jobject thiz, jstring text) {
    const char *input = (*env)->GetStringUTFChars(env, text, NULL);
    if (input == NULL) {
        return NULL;
    }
    const void *cursor = input;
    const char *phonemes = espeak_TextToPhonemes(&cursor, espeakCHARS_UTF8, PHONEME_MODE);
    jstring result = phonemes != NULL ? (*env)->NewStringUTF(env, phonemes) : NULL;
    (*env)->ReleaseStringUTFChars(env, text, input);
    return result;
}
