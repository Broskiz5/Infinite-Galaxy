package com.infinitegalaxy

import android.content.res.AssetManager

object NativeBridge {
    init {
        System.loadLibrary("infinitegalaxy-jni")
    }

    external fun nativeCoreVersion(): String

    external fun nativeInit(
        assets: AssetManager,
        internalFilesDir: String
    ): Boolean

    external fun nativeLoadRom(
        romPath: String,
        sramPath: String
    ): Int

    external fun nativeRunFrame(pixels: IntArray): Boolean

    external fun nativeSetKey(key: Int, pressed: Boolean)

    external fun nativeTouchScreen(x: Int, y: Int, pressed: Boolean)

    external fun nativePause()

    external fun nativeResume()

    external fun nativeStop()
}
