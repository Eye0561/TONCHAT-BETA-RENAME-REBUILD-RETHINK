package com.example.media

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

/**
 * Full-duplex audio streaming + lightweight video frame encoder/decoder
 * used for live Voice and Video calls across Nearby P2P and Internet signaling.
 */
class CallMediaEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var isMuted = false
    private var isSpeakerOn = false

    @SuppressLint("MissingPermission")
    fun startAudioStream(
        speakerByDefault: Boolean,
        onEncodedAudioChunk: (String) -> Unit,
    ) {
        stopAudioStream()
        isMuted = false
        isSpeakerOn = speakerByDefault
        applyAudioRouting(speakerByDefault)

        val minInBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(CHUNK_BYTES * 2)

        val minOutBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(CHUNK_BYTES * 2)

        runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minOutBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            track.play()
            audioTrack = track
        }

        captureJob = scope.launch {
            val rec = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minInBuf,
                )
            }.getOrNull()

            if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { rec?.release() }
                return@launch
            }

            audioRecord = rec
            runCatching { rec.startRecording() }.onFailure {
                runCatching { rec.release() }
                audioRecord = null
                return@launch
            }

            val buffer = ByteArray(CHUNK_BYTES)
            while (isActive) {
                val read = runCatching { rec.read(buffer, 0, buffer.size) }.getOrDefault(-1)
                if (read > 0 && !isMuted) {
                    val b64 = Base64.encodeToString(buffer, 0, read, Base64.NO_WRAP)
                    onEncodedAudioChunk(b64)
                }
            }
        }
    }

    fun playRemoteAudioChunk(base64Chunk: String) {
        val track = audioTrack ?: return
        runCatching {
            val bytes = Base64.decode(base64Chunk, Base64.NO_WRAP)
            if (bytes.isNotEmpty()) {
                track.write(bytes, 0, bytes.size)
            }
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
    }

    fun setSpeakerphone(enabled: Boolean) {
        isSpeakerOn = enabled
        applyAudioRouting(enabled)
    }

    private fun applyAudioRouting(speakerEnabled: Boolean) {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = speakerEnabled
        }
    }

    fun stopAudioStream() {
        captureJob?.cancel()
        captureJob = null
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
        runCatching { audioTrack?.stop() }
        runCatching { audioTrack?.release() }
        audioTrack = null
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (am != null) {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = false
                am.mode = AudioManager.MODE_NORMAL
            }
        }
    }

    companion object {
        private const val SAMPLE_RATE = 16_000
        private const val CHUNK_BYTES = 2048 // 64ms PCM16 mono @ 16kHz

        fun encodeVideoFrameBase64(
            imageProxy: ImageProxy,
            mirrorHorizontal: Boolean,
            maxRawBytes: Int = 44_000,
        ): String? {
            return runCatching {
                val yBuffer = imageProxy.planes[0].buffer
                val uBuffer = imageProxy.planes[1].buffer
                val vBuffer = imageProxy.planes[2].buffer
                val ySize = yBuffer.remaining()
                val uSize = uBuffer.remaining()
                val vSize = vBuffer.remaining()
                val nv21 = ByteArray(ySize + uSize + vSize)
                yBuffer.get(nv21, 0, ySize)
                vBuffer.get(nv21, ySize, vSize)
                uBuffer.get(nv21, ySize + vSize, uSize)

                val yuvImage = YuvImage(nv21, ImageFormat.NV21, imageProxy.width, imageProxy.height, null)
                val rawOut = ByteArrayOutputStream()
                yuvImage.compressToJpeg(Rect(0, 0, imageProxy.width, imageProxy.height), 55, rawOut)
                val rawBytes = rawOut.toByteArray()
                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null

                val rotation = imageProxy.imageInfo.rotationDegrees.toFloat()
                val matrix = Matrix().apply {
                    if (rotation != 0f) postRotate(rotation)
                    if (mirrorHorizontal) postScale(-1f, 1f)
                }
                val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                val ratio = rotated.height.toFloat() / rotated.width.coerceAtLeast(1)

                var targetW = if (maxRawBytes <= 16_000) 144 else 180
                var quality = if (maxRawBytes <= 16_000) 42 else 48
                var encodedBytes: ByteArray? = null
                val out = ByteArrayOutputStream()
                while (targetW >= 96) {
                    val targetH = (ratio * targetW).toInt().coerceIn(72, 320)
                    val scaled = Bitmap.createScaledBitmap(rotated, targetW, targetH, true)
                    var q = quality
                    while (q >= 24) {
                        out.reset()
                        scaled.compress(Bitmap.CompressFormat.JPEG, q, out)
                        if (out.size() <= maxRawBytes) {
                            encodedBytes = out.toByteArray()
                            break
                        }
                        q -= 8
                    }
                    if (scaled !== rotated) scaled.recycle()
                    if (encodedBytes != null) break
                    targetW -= 24
                    quality = 38
                }
                if (rotated !== decoded) rotated.recycle()
                decoded.recycle()

                val bytes = encodedBytes ?: return null
                Base64.encodeToString(bytes, Base64.NO_WRAP)
            }.getOrNull()
        }

        fun decodeVideoFrameBitmap(base64: String): Bitmap? {
            return runCatching {
                val bytes = Base64.decode(base64, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }
}
