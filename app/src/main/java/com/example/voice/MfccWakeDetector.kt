package com.example.voice

import android.content.Context
import android.util.Log
import org.json.JSONArray
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin lightweight 16kHz PCM Voice Activity Detection (VAD), 16-band Spectrum Analyzer,
 * and 13-coefficient MFCC + Dynamic Time Warping (DTW) local wake-word matcher.
 * Designed with pre-allocated buffers for low RAM / CPU usage on Infinix Smart 7 HD.
 */
class MfccWakeDetector(context: Context) {

    companion object {
        private const val TAG = "MfccWakeDetector"
        const val SAMPLE_RATE = 16000
        const val FRAME_SIZE = 400 // 25ms at 16kHz
        const val FFT_SIZE = 512
        private const val NUM_MEL_FILTERS = 26
        private const val NUM_MFCC = 13
        private const val NUM_SPECTRUM_BANDS = 16
        private const val TEMPLATES_FILE = "edith_wake_templates.json"
        private const val DTW_MATCH_THRESHOLD = 46.0f
    }

    private val templatesFile = File(context.filesDir, TEMPLATES_FILE)
    private val templates = mutableListOf<Array<FloatArray>>()

    // Pre-allocated DSP buffers (no GC churn in audio loop)
    private val preEmphasized = FloatArray(FRAME_SIZE)
    private val fftReal = FloatArray(FFT_SIZE)
    private val fftImag = FloatArray(FFT_SIZE)
    private val powerSpectrum = FloatArray(FFT_SIZE / 2 + 1)
    private val melEnergies = FloatArray(NUM_MEL_FILTERS)
    private val hammingWindow = FloatArray(FRAME_SIZE) { i ->
        (0.54 - 0.46 * cos(2.0 * PI * i / (FRAME_SIZE - 1))).toFloat()
    }
    private val melFilterbank: Array<FloatArray> = buildMelFilterbank()
    private val dctMatrix: Array<FloatArray> = buildDctMatrix()

    // Adaptive VAD state
    private var noiseFloorRms = 140f
    private var speechActive = false
    private var speechFrameCount = 0
    private var silenceFrameCount = 0
    private val activeUtteranceFrames = ArrayList<FloatArray>(120)

    init {
        loadTemplates()
    }

    fun getTemplateCount(): Int = templates.size

    fun clearTemplates() {
        templates.clear()
        if (templatesFile.exists()) {
            templatesFile.delete()
        }
    }

    data class FrameAnalysis(
        val rmsNormalized: Float,
        val spectrumBands: List<Float>,
        val isSpeech: Boolean,
        val utteranceCompleted: List<FloatArray>? = null
    )

    /**
     * Analyzes a 16kHz mono PCM chunk (400 samples) and updates VAD + spectrum bands.
     * When a speech utterance ends (0.35s - 1.8s), returns its MFCC frames for matching or enrollment.
     */
    fun processFrame(pcm: ShortArray, length: Int): FrameAnalysis {
        val count = min(length, FRAME_SIZE)
        if (count < 64) {
            return FrameAnalysis(0f, List(NUM_SPECTRUM_BANDS) { 0.05f }, false, null)
        }

        var sumSquares = 0.0
        var zeroCrossings = 0
        var prevSample = pcm[0].toInt()

        for (i in 0 until count) {
            val s = pcm[i].toInt()
            sumSquares += s.toDouble() * s.toDouble()
            if ((s >= 0 && prevSample < 0) || (s < 0 && prevSample >= 0)) {
                zeroCrossings++
            }
            prevSample = s
        }

        val rms = sqrt(sumSquares / count).toFloat()
        val zcr = zeroCrossings.toFloat() / count

        // Adaptive noise floor tracking during quiet frames
        if (!speechActive && rms < noiseFloorRms * 2.2f) {
            noiseFloorRms = noiseFloorRms * 0.96f + rms * 0.04f
            noiseFloorRms = noiseFloorRms.coerceIn(70f, 900f)
        }

        val speechThreshold = max(240f, noiseFloorRms * 2.4f)
        val frameIsVoice = rms > speechThreshold && zcr in 0.015f..0.48f

        computeSpectrum(pcm, count)
        val bands = extract16Bands()
        val mfcc = computeMfccFrame()
        val rmsNorm = ((rms / 3600f).coerceIn(0f, 1f))

        var completedUtterance: List<FloatArray>? = null

        if (frameIsVoice) {
            speechActive = true
            silenceFrameCount = 0
            speechFrameCount++
            if (activeUtteranceFrames.size < 110) {
                activeUtteranceFrames.add(mfcc)
            }
        } else if (speechActive) {
            silenceFrameCount++
            if (activeUtteranceFrames.size < 110) {
                activeUtteranceFrames.add(mfcc)
            }
            // End of utterance after ~280ms trailing silence (11 frames at 25ms)
            if (silenceFrameCount >= 11) {
                if (speechFrameCount in 12..85) {
                    completedUtterance = activeUtteranceFrames.toList()
                }
                resetVad()
            }
        }

        return FrameAnalysis(
            rmsNormalized = rmsNorm,
            spectrumBands = bands,
            isSpeech = speechActive,
            utteranceCompleted = completedUtterance
        )
    }

