#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <cctype>
#include <cerrno>
#include <cstring>
#include <fstream>
#include <string>
#include <sys/ptrace.h>
#include <unistd.h>

namespace {

// Replace this value with the uppercase SHA-256 signing-certificate fingerprint
// (64 hex characters, no colons) for the key used to sign the APK.
constexpr char EXPECTED_SHA256_HASH[] = "REPLACE_WITH_EXPECTED_SHA256_HASH";
constexpr char LOG_TAG[] = "FortressSecurity";

bool hasRootBinary() {
    constexpr const char* paths[] = {
        "/system/bin/su",
        "/sbin/su",
        "/system/xbin/su",
        "/sbin/magisk",
    };

    for (const char* path : paths) {
        if (access(path, F_OK) == 0) {
            __android_log_print(ANDROID_LOG_WARN, LOG_TAG, "Root marker detected");
            return true;
        }
    }
    return false;
}

bool debuggerCheckPassed() {
    errno = 0;
    const long result = ptrace(PTRACE_TRACEME, 0, 1, 0);
    if (result == -1) {
        __android_log_print(ANDROID_LOG_WARN, LOG_TAG, "ptrace check failed: %s", strerror(errno));
        return false;
    }
    return true;
}

bool mapsCheckPassed() {
    std::ifstream maps("/proc/self/maps");
    if (!maps.is_open()) {
        __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, "Cannot read /proc/self/maps");
        return false; // Fail-secure: unreadable maps is a failed security check.
    }

    constexpr const char* blocked[] = {
        "frida",
        "xposed",
        "substrate",
        "gum-js-loop",
        "gmain",
        "linjector",
    };

    std::string line;
    while (std::getline(maps, line)) {
        std::transform(line.begin(), line.end(), line.begin(), [](unsigned char c) {
            return static_cast<char>(std::tolower(c));
        });
        for (const char* keyword : blocked) {
            if (line.find(keyword) != std::string::npos) {
                __android_log_print(ANDROID_LOG_WARN, LOG_TAG, "Hook marker detected in process maps");
                return false;
            }
        }
    }

    if (maps.bad()) {
        __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, "Error while reading /proc/self/maps");
        return false;
    }
    return true;
}

bool signatureCheckPassed(JNIEnv* env, jstring signatureHash) {
    if (signatureHash == nullptr) {
        return false;
    }

    const char* received = env->GetStringUTFChars(signatureHash, nullptr);
    if (received == nullptr) {
        return false;
    }

    const bool matches = std::strcmp(received, EXPECTED_SHA256_HASH) == 0;
    env->ReleaseStringUTFChars(signatureHash, received);
    if (!matches) {
        __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, "Signing certificate fingerprint mismatch");
    }
    return matches;
}

void callKotlinKillSwitch(JNIEnv* env, jobject activity) {
    jclass activityClass = env->GetObjectClass(activity);
    if (activityClass == nullptr) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return;
    }

    jmethodID killMethod = env->GetMethodID(activityClass, "nativeKillProcess", "()V");
    if (killMethod != nullptr) {
        env->CallVoidMethod(activity, killMethod);
    }
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }
    env->DeleteLocalRef(activityClass);
}

} // namespace

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_fortress_MainActivity_nativeSecurityCheck(
    JNIEnv* env,
    jobject activity,
    jstring signatureHash
) {
    const bool checksPassed =
        signatureCheckPassed(env, signatureHash) &&
        !hasRootBinary() &&
        debuggerCheckPassed() &&
        mapsCheckPassed();

    if (!checksPassed) {
        callKotlinKillSwitch(env, activity);
        return JNI_FALSE;
    }
    return JNI_TRUE;
}
