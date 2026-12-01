#include <jni.h>
#include <pthread.h>
#include <unistd.h>
#include <cstdio>
#include <cstring>
#include <android/log.h>
#include <node.h>

#define TAG "WormBotNode"
static pthread_t nodeThread;
static bool threadStarted = false;
static int argcNode = 0;
static char** argvNode = nullptr;

static void* runNode(void*) {
    __android_log_print(ANDROID_LOG_INFO, TAG, "Starting embedded Node");
    int rc = node::Start(argcNode, argvNode);
    __android_log_print(ANDROID_LOG_INFO, TAG, "Node exited: %d", rc);
    threadStarted = false;
    return nullptr;
}

extern "C" JNIEXPORT void JNICALL
Java_com_wormbot_app_MainActivity_nativeStartNode(JNIEnv* env, jclass,
        jstring dir_, jstring log_, jstring phone_) {
    if (threadStarted) return;
    const char* dir = env->GetStringUTFChars(dir_, nullptr);
    const char* logPath = env->GetStringUTFChars(log_, nullptr);
    const char* phone = env->GetStringUTFChars(phone_, nullptr);
    chdir(dir);
    freopen(logPath, "a", stdout);
    freopen(logPath, "a", stderr);
    setvbuf(stdout, nullptr, _IOLBF, 0);
    static char a0[] = "node";
    static char a1[] = "bot.js";
    static char phoneArg[64];
    snprintf(phoneArg, sizeof(phoneArg), "%s", phone);
    static char* args[] = {a0, a1, phoneArg, nullptr};
    argcNode = 3; argvNode = args; threadStarted = true;
    pthread_create(&nodeThread, nullptr, runNode, nullptr);
    pthread_detach(nodeThread);
    env->ReleaseStringUTFChars(dir_, dir);
    env->ReleaseStringUTFChars(log_, logPath);
    env->ReleaseStringUTFChars(phone_, phone);
}

extern "C" JNIEXPORT void JNICALL
Java_com_wormbot_app_MainActivity_nativeStopNode(JNIEnv*, jclass) {
    // nodejs-mobile's node::Stop API differs by release; stop command is handled by JS process signal.
    // This native bridge intentionally avoids unsafe pthread cancellation.
    __android_log_print(ANDROID_LOG_WARN, TAG, "Stop requested; use app process lifecycle if runtime cannot stop cleanly");
}
