package org.snoretrace.app.domain

import kotlinx.coroutines.channels.Channel

data class AnalysisResult(
    val droppedFrames: Long,
    val maxLatencyMs: Long,
    val failed: Boolean,
)

/** One producer, one consumer. A full queue drops the incoming block without suspending capture. */
class Analysis(private val clock: () -> Long) {
    private data class Block(val session: Session, val offset: Long, val time: Long, val samples: ShortArray)
    private val blocks = Channel<Block>(32)
    private var dropped = 0L

    fun offer(session: Session, offset: Long, samples: ShortArray, count: Int) {
        val block = Block(session, offset, clock(), samples.copyOf(count))
        if (!blocks.trySend(block).isSuccess) dropped += count
    }

    fun close() {
        blocks.close()
    }

    suspend fun consume(
        score: (ShortArray) -> Scores,
        save: (Session, Detection, ShortArray?) -> Unit,
    ): AnalysisResult {
        var latency = 0L
        lateinit var current: Session
        val detector = Detector(score) { event, clip -> save(current, event, clip) }
        for (block in blocks) {
            current = block.session
            detector.push(block.offset, block.samples)
            latency = maxOf(latency, clock() - block.time)
        }
        val start = clock()
        detector.finish()
        latency = maxOf(latency, clock() - start)
        return AnalysisResult(dropped, latency, failed = false)
    }
}
