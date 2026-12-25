// جلسات ONNX Runtime المباشرة (Tiny-Voca و nipponjo و Piper) — اتفصلت من svbridge.cpp في v2173 عشان الملف يفضل صغير.
// نفس المكتبة (libsvbridge) ونفس أسماء دوال JNI.
#include <jni.h>
#include <dlfcn.h>
#include <android/log.h>
#include <atomic>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>
#include <algorithm>
#include "onnxruntime_c_api.h"

// ═══════════════════ (v2155) Tiny-Voca: جلسة ONNX Runtime مباشرة ═══════════════════
// موديل tiny-voca-arabic-v2.1 مش Piper/VITS زي TtsLib: مدخلاته tokens/stress/voice/speed/pitch_shift/pitch_range
// ومخرجاته audio + durations. فمحتاج جلسة ONNX خام. نفس libonnxruntime.so اللي بتنزّلها محركات التفريغ المحلي
// (loadApi فوق بتفتحها) — مفيش مكتبة جديدة ولا تعديل في CMake ولا في حجم الـAPK.
// الاسم مرتبط بأسماء دوال Kotlin في TvLib — مايتغيّرش.
static const OrtApi *g_tvApi = nullptr;
static void *g_tvLib = nullptr;
static std::mutex g_tvMu;
static std::string g_tvErr;

struct TvCtx {
    OrtEnv *env = nullptr;
    OrtSession *sess = nullptr;
    OrtMemoryInfo *mem = nullptr;
};

static std::string tvMsg(OrtStatus *st) {
    if (!st || !g_tvApi) return "";
    const char *m = g_tvApi->GetErrorMessage(st);
    return m ? std::string(m) : std::string("");
}

static bool tvApi(const std::string &dir) {
    if (g_tvApi) return true;
    if (!g_tvLib) {
        std::string p = dir + "/libonnxruntime.so";
        g_tvLib = dlopen(p.c_str(), RTLD_NOW | RTLD_GLOBAL);
        if (!g_tvLib) { const char *e = dlerror(); g_tvErr = std::string("فشل فتح libonnxruntime: ") + (e ? e : ""); return false; }
    }
    typedef const OrtApiBase *(*FnBase)();
    FnBase base = (FnBase) dlsym(g_tvLib, "OrtGetApiBase");
    if (!base) { g_tvErr = "OrtGetApiBase مش موجود في المكتبة المنزّلة"; return false; }
    const OrtApiBase *b = base();
    // المكتبة المنزّلة ممكن تكون أقدم من الهيدر: نجرّب من إصدار الهيدر لتحت لحد أول إصدار مدعوم
    for (uint32_t v = ORT_API_VERSION; v >= 15 && !g_tvApi; v--) g_tvApi = b->GetApi(v);
    if (!g_tvApi) { g_tvErr = "إصدار ONNX Runtime المنزّل أقدم من اللازم"; return false; }
    return true;
}

extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_TvLib_nLoad(JNIEnv *env, jclass, jstring libDir, jstring model, jint threads) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    const char *d = env->GetStringUTFChars(libDir, nullptr);
    const char *m = env->GetStringUTFChars(model, nullptr);
    std::string dir = d ? d : "", mp = m ? m : "";
    env->ReleaseStringUTFChars(libDir, d); env->ReleaseStringUTFChars(model, m);
    if (mp.empty()) { g_tvErr = "مسار الموديل فاضي"; return 0; }
    if (!tvApi(dir)) return 0;
    TvCtx *c = new TvCtx();
    OrtStatus *st = g_tvApi->CreateEnv(ORT_LOGGING_LEVEL_WARNING, "joyboy-dub", &c->env);
    if (st) { g_tvErr = "إنشاء بيئة ONNX فشل: " + tvMsg(st); g_tvApi->ReleaseStatus(st); delete c; return 0; }
    OrtSessionOptions *o = nullptr;
    st = g_tvApi->CreateSessionOptions(&o);
    if (st) { g_tvErr = "إعدادات الجلسة فشلت: " + tvMsg(st); g_tvApi->ReleaseStatus(st); g_tvApi->ReleaseEnv(c->env); delete c; return 0; }
    g_tvApi->SetIntraOpNumThreads(o, threads > 0 ? threads : 2);
    g_tvApi->SetSessionGraphOptimizationLevel(o, ORT_ENABLE_ALL);
    st = g_tvApi->CreateSession(c->env, mp.c_str(), o, &c->sess);
    g_tvApi->ReleaseSessionOptions(o);
    if (st) {
        g_tvErr = "تحميل الموديل فشل: " + tvMsg(st);
        g_tvApi->ReleaseStatus(st);
        g_tvApi->ReleaseEnv(c->env);
        delete c;
        return 0;
    }
    st = g_tvApi->CreateCpuMemoryInfo(OrtArenaAllocator, OrtMemTypeDefault, &c->mem);
    if (st) { g_tvErr = "ذاكرة ONNX فشلت: " + tvMsg(st); g_tvApi->ReleaseStatus(st); g_tvApi->ReleaseSession(c->sess); g_tvApi->ReleaseEnv(c->env); delete c; return 0; }
    return (jlong) (intptr_t) c;
}

