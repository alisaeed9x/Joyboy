// جسر محرك تليجرام (TinyASR): صغير جوه الـAPK، و libtinyasr.so بتتنزّل من مركز الموديلات وتتفتح بـ dlopen.
#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include <jni.h>
#include <dlfcn.h>
#include <sched.h>
#include <unistd.h>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <mutex>
#include <string>

typedef uint32_t (*FnVersion)();
typedef void *(*FnLoad)(const char *, const char *, char *, size_t);
typedef void (*FnFree)(void *);
typedef void (*FnThreads)(void *, uint32_t);
typedef void *(*FnFileNew)(const void *, const char *, uint32_t, char *, size_t);
typedef void (*FnPush)(void *, const float *, size_t);
typedef void (*FnFinish)(void *);
typedef const char *(*FnNext)(void *);
typedef void *(*FnLidLoad)(const uint8_t *, size_t);
typedef int32_t (*FnLidVad)(void *, const uint8_t *, size_t);
typedef int32_t (*FnLidDetect)(const void *, const float *, size_t, const char *, char *, size_t, float *);

static FnVersion pVersion; static FnLoad pLoad; static FnFree pFree; static FnThreads pThreads;
static FnFileNew pFileNew; static FnPush pPush; static FnFinish pFinish; static FnNext pNext; static FnFree pFileFree;
static FnLidLoad pLidLoad; static FnFree pLidFree; static FnLidVad pLidVad; static FnLidDetect pLidDetect;
static void *g_lib = nullptr;
static std::string g_err;
static std::mutex g_mu;
static void *g_lid = nullptr;
static std::string g_lidPath;

// (v2288) الأنوية الكبيرة: خلط الكبيرة بالصغيرة بيبطّأ TinyASR جدًا (كل خطوة بتستنى أبطأ خيط)
static int coreValue(int i) {
    const char *files[] = {"/sys/devices/system/cpu/cpu%d/cpu_capacity", "/sys/devices/system/cpu/cpu%d/cpufreq/cpuinfo_max_freq"};
    for (const char *fmt : files) {
        char path[96]; snprintf(path, sizeof path, fmt, i);
        FILE *f = fopen(path, "r");
        if (!f) continue;
        int v = 0; int ok = fscanf(f, "%d", &v); fclose(f);
        if (ok == 1 && v > 0) return v;
    }
    return 0;
}

static int bigSet(cpu_set_t *set) {
    long n = sysconf(_SC_NPROCESSORS_CONF);
    if (n > 64) n = 64;
    int val[64], mx = 0;
    for (int i = 0; i < n; i++) { val[i] = coreValue(i); if (val[i] > mx) mx = val[i]; }
    CPU_ZERO(set);
    if (mx == 0) return 0;
    int big = 0;
    for (int pct = 90; pct >= 70 && big < 2; pct -= 20) {
        CPU_ZERO(set); big = 0;
        for (int i = 0; i < n; i++) if ((long long) val[i] * 100 >= (long long) mx * pct) { CPU_SET(i, set); big++; }
    }
    return big;
}

// بيثبّت الخيط على الأنوية الكبيرة طول النداء وبيرجّعه زي ما كان
struct BigPin {
    cpu_set_t old;
    bool pinned = false;
    BigPin() {
        cpu_set_t big;
        if (bigSet(&big) > 0 && sched_getaffinity(0, sizeof old, &old) == 0) pinned = sched_setaffinity(0, sizeof big, &big) == 0;
    }
    ~BigPin() { if (pinned) sched_setaffinity(0, sizeof old, &old); }
};

static bool sym(const char *n, void **out) {
    *out = dlsym(g_lib, n);
    if (!*out) g_err = std::string("رمز ناقص: ") + n;
    return *out != nullptr;
}

static bool openLib(const std::string &path) {
    if (g_lib) return true;
    g_lib = dlopen(path.c_str(), RTLD_NOW);
    if (!g_lib) { const char *e = dlerror(); g_err = std::string("فشل فتح المكتبة: ") + (e ? e : ""); return false; }
    bool ok = sym("tinyasr_version", (void **) &pVersion) && sym("tinyasr_load_file", (void **) &pLoad)
        && sym("tinyasr_free", (void **) &pFree) && sym("tinyasr_set_threads", (void **) &pThreads)
        && sym("tinyasr_file_new", (void **) &pFileNew) && sym("tinyasr_file_push", (void **) &pPush)
        && sym("tinyasr_file_finish", (void **) &pFinish) && sym("tinyasr_file_next", (void **) &pNext)
        && sym("tinyasr_file_free", (void **) &pFileFree) && sym("tinylid_load", (void **) &pLidLoad)
        && sym("tinylid_free", (void **) &pLidFree) && sym("tinylid_set_vad", (void **) &pLidVad)
        && sym("tinylid_detect", (void **) &pLidDetect);
    if (ok && pVersion() != 10) { g_err = "نسخة المكتبة مختلفة"; ok = false; }
    if (!ok) { dlclose(g_lib); g_lib = nullptr; }
    return ok;
}

static std::string str(JNIEnv *env, jstring s) {
    const char *c = env->GetStringUTFChars(s, nullptr);
    std::string r = c ? c : "";
    if (c) env->ReleaseStringUTFChars(s, c);
    return r;
}

