// (v1570) جسر SenseVoice (sherpa-onnx): المكتبة دي صغيرة جوه الـAPK (كيلوبايتات)، ومكتبات sherpa-onnx/onnxruntime
// نفسها بتتنزّل من مركز الموديلات وتتفتح هنا بـ dlopen — فحجم البرنامج نفسه مايزيدش (قرار علي).
// الموديل: SenseVoice-Small (int8) — إنجليزي/ياباني/كوري/صيني/كانتوني، وكل مقطع بيكتشف لغته لوحده.
#include <jni.h>
#include <dlfcn.h>
#include <android/log.h>
#include <atomic>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>
#include <algorithm>
#include "sherpa-c-api.h"

#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "svbridge", __VA_ARGS__)

// ── مؤشرات دوال الـ C API (بتتملى بالـ dlsym من المكتبة المنزّلة) ──
typedef const SherpaOnnxOfflineRecognizer *(*FnCreateRec)(const SherpaOnnxOfflineRecognizerConfig *);
typedef void (*FnDestroyRec)(const SherpaOnnxOfflineRecognizer *);
typedef const SherpaOnnxOfflineStream *(*FnCreateStream)(const SherpaOnnxOfflineRecognizer *);
typedef void (*FnDestroyStream)(const SherpaOnnxOfflineStream *);
typedef void (*FnAcceptWave)(const SherpaOnnxOfflineStream *, int32_t, const float *, int32_t);
typedef void (*FnDecode)(const SherpaOnnxOfflineRecognizer *, const SherpaOnnxOfflineStream *);
typedef const SherpaOnnxOfflineRecognizerResult *(*FnGetResult)(const SherpaOnnxOfflineStream *);
typedef void (*FnDestroyResult)(const SherpaOnnxOfflineRecognizerResult *);
typedef const SherpaOnnxVoiceActivityDetector *(*FnCreateVad)(const SherpaOnnxVadModelConfig *, float);
typedef void (*FnDestroyVad)(const SherpaOnnxVoiceActivityDetector *);
typedef void (*FnVadAccept)(const SherpaOnnxVoiceActivityDetector *, const float *, int32_t);
typedef int32_t (*FnVadEmpty)(const SherpaOnnxVoiceActivityDetector *);
typedef const SherpaOnnxSpeechSegment *(*FnVadFront)(const SherpaOnnxVoiceActivityDetector *);
typedef void (*FnVadPop)(const SherpaOnnxVoiceActivityDetector *);
typedef void (*FnVadFlush)(const SherpaOnnxVoiceActivityDetector *);
typedef void (*FnVadReset)(const SherpaOnnxVoiceActivityDetector *);
typedef void (*FnDestroySeg)(const SherpaOnnxSpeechSegment *);
typedef const SherpaOnnxSpokenLanguageIdentification *(*FnCreateLid)(const SherpaOnnxSpokenLanguageIdentificationConfig *);
typedef void (*FnDestroyLid)(const SherpaOnnxSpokenLanguageIdentification *);
typedef SherpaOnnxOfflineStream *(*FnLidCreateStream)(const SherpaOnnxSpokenLanguageIdentification *);
typedef const SherpaOnnxSpokenLanguageIdentificationResult *(*FnLidCompute)(const SherpaOnnxSpokenLanguageIdentification *, const SherpaOnnxOfflineStream *);
typedef void (*FnDestroyLidResult)(const SherpaOnnxSpokenLanguageIdentificationResult *);

static void *g_ort = nullptr;    // libonnxruntime.so المنزّلة
static void *g_api = nullptr;    // libsherpa-onnx-c-api.so المنزّلة
static FnCreateRec pCreateRec; static FnDestroyRec pDestroyRec;
static FnCreateStream pCreateStream; static FnDestroyStream pDestroyStream;
static FnAcceptWave pAcceptWave; static FnDecode pDecode;
static FnGetResult pGetResult; static FnDestroyResult pDestroyResult;
static FnCreateVad pCreateVad; static FnDestroyVad pDestroyVad;
static FnVadAccept pVadAccept; static FnVadEmpty pVadEmpty; static FnVadFront pVadFront;
static FnVadPop pVadPop; static FnVadFlush pVadFlush; static FnVadReset pVadReset;
static FnDestroySeg pDestroySeg;
static FnCreateLid pCreateLid; static FnDestroyLid pDestroyLid;
static FnLidCreateStream pLidCreateStream; static FnLidCompute pLidCompute; static FnDestroyLidResult pDestroyLidResult;
static std::string g_err;
static std::atomic<int> g_prog{0};
static std::mutex g_mu;

struct SvCtx {
    const SherpaOnnxOfflineRecognizer *rec = nullptr;
    const SherpaOnnxVoiceActivityDetector *vad = nullptr;
};

static bool sym(void *lib, const char *name, void **out) {
    *out = dlsym(lib, name);
    if (!*out) g_err = std::string("رمز ناقص: ") + name;
    return *out != nullptr;
}