extern "C" JNIEXPORT void JNICALL Java_com_tttt_subtitler_TvLib_nFree(JNIEnv *, jclass, jlong h) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    TvCtx *c = (TvCtx *) (intptr_t) h;
    if (!c) return;
    if (g_tvApi) {
        if (c->mem) g_tvApi->ReleaseMemoryInfo(c->mem);
        if (c->sess) g_tvApi->ReleaseSession(c->sess);
        if (c->env) g_tvApi->ReleaseEnv(c->env);
    }
    delete c;
}

/** معدل العينات الثابت للموديل (onnx/model.json: sample_rate = 24000) */
extern "C" JNIEXPORT jint JNICALL Java_com_tttt_subtitler_TvLib_nRate(JNIEnv *, jclass, jlong h) {
    return h ? 24000 : 0;
}

extern "C" JNIEXPORT jstring JNICALL Java_com_tttt_subtitler_TvLib_nLastErr(JNIEnv *env, jclass) {
    return env->NewStringUTF(g_tvErr.c_str());
}

/** tokens/stress: [N] int64 · voice: واحد · speed/pitch_shift/pitch_range: عوام. الناتج: عينات الصوت 24kHz */
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_tttt_subtitler_TvLib_nGen(JNIEnv *env, jclass, jlong h, jlongArray tokens, jlongArray stress, jint voice, jfloat speed, jfloat pitchShift, jfloat pitchRange) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    TvCtx *c = (TvCtx *) (intptr_t) h;
    if (!c || !c->sess || !c->mem || !g_tvApi) { g_tvErr = "الجلسة مش مفتوحة"; return nullptr; }
    jsize n = env->GetArrayLength(tokens);
    if (n <= 0 || n > 4000) { g_tvErr = "طول الرموز غير صالح"; return nullptr; }
    std::vector<int64_t> tok((size_t) n, 0), str((size_t) n, 0);
    env->GetLongArrayRegion(tokens, 0, n, (jlong *) tok.data());
    if (env->GetArrayLength(stress) == n) env->GetLongArrayRegion(stress, 0, n, (jlong *) str.data());
    const int64_t dims[2] = {1, (int64_t) n};
    const int64_t dimOne[1] = {1};
    int64_t vi = (int64_t) voice;
    float sp = speed, ps = pitchShift, pr = pitchRange;
    OrtValue *vTok = nullptr, *vStr = nullptr, *vVoice = nullptr, *vSp = nullptr, *vPs = nullptr, *vPr = nullptr;
    OrtStatus *st = nullptr;
    size_t bytes = (size_t) n * sizeof(int64_t);
    st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, tok.data(), bytes, dims, 2, ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64, &vTok);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, str.data(), bytes, dims, 2, ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64, &vStr);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, &vi, sizeof(int64_t), dimOne, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64, &vVoice);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, &sp, sizeof(float), dimOne, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &vSp);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, &ps, sizeof(float), dimOne, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &vPs);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, &pr, sizeof(float), dimOne, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &vPr);
    if (st) {
        g_tvErr = "تجهيز مدخلات الموديل فشل: " + tvMsg(st);
        g_tvApi->ReleaseStatus(st);
        if (vTok) g_tvApi->ReleaseValue(vTok);
        if (vStr) g_tvApi->ReleaseValue(vStr);
        if (vVoice) g_tvApi->ReleaseValue(vVoice);
        if (vSp) g_tvApi->ReleaseValue(vSp);
        if (vPs) g_tvApi->ReleaseValue(vPs);
        if (vPr) g_tvApi->ReleaseValue(vPr);
        return nullptr;
    }
    const char *inNames[6] = {"tokens", "stress", "voice", "speed", "pitch_shift", "pitch_range"};
    const OrtValue *ins[6] = {vTok, vStr, vVoice, vSp, vPs, vPr};
    const char *outNames[1] = {"audio"};
    OrtValue *out = nullptr;
    st = g_tvApi->Run(c->sess, nullptr, inNames, ins, 6, outNames, 1, &out);
    g_tvApi->ReleaseValue(vTok); g_tvApi->ReleaseValue(vStr); g_tvApi->ReleaseValue(vVoice);
    g_tvApi->ReleaseValue(vSp); g_tvApi->ReleaseValue(vPs); g_tvApi->ReleaseValue(vPr);
    if (st) { g_tvErr = "التوليد فشل: " + tvMsg(st); g_tvApi->ReleaseStatus(st); return nullptr; }
    jfloatArray res = nullptr;
    OrtTensorTypeAndShapeInfo *info = nullptr;
    st = g_tvApi->GetTensorTypeAndShape(out, &info);
    if (!st && info) {
        size_t cnt = 0;
        if (!g_tvApi->GetTensorShapeElementCount(info, &cnt)) {
            void *raw = nullptr;
            if (!g_tvApi->GetTensorMutableData(out, &raw) && raw && cnt > 0) {
                res = env->NewFloatArray((jsize) cnt);
                if (res) env->SetFloatArrayRegion(res, 0, (jsize) cnt, (const jfloat *) raw);
            }
        }
        g_tvApi->ReleaseTensorTypeAndShapeInfo(info);
    } else if (st) { g_tvErr = "قراءة ناتج الموديل فشلت: " + tvMsg(st); g_tvApi->ReleaseStatus(st); }
    g_tvApi->ReleaseValue(out);
    if (!res) g_tvErr = g_tvErr.empty() ? "الموديل رجّع صوت فاضي" : g_tvErr;
    return res;
}

