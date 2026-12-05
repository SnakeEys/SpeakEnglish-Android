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
#include <stdio.h>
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

/* ---------- 单词发音离线兜底：eSpeak 合成 PCM 到 WAV ---------- */

static FILE *g_synth_out = NULL;
static long g_synth_samples = 0;

static void synth_write_sample(short sample) {
    if (g_synth_out == NULL) return;
    unsigned char bytes[2];
    bytes[0] = (unsigned char) (sample & 0xFF);
    bytes[1] = (unsigned char) ((sample >> 8) & 0xFF);
    if (fwrite(bytes, 1, 2, g_synth_out) == 2) {
        g_synth_samples++;
    }
}

static void synth_voiced(short sample) {
    synth_write_sample(sample);
}

static void synth_unvoiced(short sample) {
    synth_write_sample(sample);
}

static void put_le32(unsigned char *dst, unsigned int value) {
    dst[0] = (unsigned char) (value & 0xFF);
    dst[1] = (unsigned char) ((value >> 8) & 0xFF);
    dst[2] = (unsigned char) ((value >> 16) & 0xFF);
    dst[3] = (unsigned char) ((value >> 24) & 0xFF);
}

static void put_le16(unsigned char *dst, unsigned int value) {
    dst[0] = (unsigned char) (value & 0xFF);
    dst[1] = (unsigned char) ((value >> 8) & 0xFF);
}

/**
 * 用 eSpeak-NG 的输出钩子捕获 PCM，写成 16-bit 单声道 WAV。
 * 返回 0 成功；负数为失败码（-1 参数、-2 语音、-3 文件）。
 * 调用方必须与 textToPhonemes 串行（Kotlin 侧共用 ESPEAK_LOCK）。
 */
JNIEXPORT jint JNICALL
Java_com_english_app_data_pronunciation_EspeakBridge_synthesizeToFile(
        JNIEnv *env, jobject thiz, jstring text, jstring voice, jstring path) {
    const char *text_chars = (*env)->GetStringUTFChars(env, text, NULL);
    if (text_chars == NULL) return -1;
    const char *voice_chars = (*env)->GetStringUTFChars(env, voice, NULL);
    if (voice_chars == NULL) {
        (*env)->ReleaseStringUTFChars(env, text, text_chars);
        return -1;
    }
    const char *path_chars = (*env)->GetStringUTFChars(env, path, NULL);
    if (path_chars == NULL) {
        (*env)->ReleaseStringUTFChars(env, text, text_chars);
        (*env)->ReleaseStringUTFChars(env, voice, voice_chars);
        return -1;
    }

    if (espeak_SetVoiceByName(voice_chars) != EE_OK) {
        (*env)->ReleaseStringUTFChars(env, text, text_chars);
        (*env)->ReleaseStringUTFChars(env, voice, voice_chars);
        (*env)->ReleaseStringUTFChars(env, path, path_chars);
        return -2;
    }

    FILE *file = fopen(path_chars, "wb");
    if (file == NULL) {
        (*env)->ReleaseStringUTFChars(env, text, text_chars);
        (*env)->ReleaseStringUTFChars(env, voice, voice_chars);
        (*env)->ReleaseStringUTFChars(env, path, path_chars);
        return -3;
    }

    espeak_ng_OUTPUT_HOOKS hooks;
    memset(&hooks, 0, sizeof(hooks));
    hooks.outputVoiced = synth_voiced;
    hooks.outputUnvoiced = synth_unvoiced;
    espeak_ng_SetOutputHooks(&hooks);

    unsigned char header[44];
    memset(header, 0, sizeof(header));
    fwrite(header, 1, sizeof(header), file);
    g_synth_out = file;
    g_synth_samples = 0;

    int rate = espeak_ng_GetSampleRate();
    if (rate <= 0) rate = 22050;

    espeak_Synth(text_chars, strlen(text_chars) + 1, 0, POS_CHARACTER, 0,
                 espeakCHARS_UTF8, NULL, NULL);
    espeak_Synchronize();

    long samples = g_synth_samples;
    g_synth_out = NULL;
    espeak_ng_SetOutputHooks(NULL);

    unsigned int data_bytes = (unsigned int) (samples * 2);
    put_le32(header + 0, 0x46464952);          /* "RIFF" */
    put_le32(header + 4, 36 + data_bytes);
    put_le32(header + 8, 0x45564157);          /* "WAVE" */
    put_le32(header + 12, 0x20746D66);         /* "fmt " */
    put_le32(header + 16, 16);
    put_le16(header + 20, 1);                  /* PCM */
    put_le16(header + 22, 1);                  /* mono */
    put_le32(header + 24, (unsigned int) rate);
    put_le32(header + 28, (unsigned int) (rate * 2));
    put_le16(header + 32, 2);
    put_le16(header + 34, 16);
    put_le32(header + 36, 0x61746164);         /* "data" */
    put_le32(header + 40, data_bytes);

    int ok = 0;
    if (fseek(file, 0, SEEK_SET) != 0) ok = -4;
    if (ok == 0 && fwrite(header, 1, sizeof(header), file) != sizeof(header)) ok = -4;
    if (fclose(file) != 0 && ok == 0) ok = -4;

    (*env)->ReleaseStringUTFChars(env, text, text_chars);
    (*env)->ReleaseStringUTFChars(env, voice, voice_chars);
    (*env)->ReleaseStringUTFChars(env, path, path_chars);
    if (ok == 0 && samples <= 0) ok = -5;
    return ok;
}
