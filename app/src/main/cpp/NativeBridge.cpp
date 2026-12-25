#include <jni.h>
#include <string>

#include "NativeLauncher.h"

extern "C"
JNIEXPORT jstring JNICALL
Java_com_novahub_emulator_core_NativeEngine_nativeInspectExecutable(
    JNIEnv* env, jobject /* thiz */, jstring path) {
    if (path == nullptr) {
        return env->NewStringUTF("{\"valid\":false,\"error\":\"empty_path\"}");
    }

    const char* chars = env->GetStringUTFChars(path, nullptr);
    if (chars == nullptr) {
        return env->NewStringUTF("{\"valid\":false,\"error\":\"jni_string_error\"}");
    }

    const std::string result = novahub::inspectPeFile(chars);
    env->ReleaseStringUTFChars(path, chars);
    return env->NewStringUTF(result.c_str());
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_novahub_emulator_core_NativeEngine_nativeGetEngineInfo(
    JNIEnv* env, jobject /* thiz */) {
    return env->NewStringUTF(
        "{\"name\":\"NovaHub Native Core\",\"version\":1,"
        "\"peInspector\":true,\"windowsRuntimeInstalled\":false}");
}