// ═══════════════════ (v2234) nipponjo (Mixer-TTS + Vocos) بجلسات ONNX Runtime مباشرة ═══════════════════
struct FpCtx {
    OrtEnv *env = nullptr;
    OrtSession *mel = nullptr, *voc = nullptr;
    OrtMemoryInfo *mem = nullptr;
};

static bool fpOk(OrtStatus *st, const char *what) {
    if (!st) return true;
    g_tvErr = std::string(what) + ": " + tvMsg(st);
    g_tvApi->ReleaseStatus(st);
    return false;
}

static void fpFree(FpCtx *c) {
    if (!c) return;
    if (c->mem) g_tvApi->ReleaseMemoryInfo(c->mem);
    if (c->voc) g_tvApi->ReleaseSession(c->voc);
    if (c->mel) g_tvApi->ReleaseSession(c->mel);
    if (c->env) g_tvApi->ReleaseEnv(c->env);
    delete c;
}

extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_NjLib_nLoad(JNIEnv *env, jclass, jstring libDir, jstring mel, jstring voc, jint threads) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    const char *d = env->GetStringUTFChars(libDir, nullptr);
    const char *m = env->GetStringUTFChars(mel, nullptr);
    const char *v = env->GetStringUTFChars(voc, nullptr);
    std::string dir = d ? d : "", mp = m ? m : "", vp = v ? v : "";
    env->ReleaseStringUTFChars(libDir, d); env->ReleaseStringUTFChars(mel, m); env->ReleaseStringUTFChars(voc, v);
    if (!tvApi(dir)) return 0;
    FpCtx *c = new FpCtx();
    if (!fpOk(g_tvApi->CreateEnv(ORT_LOGGING_LEVEL_WARNING, "joyboy-nj", &c->env), "بيئة ONNX")) { fpFree(c); return 0; }
    OrtSessionOptions *o = nullptr;
    if (!fpOk(g_tvApi->CreateSessionOptions(&o), "إعدادات الجلسة")) { fpFree(c); return 0; }
    g_tvApi->SetIntraOpNumThreads(o, threads > 0 ? threads : 2);
    g_tvApi->SetSessionGraphOptimizationLevel(o, ORT_ENABLE_ALL);
    bool ok = fpOk(g_tvApi->CreateSession(c->env, mp.c_str(), o, &c->mel), "تحميل MixerTTS")
           && fpOk(g_tvApi->CreateSession(c->env, vp.c_str(), o, &c->voc), "تحميل Vocos")
           && fpOk(g_tvApi->CreateCpuMemoryInfo(OrtArenaAllocator, OrtMemTypeDefault, &c->mem), "ذاكرة ONNX");
    g_tvApi->ReleaseSessionOptions(o);
    if (!ok) { fpFree(c); return 0; }
    return (jlong) (intptr_t) c;
}

