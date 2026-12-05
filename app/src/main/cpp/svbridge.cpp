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

// ── OCR (RapidOCR PP-OCR على onnxruntime مباشرة) ──
struct OcrCtx {
    OrtEnv *env = nullptr;
    OrtSession *det = nullptr;
    OrtSession *rec = nullptr;
    OrtMemoryInfo *mem = nullptr;
    OrtAllocator *alloc = nullptr;
    std::vector<std::string> dict;   // السطر الأول placeholder للـ blank
};

static const OrtApi *ortApi() {
    if (!g_ort) return nullptr;
    OrtApiBase *base = (OrtApiBase *) dlsym(g_ort, "OrtGetApiBase");
    if (!base) { g_err = "ORT مابيصدّرش OrtGetApiBase"; return nullptr; }
    return base->GetApi(ORT_API_VERSION);
}

static jlong ocrLoadImpl(JNIEnv *env, jstring libDir, jstring detPath, jstring recPath, jstring dictTxt, jint safe) {
    std::lock_guard<std::mutex> lk(g_mu);
    const char *d = env->GetStringUTFChars(libDir, nullptr);
    const char *dp = env->GetStringUTFChars(detPath, nullptr);
    const char *rp = env->GetStringUTFChars(recPath, nullptr);
    const char *dt = env->GetStringUTFChars(dictTxt, nullptr);
    std::string dir = d ? d : "", det = dp ? dp : "", rec = rp ? rp : "", dictS = dt ? dt : "";
    env->ReleaseStringUTFChars(libDir, d); env->ReleaseStringUTFChars(detPath, dp);
    env->ReleaseStringUTFChars(recPath, rp); env->ReleaseStringUTFChars(dictTxt, dt);
    if (!loadApi(dir)) return 0;   // بيفتح g_ort (libonnxruntime) — كافي لـ OCR من غير sherpa
    const OrtApi *A = ortApi();
    if (!A) return 0;
    OcrCtx *c = new OcrCtx();
    OrtStatus *st = A->CreateEnv(ORT_LOGGING_LEVEL_WARNING, "ocr", &c->env);
    if (st) { A->ReleaseStatus(st); g_err = "OCR: إنشاء البيئة فشل"; delete c; return 0; }
    A->CreateCpuMemoryInfo(OrtArenaAllocator, OrtMemTypeDefault, &c->mem);
    A->GetAllocatorWithDefaultOptions(&c->alloc);
    OrtSessionOptions *so = nullptr;
    A->CreateSessionOptions(&so);
    if (so) A->SetIntraOpNumThreads(so, safe ? 1 : 2);
    if (so && safe) {   // (v1724) وضع آمن بعد كراش تهيئة: خيط واحد من غير spinning ولا arena ولا تحسين مخطّط
        OrtStatus *s1 = A->DisableCpuMemArena(so); if (s1) A->ReleaseStatus(s1);
        OrtStatus *s2 = A->DisableMemPattern(so); if (s2) A->ReleaseStatus(s2);
        OrtStatus *s3 = A->SetSessionGraphOptimizationLevel(so, ORT_DISABLE_ALL); if (s3) A->ReleaseStatus(s3);
        OrtStatus *s4 = A->AddSessionConfigEntry(so, "session.intra_op.allow_spinning", "0"); if (s4) A->ReleaseStatus(s4);
    }
    st = A->CreateSession(c->env, det.c_str(), so, &c->det);
    if (st) { std::string msg = A->GetErrorMessage(st); A->ReleaseStatus(st); g_err = "OCR: موديل الكشف تالف: " + msg.substr(0, 120); if (so) A->ReleaseSessionOptions(so); delete c; return 0; }
    st = A->CreateSession(c->env, rec.c_str(), so, &c->rec);
    if (st) { std::string msg = A->GetErrorMessage(st); A->ReleaseStatus(st); g_err = "OCR: موديل التعرّف تالف: " + msg.substr(0, 120); if (so) A->ReleaseSessionOptions(so); delete c; return 0; }
    if (so) A->ReleaseSessionOptions(so);
    c->dict.push_back("#");   // خانة 0 = blank
    size_t p = 0;
    while (p < dictS.size()) {
        size_t nl = dictS.find('\n', p);
        std::string line = (nl == std::string::npos) ? dictS.substr(p) : dictS.substr(p, nl - p);
        if (!line.empty() && line.back() == '\r') line.pop_back();
        if (!line.empty()) c->dict.push_back(line);
        if (nl == std::string::npos) break;
        p = nl + 1;
    }
    if (c->dict.size() < 10) { g_err = "OCR: قاموس الحروف ناقص"; delete c; return 0; }
    LOGI("OCR loaded (dict=%zu)", c->dict.size());
    return (jlong) (intptr_t) c;
}
// (v1749) كراش nLoad النيتف على Infinix/MediaTek: حارس إشارات حوالين التهيئة. SIGSEGV/SIGILL/SIGBUS/SIGFPE على نفس الخيط بتتحوّل لرجوع 0 + سبب في g_err
// (الإشارة + عنوان العطل + المكتبة والإزاحة) بدل ما التطبيق يقفل — فالـOCR بيتعطّل بأدب واللوج بيقول فين الجذر. الوضع الآمن = خيط واحد فمفيش thread pool بيعمل العطل على خيط تاني.
#include <csignal>
#include <csetjmp>
#include <unistd.h>
#include <sys/syscall.h>
#include <ucontext.h>
static sigjmp_buf g_ocrJb;
static volatile sig_atomic_t g_ocrSig = 0;
static volatile sig_atomic_t g_ocrCode = 0;
static volatile uintptr_t g_ocrAddr = 0;
static volatile uintptr_t g_ocrPc = 0;
static volatile pid_t g_ocrTid = 0;
static void ocrCrashHandler(int sig, siginfo_t *si, void *uc) {
    if ((pid_t) syscall(SYS_gettid) != g_ocrTid) { signal(sig, SIG_DFL); return; }   // خيط تاني: سيب النظام يتصرف (نفس السلوك القديم)
    g_ocrSig = sig; g_ocrCode = si ? si->si_code : 0; g_ocrAddr = si ? (uintptr_t) si->si_addr : 0;
#if defined(__aarch64__)
    g_ocrPc = uc ? (uintptr_t) ((ucontext_t *) uc)->uc_mcontext.pc : 0;
#else
    (void) uc; g_ocrPc = 0;
#endif
    siglongjmp(g_ocrJb, 1);
}
extern "C" JNIEXPORT jlong JNICALL Java_com_tttt_subtitler_OcrLib_nLoad(JNIEnv *env, jclass, jstring libDir, jstring detPath, jstring recPath, jstring dictTxt, jint safe) {
    static const int sigs[] = {SIGSEGV, SIGILL, SIGBUS, SIGFPE};
    struct sigaction sa, olds[4];
    memset(&sa, 0, sizeof(sa));
    sa.sa_sigaction = ocrCrashHandler; sa.sa_flags = SA_SIGINFO | SA_NODEFER; sigemptyset(&sa.sa_mask);
    g_ocrSig = 0; g_ocrTid = (pid_t) syscall(SYS_gettid);
    for (int i = 0; i < 4; i++) sigaction(sigs[i], &sa, &olds[i]);
    jlong r = 0;
    if (sigsetjmp(g_ocrJb, 1) == 0) {
        r = ocrLoadImpl(env, libDir, detPath, recPath, dictTxt, safe);
    } else {
        r = 0;
        g_mu.unlock();   // القفل كان ماسكه الخيط ده وقت العطل (destructor اتخطّى بالـlongjmp)
        Dl_info di; memset(&di, 0, sizeof(di));
        const char *lib = "?"; uintptr_t off = 0;
        if (g_ocrPc && dladdr((void *) g_ocrPc, &di) && di.dli_fname) { lib = di.dli_fname; off = g_ocrPc - (uintptr_t) di.dli_fbase; }
        char buf[360];
        snprintf(buf, sizeof(buf), "OCR: كراش نيتف اتمسك في التهيئة — إشارة=%d code=%d addr=0x%lx pc-lib=%s +0x%lx", (int) g_ocrSig, (int) g_ocrCode, (unsigned long) g_ocrAddr, lib, (unsigned long) off);
        g_err = buf;
        LOGI("%s", buf);
    }
    for (int i = 0; i < 4; i++) sigaction(sigs[i], &olds[i], nullptr);
    return r;
}
extern "C" JNIEXPORT void JNICALL Java_com_tttt_subtitler_OcrLib_nFree(JNIEnv *, jclass, jlong h) {
    std::lock_guard<std::mutex> lk(g_mu);
    OcrCtx *c = (OcrCtx *) (intptr_t) h;
    if (!c) return;
    const OrtApi *A = ortApi();
    if (A) {
        if (c->det) A->ReleaseSession(c->det);
        if (c->rec) A->ReleaseSession(c->rec);
        if (c->mem) A->ReleaseMemoryInfo(c->mem);
        if (c->env) A->ReleaseEnv(c->env);
    }
    delete c;
}