    fun resetVad() {
        speechActive = false
        speechFrameCount = 0
        silenceFrameCount = 0
        activeUtteranceFrames.clear()
    }

    fun enrollTemplate(frames: List<FloatArray>): Boolean {
        if (frames.size < 12) return false
        val normalized = cmvnNormalize(frames.toTypedArray())
        templates.add(normalized)
        if (templates.size > 5) {
            templates.removeAt(0)
        }
        saveTemplates()
        return true
    }

    fun matchesWakeWord(frames: List<FloatArray>): Pair<Boolean, Float> {
        if (templates.isEmpty() || frames.size < 12) return false to Float.MAX_VALUE
        val candidate = cmvnNormalize(frames.toTypedArray())
        var bestDistance = Float.MAX_VALUE
        for (template in templates) {
            val dist = dtwDistance(candidate, template)
            if (dist < bestDistance) {
                bestDistance = dist
            }
        }
        return (bestDistance <= DTW_MATCH_THRESHOLD) to bestDistance
    }

    private fun computeSpectrum(pcm: ShortArray, count: Int) {
        var prev = 0f
        for (i in 0 until FRAME_SIZE) {
            val sample = if (i < count) pcm[i].toFloat() else 0f
            preEmphasized[i] = (sample - 0.97f * prev) * hammingWindow[i]
            prev = sample
        }
        for (i in 0 until FFT_SIZE) {
            fftReal[i] = if (i < FRAME_SIZE) preEmphasized[i] else 0f
            fftImag[i] = 0f
        }
        fftInPlace(fftReal, fftImag)
        val half = FFT_SIZE / 2
        for (k in 0..half) {
            val r = fftReal[k]
            val im = fftImag[k]
            powerSpectrum[k] = (r * r + im * im) / FFT_SIZE
        }
    }

    private fun extract16Bands(): List<Float> {
        val binsPerBand = (FFT_SIZE / 2) / NUM_SPECTRUM_BANDS
        return List(NUM_SPECTRUM_BANDS) { b ->
            val start = 1 + b * binsPerBand
            val end = min(powerSpectrum.size - 1, start + binsPerBand)
            var sum = 0f
            for (k in start until end) {
                sum += powerSpectrum[k]
            }
            val avg = sum / max(1, end - start)
            val db = (10f * log10(max(1f, avg))) / 90f
            db.coerceIn(0.06f, 1.0f)
        }
    }

    private fun computeMfccFrame(): FloatArray {
        for (m in 0 until NUM_MEL_FILTERS) {
            var energy = 0f
            val filter = melFilterbank[m]
            for (k in powerSpectrum.indices) {
                energy += powerSpectrum[k] * filter[k]
            }
            melEnergies[m] = ln(max(1e-6f, energy))
        }
        val mfcc = FloatArray(NUM_MFCC)
        for (c in 0 until NUM_MFCC) {
            var sum = 0f
            val row = dctMatrix[c]
            for (m in 0 until NUM_MEL_FILTERS) {
                sum += melEnergies[m] * row[m]
            }
            mfcc[c] = sum
        }
        return mfcc
    }

    private fun cmvnNormalize(frames: Array<FloatArray>): Array<FloatArray> {
        val mean = FloatArray(NUM_MFCC)
        val variance = FloatArray(NUM_MFCC)
        val n = frames.size.toFloat()
        for (f in frames) {
            for (c in 0 until NUM_MFCC) mean[c] += f[c] / n
        }
        for (f in frames) {
            for (c in 0 until NUM_MFCC) {
                val d = f[c] - mean[c]
                variance[c] += (d * d) / n
            }
        }
        return Array(frames.size) { i ->
            FloatArray(NUM_MFCC) { c ->
                val std = sqrt(max(1e-4f, variance[c]))
                (frames[i][c] - mean[c]) / std
            }
        }
    }