extern "C" JNIEXPORT void JNICALL Java_com_tttt_subtitler_NjLib_nFree(JNIEnv *, jclass, jlong h) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    if (h && g_tvApi) fpFree((FpCtx *) (intptr_t) h);
}

/** tokens [1,N] → mel (MixerTTS) → موجة 22050 هرتز (Vocos: mel_spec + denoise) */
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_tttt_subtitler_NjLib_nGen(JNIEnv *env, jclass, jlong h, jlongArray tokens, jint speaker, jfloat pace, jfloat pitchMul, jfloat pitchAdd) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    FpCtx *c = (FpCtx *) (intptr_t) h;
    if (!c || !g_tvApi) { g_tvErr = "الجلسة مش مفتوحة"; return nullptr; }
    jsize n = env->GetArrayLength(tokens);
    if (n <= 0 || n > 4000) { g_tvErr = "طول الرموز غير صالح"; return nullptr; }
    std::vector<int64_t> tok((size_t) n, 0);
    env->GetLongArrayRegion(tokens, 0, n, (jlong *) tok.data());
    const int64_t dims[2] = {1, (int64_t) n};
    const int64_t one[1] = {1};
    int32_t spk = speaker;
    float pc = pace, pm = pitchMul, pa = pitchAdd;
    OrtValue *in[5] = {nullptr, nullptr, nullptr, nullptr, nullptr};
    OrtValue *mel = nullptr, *wav = nullptr;
    jfloatArray res = nullptr;
    bool ok = fpOk(g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, tok.data(), (size_t) n * sizeof(int64_t), dims, 2, ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64, &in[0]), "مدخلات")
        && fpOk(g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, &pc, sizeof(float), one, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in[1]), "مدخلات")
        && fpOk(g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, &spk, sizeof(int32_t), one, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_INT32, &in[2]), "مدخلات")
        && fpOk(g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, &pm, sizeof(float), one, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in[3]), "مدخلات")
        && fpOk(g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, &pa, sizeof(float), one, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in[4]), "مدخلات");
    if (ok) {
        const char *names[5] = {"token_ids", "pace", "speaker", "pitch_mul", "pitch_add"};
        OrtAllocator *al = nullptr;
        char *melName = nullptr;
        ok = fpOk(g_tvApi->GetAllocatorWithDefaultOptions(&al), "ذاكرة")
          && fpOk(g_tvApi->SessionGetOutputName(c->mel, 0, al, &melName), "اسم المخرج");
        if (ok) {
            const char *outs[1] = {melName};
            ok = fpOk(g_tvApi->Run(c->mel, nullptr, names, (const OrtValue *const *) in, 5, outs, 1, &mel), "MixerTTS");
        }
        if (melName) al->Free(al, melName);
        char *wavName = nullptr;
        if (ok) ok = fpOk(g_tvApi->SessionGetOutputName(c->voc, 0, al, &wavName), "اسم المخرج");
        float denoise = 0.005f;
        OrtValue *vd = nullptr;
        if (ok) ok = fpOk(g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, &denoise, sizeof(float), one, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &vd), "مدخلات");
        if (ok) {
            const char *vin[2] = {"mel_spec", "denoise"};
            const char *vout[1] = {wavName};
            const OrtValue *vv[2] = {mel, vd};
            ok = fpOk(g_tvApi->Run(c->voc, nullptr, vin, vv, 2, vout, 1, &wav), "Vocos");
        }
        if (vd) g_tvApi->ReleaseValue(vd);
        if (wavName) al->Free(al, wavName);
    }
    if (ok && wav) {
        OrtTensorTypeAndShapeInfo *info = nullptr;
        if (fpOk(g_tvApi->GetTensorTypeAndShape(wav, &info), "الناتج") && info) {
            size_t cnt = 0;
            void *raw = nullptr;
            if (fpOk(g_tvApi->GetTensorShapeElementCount(info, &cnt), "الناتج") && fpOk(g_tvApi->GetTensorMutableData(wav, &raw), "الناتج") && raw && cnt > 0) {
                res = env->NewFloatArray((jsize) cnt);
                if (res) env->SetFloatArrayRegion(res, 0, (jsize) cnt, (const jfloat *) raw);
            }
            g_tvApi->ReleaseTensorTypeAndShapeInfo(info);
        }
    }
    for (int i = 0; i < 5; i++) if (in[i]) g_tvApi->ReleaseValue(in[i]);
    if (mel) g_tvApi->ReleaseValue(mel);
    if (wav) g_tvApi->ReleaseValue(wav);
    return res;
}

