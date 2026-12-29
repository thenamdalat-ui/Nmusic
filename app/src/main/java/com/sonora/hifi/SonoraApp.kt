package com.sonora.hifi

import android.app.Application
import com.sonora.hifi.player.AudioFxController

class SonoraApp : Application() {
    companion object {
        val audioFx: AudioFxController by lazy { AudioFxController() }
    }
}