static bool readAll(const std::string &p, std::string &out) {
    FILE *f = fopen(p.c_str(), "rb");
    if (!f) return false;
    char buf[65536]; size_t n;
    while ((n = fread(buf, 1, sizeof buf, f)) > 0) out.append(buf, n);
    fclose(f);
    return !out.empty();
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_tttt_subtitler_TaLib_nLoad(JNIEnv *env, jclass, jstring lib, jstring model, jstring vad, jint threads) {
    std::lock_guard<std::mutex> g(g_mu);
    if (!openLib(str(env, lib))) return 0;
    BigPin pin;
    cpu_set_t big; int nb = bigSet(&big);
    if (nb > 0) threads = nb > 4 ? 4 : nb;
    char err[512] = {0};
    void *m = pLoad(str(env, model).c_str(), str(env, vad).c_str(), err, sizeof err);
    if (!m) { g_err = err; return 0; }
    pThreads(m, (uint32_t) threads);
    return (jlong) (intptr_t) m;
}

extern "C" JNIEXPORT void JNICALL
Java_com_tttt_subtitler_TaLib_nFree(JNIEnv *, jclass, jlong h) {
    std::lock_guard<std::mutex> g(g_mu);
    if (h && g_lib) pFree((void *) (intptr_t) h);
}

// سطور: نص \t بداية \t نهاية \t ملزوق(0/1) — من الـJSON بيتفك في كوتلن. هنا بنرجّع مصفوفات JSON سطر لكل دفعة (UTF-8 خام).
extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_tttt_subtitler_TaLib_nRun(JNIEnv *env, jclass, jlong h, jstring lang, jfloatArray pcm) {
    std::lock_guard<std::mutex> g(g_mu);
    if (!h || !g_lib) return nullptr;
    BigPin pin;
    char err[512] = {0};
    void *f = pFileNew((const void *) (intptr_t) h, str(env, lang).c_str(), 0, err, sizeof err);
    if (!f) { g_err = err; return nullptr; }
    std::string out;
    auto drain = [&]() { const char *j; while ((j = pNext(f)) != nullptr) { out += j; out += '\n'; } };
    jsize n = env->GetArrayLength(pcm);
    jfloat *a = env->GetFloatArrayElements(pcm, nullptr);
    for (jsize o = 0; o < n; o += 16000) { pPush(f, a + o, (size_t) (n - o < 16000 ? n - o : 16000)); drain(); }
    env->ReleaseFloatArrayElements(pcm, a, JNI_ABORT);
    pFinish(f);
    drain();
    pFileFree(f);
    jbyteArray r = env->NewByteArray((jsize) out.size());
    env->SetByteArrayRegion(r, 0, (jsize) out.size(), (const jbyte *) out.data());
    return r;
}

// "كود|احتمالية" للغة المكتشفة، أو فاضي لو مفيش كلام / فشل. vadPath فاضي = من غير كاشف كلام (أغاني)
extern "C" JNIEXPORT jstring JNICALL
Java_com_tttt_subtitler_TaLib_nDetect(JNIEnv *env, jclass, jstring lib, jstring lidPath, jstring vadPath, jfloatArray pcm) {
    std::lock_guard<std::mutex> g(g_mu);
    char out[32] = {0};
    if (!openLib(str(env, lib))) return env->NewStringUTF("");
    std::string lp = str(env, lidPath), vp = str(env, vadPath), vm;
    std::string want = lp + "|" + vp;
    BigPin pin;
    if (!g_lid || g_lidPath != want) {
        if (g_lid) { pLidFree(g_lid); g_lid = nullptr; }
        std::string lm;
        if (!readAll(lp, lm) || (!vp.empty() && !readAll(vp, vm))) return env->NewStringUTF("");
        g_lid = pLidLoad((const uint8_t *) lm.data(), lm.size());
        if (!g_lid) return env->NewStringUTF("");
        if (!vp.empty()) pLidVad(g_lid, (const uint8_t *) vm.data(), vm.size());
        g_lidPath = want;
    }
    jsize n = env->GetArrayLength(pcm);
    jfloat *a = env->GetFloatArrayElements(pcm, nullptr);
    float p = 0;
    if (pLidDetect(g_lid, a, (size_t) n, nullptr, out, sizeof out, &p) != 1) out[0] = 0;
    env->ReleaseFloatArrayElements(pcm, a, JNI_ABORT);
    if (!out[0]) return env->NewStringUTF("");
    char res[64]; snprintf(res, sizeof res, "%s|%.3f", out, p);
    return env->NewStringUTF(res);
}

extern "C" JNIEXPORT void JNICALL
Java_com_tttt_subtitler_TaLib_nLidFree(JNIEnv *, jclass) {
    std::lock_guard<std::mutex> g(g_mu);
    if (g_lid && g_lib) pLidFree(g_lid);
    g_lid = nullptr;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_tttt_subtitler_TaLib_nBigCores(JNIEnv *, jclass) {
    cpu_set_t big;
    return bigSet(&big);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_tttt_subtitler_TaLib_nLastErr(JNIEnv *env, jclass) {
    std::string s = g_err.substr(0, 200);
    for (char &c : s) if ((unsigned char) c >= 0xF0) c = '?';
    return env->NewStringUTF(s.c_str());
}
