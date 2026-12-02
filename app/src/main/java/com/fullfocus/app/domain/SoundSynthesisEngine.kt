package com.fullfocus.app.domain

import com.fullfocus.app.model.BrainwaveType
import com.fullfocus.app.model.SoundMixConfig
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Phase-continuous multi-layer stereo PCM synthesizer engineered for multi-hour focus playback.
 * Supports free real-time mixing of brainwave oscillations (binaural / isochronic), brown noise,
 * pink noise, procedural rain, and warm harmonic drone, plus a synthesized Zen Pomodoro chime.
 */
class SoundSynthesisEngine(
    val sampleRate: Int = 44100,
    seed: Long = 42L
) {
    private val rng = Random(seed)

    // Phase accumulators kept in [0, 2*PI) to avoid float precision drift across 8+ hours
    private var phaseLeft = 0.0
    private var phaseRight = 0.0
    private var phaseDroneRoot = 0.0
    private var phaseDroneFifth = 0.0
    private var phasePulse = 0.0
    private var phaseBreath = 0.0

    // Brown noise leaky integrator states (stereo)
    private var brownL = 0.0
    private var brownR = 0.0

    // Pink noise Paul Kellet filter states (stereo)
    private var pL0 = 0.0; private var pL1 = 0.0; private var pL2 = 0.0
    private var pL3 = 0.0; private var pL4 = 0.0; private var pL5 = 0.0; private var pL6 = 0.0
    private var pR0 = 0.0; private var pR1 = 0.0; private var pR2 = 0.0
    private var pR3 = 0.0; private var pR4 = 0.0; private var pR5 = 0.0; private var pR6 = 0.0

    // Rain droplet envelopes
    private var dropAmpL = 0.0
    private var dropAmpR = 0.0
    private var dropPhaseL = 0.0
    private var dropPhaseR = 0.0
    private var dropFreqL = 1100.0
    private var dropFreqR = 1400.0

    // Smooth gain ramp to prevent clicks on start/preset switching
    private var currentEnvelope = 0.0

    fun reset() {
        phaseLeft = 0.0
        phaseRight = 0.0
        phaseDroneRoot = 0.0
        phaseDroneFifth = 0.0
        phasePulse = 0.0
        phaseBreath = 0.0
        brownL = 0.0
        brownR = 0.0
        pL0 = 0.0; pL1 = 0.0; pL2 = 0.0; pL3 = 0.0; pL4 = 0.0; pL5 = 0.0; pL6 = 0.0
        pR0 = 0.0; pR1 = 0.0; pR2 = 0.0; pR3 = 0.0; pR4 = 0.0; pR5 = 0.0; pR6 = 0.0
        dropAmpL = 0.0
        dropAmpR = 0.0
        currentEnvelope = 0.0
    }

    /**
     * Fills an interleaved stereo 16-bit PCM buffer [L0, R0, L1, R1, ...] blending all active layers.
     */
    fun fillStereoPcm16(
        buffer: ShortArray,
        mix: SoundMixConfig,
        masterVolume: Float
    ) {
        val frames = buffer.size / 2
        val twoPi = 2.0 * PI
        val invSampleRate = 1.0 / sampleRate
        val vol = masterVolume.coerceIn(0f, 1f).toDouble()

        val waveGain = mix.waveLevel.coerceIn(0f, 1f).toDouble()
        val brownGain = mix.brownNoiseLevel.coerceIn(0f, 1f).toDouble()
        val pinkGain = mix.pinkNoiseLevel.coerceIn(0f, 1f).toDouble()
        val rainGain = mix.rainLevel.coerceIn(0f, 1f).toDouble()
        val droneGain = mix.droneLevel.coerceIn(0f, 1f).toDouble()

        val wave = mix.waveType
        val carrierHz = if (wave.carrierHz > 0.0) wave.carrierHz else 174.0
        val leftInc = twoPi * carrierHz * invSampleRate
        val rightInc = twoPi * (carrierHz + wave.beatHz) * invSampleRate
        val droneRootInc = twoPi * (carrierHz * 0.5) * invSampleRate
        val droneFifthInc = twoPi * (carrierHz * 0.75) * invSampleRate
        val pulseInc = twoPi * wave.beatHz * invSampleRate
        val breathInc = twoPi * 0.075 * invSampleRate

        val fadeStep = 1.0 / (sampleRate * 0.75)

        val needBrown = brownGain > 0.001 || rainGain > 0.001
        val needPink = pinkGain > 0.001 || rainGain > 0.001

        for (i in 0 until frames) {
            if (currentEnvelope < 1.0) {
                currentEnvelope = (currentEnvelope + fadeStep).coerceAtMost(1.0)
            }

            val swell = 0.90 + 0.10 * sin(phaseBreath)
            var outL = 0.0
            var outR = 0.0

            // Layer 1: Brainwave oscillator (Binaural stereo or Isochronic pulse)
            if (wave != BrainwaveType.NONE && waveGain > 0.001) {
                if (wave.isIsochronic) {
                    val pulseMod = 0.30 + 0.70 * (0.5 * (1.0 + sin(phasePulse)))
                    val carrier = sin(phaseLeft) * 0.55 * pulseMod * swell
                    outL += carrier * waveGain
                    outR += carrier * waveGain
                } else {
                    outL += sin(phaseLeft) * 0.55 * swell * waveGain
                    outR += sin(phaseRight) * 0.55 * swell * waveGain
                }
            }

            // Layer 2: Warm harmonic drone pad
            if (droneGain > 0.001) {
                val padL = (sin(phaseDroneRoot) * 0.34 + sin(phaseDroneFifth) * 0.20) * swell
                val padR = (sin(phaseDroneRoot + 0.25) * 0.34 + sin(phaseDroneFifth + 0.45) * 0.20) * swell
                outL += padL * droneGain
                outR += padR * droneGain
            }

            // Shared noise generators when needed
            var bL = 0.0
            var bR = 0.0
            if (needBrown) {
                val pair = nextBrownPair()
                bL = pair.first
                bR = pair.second
            }

            var pL = 0.0
            var pR = 0.0
            if (needPink) {
                val pair = nextPinkPair()
                pL = pair.first
                pR = pair.second
            }

            // Layer 3: Deep Brown Noise
            if (brownGain > 0.001) {
                outL += bL * 0.78 * brownGain
                outR += bR * 0.78 * brownGain
            }

            // Layer 4: Balanced Pink Noise
            if (pinkGain > 0.001) {
                outL += pL * 0.62 * pinkGain
                outR += pR * 0.62 * pinkGain
            }

            // Layer 5: Procedural Minimalist Rain + Droplets
            if (rainGain > 0.001) {
                if (dropAmpL < 0.002 && rng.nextDouble() < 0.00055) {
                    dropAmpL = 0.11 + rng.nextDouble() * 0.14
                    dropFreqL = 750.0 + rng.nextDouble() * 1150.0
                    dropPhaseL = 0.0
                }
                if (dropAmpR < 0.002 && rng.nextDouble() < 0.00055) {
                    dropAmpR = 0.11 + rng.nextDouble() * 0.14
                    dropFreqR = 750.0 + rng.nextDouble() * 1150.0
                    dropPhaseR = 0.0
                }
                val dropL = sin(dropPhaseL) * dropAmpL
                val dropR = sin(dropPhaseR) * dropAmpR
                dropPhaseL += twoPi * dropFreqL * invSampleRate
                dropPhaseR += twoPi * dropFreqR * invSampleRate
                dropAmpL *= 0.9964
                dropAmpR *= 0.9964

                val rainL = (pL * 0.44 + bL * 0.24) * swell + dropL
                val rainR = (pR * 0.44 + bR * 0.24) * swell + dropR
                outL += rainL * rainGain
                outR += rainR * rainGain
            }

            phaseLeft = wrapPhase(phaseLeft + leftInc, twoPi)
            phaseRight = wrapPhase(phaseRight + rightInc, twoPi)
            phaseDroneRoot = wrapPhase(phaseDroneRoot + droneRootInc, twoPi)
            phaseDroneFifth = wrapPhase(phaseDroneFifth + droneFifthInc, twoPi)
            phasePulse = wrapPhase(phasePulse + pulseInc, twoPi)
            phaseBreath = wrapPhase(phaseBreath + breathInc, twoPi)

            // Soft tanh limiter keeps multi-layer blends clean and distortion-free
            val finalL = tanh(outL * vol * currentEnvelope * 0.80)
            val finalR = tanh(outR * vol * currentEnvelope * 0.80)

            buffer[i * 2] = (finalL * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            buffer[i * 2 + 1] = (finalR * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun wrapPhase(phase: Double, twoPi: Double): Double {
        var p = phase
        while (p >= twoPi) p -= twoPi
        return p
    }

    private fun nextBrownPair(): Pair<Double, Double> {
        val whiteL = rng.nextDouble() * 2.0 - 1.0
        val whiteR = rng.nextDouble() * 2.0 - 1.0
        brownL = (brownL + 0.024 * whiteL) / 1.024
        brownR = (brownR + 0.024 * whiteR) / 1.024
        return Pair((brownL * 3.4).coerceIn(-1.0, 1.0), (brownR * 3.4).coerceIn(-1.0, 1.0))
    }

    private fun nextPinkPair(): Pair<Double, Double> {
        val wL = rng.nextDouble() * 2.0 - 1.0
        pL0 = 0.99886 * pL0 + wL * 0.0555179
        pL1 = 0.99332 * pL1 + wL * 0.0750759
        pL2 = 0.96900 * pL2 + wL * 0.1538520
        pL3 = 0.86650 * pL3 + wL * 0.3104856
        pL4 = 0.55000 * pL4 + wL * 0.5329522
        pL5 = -0.7616 * pL5 - wL * 0.0168980
        val pinkL = (pL0 + pL1 + pL2 + pL3 + pL4 + pL5 + pL6 + wL * 0.5362) * 0.11
        pL6 = wL * 0.115926

        val wR = rng.nextDouble() * 2.0 - 1.0
        pR0 = 0.99886 * pR0 + wR * 0.0555179
        pR1 = 0.99332 * pR1 + wR * 0.0750759
        pR2 = 0.96900 * pR2 + wR * 0.1538520
        pR3 = 0.86650 * pR3 + wR * 0.3104856
        pR4 = 0.55000 * pR4 + wR * 0.5329522
        pR5 = -0.7616 * pR5 - wR * 0.0168980
        val pinkR = (pR0 + pR1 + pR2 + pR3 + pR4 + pR5 + pR6 + wR * 0.5362) * 0.11
        pR6 = wR * 0.115926

        return Pair(pinkL.coerceIn(-1.0, 1.0), pinkR.coerceIn(-1.0, 1.0))
    }

    companion object {
        /**
         * Synthesizes a subtle, warm minimalist zen singing-bowl chime (~2.4s mono 16-bit PCM)
         * played gently when a Pomodoro work block or focus session concludes.
         */
        fun generateZenBellPcm16(
            sampleRate: Int = 44100,
            durationSeconds: Double = 2.4,
            volume: Float = 0.55f
        ): ShortArray {
            val totalSamples = (sampleRate * durationSeconds).toInt().coerceAtLeast(1)
            val output = ShortArray(totalSamples)
            val twoPi = 2.0 * PI
            val gain = volume.coerceIn(0f, 1f).toDouble()

            // Harmonic singing-bowl partials: fundamental 528 Hz + gentle overtones
            val f1 = 528.0
            val f2 = 1056.0
            val f3 = 1588.0 // slight shimmer detune
            val f4 = 792.0  // warm fifth

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate
                // Soft 18ms attack + silky exponential decay
                val attack = (t / 0.018).coerceAtMost(1.0)
                val env1 = exp(-1.65 * t)
                val env2 = exp(-2.9 * t)
                val env3 = exp(-4.5 * t)

                val sample = attack * (
                    sin(twoPi * f1 * t) * 0.52 * env1 +
                        sin(twoPi * f4 * t) * 0.22 * env1 +
                        sin(twoPi * f2 * t) * 0.18 * env2 +
                        sin(twoPi * f3 * t) * 0.08 * env3
                    )

                // Smooth tail fade out in the last 100ms
                val tailFade = if (t > durationSeconds - 0.10) {
                    ((durationSeconds - t) / 0.10).coerceIn(0.0, 1.0)
                } else 1.0

                val scaled = tanh(sample * gain * tailFade)
                output[i] = (scaled * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            return output
        }
    }
}
