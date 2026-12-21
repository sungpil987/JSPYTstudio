#include <jni.h>
#include <whisper.h>
#include <algorithm>
#include <atomic>
#include <cctype>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <iomanip>
#include <sstream>
#include <string>
#include <thread>
#include <vector>

namespace {
std::atomic<bool> cancelled{false};
bool abort_requested(void *) { return cancelled.load(std::memory_order_relaxed); }
struct Word { std::string text; double start=0, end=0, prob=0; int pieces=0; };
std::string quote(const std::string &s) {
    std::ostringstream o; o << '"';
    for (unsigned char c : s) {
        switch (c) {
            case '"': o << "\\\""; break;
            case '\\': o << "\\\\"; break;
            case '\n': o << "\\n"; break;
            case '\r': o << "\\r"; break;
            case '\t': o << "\\t"; break;
            default:
                if (c < 32) { char b[7]; snprintf(b,sizeof(b),"\\u%04x",c); o << b; }
                else o << static_cast<char>(c);
        }
    }
    o << '"'; return o.str();
}
void fail(JNIEnv *env, const char *msg) {
    jclass ex=env->FindClass("java/lang/IllegalStateException");
    if (ex) env->ThrowNew(ex,msg);
}
jbyteArray bytes(JNIEnv *env,const std::string &s) {
    jbyteArray a=env->NewByteArray(static_cast<jsize>(s.size()));
    if (a) env->SetByteArrayRegion(a,0,static_cast<jsize>(s.size()),reinterpret_cast<const jbyte*>(s.data()));
    return a;
}
}
extern "C" JNIEXPORT void JNICALL
Java_kr_jspyt_studio_WhisperEngine_nativeReset(JNIEnv *,jclass) { cancelled.store(false); }
extern "C" JNIEXPORT void JNICALL
Java_kr_jspyt_studio_WhisperEngine_nativeCancel(JNIEnv *,jclass) { cancelled.store(true); }
extern "C" JNIEXPORT jlong JNICALL
Java_kr_jspyt_studio_WhisperEngine_nativeOpen(JNIEnv *env,jclass,jstring path,jint model) {
    const char *p=env->GetStringUTFChars(path,nullptr);
    if (!p) return 0;
    whisper_context_params cp=whisper_context_default_params();
    cp.use_gpu=false;
    cp.dtw_token_timestamps=true;
    cp.dtw_aheads_preset=model==1?WHISPER_AHEADS_SMALL_EN:
                         model==2?WHISPER_AHEADS_BASE:WHISPER_AHEADS_BASE_EN;
    whisper_context *ctx=whisper_init_from_file_with_params(p,cp);
    env->ReleaseStringUTFChars(path,p);
    if (!ctx) { fail(env,"Whisper model could not be loaded"); return 0; }
    return reinterpret_cast<jlong>(ctx);
}
extern "C" JNIEXPORT jbyteArray JNICALL
Java_kr_jspyt_studio_WhisperEngine_nativeRun(JNIEnv *env,jclass,jlong handle,jfloatArray samples,jboolean multilingual) {
    auto *ctx=reinterpret_cast<whisper_context*>(handle);
    if (!ctx || !samples) { fail(env,"Invalid Whisper input"); return nullptr; }
    jsize n=env->GetArrayLength(samples);
    if (n<=0 || n>30*16000) { fail(env,"Invalid audio window"); return nullptr; }
    std::vector<float> pcm(n);
    env->GetFloatArrayRegion(samples,0,n,pcm.data());
    if (env->ExceptionCheck()) return nullptr;
    whisper_full_params p=whisper_full_default_params(WHISPER_SAMPLING_BEAM_SEARCH);
    p.n_threads=std::max(1u,std::min(4u,std::thread::hardware_concurrency()));
    p.language=multilingual?"auto":"en"; p.translate=false; p.no_context=true;
    p.token_timestamps=true; p.split_on_word=true;
    p.print_progress=false; p.print_realtime=false; p.print_special=false; p.print_timestamps=false;
    p.suppress_nst=true; p.beam_search.beam_size=3;
    p.abort_callback=abort_requested; p.abort_callback_user_data=nullptr;
    int rc=whisper_full(ctx,p,pcm.data(),n);
    if (cancelled.load()) { fail(env,"Cancelled"); return nullptr; }
    if (rc!=0) { fail(env,"Whisper inference failed"); return nullptr; }
    std::vector<Word> words;
    const double limit=n/16000.0;
    for (int s=0;s<whisper_full_n_segments(ctx);s++) {
        int nt=whisper_full_n_tokens(ctx,s);
        double seg0=whisper_full_get_segment_t0(ctx,s)/100.0;
        double seg1=whisper_full_get_segment_t1(ctx,s)/100.0;
        Word cur; bool active=false;
        auto flush=[&]() { if (active && !cur.text.empty()) words.push_back(cur); cur=Word{};active=false; };
        for (int i=0;i<nt;i++) {
            whisper_token_data td=whisper_full_get_token_data(ctx,s,i);
            if (td.id>=whisper_token_eot(ctx)) continue;
            const char *raw=whisper_full_get_token_text(ctx,s,i);
            if (!raw) continue;
            double a=td.t0>=0?td.t0/100.0:seg0+(seg1-seg0)*i/std::max(1,nt);
            double b=td.t1>td.t0 && td.t1>=0?td.t1/100.0:seg0+(seg1-seg0)*(i+1)/std::max(1,nt);
            a=std::clamp(a,0.0,limit); b=std::clamp(b,a,limit);
            for (const unsigned char *q=reinterpret_cast<const unsigned char*>(raw);*q;q++) {
                if (*q<128 && std::isspace(*q)) { flush(); continue; }
                if (!active) { cur.start=a;cur.end=b;active=true; }
                cur.text.push_back(static_cast<char>(*q));
                cur.end=std::max(cur.end,b);
            }
            if (active) { cur.prob+=td.p;cur.pieces++; }
        }
        flush();
    }
    std::ostringstream out;out << std::fixed << std::setprecision(4) << '[';
    bool first=true;
    for (const Word &w:words) {
        if (w.end<=w.start || w.text.empty()) continue;
        if (!first) out << ','; first=false;
        out << "{\"text\":" << quote(w.text) << ",\"start\":" << w.start
            << ",\"end\":" << w.end << ",\"p\":" << (w.pieces?w.prob/w.pieces:0) << '}';
    }
    out << ']'; return bytes(env,out.str());
}
extern "C" JNIEXPORT void JNICALL
Java_kr_jspyt_studio_WhisperEngine_nativeClose(JNIEnv *,jclass,jlong handle) {
    if (handle) whisper_free(reinterpret_cast<whisper_context*>(handle));
}
