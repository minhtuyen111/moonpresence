package com.example.moonpresence

object Native {
    init { System.loadLibrary("moonpresence") }

    external fun nativeConnect(appId: Long)
    external fun nativeSetPresence(
        name: ByteArray, details: ByteArray, state: ByteArray, image: ByteArray,
        btnLabel: ByteArray, btnUrl: ByteArray, timer: Boolean
    )
    external fun nativeStop()
    external fun nativeTick()
    external fun nativeStatus(): String
}
