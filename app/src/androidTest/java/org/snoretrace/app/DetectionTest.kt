package org.snoretrace.app

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.snoretrace.app.domain.*
import org.snoretrace.app.recording.YamNet
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal fun readFixture(file: String): ShortArray {
    val assets = InstrumentationRegistry.getInstrumentation().context.assets
    val bytes = assets.open("sounds/$file").use { it.readBytes() }
    val pcm = ShortArray(5 * SAMPLE_RATE_HZ)
    assertEquals(pcm.size * 2, bytes.size)
    ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm)
    return pcm
}

class DetectionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test fun offlineModelRejectsSilence() {
        YamNet(context).use { model ->
            val detector = Detector(model::score) { _, _ -> fail("Silence saved") }
            detector.push(0, ShortArray(80_000))
            detector.finish()
        }
    }

    @Test fun labeledFixtures() {
        val assets = instrumentation.context.assets
        val files = assets.list("sounds").orEmpty()
        org.junit.Assume.assumeTrue("Run bash scripts/prepare-fixtures.sh", files.isNotEmpty())
        assertEquals(11, files.size)
        YamNet(context).use { model ->
            for (file in files.sorted()) {
                val pcm = readFixture(file)
                var peak = 0f
                var clips = 0
                var detected = 0L
                val detector = Detector({
                    model.score(it).also { scores -> peak = maxOf(peak, scores.snoring) }
                }) { event, clip ->
                    detected += event.end - event.start
                    if (clip != null) clips++
                }
                detector.push(0, pcm)
                detector.finish()
                println("FIXTURE $file peak=$peak detectedMs=${detected / 16} clips=$clips")
                if (file.startsWith("snore")) assertTrue(file, clips > 0)
                else if (file != "mixed.pcm") assertEquals(file, 0, clips)
            }
        }
    }
}