    private fun dtwDistance(seqA: Array<FloatArray>, seqB: Array<FloatArray>): Float {
        val n = seqA.size
        val m = seqB.size
        if (n == 0 || m == 0) return Float.MAX_VALUE
        // Sakoe-Chiba band constraint for fast low-CPU matching
        val band = max(10, kotlin.math.abs(n - m) + 8)
        var prevRow = FloatArray(m + 1) { Float.MAX_VALUE }
        var currRow = FloatArray(m + 1) { Float.MAX_VALUE }
        prevRow[0] = 0f

        for (i in 1..n) {
            currRow.fill(Float.MAX_VALUE)
            val jStart = max(1, i - band)
            val jEnd = min(m, i + band)
            for (j in jStart..jEnd) {
                var dist = 0f
                val a = seqA[i - 1]
                val b = seqB[j - 1]
                // Skip c=0 energy bias, compare c=1..12 spectral shape
                for (c in 1 until NUM_MFCC) {
                    val diff = a[c] - b[c]
                    dist += diff * diff
                }
                val bestPrev = min(prevRow[j], min(currRow[j - 1], prevRow[j - 1]))
                currRow[j] = sqrt(dist) + bestPrev
            }
            val tmp = prevRow
            prevRow = currRow
            currRow = tmp
        }
        return prevRow[m] / (n + m)
    }

    private fun fftInPlace(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]
                real[i] = real[j]
                real[j] = tr
                val ti = imag[i]
                imag[i] = imag[j]
                imag[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val angle = -2.0 * PI / len
            val wLenReal = cos(angle).toFloat()
            val wLenImag = sin(angle).toFloat()
            var i = 0
            while (i < n) {
                var wReal = 1f
                var wImag = 0f
                for (k in 0 until len / 2) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val vR = real[i + k + len / 2] * wReal - imag[i + k + len / 2] * wImag
                    val vI = real[i + k + len / 2] * wImag + imag[i + k + len / 2] * wReal
                    real[i + k] = uR + vR
                    imag[i + k] = uI + vI
                    real[i + k + len / 2] = uR - vR
                    imag[i + k + len / 2] = uI - vI
                    val nextWReal = wReal * wLenReal - wImag * wLenImag
                    wImag = wReal * wLenImag + wImag * wLenReal
                    wReal = nextWReal
                }
                i += len
            }
            len = len shl 1
        }
    }

    private fun hzToMel(hz: Double): Double = 2595.0 * log10(1.0 + hz / 700.0)
    private fun melToHz(mel: Double): Double = 700.0 * (10.0.pow(mel / 2595.0) - 1.0)

    private fun buildMelFilterbank(): Array<FloatArray> {
        val lowMel = hzToMel(80.0)
        val highMel = hzToMel(SAMPLE_RATE / 2.0)
        val melPoints = DoubleArray(NUM_MEL_FILTERS + 2) { i ->
            lowMel + (highMel - lowMel) * i / (NUM_MEL_FILTERS + 1)
        }
        val binIndices = IntArray(NUM_MEL_FILTERS + 2) { i ->
            ((FFT_SIZE + 1) * melToHz(melPoints[i]) / SAMPLE_RATE).toInt()
                .coerceIn(0, FFT_SIZE / 2)
        }
        return Array(NUM_MEL_FILTERS) { m ->
            FloatArray(FFT_SIZE / 2 + 1) { k ->
                val left = binIndices[m]
                val center = binIndices[m + 1]
                val right = binIndices[m + 2]
                when {
                    k in left..center && center > left -> (k - left).toFloat() / (center - left)
                    k in center..right && right > center -> (right - k).toFloat() / (right - center)
                    else -> 0f
                }
            }
        }
    }

    private fun buildDctMatrix(): Array<FloatArray> {
        return Array(NUM_MFCC) { c ->
            FloatArray(NUM_MEL_FILTERS) { m ->
                cos(PI * c * (m + 0.5) / NUM_MEL_FILTERS).toFloat()
            }
        }
    }

    private fun saveTemplates() {
        try {
            val root = JSONArray()
            templates.forEach { tmpl ->
                val frameArr = JSONArray()
                tmpl.forEach { vec ->
                    val vecArr = JSONArray()
                    vec.forEach { v -> vecArr.put(v.toDouble()) }
                    frameArr.put(vecArr)
                }
                root.put(frameArr)
            }
            templatesFile.writeText(root.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving wake templates", e)
        }
    }

    private fun loadTemplates() {
        try {
            if (!templatesFile.exists()) return
            val root = JSONArray(templatesFile.readText())
            templates.clear()
            for (t in 0 until root.length()) {
                val frameArr = root.getJSONArray(t)
                val tmpl = Array(frameArr.length()) { f ->
                    val vecArr = frameArr.getJSONArray(f)
                    FloatArray(vecArr.length()) { c -> vecArr.getDouble(c).toFloat() }
                }
                templates.add(tmpl)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed loading wake templates", e)
        }
    }
}
