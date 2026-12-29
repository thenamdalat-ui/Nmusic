package com.sonora.hifi.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import com.sonora.hifi.data.EqPresetCatalog

data class EqBandUi(
    val index: Int,
    val centerFreqLabel: String,
    val levelMb: Int
)

/**
 * Wraps Android native hardware AudioFX (Equalizer, BassBoost, LoudnessEnhancer)
 * safely attached to ExoPlayer's audioSessionId.
 */
class AudioFxController {
    private var sessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudness: LoudnessEnhancer? = null

    var minMb: Int = -1500
        private set
    var maxMb: Int = 1500
        private set
    var enabled: Boolean = true
        private set
    var presetKey: String = "flat"
        private set
    var bassStrength: Int = 0
        private set
    var loudnessMb: Int = 0
        private set
    var bands: List<EqBandUi> = defaultBands()
        private set

    fun attach(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == sessionId) return
        release()
        sessionId = audioSessionId
        runCatching {
            equalizer = Equalizer(0, audioSessionId).apply {
                minMb = bandLevelRange[0].toInt()
                maxMb = bandLevelRange[1].toInt()
                this.enabled = this@AudioFxController.enabled
                val n = numberOfBands.toInt()
                val loaded = (0 until n).map { i ->
                    val hz = getCenterFreq(i.toShort()) / 1000
                    val label = if (hz >= 1000) "${hz / 1000}k" else "${hz}"
                    val prev = bands.getOrNull(i)?.levelMb ?: 0
                    val clamped = prev.coerceIn(minMb, maxMb)
                    setBandLevel(i.toShort(), clamped.toShort())
                    EqBandUi(i, label, clamped)
                }
                bands = loaded
            }
        }
        runCatching {
            bassBoost = BassBoost(0, audioSessionId).apply {
                this.enabled = this@AudioFxController.enabled && bassStrength > 0
                setStrength(bassStrength.toShort())
            }
        }
        runCatching {
            loudness = LoudnessEnhancer(audioSessionId).apply {
                this.enabled = this@AudioFxController.enabled && loudnessMb > 0
                setTargetGain(loudnessMb)
            }
        }
    }

    fun setEqEnabled(on: Boolean) {
        enabled = on
        runCatching { equalizer?.enabled = on }
        runCatching { bassBoost?.enabled = on && bassStrength > 0 }
        runCatching { loudness?.enabled = on && loudnessMb > 0 }
    }

    fun setBandLevel(index: Int, levelMb: Int) {
        val clamped = levelMb.coerceIn(minMb, maxMb)
        presetKey = "custom"
        bands = bands.map { if (it.index == index) it.copy(levelMb = clamped) else it }
        runCatching { equalizer?.setBandLevel(index.toShort(), clamped.toShort()) }
    }

    fun applyPreset(key: String) {
        val preset = EqPresetCatalog.presets.find { it.key == key } ?: return
        presetKey = key
        val span = maxMb.coerceAtLeast(1000)
        val n = bands.size
        bands = bands.mapIndexed { idx, band ->
            val ratioIdx = ((idx.toFloat() / (n - 1).coerceAtLeast(1)) * (preset.ratios.size - 1)).toInt()
                .coerceIn(0, preset.ratios.lastIndex)
            val target = (preset.ratios[ratioIdx] * span).toInt().coerceIn(minMb, maxMb)
            runCatching { equalizer?.setBandLevel(idx.toShort(), target.toShort()) }
            band.copy(levelMb = target)
        }
    }

    fun setBass(strength: Int) {
        bassStrength = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.enabled = enabled && bassStrength > 0
            bassBoost?.setStrength(bassStrength.toShort())
        }
    }

    fun setLoudness(gainMb: Int) {
        loudnessMb = gainMb.coerceIn(0, 1200)
        runCatching {
            loudness?.enabled = enabled && loudnessMb > 0
            loudness?.setTargetGain(loudnessMb)
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudness?.release() }
        equalizer = null
        bassBoost = null
        loudness = null
        sessionId = 0
    }

    private fun defaultBands() = listOf(
        EqBandUi(0, "60", 0),
        EqBandUi(1, "230", 0),
        EqBandUi(2, "910", 0),
        EqBandUi(3, "3.6k", 0),
        EqBandUi(4, "14k", 0)
    )
}
