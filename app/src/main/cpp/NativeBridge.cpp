#include <jni.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <cstdint>
#include <cstdlib>
#include <string>

#include "NativeLauncher.h"

extern "C"
JNIEXPORT jstring JNICALL
Java_com_novahub_emulator_core_NativeEngine_nativeInspectExecutable(
    JNIEnv* env, jobject /* thiz */, jstring path) {
    if (path == nullptr) {
        return env->NewStringUTF("{\\"valid\\":false,\\"error\\":\\"empty_path\\"}");
    }

    const char* chars = env->GetStringUTFChars(path, nullptr);
    if (chars == nullptr) {
        return env->NewStringUTF("{\\"valid\\":false,\\"error\\":\\"jni_string_error\\"}");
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
        "{\\"name\\":\\"NovaHub Native Core\\",\\"version\\":2,"
        "\\"peInspector\\":true,\\"nativeSurfaceRenderer\\":true,"
        "\\"windowsRuntimeInstalled\\":false}");
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_novahub_emulator_core_NativeEngine_nativeRenderSurface(
    JNIEnv* env, jobject /* thiz */, jobject surface) {
    if (surface == nullptr) return JNI_FALSE;

    ANativeWindow* window = ANativeWindow_fromSurface(env, surface);
    if (window == nullptr) return JNI_FALSE;

    ANativeWindow_Buffer buffer{};
    const int lockResult = ANativeWindow_lock(window, &buffer, nullptr);
    if (lockResult != 0 || buffer.bits == nullptr) {
        ANativeWindow_release(window);
        return JNI_FALSE;
    }

    const int width = buffer.width;
    const int height = buffer.height;
    const int stride = buffer.stride;
    const int format = buffer.format;
    bool supported = true;

    if (format == WINDOW_FORMAT_RGBA_8888 || format == WINDOW_FORMAT_RGBX_8888) {
        auto* pixels = static_cast<uint8_t*>(buffer.bits);
        for (int y = 0; y < height; ++y) {
            auto* row = pixels + static_cast<size_t>(y) * static_cast<size_t>(stride) * 4U;
            for (int x = 0; x < width; ++x) {
                const uint8_t r = static_cast<uint8_t>(5 + (x * 9 / (width > 0 ? width : 1)));
                const uint8_t g = static_cast<uint8_t>(12 + (y * 24 / (height > 0 ? height : 1)));
                const uint8_t b = static_cast<uint8_t>(25 + (x * 18 / (width > 0 ? width : 1)));
                uint8_t* pixel = row + static_cast<size_t>(x) * 4U;
                pixel[0] = r;
                pixel[1] = g;
                pixel[2] = b;
                pixel[3] = 255;

                // Cyan diagnostic frame and center crosshair.
                const bool border = x < 3 || y < 3 || x >= width - 3 || y >= height - 3;
                const bool crosshair =
                    (std::abs(x - width / 2) < 2 && std::abs(y - height / 2) < 24) ||
                    (std::abs(y - height / 2) < 2 && std::abs(x - width / 2) < 24);
                if (border || crosshair) {
                    pixel[0] = 45;
                    pixel[1] = 225;
                    pixel[2] = 245;
                }
            }
        }
    } else if (format == WINDOW_FORMAT_RGB_565) {
        auto* pixels = static_cast<uint16_t*>(buffer.bits);
        for (int y = 0; y < height; ++y) {
            auto* row = pixels + static_cast<size_t>(y) * static_cast<size_t>(stride);
            for (int x = 0; x < width; ++x) {
                const uint16_t r = static_cast<uint16_t>(4 + (x * 4 / (width > 0 ? width : 1)));
                const uint16_t g = static_cast<uint16_t>(8 + (y * 20 / (height > 0 ? height : 1)));
                const uint16_t b = static_cast<uint16_t>(12 + (x * 18 / (width > 0 ? width : 1)));
                row[x] = static_cast<uint16_t>((r << 11U) | (g << 5U) | b);
            }
        }
    } else {
        supported = false;
    }

    const int postResult = ANativeWindow_unlockAndPost(window);
    ANativeWindow_release(window);
    return (supported && postResult == 0) ? JNI_TRUE : JNI_FALSE;
}
