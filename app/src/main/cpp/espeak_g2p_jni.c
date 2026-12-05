/*
 * eSpeak-NG 的 JNI 桥：只做四件事——加载数据目录、选择语音、取音素、释放字符串。
 *
 * 使用 eSpeak-NG 的 legacy API（espeak_Initialize / espeak_TextToPhonemes），
 * 与 resources/scripts/build_lexicon.py 走的 phonemizer 路径输出的音素一致：
 * phonememode = IPA(0x02) | 分隔符 '_'(0x5F << 8)。
 */
#include <jni.h>
#include <stddef.h>
#include <stdlib.h>
#include <string.h>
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

/**
 * espeak_TextToPhonemes 每次只处理到句子/逗号/分号/冒号等标点为止并推进 cursor，
 * 所以必须循环到返回 NULL，否则含数字/日期/标点的词会只剩第一段音素。
 * 各段以 '_' 连接（与 PHONEME_MODE 的分隔符一致），Kotlin 侧再统一切分。
 */
JNIEXPORT jstring JNICALL
Java_com_english_app_data_pronunciation_EspeakBridge_textToPhonemes(
        JNIEnv *env, jobject thiz, jstring text) {
    const char *input = (*env)->GetStringUTFChars(env, text, NULL);
    if (input == NULL) {
        return NULL;
    }

    char *out = NULL;
    size_t out_len = 0;
    size_t out_cap = 0;
    int segments = 0;
    const void *cursor = input;
    while (cursor != NULL) {
        const void *before = cursor;
        const char *chunk = espeak_TextToPhonemes(&cursor, espeakCHARS_UTF8, PHONEME_MODE);
        if (chunk == NULL) {
            break;
        }
        size_t chunk_len = strlen(chunk);
        if (chunk_len > 0) {
            size_t needed = out_len + chunk_len + 2;
            if (needed > out_cap) {
                size_t next_cap = out_cap == 0 ? (needed * 2) : out_cap;
                while (next_cap < needed) {
                    next_cap *= 2;
                }
                char *grown = realloc(out, next_cap);
                if (grown == NULL) {
                    free(out);
                    (*env)->ReleaseStringUTFChars(env, text, input);
                    return NULL;
                }
                out = grown;
                out_cap = next_cap;
            }
            if (segments > 0) {
                out[out_len++] = '_';
            }
            memcpy(out + out_len, chunk, chunk_len);
            out_len += chunk_len;
            out[out_len] = '\0';
            segments++;
        }
        /* 防死循环：cursor 未推进说明已耗尽或数据异常。 */
        if (cursor == before) {
            break;
        }
    }

    jstring result = NULL;
    if (out != NULL) {
        result = (*env)->NewStringUTF(env, out);
        free(out);
    }
    (*env)->ReleaseStringUTFChars(env, text, input);
    return result;
}
