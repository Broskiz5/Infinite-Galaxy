#include <jni.h>
#include <android/asset_manager_jni.h>

#include "MelonDS.h"
#include "InputAndroid.h"

#include <algorithm>
#include <cstdio>
#include <cstring>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

namespace {

constexpr size_t SCREEN_WIDTH = 256;
constexpr size_t SCREEN_HEIGHT = 192;
constexpr size_t FRAME_PIXELS = SCREEN_WIDTH * SCREEN_HEIGHT * 2;

std::mutex gMutex;

bool gInitialized = false;
bool gLoaded = false;

std::vector<u32> gTextureBuffer(FRAME_PIXELS);

class GalaxyFileHandler final :
    public MelonDSAndroid::AndroidFileHandler {

public:
    explicit GalaxyFileHandler(std::string directory)
        : root(std::move(directory)) {}

    FILE* open(const char* path, const char* mode) override {
        if (path == nullptr || mode == nullptr) {
            return nullptr;
        }

        if (path[0] == '/') {
            return fopen(path, mode);
        }

        std::string fullPath = root + "/" + path;
        return fopen(fullPath.c_str(), mode);
    }

private:
    std::string root;
};

std::unique_ptr<GalaxyFileHandler> gFileHandler;

std::string fromJava(JNIEnv* env, jstring value) {
    if (value == nullptr) {
        return {};
    }

    const char* chars = env->GetStringUTFChars(value, nullptr);

    if (chars == nullptr) {
        return {};
    }

    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);

