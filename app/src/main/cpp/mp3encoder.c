// Small bridge between My Music (Java) and the LAME MP3 encoder.
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include "lame.h"

#define FN(name) Java_com_mymusic_app_Mp3Encoder_##name

static char *dup_str(JNIEnv *env, jstring s) {
    if (s == NULL) return NULL;
    const char *c = (*env)->GetStringUTFChars(env, s, NULL);
    char *out = strdup(c);
    (*env)->ReleaseStringUTFChars(env, s, c);
    return out;
}

JNIEXPORT jlong JNICALL FN(nativeInit)(JNIEnv *env, jclass cls, jint sampleRate, jint channels, jint kbps,
                                       jstring title, jstring artist, jstring album, jstring genre, jbyteArray cover) {
    lame_global_flags *gf = lame_init();
    if (gf == NULL) return 0;
    lame_set_in_samplerate(gf, sampleRate);
    lame_set_num_channels(gf, channels);
    lame_set_out_samplerate(gf, sampleRate >= 32000 ? sampleRate : 44100);
    lame_set_brate(gf, kbps);
    lame_set_mode(gf, channels == 1 ? MONO : JOINT_STEREO);
    lame_set_quality(gf, 2);
    id3tag_init(gf);
    id3tag_v2_only(gf);
    id3tag_set_pad(gf, 128);
    char *t = dup_str(env, title), *a = dup_str(env, artist), *al = dup_str(env, album), *g = dup_str(env, genre);
    if (t) id3tag_set_title(gf, t);
    if (a) id3tag_set_artist(gf, a);
    if (al) id3tag_set_album(gf, al);
    if (g) id3tag_set_genre(gf, g);
    free(t); free(a); free(al); free(g);
    // LAME only has room for a 128 KB picture and doesn't check: a bigger one overwrites memory and crashes the app.
    // So a picture that's too big is simply left out (the Java side already makes it small).
    if (cover != NULL && (*env)->GetArrayLength(env, cover) <= LAME_MAXALBUMART - 16 * 1024) {
        jsize n = (*env)->GetArrayLength(env, cover);
        jbyte *b = (*env)->GetByteArrayElements(env, cover, NULL);
        id3tag_set_albumart(gf, (const char *) b, (size_t) n);
        (*env)->ReleaseByteArrayElements(env, cover, b, JNI_ABORT);
    }
    if (lame_init_params(gf) < 0) { lame_close(gf); return 0; }
    return (jlong) (intptr_t) gf;
}

// pcm = 16-bit samples, interleaved when stereo. Returns bytes written to out, or < 0 on error.
JNIEXPORT jint JNICALL FN(nativeEncode)(JNIEnv *env, jclass cls, jlong h, jshortArray pcm, jint samplesPerChannel,
                                        jint channels, jbyteArray out) {
    lame_global_flags *gf = (lame_global_flags *) (intptr_t) h;
    jshort *in = (*env)->GetShortArrayElements(env, pcm, NULL);
    jsize outLen = (*env)->GetArrayLength(env, out);
    jbyte *o = (*env)->GetByteArrayElements(env, out, NULL);
    int r;
    if (channels == 2) r = lame_encode_buffer_interleaved(gf, in, samplesPerChannel, (unsigned char *) o, outLen);
    else r = lame_encode_buffer(gf, in, in, samplesPerChannel, (unsigned char *) o, outLen);
    (*env)->ReleaseShortArrayElements(env, pcm, in, JNI_ABORT);
    (*env)->ReleaseByteArrayElements(env, out, o, 0);
    return r;
}

JNIEXPORT jint JNICALL FN(nativeFlush)(JNIEnv *env, jclass cls, jlong h, jbyteArray out) {
    lame_global_flags *gf = (lame_global_flags *) (intptr_t) h;
    jsize outLen = (*env)->GetArrayLength(env, out);
    jbyte *o = (*env)->GetByteArrayElements(env, out, NULL);
    int r = lame_encode_flush(gf, (unsigned char *) o, outLen);
    (*env)->ReleaseByteArrayElements(env, out, o, 0);
    return r;
}

JNIEXPORT void JNICALL FN(nativeClose)(JNIEnv *env, jclass cls, jlong h) {
    lame_global_flags *gf = (lame_global_flags *) (intptr_t) h;
    if (gf != NULL) lame_close(gf);
}
