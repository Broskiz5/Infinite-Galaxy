package com.infinitegalaxy

object NativeBridge {
    init {
        System.loadLibrary("infinitegalaxy-jni")
    }
    external fun nativeCoreVersion(): String
}
