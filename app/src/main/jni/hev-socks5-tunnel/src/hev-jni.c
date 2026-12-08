/*
 * JNI bridge integrated for NEXUS PROXY VPN.
 * The upstream bridge/API pattern is from hev-socks5-tunnel, Copyright (c) 2019-2023 hev.
 * This adapted bridge is distributed under the upstream MIT license; see ../LICENSE.
 */
#if defined(ANDROID) || defined(__ANDROID__)
#include <jni.h>
#include <pthread.h>
#include <stdatomic.h>
#include <stdlib.h>
#include <string.h>
#include "hev-main.h"
#ifndef PKGNAME
#define PKGNAME com/nexus/proxyvpn
#endif
#ifndef CLSNAME
#define CLSNAME NativeTunnel
#endif
#define STR0(x) #x
#define STR(x) STR0(x)
typedef struct { char *config; int fd; } WorkerArgs;
static pthread_t g_thread;
static pthread_mutex_t g_lock = PTHREAD_MUTEX_INITIALIZER;
static atomic_int g_running = 0;
static int g_joinable = 0;
static void *run_worker(void *opaque) {
    WorkerArgs *args = (WorkerArgs *)opaque;
    char *config = args->config; int fd = args->fd; free(args);
    hev_socks5_tunnel_main_from_str((const unsigned char *)config, (unsigned int)strlen(config), fd);
    free(config); atomic_store_explicit(&g_running, 0, memory_order_release); return NULL;
}
static jboolean start_tunnel(JNIEnv *env, jclass clazz, jstring config, jint fd) {
    jboolean result = JNI_FALSE; const char *utf = NULL; WorkerArgs *args = NULL;
    pthread_mutex_lock(&g_lock);
    if (atomic_load_explicit(&g_running, memory_order_acquire)) goto done;
    if (g_joinable) { pthread_join(g_thread, NULL); g_joinable = 0; }
    utf = (*env)->GetStringUTFChars(env, config, NULL); if (!utf) goto done;
    args = (WorkerArgs *)calloc(1, sizeof(*args)); if (!args) goto done;
    args->config = strdup(utf); args->fd = fd;
    (*env)->ReleaseStringUTFChars(env, config, utf); utf = NULL;
    if (!args->config) { free(args); args = NULL; goto done; }
    hev_socks5_tunnel_prepare();
    atomic_store_explicit(&g_running, 1, memory_order_release);
    if (pthread_create(&g_thread, NULL, run_worker, args) != 0) {
        atomic_store_explicit(&g_running, 0, memory_order_release); free(args->config); free(args); args = NULL; goto done;
    }
    g_joinable = 1; result = JNI_TRUE;
done:
    if (utf) (*env)->ReleaseStringUTFChars(env, config, utf);
    pthread_mutex_unlock(&g_lock); return result;
}
static jboolean stop_tunnel(JNIEnv *env, jclass clazz) {
    pthread_mutex_lock(&g_lock);
    if (g_joinable) {
        if (atomic_load_explicit(&g_running, memory_order_acquire)) hev_socks5_tunnel_request_stop();
        pthread_join(g_thread, NULL); g_joinable = 0;
    }
    atomic_store_explicit(&g_running, 0, memory_order_release);
    pthread_mutex_unlock(&g_lock); return JNI_TRUE;
}
static jboolean is_running(JNIEnv *env, jclass clazz) { return atomic_load_explicit(&g_running, memory_order_acquire) ? JNI_TRUE : JNI_FALSE; }
static jboolean is_ready(JNIEnv *env, jclass clazz) { return hev_socks5_tunnel_is_ready() ? JNI_TRUE : JNI_FALSE; }
static jlongArray get_stats(JNIEnv *env, jclass clazz) {
    size_t txp = 0, txb = 0, rxp = 0, rxb = 0; jlong values[4];
    hev_socks5_tunnel_stats(&txp, &txb, &rxp, &rxb);
    values[0] = (jlong)txp; values[1] = (jlong)txb; values[2] = (jlong)rxp; values[3] = (jlong)rxb;
    jlongArray array = (*env)->NewLongArray(env, 4); if (array) (*env)->SetLongArrayRegion(env, array, 0, 4, values); return array;
}
static JNINativeMethod methods[] = {
    {"start", "(Ljava/lang/String;I)Z", (void *)start_tunnel},
    {"stop", "()Z", (void *)stop_tunnel},
    {"isRunning", "()Z", (void *)is_running},
    {"isReady", "()Z", (void *)is_ready},
    {"stats", "()[J", (void *)get_stats}
};
JNIEXPORT jint JNI_OnLoad(JavaVM *vm, void *reserved) {
    JNIEnv *env = NULL; if ((*vm)->GetEnv(vm, (void **)&env, JNI_VERSION_1_6) != JNI_OK) return JNI_ERR;
    jclass cls = (*env)->FindClass(env, STR(PKGNAME) "/" STR(CLSNAME)); if (!cls) return JNI_ERR;
    jint rc = (*env)->RegisterNatives(env, cls, methods, sizeof(methods) / sizeof(methods[0]));
    (*env)->DeleteLocalRef(env, cls); return rc == 0 ? JNI_VERSION_1_6 : JNI_ERR;
}

#endif /* Android JNI bridge */