// ═══════════════════ (v2235) OpenVoice v2: بصمة لون الصوت + تحويله ═══════════════════
static jfloatArray tvFloats(JNIEnv *env, OrtValue *out) {
    jfloatArray res = nullptr;
    OrtTensorTypeAndShapeInfo *info = nullptr;
    OrtStatus *st = g_tvApi->GetTensorTypeAndShape(out, &info);
    if (!st && info) {
        size_t cnt = 0;
        void *raw = nullptr;
        if (!g_tvApi->GetTensorShapeElementCount(info, &cnt) && !g_tvApi->GetTensorMutableData(out, &raw) && raw && cnt > 0) {
            res = env->NewFloatArray((jsize) cnt);
            if (res) env->SetFloatArrayRegion(res, 0, (jsize) cnt, (const jfloat *) raw);
        }
        g_tvApi->ReleaseTensorTypeAndShapeInfo(info);
    } else if (st) g_tvApi->ReleaseStatus(st);
    g_tvApi->ReleaseValue(out);
    return res;
}

/** spec [1,frames,513] ← tone_embedding [1,256] */
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_tttt_subtitler_ToneLib_nEmbed(JNIEnv *env, jclass, jlong h, jfloatArray spec, jint frames) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    TvCtx *c = (TvCtx *) (intptr_t) h;
    if (!c || !g_tvApi || frames <= 0 || env->GetArrayLength(spec) != frames * 513) { g_tvErr = "بصمة الصوت: مدخلات غلط"; return nullptr; }
    std::vector<float> x((size_t) frames * 513);
    env->GetFloatArrayRegion(spec, 0, (jsize) x.size(), x.data());
    const int64_t d[3] = {1, frames, 513};
    OrtValue *in = nullptr, *out = nullptr;
    OrtStatus *st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, x.data(), x.size() * sizeof(float), d, 3, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in);
    if (!st) {
        const char *inN[1] = {"spec"};
        const char *outN[1] = {"tone_embedding"};
        const OrtValue *ins[1] = {in};
        st = g_tvApi->Run(c->sess, nullptr, inN, ins, 1, outN, 1, &out);
    }
    if (in) g_tvApi->ReleaseValue(in);
    if (st) { g_tvErr = "بصمة الصوت فشلت: " + tvMsg(st); g_tvApi->ReleaseStatus(st); return nullptr; }
    return tvFloats(env, out);
}

