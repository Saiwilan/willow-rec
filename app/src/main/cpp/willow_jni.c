#include <jni.h>
#include <string.h>
#include "cactus.h"

// The Cactus API returns a status code and writes NUL-terminated JSON into the
// caller's buffer, so the payload length is found by scanning for the terminator.
static jbyteArray drain_out(JNIEnv *env, jbyteArray out, int written) {
    if (written < 0) {
        return NULL;
    }
    jsize capacity = (*env)->GetArrayLength(env, out);
    jbyte *src = (*env)->GetByteArrayElements(env, out, NULL);
    if (src == NULL) {
        return NULL;
    }
    jsize actual = 0;
    while (actual < capacity && ((const char *)src)[actual] != '\0') {
        actual++;
    }
    jbyteArray result = (*env)->NewByteArray(env, actual);
    if (result != NULL) {
        (*env)->SetByteArrayRegion(env, result, 0, actual, src);
    }
    (*env)->ReleaseByteArrayElements(env, out, src, JNI_ABORT);
    return result;
}

JNIEXPORT jint JNICALL
Java_com_willow_app_whisper_WhistleJni_nativeLoadModel(JNIEnv *env, jclass clazz,
                                                      jbyteArray cact) {
    (void)clazz;
    jsize n = (*env)->GetArrayLength(env, cact);
    jbyte *data = (*env)->GetByteArrayElements(env, cact, NULL);
    if (data == NULL) {
        return -1;
    }
    int rc = cactus_load((const unsigned char *)data, (unsigned long long)n);
    (*env)->ReleaseByteArrayElements(env, cact, data, JNI_ABORT);
    return rc;
}

JNIEXPORT jbyteArray JNICALL
Java_com_willow_app_whisper_WhistleJni_nativeTranscribe(JNIEnv *env, jclass clazz,
                                                       jfloatArray pcm, jint samples,
                                                       jstring language, jstring keywords,
                                                       jint word_timestamps, jbyteArray out) {
    (void)clazz;
    jfloat *samples_ptr = (*env)->GetFloatArrayElements(env, pcm, NULL);
    if (samples_ptr == NULL) {
        return NULL;
    }
    const char *lang = language ? (*env)->GetStringUTFChars(env, language, NULL) : NULL;
    const char *kw = keywords ? (*env)->GetStringUTFChars(env, keywords, NULL) : NULL;

    jsize capacity = (*env)->GetArrayLength(env, out);
    jbyte *out_ptr = (*env)->GetByteArrayElements(env, out, NULL);

    jbyteArray result = NULL;
    if (out_ptr != NULL) {
        int rc = cactus_transcribe((const float *)samples_ptr, samples, lang, kw,
                                   (int)word_timestamps, (char *)out_ptr, capacity);
        if (rc >= 0) {
            result = drain_out(env, out, rc);
        }
    }

    if (out_ptr != NULL) {
        (*env)->ReleaseByteArrayElements(env, out, out_ptr, JNI_ABORT);
    }
    if (kw) (*env)->ReleaseStringUTFChars(env, keywords, kw);
    if (lang) (*env)->ReleaseStringUTFChars(env, language, lang);
    (*env)->ReleaseFloatArrayElements(env, pcm, samples_ptr, JNI_ABORT);
    return result;
}

JNIEXPORT jbyteArray JNICALL
Java_com_willow_app_whisper_WhistleJni_nativeStreamProcess(JNIEnv *env, jclass clazz,
                                                          jfloatArray pcm, jint samples,
                                                          jstring language, jstring keywords,
                                                          jbyteArray out) {
    (void)clazz;
    jfloat *samples_ptr = (*env)->GetFloatArrayElements(env, pcm, NULL);
    if (samples_ptr == NULL) {
        return NULL;
    }
    const char *lang = language ? (*env)->GetStringUTFChars(env, language, NULL) : NULL;
    const char *kw = keywords ? (*env)->GetStringUTFChars(env, keywords, NULL) : NULL;

    jsize capacity = (*env)->GetArrayLength(env, out);
    jbyte *out_ptr = (*env)->GetByteArrayElements(env, out, NULL);

    jbyteArray result = NULL;
    if (out_ptr != NULL) {
        int rc = cactus_stream_transcribe_process((const float *)samples_ptr, samples, lang, kw,
                                                  (char *)out_ptr, capacity);
        if (rc >= 0) {
            result = drain_out(env, out, rc);
        }
    }

    if (out_ptr != NULL) {
        (*env)->ReleaseByteArrayElements(env, out, out_ptr, JNI_ABORT);
    }
    if (kw) (*env)->ReleaseStringUTFChars(env, keywords, kw);
    if (lang) (*env)->ReleaseStringUTFChars(env, language, lang);
    (*env)->ReleaseFloatArrayElements(env, pcm, samples_ptr, JNI_ABORT);
    return result;
}

JNIEXPORT jbyteArray JNICALL
Java_com_willow_app_whisper_WhistleJni_nativeStreamStop(JNIEnv *env, jclass clazz, jbyteArray out) {
    (void)clazz;
    jsize capacity = (*env)->GetArrayLength(env, out);
    jbyte *out_ptr = (*env)->GetByteArrayElements(env, out, NULL);
    jbyteArray result = NULL;
    if (out_ptr != NULL) {
        int rc = cactus_stream_transcribe_stop((char *)out_ptr, capacity);
        if (rc >= 0) {
            result = drain_out(env, out, rc);
        }
    }
    if (out_ptr != NULL) {
        (*env)->ReleaseByteArrayElements(env, out, out_ptr, JNI_ABORT);
    }
    return result;
}

JNIEXPORT void JNICALL
Java_com_willow_app_whisper_WhistleJni_nativeReset(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    cactus_reset();
}

JNIEXPORT jstring JNICALL
Java_com_willow_app_whisper_WhistleJni_nativeLastError(JNIEnv *env, jclass clazz) {
    (void)clazz;
    const char *err = cactus_last_error();
    if (err == NULL) {
        return NULL;
    }
    return (*env)->NewStringUTF(env, err);
}

JNIEXPORT void JNICALL
Java_com_willow_app_whisper_WhistleJni_nativeSetThreads(JNIEnv *env, jclass clazz, jint threads) {
    (void)env;
    (void)clazz;
    cactus_set_threads((int)threads);
}
