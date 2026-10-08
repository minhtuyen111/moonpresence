package com.example.moonpresence

object Native {
    init { System.loadLibrary("moonpresence") }

    external fun nativeConnect(appId: Long)
    external fun nativeConnectWithRefresh(appId: Long, refresh: ByteArray)
    external fun nativeGetRefreshToken(): String
    external fun nativeSetPresence(
        name: ByteArray, details: ByteArray, state: ByteArray,
        btnLabel: ByteArray, btnUrl: ByteArray, timer: Boolean, startSec: Long
    )
    external fun nativeStop()
    external fun nativeTick()
    external fun nativeStatus(): String
}