/** spec [1,513,frames] · spec_lengths [1] · src_g/tgt_g [1,256,1] ← audio */
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_tttt_subtitler_ToneLib_nConvert(JNIEnv *env, jclass, jlong h, jfloatArray spec, jint frames, jfloatArray src, jfloatArray tgt) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    TvCtx *c = (TvCtx *) (intptr_t) h;
    if (!c || !g_tvApi || frames <= 0 || env->GetArrayLength(spec) != frames * 513 || env->GetArrayLength(src) != 256 || env->GetArrayLength(tgt) != 256) { g_tvErr = "تلبيس الصوت: مدخلات غلط"; return nullptr; }
    std::vector<float> x((size_t) frames * 513), a(256), b(256);
    env->GetFloatArrayRegion(spec, 0, (jsize) x.size(), x.data());
    env->GetFloatArrayRegion(src, 0, 256, a.data());
    env->GetFloatArrayRegion(tgt, 0, 256, b.data());
    int64_t len = frames;
    const int64_t d[3] = {1, 513, frames}, d1[1] = {1}, dg[3] = {1, 256, 1};
    OrtValue *in[4] = {nullptr, nullptr, nullptr, nullptr};
    OrtValue *out = nullptr;
    OrtStatus *st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, x.data(), x.size() * sizeof(float), d, 3, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in[0]);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, &len, sizeof(int64_t), d1, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64, &in[1]);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, a.data(), 256 * sizeof(float), dg, 3, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in[2]);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, b.data(), 256 * sizeof(float), dg, 3, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in[3]);
    if (!st) {
        const char *inN[4] = {"spec", "spec_lengths", "src_g", "tgt_g"};
        const char *outN[1] = {"audio"};
        st = g_tvApi->Run(c->sess, nullptr, inN, (const OrtValue *const *) in, 4, outN, 1, &out);
    }
    for (int i = 0; i < 4; i++) if (in[i]) g_tvApi->ReleaseValue(in[i]);
    if (st) { g_tvErr = "تلبيس الصوت فشل: " + tvMsg(st); g_tvApi->ReleaseStatus(st); return nullptr; }
    return tvFloats(env, out);
}

// (v2241) نوع المتكلم: صوت [1,n] ← logits [1,2] = (راجل، ست)
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_tttt_subtitler_TvLib_nGender(JNIEnv *env, jclass, jlong h, jfloatArray pcm) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    TvCtx *c = (TvCtx *) (intptr_t) h;
    jsize n = env->GetArrayLength(pcm);
    if (!c || !g_tvApi || n <= 0) { g_tvErr = "نوع المتكلم: مدخلات غلط"; return nullptr; }
    std::vector<float> x((size_t) n);
    env->GetFloatArrayRegion(pcm, 0, n, x.data());
    OrtAllocator *al = nullptr;
    char *inName = nullptr, *outName = nullptr;
    OrtValue *in = nullptr, *out = nullptr;
    OrtStatus *st = g_tvApi->GetAllocatorWithDefaultOptions(&al);
    if (!st) st = g_tvApi->SessionGetInputName(c->sess, 0, al, &inName);
    if (!st) st = g_tvApi->SessionGetOutputName(c->sess, 0, al, &outName);
    const int64_t d[2] = {1, n};
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, x.data(), x.size() * sizeof(float), d, 2, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in);
    if (!st) {
        const char *inN[1] = {inName};
        const char *outN[1] = {outName};
        const OrtValue *ins[1] = {in};
        st = g_tvApi->Run(c->sess, nullptr, inN, ins, 1, outN, 1, &out);
    }
    if (in) g_tvApi->ReleaseValue(in);
    if (al && inName) al->Free(al, inName);
    if (al && outName) al->Free(al, outName);
    if (st) { g_tvErr = "نوع المتكلم فشل: " + tvMsg(st); g_tvApi->ReleaseStatus(st); return nullptr; }
    return tvFloats(env, out);
}

