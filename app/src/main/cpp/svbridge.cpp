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