static bool loadApi(const std::string &dir) {
    if (g_api) return true;
    std::string ortPath = dir + "/libonnxruntime.so";
    std::string apiPath = dir + "/libsherpa-onnx-c-api.so";
    g_ort = dlopen(ortPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
    if (!g_ort) { g_err = std::string("فشل فتح libonnxruntime: ") + (dlerror() ?: ""); return false; }
    g_api = dlopen(apiPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
    if (!g_api) {
        std::string e = dlerror() ?: "";
        bool hasBase = dlsym(g_ort, "OrtGetApiBase") != nullptr;   // (v1579) تشخيص: مين الناقص — ORT ولا sherpa
        g_err = std::string("فشل فتح libsherpa-onnx-c-api: ") + e + (hasBase ? " | ORT بيصدّر OrtGetApiBase" : " | ORT مابيصدّرش OrtGetApiBase");
        dlclose(g_ort); g_ort = nullptr; return false;
    }
    bool ok = true;
    ok &= sym(g_api, "SherpaOnnxCreateOfflineRecognizer", (void **) &pCreateRec);
    ok &= sym(g_api, "SherpaOnnxDestroyOfflineRecognizer", (void **) &pDestroyRec);
    ok &= sym(g_api, "SherpaOnnxCreateOfflineStream", (void **) &pCreateStream);
    ok &= sym(g_api, "SherpaOnnxDestroyOfflineStream", (void **) &pDestroyStream);
    ok &= sym(g_api, "SherpaOnnxAcceptWaveformOffline", (void **) &pAcceptWave);
    ok &= sym(g_api, "SherpaOnnxDecodeOfflineStream", (void **) &pDecode);
    ok &= sym(g_api, "SherpaOnnxGetOfflineStreamResult", (void **) &pGetResult);
    ok &= sym(g_api, "SherpaOnnxDestroyOfflineRecognizerResult", (void **) &pDestroyResult);
    ok &= sym(g_api, "SherpaOnnxCreateVoiceActivityDetector", (void **) &pCreateVad);
    ok &= sym(g_api, "SherpaOnnxDestroyVoiceActivityDetector", (void **) &pDestroyVad);
    ok &= sym(g_api, "SherpaOnnxVoiceActivityDetectorAcceptWaveform", (void **) &pVadAccept);
    ok &= sym(g_api, "SherpaOnnxVoiceActivityDetectorEmpty", (void **) &pVadEmpty);
    ok &= sym(g_api, "SherpaOnnxVoiceActivityDetectorFront", (void **) &pVadFront);
    ok &= sym(g_api, "SherpaOnnxVoiceActivityDetectorPop", (void **) &pVadPop);
    ok &= sym(g_api, "SherpaOnnxVoiceActivityDetectorFlush", (void **) &pVadFlush);
    ok &= sym(g_api, "SherpaOnnxVoiceActivityDetectorReset", (void **) &pVadReset);
    ok &= sym(g_api, "SherpaOnnxDestroySpeechSegment", (void **) &pDestroySeg);
    ok &= sym(g_api, "SherpaOnnxCreateSpokenLanguageIdentification", (void **) &pCreateLid);
    ok &= sym(g_api, "SherpaOnnxDestroySpokenLanguageIdentification", (void **) &pDestroyLid);
    ok &= sym(g_api, "SherpaOnnxSpokenLanguageIdentificationCreateOfflineStream", (void **) &pLidCreateStream);
    ok &= sym(g_api, "SherpaOnnxSpokenLanguageIdentificationCompute", (void **) &pLidCompute);
    ok &= sym(g_api, "SherpaOnnxDestroySpokenLanguageIdentificationResult", (void **) &pDestroyLidResult);
    if (!ok) { dlclose(g_api); g_api = nullptr; dlclose(g_ort); g_ort = nullptr; }
    return ok;
}

/** بيشيل رموز <|...|> من النص/اللغة ويمنع تاب/سطر جديد يكسروا التنسيق */
static std::string clean(const char *s) {
    std::string o = s ? s : "";
    std::string r; r.reserve(o.size());
    for (size_t i = 0; i < o.size();) {
        if (o[i] == '<' && i + 1 < o.size() && o[i + 1] == '|') {
            size_t e = o.find("|>", i + 2);
            if (e != std::string::npos) { i = e + 2; continue; }
        }
        char c = o[i];
        r += (c == '\n' || c == '\t' || c == '\r') ? ' ' : c;
        i++;
    }
    // trim
    size_t a = r.find_first_not_of(' ');
    size_t b = r.find_last_not_of(' ');
    return a == std::string::npos ? "" : r.substr(a, b - a + 1);
}

extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_SvLib_nLoad(
        JNIEnv *env, jclass, jstring libDir, jstring model, jstring tokens, jstring vadPath, jstring lang, jint threads) {
    std::lock_guard<std::mutex> lk(g_mu);
    const char *d = env->GetStringUTFChars(libDir, nullptr);
    const char *m = env->GetStringUTFChars(model, nullptr);
    const char *t = env->GetStringUTFChars(tokens, nullptr);
    const char *v = env->GetStringUTFChars(vadPath, nullptr);
    const char *l = env->GetStringUTFChars(lang, nullptr);
    std::string dir = d ? d : "", mp = m ? m : "", tp = t ? t : "", vp = v ? v : "", lp = l ? l : "";
    env->ReleaseStringUTFChars(libDir, d); env->ReleaseStringUTFChars(model, m);
    env->ReleaseStringUTFChars(tokens, t); env->ReleaseStringUTFChars(vadPath, v);
    env->ReleaseStringUTFChars(lang, l);
    if (!loadApi(dir)) { LOGI("loadApi failed: %s", g_err.c_str()); return 0; }

    SherpaOnnxOfflineRecognizerConfig rc;
    memset(&rc, 0, sizeof(rc));
    rc.feat_config.sample_rate = 16000;
    rc.feat_config.feature_dim = 80;
    rc.model_config.tokens = tp.c_str();
    rc.model_config.num_threads = threads > 0 ? threads : 2;
    rc.model_config.provider = "cpu";
    rc.model_config.sense_voice.model = mp.c_str();
    rc.model_config.sense_voice.language = lp.empty() ? "" : lp.c_str();
    rc.model_config.sense_voice.use_itn = 1;
    rc.decoding_method = "greedy_search";
    const SherpaOnnxOfflineRecognizer *rec = pCreateRec(&rc);
    if (!rec) { g_err = "إنشاء المتعرّف فشل (موديل تالف أو رام ناقصة)"; return 0; }

    const SherpaOnnxVoiceActivityDetector *vad = nullptr;
    if (!vp.empty()) {
        SherpaOnnxVadModelConfig vc;
        memset(&vc, 0, sizeof(vc));
        vc.silero_vad.model = vp.c_str();
        vc.silero_vad.threshold = 0.5f;
        vc.silero_vad.min_silence_duration = 0.5f;
        vc.silero_vad.min_speech_duration = 0.25f;
        vc.silero_vad.window_size = 512;
        vc.silero_vad.max_speech_duration = 20.0f;
        vc.sample_rate = 16000;
        vc.num_threads = 1;
        vc.provider = "cpu";
        vad = pCreateVad(&vc, 30.0f);
        if (!vad) LOGI("VAD create failed — شغال من غير تقطيع صمتي");
    }
    SvCtx *c = new SvCtx();
    c->rec = rec; c->vad = vad;
    LOGI("SenseVoice loaded (vad=%d)", vad ? 1 : 0);
    return (jlong) (intptr_t) c;
}

extern "C" JNIEXPORT void JNICALL Java_com_tttt_subtitler_SvLib_nFree(JNIEnv *, jclass, jlong h) {
    std::lock_guard<std::mutex> lk(g_mu);
    SvCtx *c = (SvCtx *) (intptr_t) h;
    if (!c) return;
    if (c->vad) pDestroyVad(c->vad);
    if (c->rec) pDestroyRec(c->rec);
    delete c;
}

extern "C" JNIEXPORT jint JNICALL Java_com_tttt_subtitler_SvLib_nProgress(JNIEnv *, jclass) { return g_prog.load(); }

extern "C" JNIEXPORT jstring JNICALL Java_com_tttt_subtitler_SvLib_nLastErr(JNIEnv *env, jclass) {
    return env->NewStringUTF(g_err.c_str());
}

/** ناتج كل سطر: startMs<TAB>endMs<TAB>lang<TAB>text — أول سطر "ERR" لو في فشل */
extern "C" JNIEXPORT jstring JNICALL Java_com_tttt_subtitler_SvLib_nRun(
        JNIEnv *env, jclass, jlong h, jfloatArray pcm) {
    SvCtx *c = (SvCtx *) (intptr_t) h;
    if (!c || !c->rec) return env->NewStringUTF("ERR\tالجلسة مقفولة");
    jsize n = env->GetArrayLength(pcm);
    if (n < 1600) return env->NewStringUTF("");
    jfloat *samples = env->GetFloatArrayElements(pcm, nullptr);
    if (!samples) return env->NewStringUTF("ERR\tذاكرة ناقصة");

    struct Piece { double startSec; std::vector<float> audio; };
    std::vector<Piece> pieces;
    try {
        if (c->vad) {
            // تقطيع صمتي: كل مقطع كلام بيتفرّغ لوحده وبيكتشف لغته
            pVadReset(c->vad);
            const int WIN = 512;
            for (int i = 0; i < n; i += WIN) {
                int k = (i + WIN <= n) ? WIN : (n - i);
                pVadAccept(c->vad, samples + i, k);
            }
            std::vector<float> pad(16000 / 2, 0.0f);   // نصف ثانية صمت تقفل آخر مقطع
            pVadAccept(c->vad, pad.data(), (int32_t) pad.size());
            pVadFlush(c->vad);
            while (!pVadEmpty(c->vad)) {
                const SherpaOnnxSpeechSegment *seg = pVadFront(c->vad);
                if (seg && seg->start >= 0 && seg->n > 0) {
                    Piece p; p.startSec = (double) seg->start / 16000.0;
                    p.audio.assign(seg->samples, seg->samples + seg->n);
                    pieces.push_back(std::move(p));
                }
                if (seg) pDestroySeg(seg);
                pVadPop(c->vad);
            }
        } else {
            Piece p; p.startSec = 0.0;
            p.audio.assign(samples, samples + n);
            pieces.push_back(std::move(p));
        }
    } catch (...) {
        env->ReleaseFloatArrayElements(pcm, samples, JNI_ABORT);
        return env->NewStringUTF("ERR\tالتقطيع الصمتي فشل");
    }
    env->ReleaseFloatArrayElements(pcm, samples, JNI_ABORT);

    std::string out;
    int total = (int) pieces.size();
    if (total == 0) { g_prog = 100; return env->NewStringUTF(""); }
    for (int i = 0; i < total; i++) {
        g_prog = (i * 100) / total;
        const SherpaOnnxOfflineStream *st = pCreateStream(c->rec);
        if (!st) continue;
        pAcceptWave(st, 16000, pieces[i].audio.data(), (int32_t) pieces[i].audio.size());
        pDecode(c->rec, st);
        const SherpaOnnxOfflineRecognizerResult *r = pGetResult(st);
        if (r) {
            std::string txt = clean(r->text);
            std::string lg = clean(r->lang);
            if (!txt.empty()) {
                long startMs = (long) (pieces[i].startSec * 1000.0);
                long endMs = startMs + (long) (pieces[i].audio.size() * 1000.0 / 16000.0);
                char head[64];
                snprintf(head, sizeof(head), "%ld\t%ld\t", startMs, endMs);
                out += head; out += lg; out += '\t'; out += txt; out += '\n';
            }
            pDestroyResult(r);
        }
        pDestroyStream(st);
    }
    g_prog = 100;
    return env->NewStringUTF(out.c_str());
}

// ═══════════════════ (v2103) محرك التفريغ العربي (ArLib): نفس الجسر ونفس المكتبات المنزّلة، بإعداد transducer/whisper ═══════════════════
// kind: 1 = NeMo transducer (m1 encoder · m2 decoder · m3 joiner — موديل Drone) · 2 = Whisper (m1 encoder · m2 decoder). التشغيل/التحرير/التقدم/الخطأ بنفس دوال SvLib.
extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_ArLib_nLoad(
        JNIEnv *env, jclass, jstring libDir, jint kind, jstring m1, jstring m2, jstring m3, jstring tokens, jstring vadPath, jstring lang, jint threads) {
    std::lock_guard<std::mutex> lk(g_mu);
    auto grab = [&](jstring js) -> std::string {
        if (!js) return std::string();
        const char *c = env->GetStringUTFChars(js, nullptr);
        std::string r = c ? c : "";
        if (c) env->ReleaseStringUTFChars(js, c);
        return r;
    };
    std::string dir = grab(libDir), p1 = grab(m1), p2 = grab(m2), p3 = grab(m3), tp = grab(tokens), vp = grab(vadPath), lp = grab(lang);
    if (!loadApi(dir)) { LOGI("loadApi failed: %s", g_err.c_str()); return 0; }

    SherpaOnnxOfflineRecognizerConfig rc;
    memset(&rc, 0, sizeof(rc));
    rc.feat_config.sample_rate = 16000;
    rc.feat_config.feature_dim = 80;
    rc.model_config.tokens = tp.c_str();
    rc.model_config.num_threads = threads > 0 ? threads : 2;
    rc.model_config.provider = "cpu";
    if (kind == 1) {
        rc.model_config.transducer.encoder = p1.c_str();
        rc.model_config.transducer.decoder = p2.c_str();
        rc.model_config.transducer.joiner = p3.c_str();
        rc.model_config.model_type = "nemo_transducer";
    } else if (kind == 2) {
        rc.model_config.whisper.encoder = p1.c_str();
        rc.model_config.whisper.decoder = p2.c_str();
        rc.model_config.whisper.language = lp.empty() ? "ar" : lp.c_str();
        rc.model_config.whisper.task = "transcribe";
        rc.model_config.whisper.tail_paddings = -1;
    } else {
        g_err = "نوع موديل غير معروف";
        return 0;
    }
    rc.decoding_method = "greedy_search";
    const SherpaOnnxOfflineRecognizer *rec = pCreateRec(&rc);
    if (!rec) { g_err = "إنشاء المتعرّف فشل (موديل تالف أو رام ناقصة أو مكتبة قديمة)"; return 0; }

    const SherpaOnnxVoiceActivityDetector *vad = nullptr;
    if (!vp.empty()) {
        SherpaOnnxVadModelConfig vc;
        memset(&vc, 0, sizeof(vc));
        vc.silero_vad.model = vp.c_str();
        vc.silero_vad.threshold = 0.5f;
        vc.silero_vad.min_silence_duration = 0.5f;
        vc.silero_vad.min_speech_duration = 0.25f;
        vc.silero_vad.window_size = 512;
        vc.silero_vad.max_speech_duration = 20.0f;
        vc.sample_rate = 16000;
        vc.num_threads = 1;
        vc.provider = "cpu";
        vad = pCreateVad(&vc, 30.0f);
        if (!vad) LOGI("VAD create failed — شغال من غير تقطيع صمتي");
    }
    SvCtx *c = new SvCtx();
    c->rec = rec; c->vad = vad;
    LOGI("ArLib loaded kind=%d (vad=%d)", (int) kind, vad ? 1 : 0);
    return (jlong) (intptr_t) c;
}
extern "C" JNIEXPORT void JNICALL Java_com_tttt_subtitler_ArLib_nFree(JNIEnv *env, jclass k, jlong h) { Java_com_tttt_subtitler_SvLib_nFree(env, k, h); }
extern "C" JNIEXPORT jstring JNICALL Java_com_tttt_subtitler_ArLib_nRun(JNIEnv *env, jclass k, jlong h, jfloatArray pcm) { return Java_com_tttt_subtitler_SvLib_nRun(env, k, h, pcm); }
extern "C" JNIEXPORT jint JNICALL Java_com_tttt_subtitler_ArLib_nProgress(JNIEnv *env, jclass k) { return Java_com_tttt_subtitler_SvLib_nProgress(env, k); }
extern "C" JNIEXPORT jstring JNICALL Java_com_tttt_subtitler_ArLib_nLastErr(JNIEnv *env, jclass k) { return Java_com_tttt_subtitler_SvLib_nLastErr(env, k); }

// ── (v1585 — فويس علي) كشف اللغة: whisper-tiny عبر SpokenLanguageIdentification من نفس المكتبة ──
extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_LidLib_nLoad(
        JNIEnv *env, jclass, jstring libDir, jstring encoder, jstring decoder, jint threads) {
    std::lock_guard<std::mutex> lk(g_mu);
    const char *d = env->GetStringUTFChars(libDir, nullptr);
    const char *e = env->GetStringUTFChars(encoder, nullptr);
    const char *c = env->GetStringUTFChars(decoder, nullptr);
    std::string dir = d ? d : "", ep = e ? e : "", dp = c ? c : "";
    env->ReleaseStringUTFChars(libDir, d); env->ReleaseStringUTFChars(encoder, e); env->ReleaseStringUTFChars(decoder, c);
    if (!loadApi(dir)) { LOGI("LID loadApi failed: %s", g_err.c_str()); return 0; }
    SherpaOnnxSpokenLanguageIdentificationConfig lc;
    memset(&lc, 0, sizeof(lc));
    lc.whisper.encoder = ep.c_str();
    lc.whisper.decoder = dp.c_str();
    lc.whisper.tail_paddings = 0;
    lc.num_threads = threads > 0 ? threads : 1;
    lc.provider = "cpu";
    const SherpaOnnxSpokenLanguageIdentification *s = pCreateLid(&lc);
    if (!s) { g_err = "إنشاء كاشف اللغة فشل (موديل تالف أو رام ناقصة)"; return 0; }
    LOGI("LID loaded");
    return (jlong) (intptr_t) s;
}

extern "C" JNIEXPORT void JNICALL Java_com_tttt_subtitler_LidLib_nFree(JNIEnv *, jclass, jlong h) {
    std::lock_guard<std::mutex> lk(g_mu);
    const SherpaOnnxSpokenLanguageIdentification *s = (const SherpaOnnxSpokenLanguageIdentification *) (intptr_t) h;
    if (s) pDestroyLid(s);
}

/** بيرجّع كود اللغة («ja»/«en»/«ar»…) أو سلسلة فاضية عند الفشل */
extern "C" JNIEXPORT jstring JNICALL Java_com_tttt_subtitler_LidLib_nDetect(
        JNIEnv *env, jclass, jlong h, jfloatArray pcm) {
    const SherpaOnnxSpokenLanguageIdentification *s = (const SherpaOnnxSpokenLanguageIdentification *) (intptr_t) h;
    if (!s) return env->NewStringUTF("");
    jsize n = env->GetArrayLength(pcm);
    if (n < 1600) return env->NewStringUTF("");
    jfloat *samples = env->GetFloatArrayElements(pcm, nullptr);
    if (!samples) return env->NewStringUTF("");
    std::string lang;
    SherpaOnnxOfflineStream *st = pLidCreateStream(s);
    if (st) {
        pAcceptWave(st, 16000, samples, (int32_t) n);
        const SherpaOnnxSpokenLanguageIdentificationResult *r = pLidCompute(s, st);
        if (r) { lang = r->lang ? r->lang : ""; pDestroyLidResult(r); }
        pDestroyStream(st);
    }
    env->ReleaseFloatArrayElements(pcm, samples, JNI_ABORT);
    return env->NewStringUTF(lang.c_str());
}

// ═══════════════════ (v1586 — موافقة علي ٢:٢٢م) أدوات مركز الموديلات: تنقية/ترقيم/قراءة صوتية/متكلمين/VAD/OCR ═══════════════════
// كل الجسور بتستخدم نفس المكتبات المنزّلة (sense-libs2) عبر loadApi — وأي رمز ناقص بيعطّل أداته بس من غير ما يأثر على الباقي.
#include "onnxruntime_c_api.h"

typedef const SherpaOnnxOfflineSpeechDenoiser *(*FnCreateDnz)(const SherpaOnnxOfflineSpeechDenoiserConfig *);
typedef void (*FnDestroyDnz)(const SherpaOnnxOfflineSpeechDenoiser *);
typedef const SherpaOnnxDenoisedAudio *(*FnDnzRun)(const SherpaOnnxOfflineSpeechDenoiser *, const float *, int32_t, int32_t);
typedef void (*FnDestroyDnzAudio)(const SherpaOnnxDenoisedAudio *);
typedef const SherpaOnnxOfflinePunctuation *(*FnCreatePnc)(const SherpaOnnxOfflinePunctuationConfig *);
typedef void (*FnDestroyPnc)(const SherpaOnnxOfflinePunctuation *);
typedef const char *(*FnPncAdd)(const SherpaOnnxOfflinePunctuation *, const char *);
typedef void (*FnPncFree)(const char *);
typedef const SherpaOnnxOfflineTts *(*FnCreateTts)(const SherpaOnnxOfflineTtsConfig *);
typedef void (*FnDestroyTts)(const SherpaOnnxOfflineTts *);
typedef const SherpaOnnxGeneratedAudio *(*FnTtsGen)(const SherpaOnnxOfflineTts *, const char *, int32_t, float);
typedef void (*FnDestroyTtsAudio)(const SherpaOnnxGeneratedAudio *);
typedef int32_t (*FnTtsRate)(const SherpaOnnxOfflineTts *);
typedef const SherpaOnnxOfflineSpeakerDiarization *(*FnCreateDia)(const SherpaOnnxOfflineSpeakerDiarizationConfig *);
typedef void (*FnDestroyDia)(const SherpaOnnxOfflineSpeakerDiarization *);
typedef const SherpaOnnxOfflineSpeakerDiarizationResult *(*FnDiaProcess)(const SherpaOnnxOfflineSpeakerDiarization *, const float *, int32_t);
typedef int32_t (*FnDiaNumSpk)(const SherpaOnnxOfflineSpeakerDiarizationResult *);
typedef int32_t (*FnDiaNumSeg)(const SherpaOnnxOfflineSpeakerDiarizationResult *);
typedef const SherpaOnnxOfflineSpeakerDiarizationSegment *(*FnDiaSort)(const SherpaOnnxOfflineSpeakerDiarizationResult *);
typedef void (*FnDiaDestroyResult)(const SherpaOnnxOfflineSpeakerDiarizationResult *);
typedef void (*FnDiaDestroySegment)(const SherpaOnnxOfflineSpeakerDiarizationSegment *);
typedef const SherpaOnnxOfflineSourceSeparation *(*FnCreateSep)(const SherpaOnnxOfflineSourceSeparationConfig *);
typedef void (*FnDestroySep)(const SherpaOnnxOfflineSourceSeparation *);
typedef const SherpaOnnxSourceSeparationOutput *(*FnSepProcess)(const SherpaOnnxOfflineSourceSeparation *, const float *const *, int32_t, int32_t, int32_t);
typedef void (*FnDestroySepOut)(const SherpaOnnxSourceSeparationOutput *);
typedef int32_t (*FnSepStems)(const SherpaOnnxOfflineSourceSeparation *);
typedef int32_t (*FnSepRate)(const SherpaOnnxOfflineSourceSeparation *);

static FnCreateDnz pCreateDnz; static FnDestroyDnz pDestroyDnz; static FnDnzRun pDnzRun; static FnDestroyDnzAudio pDestroyDnzAudio;
static FnCreatePnc pCreatePnc; static FnDestroyPnc pDestroyPnc; static FnPncAdd pPncAdd; static FnPncFree pPncFree;
static FnCreateTts pCreateTts; static FnDestroyTts pDestroyTts; static FnTtsGen pTtsGen; static FnDestroyTtsAudio pDestroyTtsAudio; static FnTtsRate pTtsRate;
static FnCreateDia pCreateDia; static FnDestroyDia pDestroyDia; static FnDiaProcess pDiaProcess;
static FnDiaNumSpk pDiaNumSpk; static FnDiaNumSeg pDiaNumSeg; static FnDiaSort pDiaSort;
static FnDiaDestroyResult pDiaDestroyResult; static FnDiaDestroySegment pDiaDestroySegment;
static FnCreateSep pCreateSep; static FnDestroySep pDestroySep; static FnSepProcess pSepProcess;
static FnDestroySepOut pDestroySepOut; static FnSepStems pSepStems; static FnSepRate pSepRate;
static std::atomic<int> g_syms_tried{0};   // bitmask: 1=dnz 2=pnc 4=tts 8=dia 16=sep

// النداءات كلها من جوه دوال JNI ماسكة g_mu — ممنوع قفل تاني هنا (ميوتكس غير متكرر = deadlock)
static bool toolSyms(int which) {
    if (!g_api) return false;
    if ((g_syms_tried.load() & which) == which) return true;
    bool ok = true;
    if (which & 1) {
        ok &= sym(g_api, "SherpaOnnxCreateOfflineSpeechDenoiser", (void **) &pCreateDnz);
        ok &= sym(g_api, "SherpaOnnxDestroyOfflineSpeechDenoiser", (void **) &pDestroyDnz);
        ok &= sym(g_api, "SherpaOnnxOfflineSpeechDenoiserRun", (void **) &pDnzRun);
        ok &= sym(g_api, "SherpaOnnxDestroyDenoisedAudio", (void **) &pDestroyDnzAudio);
    }
    if (ok && (which & 2)) {
        ok &= sym(g_api, "SherpaOnnxCreateOfflinePunctuation", (void **) &pCreatePnc);
        ok &= sym(g_api, "SherpaOnnxDestroyOfflinePunctuation", (void **) &pDestroyPnc);
        ok &= sym(g_api, "SherpaOfflinePunctuationAddPunct", (void **) &pPncAdd);
        ok &= sym(g_api, "SherpaOfflinePunctuationFreeText", (void **) &pPncFree);
    }
    if (ok && (which & 4)) {
        ok &= sym(g_api, "SherpaOnnxCreateOfflineTts", (void **) &pCreateTts);
        ok &= sym(g_api, "SherpaOnnxDestroyOfflineTts", (void **) &pDestroyTts);
        ok &= sym(g_api, "SherpaOnnxOfflineTtsGenerate", (void **) &pTtsGen);
        ok &= sym(g_api, "SherpaOnnxDestroyOfflineTtsGeneratedAudio", (void **) &pDestroyTtsAudio);
        ok &= sym(g_api, "SherpaOnnxOfflineTtsSampleRate", (void **) &pTtsRate);
    }
    if (ok && (which & 8)) {
        ok &= sym(g_api, "SherpaOnnxCreateOfflineSpeakerDiarization", (void **) &pCreateDia);
        ok &= sym(g_api, "SherpaOnnxDestroyOfflineSpeakerDiarization", (void **) &pDestroyDia);
        ok &= sym(g_api, "SherpaOnnxOfflineSpeakerDiarizationProcess", (void **) &pDiaProcess);
        ok &= sym(g_api, "SherpaOnnxOfflineSpeakerDiarizationResultGetNumSpeakers", (void **) &pDiaNumSpk);
        ok &= sym(g_api, "SherpaOnnxOfflineSpeakerDiarizationResultGetNumSegments", (void **) &pDiaNumSeg);
        ok &= sym(g_api, "SherpaOnnxOfflineSpeakerDiarizationResultSortByStartTime", (void **) &pDiaSort);
        ok &= sym(g_api, "SherpaOnnxOfflineSpeakerDiarizationDestroyResult", (void **) &pDiaDestroyResult);
        ok &= sym(g_api, "SherpaOnnxOfflineSpeakerDiarizationDestroySegment", (void **) &pDiaDestroySegment);
    }
    if (ok && (which & 16)) {
        ok &= sym(g_api, "SherpaOnnxCreateOfflineSourceSeparation", (void **) &pCreateSep);
        ok &= sym(g_api, "SherpaOnnxDestroyOfflineSourceSeparation", (void **) &pDestroySep);
        ok &= sym(g_api, "SherpaOnnxOfflineSourceSeparationProcess", (void **) &pSepProcess);
        ok &= sym(g_api, "SherpaOnnxDestroySourceSeparationOutput", (void **) &pDestroySepOut);
        ok &= sym(g_api, "SherpaOnnxOfflineSourceSeparationGetNumberOfStems", (void **) &pSepStems);
        ok &= sym(g_api, "SherpaOnnxOfflineSourceSeparationGetOutputSampleRate", (void **) &pSepRate);
    }
    if (ok) g_syms_tried.fetch_or(which);
    return ok;
}

// ── تنقية الصوت (GTCRN) ──
extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_DnzLib_nLoad(JNIEnv *env, jclass, jstring libDir, jstring model, jint threads) {
    std::lock_guard<std::mutex> lk(g_mu);
    const char *d = env->GetStringUTFChars(libDir, nullptr);
    const char *m = env->GetStringUTFChars(model, nullptr);
    std::string dir = d ? d : "", mp = m ? m : "";
    env->ReleaseStringUTFChars(libDir, d); env->ReleaseStringUTFChars(model, m);
    if (!loadApi(dir)) return 0;
    if (!toolSyms(1)) { g_err = "المكتبة المنزّلة أقدم من اللازم (رمز التنقية ناقص) — حدّث «مكتبات التشغيل»"; return 0; }
    SherpaOnnxOfflineSpeechDenoiserConfig c; memset(&c, 0, sizeof(c));
    c.model.gtcrn.model = mp.c_str();
    c.model.num_threads = threads > 0 ? threads : 1;
    c.model.provider = "cpu";
    const SherpaOnnxOfflineSpeechDenoiser *s = pCreateDnz(&c);
    if (!s) { g_err = "إنشاء منقّي الصوت فشل (موديل تالف؟)"; return 0; }
    return (jlong) (intptr_t) s;
}
extern "C" JNIEXPORT void JNICALL Java_com_tttt_subtitler_DnzLib_nFree(JNIEnv *, jclass, jlong h) {
    std::lock_guard<std::mutex> lk(g_mu);
    if (h) pDestroyDnz((const SherpaOnnxOfflineSpeechDenoiser *) (intptr_t) h);
}
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_tttt_subtitler_DnzLib_nRun(JNIEnv *env, jclass, jlong h, jfloatArray pcm) {
    const SherpaOnnxOfflineSpeechDenoiser *s = (const SherpaOnnxOfflineSpeechDenoiser *) (intptr_t) h;
    if (!s) return nullptr;
    jsize n = env->GetArrayLength(pcm);
    if (n < 1600) return nullptr;
    jfloat *in = env->GetFloatArrayElements(pcm, nullptr);
    if (!in) return nullptr;
    const SherpaOnnxDenoisedAudio *r = pDnzRun(s, in, (int32_t) n, 16000);
    env->ReleaseFloatArrayElements(pcm, in, JNI_ABORT);
    if (!r || !r->samples || r->n <= 0) { if (r) pDestroyDnzAudio(r); return nullptr; }
    jfloatArray out = env->NewFloatArray(r->n);
    if (out) env->SetFloatArrayRegion(out, 0, r->n, r->samples);
    pDestroyDnzAudio(r);
    return out;
}

// ── الترقيم (ct-transformer zh/en) ──
extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_PncLib_nLoad(JNIEnv *env, jclass, jstring libDir, jstring model, jint threads) {
    std::lock_guard<std::mutex> lk(g_mu);
    const char *d = env->GetStringUTFChars(libDir, nullptr);
    const char *m = env->GetStringUTFChars(model, nullptr);
    std::string dir = d ? d : "", mp = m ? m : "";
    env->ReleaseStringUTFChars(libDir, d); env->ReleaseStringUTFChars(model, m);
    if (!loadApi(dir)) return 0;
    if (!toolSyms(2)) { g_err = "المكتبة المنزّلة أقدم من اللازم (رمز الترقيم ناقص) — حدّث «مكتبات التشغيل»"; return 0; }
    SherpaOnnxOfflinePunctuationConfig c; memset(&c, 0, sizeof(c));
    c.model.ct_transformer = mp.c_str();
    c.model.num_threads = threads > 0 ? threads : 1;
    c.model.provider = "cpu";
    const SherpaOnnxOfflinePunctuation *p = pCreatePnc(&c);
    if (!p) { g_err = "إنشاء موديل الترقيم فشل (موديل تالف؟)"; return 0; }
    return (jlong) (intptr_t) p;
}
extern "C" JNIEXPORT void JNICALL Java_com_tttt_subtitler_PncLib_nFree(JNIEnv *, jclass, jlong h) {
    std::lock_guard<std::mutex> lk(g_mu);
    if (h) pDestroyPnc((const SherpaOnnxOfflinePunctuation *) (intptr_t) h);
}
extern "C" JNIEXPORT jstring JNICALL Java_com_tttt_subtitler_PncLib_nAdd(JNIEnv *env, jclass, jlong h, jstring text) {
    const SherpaOnnxOfflinePunctuation *p = (const SherpaOnnxOfflinePunctuation *) (intptr_t) h;
    if (!p) return text;
    const char *t = env->GetStringUTFChars(text, nullptr);
    if (!t) return text;
    const char *r = pPncAdd(p, t);
    jstring out = r ? env->NewStringUTF(r) : text;
    if (r) pPncFree(r);
    env->ReleaseStringUTFChars(text, t);
    return out;
}

// ── القراءة الصوتية (Piper/VITS) ──
extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_TtsLib_nLoad(JNIEnv *env, jclass, jstring libDir, jstring model, jstring tokens, jstring dataDir, jint threads) {
    std::lock_guard<std::mutex> lk(g_mu);
    const char *d = env->GetStringUTFChars(libDir, nullptr);
    const char *m = env->GetStringUTFChars(model, nullptr);
    const char *t = env->GetStringUTFChars(tokens, nullptr);
    const char *dd = env->GetStringUTFChars(dataDir, nullptr);
    std::string dir = d ? d : "", mp = m ? m : "", tp = t ? t : "", dp = dd ? dd : "";
    env->ReleaseStringUTFChars(libDir, d); env->ReleaseStringUTFChars(model, m);
    env->ReleaseStringUTFChars(tokens, t); env->ReleaseStringUTFChars(dataDir, dd);
    if (!loadApi(dir)) return 0;
    if (!toolSyms(4)) { g_err = "المكتبة المنزّلة أقدم من اللازم (رمز القراءة الصوتية ناقص) — حدّث «مكتبات التشغيل»"; return 0; }
    SherpaOnnxOfflineTtsConfig c; memset(&c, 0, sizeof(c));
    c.model.vits.model = mp.c_str();
    c.model.vits.tokens = tp.c_str();
    c.model.vits.data_dir = dp.c_str();
    c.model.vits.noise_scale = 0.667f;
    c.model.vits.noise_scale_w = 0.8f;
    c.model.vits.length_scale = 1.0f;
    c.model.num_threads = threads > 0 ? threads : 2;
    c.model.provider = "cpu";
    c.max_num_sentences = 2;
    const SherpaOnnxOfflineTts *tts = pCreateTts(&c);
    if (!tts) { g_err = "إنشاء قارئ الصوت فشل (موديل تالف أو بيانات espeak ناقصة)"; return 0; }
    return (jlong) (intptr_t) tts;
}
extern "C" JNIEXPORT void JNICALL Java_com_tttt_subtitler_TtsLib_nFree(JNIEnv *, jclass, jlong h) {
    std::lock_guard<std::mutex> lk(g_mu);
    if (h) pDestroyTts((const SherpaOnnxOfflineTts *) (intptr_t) h);
}
extern "C" JNIEXPORT jint JNICALL Java_com_tttt_subtitler_TtsLib_nRate(JNIEnv *, jclass, jlong h) {
    if (!h) return 0;
    return pTtsRate((const SherpaOnnxOfflineTts *) (intptr_t) h);
}
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_tttt_subtitler_TtsLib_nGen(JNIEnv *env, jclass, jlong h, jstring text, jfloat speed) {
    const SherpaOnnxOfflineTts *tts = (const SherpaOnnxOfflineTts *) (intptr_t) h;
    if (!tts) return nullptr;
    const char *t = env->GetStringUTFChars(text, nullptr);
    if (!t) return nullptr;
    const SherpaOnnxGeneratedAudio *a = pTtsGen(tts, t, 0, speed > 0.2f ? speed : 1.0f);
    env->ReleaseStringUTFChars(text, t);
    if (!a || !a->samples || a->n <= 0) { if (a) pDestroyTtsAudio(a); return nullptr; }
    jfloatArray out = env->NewFloatArray(a->n);
    if (out) env->SetFloatArrayRegion(out, 0, a->n, a->samples);
    pDestroyTtsAudio(a);
    return out;
}

// ── تقسيم المتكلمين (pyannote + wespeaker) ──
extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_DiaLib_nLoad(JNIEnv *env, jclass, jstring libDir, jstring seg, jstring emb, jint threads) {
    std::lock_guard<std::mutex> lk(g_mu);
    const char *d = env->GetStringUTFChars(libDir, nullptr);
    const char *s = env->GetStringUTFChars(seg, nullptr);
    const char *e = env->GetStringUTFChars(emb, nullptr);
    std::string dir = d ? d : "", sp = s ? s : "", ep = e ? e : "";
    env->ReleaseStringUTFChars(libDir, d); env->ReleaseStringUTFChars(seg, s); env->ReleaseStringUTFChars(emb, e);
    if (!loadApi(dir)) return 0;
    if (!toolSyms(8)) { g_err = "المكتبة المنزّلة أقدم من اللازم (رمز تقسيم المتكلمين ناقص) — حدّث «مكتبات التشغيل»"; return 0; }
    SherpaOnnxOfflineSpeakerDiarizationConfig c; memset(&c, 0, sizeof(c));
    c.segmentation.pyannote.model = sp.c_str();
    c.segmentation.num_threads = threads > 0 ? threads : 1;
    c.segmentation.provider = "cpu";
    c.embedding.model = ep.c_str();
    c.embedding.num_threads = 1;
    c.embedding.provider = "cpu";
    c.clustering.num_clusters = -1;
    c.clustering.threshold = 0.5f;
    c.min_duration_on = 0.2f;
    c.min_duration_off = 0.3f;
    const SherpaOnnxOfflineSpeakerDiarization *sd = pCreateDia(&c);
    if (!sd) { g_err = "إنشاء موديل المتكلمين فشل (موديل تالف؟)"; return 0; }
    return (jlong) (intptr_t) sd;
}
extern "C" JNIEXPORT void JNICALL Java_com_tttt_subtitler_DiaLib_nFree(JNIEnv *, jclass, jlong h) {
    std::lock_guard<std::mutex> lk(g_mu);
    if (h) pDestroyDia((const SherpaOnnxOfflineSpeakerDiarization *) (intptr_t) h);
}
/** ناتج: سطر أول «عدد_المتكلمين» وبعدين سطر لكل مقطع: start<TAB>end<TAB>speaker */
extern "C" JNIEXPORT jstring JNICALL Java_com_tttt_subtitler_DiaLib_nRun(JNIEnv *env, jclass, jlong h, jfloatArray pcm) {
    const SherpaOnnxOfflineSpeakerDiarization *sd = (const SherpaOnnxOfflineSpeakerDiarization *) (intptr_t) h;
    if (!sd) return env->NewStringUTF("");
    jsize n = env->GetArrayLength(pcm);
    if (n < 8000) return env->NewStringUTF("");
    jfloat *in = env->GetFloatArrayElements(pcm, nullptr);
    if (!in) return env->NewStringUTF("");
    const SherpaOnnxOfflineSpeakerDiarizationResult *r = pDiaProcess(sd, in, (int32_t) n);
    env->ReleaseFloatArrayElements(pcm, in, JNI_ABORT);
    if (!r) return env->NewStringUTF("");
    int ns = pDiaNumSpk(r), nseg = pDiaNumSeg(r);
    const SherpaOnnxOfflineSpeakerDiarizationSegment *segs = pDiaSort(r);
    std::string out = std::to_string(ns) + "\n";
    for (int i = 0; i < nseg; i++) {
        char line[96];
        snprintf(line, sizeof(line), "%.3f\t%.3f\t%d\n", segs[i].start, segs[i].end, segs[i].speaker);
        out += line;
    }
    if (segs) pDiaDestroySegment(segs);
    pDiaDestroyResult(r);
    return env->NewStringUTF(out.c_str());
}

// ── VAD مستقل (silero — لقص الصمت قبل الرفع السحابي) ──
extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_VadLib_nLoad(JNIEnv *env, jclass, jstring libDir, jstring model) {
    std::lock_guard<std::mutex> lk(g_mu);
    const char *d = env->GetStringUTFChars(libDir, nullptr);
    const char *m = env->GetStringUTFChars(model, nullptr);
    std::string dir = d ? d : "", mp = m ? m : "";
    env->ReleaseStringUTFChars(libDir, d); env->ReleaseStringUTFChars(model, m);
    if (!loadApi(dir)) return 0;
    SherpaOnnxVadModelConfig vc; memset(&vc, 0, sizeof(vc));
    vc.silero_vad.model = mp.c_str();
    vc.silero_vad.threshold = 0.5f;
    vc.silero_vad.min_silence_duration = 0.5f;
    vc.silero_vad.min_speech_duration = 0.25f;
    vc.silero_vad.window_size = 512;
    vc.silero_vad.max_speech_duration = 20.0f;
    vc.sample_rate = 16000;
    vc.num_threads = 1;
    vc.provider = "cpu";
    const SherpaOnnxVoiceActivityDetector *v = pCreateVad(&vc, 60.0f);
    if (!v) { g_err = "إنشاء كاشف الصمت فشل"; return 0; }
    return (jlong) (intptr_t) v;
}
extern "C" JNIEXPORT void JNICALL Java_com_tttt_subtitler_VadLib_nFree(JNIEnv *, jclass, jlong h) {
    std::lock_guard<std::mutex> lk(g_mu);
    if (h) pDestroyVad((const SherpaOnnxVoiceActivityDetector *) (intptr_t) h);
}
/** بيرجّع FloatArray أزواج [بداية, نهاية] بالثواني لمقاطع الكلام */
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_tttt_subtitler_VadLib_nSegs(JNIEnv *env, jclass, jlong h, jfloatArray pcm) {
    const SherpaOnnxVoiceActivityDetector *v = (const SherpaOnnxVoiceActivityDetector *) (intptr_t) h;
    if (!v) return nullptr;
    jsize n = env->GetArrayLength(pcm);
    if (n < 1600) return nullptr;
    jfloat *in = env->GetFloatArrayElements(pcm, nullptr);
    if (!in) return nullptr;
    std::vector<float> spans;
    pVadReset(v);
    const int WIN = 512;
    for (int i = 0; i < n; i += WIN) { int k = (i + WIN <= n) ? WIN : (n - i); pVadAccept(v, in + i, k); }
    env->ReleaseFloatArrayElements(pcm, in, JNI_ABORT);
    std::vector<float> pad(8000, 0.0f);
    pVadAccept(v, pad.data(), (int32_t) pad.size());
    pVadFlush(v);
    while (!pVadEmpty(v)) {
        const SherpaOnnxSpeechSegment *seg = pVadFront(v);
        if (seg) {
            if (seg->start >= 0 && seg->n > 0) {
                spans.push_back((float) seg->start / 16000.0f);
                spans.push_back((float) (seg->start + seg->n) / 16000.0f);
            }
            pDestroySeg(seg);
        }
        pVadPop(v);
    }
    pVadReset(v);
    jfloatArray out = env->NewFloatArray((jsize) spans.size());
    if (out && !spans.empty()) env->SetFloatArrayRegion(out, 0, (jsize) spans.size(), spans.data());
    return out;
}


// ── (v1599 — أداة ١ المعتمدة) فصل المصدر: كاريوكي UVR MDX-Net — موسيقى بلا صوت + صوت بس ──
extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_SepLib_nLoad(JNIEnv *env, jclass, jstring libDir, jstring model, jint threads) {
    std::lock_guard<std::mutex> lk(g_mu);
    const char *d = env->GetStringUTFChars(libDir, nullptr);
    const char *m = env->GetStringUTFChars(model, nullptr);
    std::string dir = d ? d : "", mp = m ? m : "";
    env->ReleaseStringUTFChars(libDir, d); env->ReleaseStringUTFChars(model, m);
    if (!loadApi(dir)) return 0;
    if (!toolSyms(16)) { g_err = "المكتبة المنزّلة أقدم من اللازم (رمز فصل المصدر ناقص) — حدّث «مكتبات التشغيل»"; return 0; }
    SherpaOnnxOfflineSourceSeparationConfig c; memset(&c, 0, sizeof(c));
    c.model.uvr.model = mp.c_str();
    c.model.num_threads = threads > 0 ? threads : 1;
    c.model.provider = "cpu";
    const SherpaOnnxOfflineSourceSeparation *s = pCreateSep(&c);
    if (!s) { g_err = "إنشاء فاصل الصوت فشل (موديل تالف؟)"; return 0; }
    return (jlong) (intptr_t) s;
}
extern "C" JNIEXPORT void JNICALL Java_com_tttt_subtitler_SepLib_nFree(JNIEnv *, jclass, jlong h) {
    std::lock_guard<std::mutex> lk(g_mu);
    if (h && pDestroySep) pDestroySep((const SherpaOnnxOfflineSourceSeparation *) (intptr_t) h);
}
extern "C" JNIEXPORT jint JNICALL Java_com_tttt_subtitler_SepLib_nStems(JNIEnv *, jclass, jlong h) {
    const SherpaOnnxOfflineSourceSeparation *s = (const SherpaOnnxOfflineSourceSeparation *) (intptr_t) h;
    return (s && pSepStems) ? pSepStems(s) : 0;
}
extern "C" JNIEXPORT jint JNICALL Java_com_tttt_subtitler_SepLib_nRate(JNIEnv *, jclass, jlong h) {
    const SherpaOnnxOfflineSourceSeparation *s = (const SherpaOnnxOfflineSourceSeparation *) (intptr_t) h;
    return (s && pSepRate) ? pSepRate(s) : 0;
}
/** pcm: ستيريو متداخل [L0 R0 L1 R1 …]. الناتج: [stem0 متداخل | stem1 متداخل] (نفس الطول لكل واحد، بريت المخرج)، أو null عند الفشل */
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_tttt_subtitler_SepLib_nRun(JNIEnv *env, jclass, jlong h, jfloatArray pcm, jint rate) {
    const SherpaOnnxOfflineSourceSeparation *s = (const SherpaOnnxOfflineSourceSeparation *) (intptr_t) h;
    if (!s || !pSepProcess) return nullptr;
    jsize total = env->GetArrayLength(pcm);
    if (total < 44100 * 2) return nullptr;
    int32_t n = (int32_t) (total / 2);
    jfloat *in = env->GetFloatArrayElements(pcm, nullptr);
    if (!in) return nullptr;
    std::vector<float> L(n), R(n);
    for (int32_t i = 0; i < n; i++) { L[i] = in[2 * i]; R[i] = in[2 * i + 1]; }
    env->ReleaseFloatArrayElements(pcm, in, JNI_ABORT);
    const float *chans[2] = { L.data(), R.data() };
    const SherpaOnnxSourceSeparationOutput *out = pSepProcess(s, chans, 2, n, rate);
    if (!out || out->num_stems <= 0 || !out->stems) { if (out) pDestroySepOut(out); return nullptr; }
    int stems = out->num_stems; if (stems > 2) stems = 2;
    int32_t on = out->stems[0].n;
    if (on <= 0 || !out->stems[0].samples) { pDestroySepOut(out); return nullptr; }
    jfloatArray res = env->NewFloatArray((jsize) on * 2 * stems);
    if (!res) { pDestroySepOut(out); return nullptr; }
    std::vector<float> tmp((size_t) on * 2);
    for (int st = 0; st < stems; st++) {
        const SherpaOnnxSourceSeparationStem &stem = out->stems[st];
        if (stem.n != on || !stem.samples) { pDestroySepOut(out); return nullptr; }
        if (stem.num_channels == 1) {
            for (int32_t i = 0; i < on; i++) { tmp[2 * i] = stem.samples[0][i]; tmp[2 * i + 1] = stem.samples[0][i]; }
        } else {
            for (int32_t i = 0; i < on; i++) { tmp[2 * i] = stem.samples[0][i]; tmp[2 * i + 1] = stem.samples[1][i]; }
        }
        env->SetFloatArrayRegion(res, (jsize) st * on * 2, (jsize) on * 2, tmp.data());
    }
    pDestroySepOut(out);
    return res;
}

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

// ═══════════════════ (v2171) Supertonic 3 (عربي) عبر sherpa-onnx — نفس المكتبات المنزّلة ═══════════════════
typedef const SherpaOnnxGeneratedAudio *(*FnTtsGenCfg)(const SherpaOnnxOfflineTts *, const char *, const SherpaOnnxGenerationConfig *, SherpaOnnxGeneratedAudioProgressCallbackWithArg, void *);
static FnTtsGenCfg pTtsGenCfg = nullptr;

extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_StLib_nLoad(JNIEnv *env, jclass, jstring libDir, jstring modelDir, jint threads) {
    std::lock_guard<std::mutex> lk(g_mu);
    const char *d = env->GetStringUTFChars(libDir, nullptr);
    const char *m = env->GetStringUTFChars(modelDir, nullptr);
    std::string dir = d ? d : "", md = m ? m : "";
    env->ReleaseStringUTFChars(libDir, d); env->ReleaseStringUTFChars(modelDir, m);
    if (!loadApi(dir)) return 0;
    if (!toolSyms(4) || !sym(g_api, "SherpaOnnxOfflineTtsGenerateWithConfig", (void **) &pTtsGenCfg)) {
        g_err = "المكتبة المنزّلة أقدم من اللازم — حدّث «مكتبات التشغيل»"; return 0;
    }
    std::string dp = md + "/duration_predictor.int8.onnx", te = md + "/text_encoder.int8.onnx";
    std::string ve = md + "/vector_estimator.int8.onnx", vo = md + "/vocoder.int8.onnx";
    std::string js = md + "/tts.json", ui = md + "/unicode_indexer.bin", vs = md + "/voice.bin";
    SherpaOnnxOfflineTtsConfig c; memset(&c, 0, sizeof(c));
    c.model.supertonic.duration_predictor = dp.c_str();
    c.model.supertonic.text_encoder = te.c_str();
    c.model.supertonic.vector_estimator = ve.c_str();
    c.model.supertonic.vocoder = vo.c_str();
    c.model.supertonic.tts_json = js.c_str();
    c.model.supertonic.unicode_indexer = ui.c_str();
    c.model.supertonic.voice_style = vs.c_str();
    c.model.num_threads = threads > 0 ? threads : 2;
    c.model.provider = "cpu";
    c.max_num_sentences = 1;
    const SherpaOnnxOfflineTts *tts = pCreateTts(&c);
    if (!tts) { g_err = "تحميل Supertonic فشل (ملف تالف أو رام ناقصة)"; return 0; }
    return (jlong) (intptr_t) tts;
}
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_tttt_subtitler_StLib_nGen(JNIEnv *env, jclass, jlong h, jstring text, jint sid, jfloat speed, jint steps) {
    const SherpaOnnxOfflineTts *tts = (const SherpaOnnxOfflineTts *) (intptr_t) h;
    if (!tts || !pTtsGenCfg) return nullptr;
    const char *t = env->GetStringUTFChars(text, nullptr);
    if (!t) return nullptr;
    SherpaOnnxGenerationConfig g; memset(&g, 0, sizeof(g));
    g.silence_scale = 0.2f;
    g.speed = speed > 0.2f ? speed : 1.0f;
    g.sid = sid;
    g.num_steps = steps > 0 ? steps : 5;
    g.extra = "{\"lang\": \"ar\"}";
    const SherpaOnnxGeneratedAudio *a = pTtsGenCfg(tts, t, &g, nullptr, nullptr);
    env->ReleaseStringUTFChars(text, t);
    if (!a || !a->samples || a->n <= 0) { if (a) pDestroyTtsAudio(a); return nullptr; }
    jfloatArray out = env->NewFloatArray(a->n);
    if (out) env->SetFloatArrayRegion(out, 0, a->n, a->samples);
    pDestroyTtsAudio(a);
    return out;
}

// ═══════════════════ (v2171) FastPitch + HiFi-GAN (nipponjo) بجلسات ONNX Runtime مباشرة ═══════════════════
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

extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_FpLib_nLoad(JNIEnv *env, jclass, jstring libDir, jstring mel, jstring voc, jint threads) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    const char *d = env->GetStringUTFChars(libDir, nullptr);
    const char *m = env->GetStringUTFChars(mel, nullptr);
    const char *v = env->GetStringUTFChars(voc, nullptr);
    std::string dir = d ? d : "", mp = m ? m : "", vp = v ? v : "";
    env->ReleaseStringUTFChars(libDir, d); env->ReleaseStringUTFChars(mel, m); env->ReleaseStringUTFChars(voc, v);
    if (!tvApi(dir)) return 0;
    FpCtx *c = new FpCtx();
    if (!fpOk(g_tvApi->CreateEnv(ORT_LOGGING_LEVEL_WARNING, "joyboy-fp", &c->env), "بيئة ONNX")) { fpFree(c); return 0; }
    OrtSessionOptions *o = nullptr;
    if (!fpOk(g_tvApi->CreateSessionOptions(&o), "إعدادات الجلسة")) { fpFree(c); return 0; }
    g_tvApi->SetIntraOpNumThreads(o, threads > 0 ? threads : 2);
    g_tvApi->SetSessionGraphOptimizationLevel(o, ORT_ENABLE_ALL);
    bool ok = fpOk(g_tvApi->CreateSession(c->env, mp.c_str(), o, &c->mel), "تحميل FastPitch")
           && fpOk(g_tvApi->CreateSession(c->env, vp.c_str(), o, &c->voc), "تحميل HiFi-GAN")
           && fpOk(g_tvApi->CreateCpuMemoryInfo(OrtArenaAllocator, OrtMemTypeDefault, &c->mem), "ذاكرة ONNX");
    g_tvApi->ReleaseSessionOptions(o);
    if (!ok) { fpFree(c); return 0; }
    return (jlong) (intptr_t) c;
}

extern "C" JNIEXPORT void JNICALL Java_com_tttt_subtitler_FpLib_nFree(JNIEnv *, jclass, jlong h) {
    std::lock_guard<std::mutex> lk(g_tvMu);
    if (h && g_tvApi) fpFree((FpCtx *) (intptr_t) h);
}

/** tokens [1,N] → mel (FastPitch) → موجة 22050 هرتز (HiFi-GAN) */
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_tttt_subtitler_FpLib_nGen(JNIEnv *env, jclass, jlong h, jlongArray tokens, jint speaker, jfloat pace, jfloat pitchMul, jfloat pitchAdd) {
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
            ok = fpOk(g_tvApi->Run(c->mel, nullptr, names, (const OrtValue *const *) in, 5, outs, 1, &mel), "FastPitch");
        }
        if (melName) al->Free(al, melName);
        char *wavName = nullptr;
        if (ok) ok = fpOk(g_tvApi->SessionGetOutputName(c->voc, 0, al, &wavName), "اسم المخرج");
        if (ok) {
            const char *vin[1] = {"input"};
            const char *vout[1] = {wavName};
            const OrtValue *vv[1] = {mel};
            ok = fpOk(g_tvApi->Run(c->voc, nullptr, vin, vv, 1, vout, 1, &wav), "HiFi-GAN");
        }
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
