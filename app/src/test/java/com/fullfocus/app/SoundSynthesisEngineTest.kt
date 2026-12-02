package com.fullfocus.app

import com.fullfocus.app.domain.SoundSynthesisEngine
import com.fullfocus.app.model.BrainwaveType
import com.fullfocus.app.model.PersistedState
import com.fullfocus.app.model.SoundMixConfig
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SoundSynthesisEngineTest {

    @Test
    fun allDefaultPresetsGenerateNonSilentBoundedStereoPcm() {
        val engine = SoundSynthesisEngine(sampleRate = 44100, seed = 123L)
        val buffer = ShortArray(4096)

        PersistedState.defaultSoundPresets().forEach { preset ->
            engine.reset()
            repeat(8) {
                engine.fillStereoPcm16(buffer, preset.mix, masterVolume = 0.7f)
            }

            var maxLeft = 0
            var maxRight = 0
            for (i in 0 until buffer.size / 2) {
                val l = abs(buffer[i * 2].toInt())
                val r = abs(buffer[i * 2 + 1].toInt())
                if (l > maxLeft) maxLeft = l
                if (r > maxRight) maxRight = r
            }

            assertTrue("Preset ${preset.name} left channel should produce audio", maxLeft > 500)
            assertTrue("Preset ${preset.name} right channel should produce audio", maxRight > 500)
            assertTrue("Preset ${preset.name} should stay within safe PCM headroom", maxLeft < Short.MAX_VALUE)
        }
    }

    @Test
    fun binauralLayerProducesDistinctLeftAndRightChannels() {
        val engine = SoundSynthesisEngine(sampleRate = 44100, seed = 99L)
        val buffer = ShortArray(4096)
        val pureBeta = SoundMixConfig(
            waveType = BrainwaveType.BETA_16HZ,
            waveLevel = 0.8f,
            brownNoiseLevel = 0f,
            pinkNoiseLevel = 0f,
            rainLevel = 0f,
            droneLevel = 0f
        )

        repeat(6) {
            engine.fillStereoPcm16(buffer, pureBeta, masterVolume = 0.8f)
        }

        var diffSum = 0L
        for (i in 0 until buffer.size / 2) {
            diffSum += abs(buffer[i * 2].toInt() - buffer[i * 2 + 1].toInt())
        }
        assertTrue("Binaural Beta layer must differ between Left and Right ears", diffSum > 50_000L)
    }

    @Test
    fun zenPomodoroBellHasGentleAttackAndDecayingTail() {
        val bell = SoundSynthesisEngine.generateZenBellPcm16(sampleRate = 44100, durationSeconds = 2.0, volume = 0.6f)
        assertTrue(bell.size == 88200)

        val peakEarly = bell.slice(2000..15000).maxOf { abs(it.toInt()) }
        val peakLate = bell.slice(84000..88199).maxOf { abs(it.toInt()) }

        assertTrue("Zen bell should produce audible ring early", peakEarly > 3_000)
        assertTrue("Zen bell should decay softly toward the end", peakLate < peakEarly / 5)
    }

    @Test
    fun zeroVolumeProducesSilence() {
        val engine = SoundSynthesisEngine(sampleRate = 44100)
        val buffer = ShortArray(1024)
        engine.fillStereoPcm16(buffer, SoundMixConfig(), masterVolume = 0f)
        assertTrue(buffer.all { it == 0.toShort() })
    }
}