// تحويل بيكسل ARGB ← قنوات RGB منفصلة مطبّعة + تغيير حجم bilinear
static void resizeNorm(const jint *px, int w, int h, int dw, int dh, float *out, bool norm255, float m0, float m1, float m2, float s0, float s1, float s2) {
    for (int y = 0; y < dh; y++) {
        float fy = (y + 0.5f) * h / dh - 0.5f; if (fy < 0) fy = 0; if (fy > h - 1) fy = h - 1;
        int y0 = (int) fy; int y1 = y0 + 1 < h ? y0 + 1 : y0; float wy = fy - y0;
        for (int x = 0; x < dw; x++) {
            float fx = (x + 0.5f) * w / dw - 0.5f; if (fx < 0) fx = 0; if (fx > w - 1) fx = w - 1;
            int x0 = (int) fx; int x1 = x0 + 1 < w ? x0 + 1 : x0; float wx = fx - x0;
            for (int ch = 0; ch < 3; ch++) {
                auto get = [&](int xx, int yy) {
                    jint p = px[yy * w + xx];
                    int v = ch == 0 ? (p >> 16) & 255 : ch == 1 ? (p >> 8) & 255 : p & 255;
                    return (float) v;
                };
                float val = get(x0, y0) * (1 - wx) * (1 - wy) + get(x1, y0) * wx * (1 - wy) + get(x0, y1) * (1 - wx) * wy + get(x1, y1) * wx * wy;
                if (norm255) val = val / 255.0f;
                float mean = ch == 0 ? m0 : ch == 1 ? m1 : m2;
                float std_ = ch == 0 ? s0 : ch == 1 ? s1 : s2;
                out[(int64_t) ch * dh * dw + (int64_t) y * dw + x] = (val - mean) / std_;
            }
        }
    }
}