// ═══════════════════ (v2234) Piper (VITS): input[1,n] · input_lengths[1] · scales[3] ← audio ═══════════════════
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_tttt_subtitler_TvLib_nPiper(JNIEnv *env, jclass, jlong h, jlongArray ids, jfloat noise, jfloat length, jfloat noiseW) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    TvCtx *c = (TvCtx *) (intptr_t) h;
    if (!c || !c->sess || !c->mem || !g_tvApi) { g_tvErr = "الجلسة مش مفتوحة"; return nullptr; }
    jsize n = env->GetArrayLength(ids);
    if (n <= 0 || n > 4000) { g_tvErr = "طول الرموز غير صالح"; return nullptr; }
    std::vector<int64_t> tok((size_t) n, 0);
    env->GetLongArrayRegion(ids, 0, n, (jlong *) tok.data());
    const int64_t dims[2] = {1, (int64_t) n}, d1[1] = {1}, d3[1] = {3};
    int64_t len = (int64_t) n;
    float scales[3] = {noise, length, noiseW};
    OrtValue *vT = nullptr, *vL = nullptr, *vS = nullptr, *out = nullptr;
    OrtStatus *st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, tok.data(), (size_t) n * sizeof(int64_t), dims, 2, ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64, &vT);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, &len, sizeof(int64_t), d1, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64, &vL);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, scales, 3 * sizeof(float), d3, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &vS);
    if (!st) {
        const char *inNames[3] = {"input", "input_lengths", "scales"};
        const OrtValue *ins[3] = {vT, vL, vS};
        const char *outNames[1] = {"output"};
        st = g_tvApi->Run(c->sess, nullptr, inNames, ins, 3, outNames, 1, &out);
    }
    if (vT) g_tvApi->ReleaseValue(vT);
    if (vL) g_tvApi->ReleaseValue(vL);
    if (vS) g_tvApi->ReleaseValue(vS);
    if (st) { g_tvErr = "التوليد فشل: " + tvMsg(st); g_tvApi->ReleaseStatus(st); return nullptr; }
    jfloatArray res = nullptr;
    OrtTensorTypeAndShapeInfo *info = nullptr;
    st = g_tvApi->GetTensorTypeAndShape(out, &info);
    if (!st && info) {
        size_t cnt = 0;
        void *raw = nullptr;
        if (!g_tvApi->GetTensorShapeElementCount(info, &cnt) && !g_tvApi->GetTensorMutableData(out, &raw) && raw && cnt > 0) {
            res = env->NewFloatArray((jsize) cnt);
            if (res) env->SetFloatArrayRegion(res, 0, (jsize) cnt, (const jfloat *) raw);
        }
        g_tvApi->ReleaseTensorTypeAndShapeInfo(info);
    } else if (st) g_tvApi->ReleaseStatus(st);
    g_tvApi->ReleaseValue(out);
    if (!res) g_tvErr = "الموديل رجّع صوت فاضي";
    return res;
}

// ═══════════════════ (v2174) libtashkeel: تشكيل عربي على الجهاز ═══════════════════
// المدخلات char_inputs/diac_inputs (1×n) و input_lengths (1)، والناتج predictions (uint8).
extern "C" JNIEXPORT jbyteArray JNICALL Java_com_tttt_subtitler_TkLib_nRun(JNIEnv *env, jclass, jlong h, jlongArray chars, jlongArray hints) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    TvCtx *c = (TvCtx *) (intptr_t) h;
    if (!c || !c->sess || !c->mem || !g_tvApi) { g_tvErr = "الجلسة مش مفتوحة"; return nullptr; }
    jsize n = env->GetArrayLength(chars);
    if (n <= 0 || n > 4000 || env->GetArrayLength(hints) != n) { g_tvErr = "طول النص غير صالح"; return nullptr; }
    std::vector<int64_t> a((size_t) n, 0), b((size_t) n, 0);
    env->GetLongArrayRegion(chars, 0, n, (jlong *) a.data());
    env->GetLongArrayRegion(hints, 0, n, (jlong *) b.data());
    int64_t len = (int64_t) n;
    const int64_t dims[2] = {1, len};
    const int64_t dimOne[1] = {1};
    size_t bytes = (size_t) n * sizeof(int64_t);
    OrtValue *va = nullptr, *vb = nullptr, *vl = nullptr, *out = nullptr;
    OrtStatus *st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, a.data(), bytes, dims, 2, ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64, &va);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, b.data(), bytes, dims, 2, ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64, &vb);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, &len, sizeof(int64_t), dimOne, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64, &vl);
    if (!st) {
        const char *inNames[3] = {"char_inputs", "diac_inputs", "input_lengths"};
        const OrtValue *ins[3] = {va, vb, vl};
        const char *outNames[1] = {"predictions"};
        st = g_tvApi->Run(c->sess, nullptr, inNames, ins, 3, outNames, 1, &out);
    }
    if (va) g_tvApi->ReleaseValue(va);
    if (vb) g_tvApi->ReleaseValue(vb);
    if (vl) g_tvApi->ReleaseValue(vl);
    if (st) { g_tvErr = "التشكيل فشل: " + tvMsg(st); g_tvApi->ReleaseStatus(st); return nullptr; }
    jbyteArray res = nullptr;
    void *raw = nullptr;
    st = g_tvApi->GetTensorMutableData(out, &raw);
    if (!st && raw) {
        res = env->NewByteArray(n);
        if (res) env->SetByteArrayRegion(res, 0, n, (const jbyte *) raw);
    } else if (st) { g_tvErr = "قراءة ناتج التشكيل فشلت: " + tvMsg(st); g_tvApi->ReleaseStatus(st); }
    g_tvApi->ReleaseValue(out);
    return res;
}

