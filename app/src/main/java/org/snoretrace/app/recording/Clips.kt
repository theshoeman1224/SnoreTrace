package org.snoretrace.app.recording

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.SystemClock
import org.snoretrace.app.domain.SAMPLE_RATE_HZ
import java.io.File
import java.io.IOException
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.UUID

/** An encoder may fail before creating the file. Idle maintenance retries any orphan. */
internal fun discardUncommittedClip(file: File) {
    try {
        Files.deleteIfExists(file.toPath())
    } catch (_: IOException) {
        // Leave the unreferenced M4A for reconciliation, which reports persistent failures.
    } catch (_: SecurityException) {
        // Cleanup must never mask the original write or transaction failure.
    }
}

/** A candidate becomes visible only when its metadata transaction commits. */
class Clips(private val directory: File) {
    fun write(samples: ShortArray): File? {
        val file = File(directory, "${UUID.randomUUID()}.m4a")
        return try {
            check(directory.isDirectory || directory.mkdirs())
            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            try {
                val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE_HZ, 1)
                format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                format.setInteger(MediaFormat.KEY_BIT_RATE, 32_000)
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                codec.start()
                val muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                try {
                    encode(codec, muxer, samples)
                    muxer.stop()
                } finally {
                    muxer.release()
                }
            } finally {
                codec.release()
            }
            check(file.length() > 0)
            file
        } catch (_: Exception) {
            discardUncommittedClip(file)
            null
        }
    }

    private fun encode(codec: MediaCodec, muxer: MediaMuxer, pcm: ShortArray) {
        val info = MediaCodec.BufferInfo()
        var track = -1
        var cursor = 0
        var wrote = false
        val deadline = SystemClock.elapsedRealtime() + 5_000
        while (SystemClock.elapsedRealtime() < deadline) {
            if (cursor < pcm.size) {
                val index = codec.dequeueInputBuffer(5_000)
                if (index >= 0) {
                    val buffer = checkNotNull(codec.getInputBuffer(index)).order(ByteOrder.nativeOrder())
                    val count = minOf(buffer.remaining() / 2, pcm.size - cursor)
                    buffer.asShortBuffer().put(pcm, cursor, count)
                    val flags = if (cursor + count == pcm.size) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                    codec.queueInputBuffer(index, 0, count * 2, cursor * 1_000_000L / SAMPLE_RATE_HZ, flags)
                    cursor += count
                }
            }
            val index = codec.dequeueOutputBuffer(info, 5_000)
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                track = muxer.addTrack(codec.outputFormat)
                muxer.start()
            } else if (index >= 0) {
                if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                    muxer.writeSampleData(track, checkNotNull(codec.getOutputBuffer(index)), info)
                    wrote = true
                }
                codec.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                    check(wrote)
                    return
                }
            }
        }
        error("Encoder timeout")
    }
}