static OrtValue *runModel(const OrtApi *A, OrtSession *sess, OrtAllocator *alloc, OrtMemoryInfo *mem, float *data, const int64_t *shape, size_t dims) {
    OrtValue *in = nullptr;
    OrtStatus *st = A->CreateTensorWithDataAsOrtValue(mem, data, sizeof(float) * shape[0] * shape[1] * shape[2] * shape[3], shape, dims, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in);
    if (st) { A->ReleaseStatus(st); return nullptr; }
    char *inName = nullptr, *outName = nullptr;
    A->SessionGetInputName(sess, 0, alloc, &inName);
    A->SessionGetOutputName(sess, 0, alloc, &outName);
    const char *inN[1] = {inName}; const char *outN[1] = {outName};
    OrtValue *out = nullptr;
    st = A->Run(sess, nullptr, inN, (const OrtValue *const *) &in, 1, outN, 1, &out);
    if (inName) A->AllocatorFree(alloc, inName);
    if (outName) A->AllocatorFree(alloc, outName);
    A->ReleaseValue(in);
    if (st) { A->ReleaseStatus(st); return nullptr; }
    return out;
}

/** ناتج: سطر لكل نص متعرّف عليه مرتّب من فوق لتحت */
extern "C" JNIEXPORT jstring JNICALL Java_com_tttt_subtitler_OcrLib_nRun(JNIEnv *env, jclass, jlong h, jintArray pixels, jint w, jint hh) {
    OcrCtx *c = (OcrCtx *) (intptr_t) h;
    if (!c || !c->det || !c->rec) return env->NewStringUTF("");
    const OrtApi *A = ortApi();
    if (!A) return env->NewStringUTF("");
    jint *px = env->GetIntArrayElements(pixels, nullptr);
    if (!px) return env->NewStringUTF("");
    // ── كشف: أكبر ضلع ≤ 960 ومضاعف 32 ──
    int maxSide = 960;
    float scale = 1.0f;
    int mx = w > hh ? w : hh;
    if (mx > maxSide) scale = (float) maxSide / mx;
    int dw = (int) (w * scale); int dh = (int) (hh * scale);
    dw = (dw + 31) / 32 * 32; dh = (dh + 31) / 32 * 32;
    if (dw < 32) dw = 32; if (dh < 32) dh = 32;
    std::vector<float> inDet((int64_t) 3 * dh * dw);
    resizeNorm(px, w, hh, dw, dh, inDet.data(), true, 0.485f, 0.456f, 0.406f, 0.229f, 0.224f, 0.225f);
    int64_t detShape[4] = {1, 3, dh, dw};
    OrtValue *detOut = runModel(A, c->det, c->alloc, c->mem, inDet.data(), detShape, 4);
    if (!detOut) { env->ReleaseIntArrayElements(pixels, px, JNI_ABORT); g_err = "OCR: تشغيل الكشف فشل"; return env->NewStringUTF(""); }
    float *prob = nullptr;
    A->GetTensorMutableData(detOut, (void **) &prob);
    // قناع + مكوّنات متصلة (تسمية بمسحين)
    std::vector<int> lbl((size_t) dh * dw, 0);
    int nextL = 1;
    std::vector<int> parent(1 << 16);
    auto find = [&](int a) { while (parent[a] != a) a = parent[a] = parent[parent[a]]; return a; };
    for (int i = 0; i < (int) parent.size(); i++) parent[i] = i;
    for (int y = 0; y < dh; y++) for (int x = 0; x < dw; x++) {
        if (prob[y * dw + x] <= 0.3f) continue;
        int up = (y > 0) ? lbl[(y - 1) * dw + x] : 0;
        int lf = (x > 0) ? lbl[y * dw + x - 1] : 0;
        if (up && lf) { int ra = find(up), rb = find(lf); if (ra != rb) parent[rb] = ra; lbl[y * dw + x] = ra; }
        else if (up || lf) lbl[y * dw + x] = up ? up : lf;
        else if (nextL < (1 << 16) - 1) lbl[y * dw + x] = nextL++;
    }
    struct Box { int x0, y0, x1, y1, n; };
    std::vector<Box> boxes(nextL, Box{dw, dh, 0, 0, 0});
    for (int y = 0; y < dh; y++) for (int x = 0; x < dw; x++) {
        int l = lbl[y * dw + x]; if (!l) continue;
        Box &b = boxes[find(l)];
        if (x < b.x0) b.x0 = x; if (x > b.x1) b.x1 = x;
        if (y < b.y0) b.y0 = y; if (y > b.y1) b.y1 = y;
        b.n++;
    }
    A->ReleaseValue(detOut);
    std::vector<Box> good;
    for (auto &b : boxes) {
        if (b.n < 40 || b.x1 <= b.x0 || b.y1 <= b.y0) continue;
        // إحداثيات الصورة الأصلية + توسيع خفيف (تقريب unclip)
        float inv = 1.0f / scale;
        float ex = (b.y1 - b.y0) * inv * 0.18f;
        int X0 = (int) (b.x0 * inv - ex); int X1 = (int) (b.x1 * inv + ex);
        int Y0 = (int) (b.y0 * inv - ex); int Y1 = (int) (b.y1 * inv + ex);
        if (X0 < 0) X0 = 0; if (Y0 < 0) Y0 = 0; if (X1 >= w) X1 = w - 1; if (Y1 >= hh) Y1 = hh - 1;
        if (X1 - X0 < 8 || Y1 - Y0 < 6) continue;
        good.push_back(Box{X0, Y0, X1, Y1, b.n});
    }
    std::sort(good.begin(), good.end(), [](const Box &a, const Box &b) { return a.y0 != b.y0 ? a.y0 < b.y0 : a.x0 < b.x0; });
    if (good.size() > 20) good.resize(20);
    // ── تعرّف لكل صندوق ──
    std::string out;
    const int RW = 320, RH = 48;
    for (auto &b : good) {
        int cw = b.x1 - b.x0 + 1, chh = b.y1 - b.y0 + 1;
        std::vector<jint> crop((size_t) cw * chh);
        for (int y = 0; y < chh; y++) memcpy(&crop[(size_t) y * cw], &px[(size_t) (b.y0 + y) * w + b.x0], cw * sizeof(jint));
        std::vector<float> inRec((int64_t) 3 * RH * RW);
        resizeNorm(crop.data(), cw, chh, RW, RH, inRec.data(), false, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f);
        int64_t recShape[4] = {1, 3, RH, RW};
        OrtValue *recOut = runModel(A, c->rec, c->alloc, c->mem, inRec.data(), recShape, 4);
        if (!recOut) continue;
        float *logits = nullptr;
        A->GetTensorMutableData(recOut, (void **) &logits);
        OrtTensorTypeAndShapeInfo *info = nullptr;
        A->GetTensorTypeAndShape(recOut, &info);
        int64_t dimsA[4] = {0}; size_t nd = 0;
        if (info) { A->GetDimensionsCount(info, &nd); if (nd <= 4) A->GetDimensions(info, dimsA, nd); }
        int64_t T = nd >= 2 ? dimsA[1] : 0, C = nd >= 3 ? dimsA[2] : 0;
        if (info) A->ReleaseTensorTypeAndShapeInfo(info);
        if (T > 0 && C > 0 && logits) {
            int prev = 0;
            for (int64_t t = 0; t < T; t++) {
                int best = 0; float bv = -1e30f;
                for (int64_t k = 0; k < C; k++) { float v = logits[t * C + k]; if (v > bv) { bv = v; best = (int) k; } }
                if (best != 0 && best != prev && best < (int) c->dict.size()) out += c->dict[best];
                prev = best;
            }
            out += "\n";
        }
        A->ReleaseValue(recOut);
    }
    env->ReleaseIntArrayElements(pixels, px, JNI_ABORT);
    while (!out.empty() && out.back() == '\n') out.pop_back();
    return env->NewStringUTF(out.c_str());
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