// ═══════════════════ (v2219) KemeTone (Kokoro): input_ids[1,n] · ref_s[1,256] · speed[1] ← audio ═══════════════════
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_tttt_subtitler_TvLib_nKt(JNIEnv *env, jclass, jlong h, jlongArray tokens, jfloatArray style, jfloat speed) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    TvCtx *c = (TvCtx *) (intptr_t) h;
    if (!c || !c->sess || !c->mem || !g_tvApi) { g_tvErr = "الجلسة مش مفتوحة"; return nullptr; }
    jsize n = env->GetArrayLength(tokens);
    if (n <= 2 || n > 512 || env->GetArrayLength(style) != 256) { g_tvErr = "طول الرموز غير صالح"; return nullptr; }
    std::vector<int64_t> tok((size_t) n, 0);
    std::vector<float> sty(256, 0.f);
    env->GetLongArrayRegion(tokens, 0, n, (jlong *) tok.data());
    env->GetFloatArrayRegion(style, 0, 256, sty.data());
    const int64_t dt[2] = {1, (int64_t) n}, ds[2] = {1, 256}, d1[1] = {1};
    float sp = speed;
    OrtValue *vT = nullptr, *vS = nullptr, *vSp = nullptr, *out = nullptr;
    OrtStatus *st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, tok.data(), (size_t) n * sizeof(int64_t), dt, 2, ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64, &vT);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, sty.data(), 256 * sizeof(float), ds, 2, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &vS);
    if (!st) st = g_tvApi->CreateTensorWithDataAsOrtValue(c->mem, &sp, sizeof(float), d1, 1, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &vSp);
    if (!st) {
        const char *inNames[3] = {"input_ids", "ref_s", "speed"};
        const OrtValue *ins[3] = {vT, vS, vSp};
        const char *outNames[1] = {"audio"};
        st = g_tvApi->Run(c->sess, nullptr, inNames, ins, 3, outNames, 1, &out);
    }
    if (vT) g_tvApi->ReleaseValue(vT);
    if (vS) g_tvApi->ReleaseValue(vS);
    if (vSp) g_tvApi->ReleaseValue(vSp);
    if (st) { g_tvErr = "التوليد فشل: " + tvMsg(st); g_tvApi->ReleaseStatus(st); return nullptr; }
    jfloatArray res = nullptr;
    OrtTensorTypeAndShapeInfo *info = nullptr;
    st = g_tvApi->GetTensorTypeAndShape(out, &info);
    if (!st && info) {
        size_t cnt = 0;
        void *raw = nullptr;
        if (!g_tvApi->GetTensorShapeElementCount(info, &cnt) && !g_tvApi->GetTensorMutableData(out, &raw) && raw && cnt > 0) {
            res = env->NewFloatArray((jsize) cnt);
            if (res) env->SetFloatArrayRegion(res, 0, (jsize) cnt, (const jfloat *) raw);
        }
        g_tvApi->ReleaseTensorTypeAndShapeInfo(info);
    } else if (st) g_tvApi->ReleaseStatus(st);
    g_tvApi->ReleaseValue(out);
    if (!res) g_tvErr = "الموديل رجّع صوت فاضي";
    return res;
}
