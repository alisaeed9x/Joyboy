/* Joyboy: tiny JNI bridge over libmp3lame (LGPL, see lame/COPYING) for com.tttt.subtitler.Mp3 */
#include <jni.h>
#include <stdint.h>
#include "lame/lame.h"

JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_Mp3_nOpen(JNIEnv *e, jobject o, jint rate, jint ch, jint kbps) {
    lame_t l = lame_init();
    if (!l) return 0;
    lame_set_in_samplerate(l, rate);
    lame_set_num_channels(l, ch);
    lame_set_mode(l, ch == 1 ? MONO : JOINT_STEREO);
    lame_set_brate(l, kbps);
    lame_set_quality(l, 5);
    if (lame_init_params(l) < 0) { lame_close(l); return 0; }
    return (jlong)(intptr_t)l;
}

/* pcm = interleaved 16-bit; frames = samples per channel */
JNIEXPORT jint JNICALL Java_com_tttt_subtitler_Mp3_nEncode(JNIEnv *e, jobject o, jlong h, jshortArray pcm, jint frames, jint ch, jbyteArray out) {
    lame_t l = (lame_t)(intptr_t)h;
    jshort *in = (*e)->GetShortArrayElements(e, pcm, 0);
    jbyte *dst = (*e)->GetByteArrayElements(e, out, 0);
    int cap = (int)(*e)->GetArrayLength(e, out), n = -1;
    if (in && dst) n = ch == 1 ? lame_encode_buffer(l, in, in, frames, (unsigned char *)dst, cap)
                               : lame_encode_buffer_interleaved(l, in, frames, (unsigned char *)dst, cap);
    if (in) (*e)->ReleaseShortArrayElements(e, pcm, in, JNI_ABORT);
    if (dst) (*e)->ReleaseByteArrayElements(e, out, dst, 0);
    return n;
}

JNIEXPORT jint JNICALL Java_com_tttt_subtitler_Mp3_nFlush(JNIEnv *e, jobject o, jlong h, jbyteArray out) {
    jbyte *dst = (*e)->GetByteArrayElements(e, out, 0);
    if (!dst) return -1;
    int n = lame_encode_flush((lame_t)(intptr_t)h, (unsigned char *)dst, (int)(*e)->GetArrayLength(e, out));
    (*e)->ReleaseByteArrayElements(e, out, dst, 0);
    return n;
}

JNIEXPORT void JNICALL Java_com_tttt_subtitler_Mp3_nClose(JNIEnv *e, jobject o, jlong h) {
    lame_close((lame_t)(intptr_t)h);
}