    return result;
}

}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_infinitegalaxy_NativeBridge_nativeCoreVersion(
    JNIEnv* env,
    jobject
) {
    return env->NewStringUTF(
        "melonDS - Infinite Galaxy native core"
    );
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_infinitegalaxy_NativeBridge_nativeInit(
    JNIEnv* env,
    jobject,
    jobject javaAssets,
    jstring javaFilesDir
) {
    std::lock_guard<std::mutex> lock(gMutex);

    if (gInitialized) {
        MelonDSAndroid::pause();
        MelonDSAndroid::cleanup();

        gInitialized = false;
        gLoaded = false;
        gFileHandler.reset();
    }

    std::string filesDir = fromJava(env, javaFilesDir);

    if (filesDir.empty() || javaAssets == nullptr) {
        return JNI_FALSE;
    }

    AAssetManager* assets =
        AAssetManager_fromJava(env, javaAssets);

    if (assets == nullptr) {
        return JNI_FALSE;
    }

    gFileHandler =
        std::make_unique<GalaxyFileHandler>(filesDir);

    MelonDSAndroid::EmulatorConfiguration config{};

    config.userInternalFirmwareAndBios = true;
    config.internalFilesDir = filesDir.data();

    config.fastForwardSpeedMultiplier = 2.0f;
    config.useJit = false;
    config.consoleType = 0;

    config.soundEnabled = false;
    config.volume = 0;
    config.audioInterpolation = 0;
    config.audioBitrate = 0;
    config.audioLatency = 2;
    config.micSource = 0;

    config.rewindEnabled = 0;
    config.rewindCaptureSpacingSeconds = 0;
    config.rewindLengthSeconds = 0;

    auto& firmware = config.firmwareConfiguration;

    std::strncpy(
        firmware.username,
        "Player",
        sizeof(firmware.username) - 1
    );

    std::strncpy(
        firmware.message,
        "Infinite Galaxy",
        sizeof(firmware.message) - 1
    );

    firmware.language = 0;
    firmware.birthdayMonth = 1;
    firmware.birthdayDay = 1;
    firmware.favouriteColour = 0;
    firmware.randomizeMacAddress = false;

    for (int i = 0; i < 6; i++) {
        firmware.macAddress[i] = 0;
    }

    config.renderSettings.Soft_Threaded = false;
    config.renderSettings.GL_ScaleFactor = 1;
    config.renderSettings.GL_BetterPolygons = false;

    MelonDSAndroid::setup(
        config,
        assets,
        gFileHandler.get(),
        gTextureBuffer.data()
    );

    gInitialized = true;
    gLoaded = false;

    return JNI_TRUE;
}

extern "C"
JNIEXPORT jint JNICALL
Java_com_infinitegalaxy_NativeBridge_nativeLoadRom(
    JNIEnv* env,
    jobject,
    jstring javaRomPath,
    jstring javaSramPath
) {
    std::lock_guard<std::mutex> lock(gMutex);

    if (!gInitialized) {
        return -1;
    }

    std::string romPath = fromJava(env, javaRomPath);
    std::string sramPath = fromJava(env, javaSramPath);

    if (romPath.empty() || sramPath.empty()) {
        return -1;
    }

    int result = MelonDSAndroid::loadRom(
        romPath.data(),
        sramPath.data(),
        false,
        false,
        nullptr,
        nullptr
    );

    if (result == 0) {
        MelonDSAndroid::start();
        gLoaded = true;
    } else {
        gLoaded = false;
    }

    return result;
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_infinitegalaxy_NativeBridge_nativeRunFrame(
    JNIEnv* env,
    jobject,
    jintArray output
) {
    std::lock_guard<std::mutex> lock(gMutex);

    if (!gInitialized || !gLoaded || output == nullptr) {
        return JNI_FALSE;
    }

    if (env->GetArrayLength(output) < FRAME_PIXELS) {
        return JNI_FALSE;
    }

    MelonDSAndroid::loop();

    env->SetIntArrayRegion(
        output,
        0,
        FRAME_PIXELS,
        reinterpret_cast<const jint*>(gTextureBuffer.data())
    );

    return JNI_TRUE;
}

extern "C"
JNIEXPORT void JNICALL
Java_com_infinitegalaxy_NativeBridge_nativePause(
    JNIEnv*,
    jobject
) {
    std::lock_guard<std::mutex> lock(gMutex);

    if (gInitialized && gLoaded) {
        MelonDSAndroid::pause();
    }
}

extern "C"
JNIEXPORT void JNICALL
Java_com_infinitegalaxy_NativeBridge_nativeResume(
    JNIEnv*,
    jobject
) {
    std::lock_guard<std::mutex> lock(gMutex);

    if (gInitialized && gLoaded) {
        MelonDSAndroid::resume();
    }
}

extern "C"
JNIEXPORT void JNICALL
Java_com_infinitegalaxy_NativeBridge_nativeSetKey(
    JNIEnv*,
    jobject,
    jint key,
    jboolean pressed
) {
    if (key < 0 || key > 11) return;

    std::lock_guard<std::mutex> lock(gMutex);

    if (!gInitialized || !gLoaded) return;

    if (pressed) {
        MelonDSAndroid::pressKey(static_cast<u32>(key));
    } else {
        MelonDSAndroid::releaseKey(static_cast<u32>(key));
    }
}

extern "C"
JNIEXPORT void JNICALL
Java_com_infinitegalaxy_NativeBridge_nativeTouchScreen(
    JNIEnv*,
    jobject,
    jint x,
    jint y,
    jboolean pressed
) {
    std::lock_guard<std::mutex> lock(gMutex);

    if (!gInitialized || !gLoaded) return;

    if (pressed) {
        const jint safeX = std::max(0, std::min(255, x));
        const jint safeY = std::max(0, std::min(191, y));

        MelonDSAndroid::touchScreen(
            static_cast<u16>(safeX),
            static_cast<u16>(safeY)
        );
    } else {
        MelonDSAndroid::releaseScreen();
    }
}

extern "C"
JNIEXPORT void JNICALL
Java_com_infinitegalaxy_NativeBridge_nativeStop(
    JNIEnv*,
    jobject
) {
    std::lock_guard<std::mutex> lock(gMutex);

    if (gInitialized) {
        if (gLoaded) {
            MelonDSAndroid::pause();
        }

        MelonDSAndroid::cleanup();

        gInitialized = false;
        gLoaded = false;
        gFileHandler.reset();
    }
}
