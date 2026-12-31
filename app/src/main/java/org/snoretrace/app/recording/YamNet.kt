package org.snoretrace.app.recording

import android.content.Context
import org.snoretrace.app.domain.Scores
import org.snoretrace.app.domain.WINDOW
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/** MediaPipe YAMNet float32/1. Indices are pinned to the label list embedded in this asset. */
class YamNet(context: Context) : AutoCloseable {
    private val input = ByteBuffer.allocateDirect(WINDOW * 4).order(ByteOrder.nativeOrder())
    private val output = arrayOf(FloatArray(521))
    private val interpreter = context.assets.openFd("yamnet.tflite").use { asset ->
        asset.createInputStream().use { stream ->
            val model = stream.channel.map(FileChannel.MapMode.READ_ONLY, asset.startOffset, asset.length)
            Interpreter(model, Interpreter.Options().setNumThreads(1))
        }
    }

    fun score(samples: ShortArray): Scores {
        require(samples.size == WINDOW)
        input.clear()
        for (sample in samples) input.putFloat(sample / 32768f)
        input.rewind()
        interpreter.run(input, output)
        val scores = output[0]
        // Breathing is a parent of Snoring. Only veto speech, cough, fan and silence.
        var competitor = maxOf(scores[42], scores[406], scores[494])
        for (i in 0..5) competitor = maxOf(competitor, scores[i])
        return Scores(scores[38], competitor)
    }

    override fun close() = interpreter.close()
}
