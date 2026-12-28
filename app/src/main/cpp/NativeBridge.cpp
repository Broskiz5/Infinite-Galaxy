#include <jni.h>
extern "C"
JNIEXPORT jstring JNICALL
Java_com_infinitegalaxy_NativeBridge_nativeCoreVersion(JNIEnv* env, jobject) {
    return env->NewStringUTF("melonDS 0.9.3 - native library loaded");
}
