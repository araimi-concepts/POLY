package com.example

import com.example.audio.MidiAndBackupExporter
import com.example.audio.OfflineAudioRenderer
import com.example.demo.DemoProjectFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.math.abs

class PolyEngineAndExportTest {

    @Test
    fun `demo project After Hours in Tokyo has valid structure and 88 bpm`() {
        val demo = DemoProjectFactory.createAfterHoursInTokyo()
        assertEquals("AFTER HOURS IN TOKYO", demo.name)
        assertEquals(88, demo.bpm)
        assertTrue(demo.tracks.size >= 6)
        assertTrue(demo.clips.isNotEmpty())
        assertTrue(demo.scenes.isNotEmpty())
    }

    @Test
    fun `offline wav renderer produces audible stereo RIFF WAV output`() {
        val demo = DemoProjectFactory.createAfterHoursInTokyo()
        val out = ByteArrayOutputStream()
        OfflineAudioRenderer.renderProjectToWav(
            project = demo,
            outputStream = out,
            sampleRate = 22050,
            soloTrackId = null
        )
        val bytes = out.toByteArray()
        assertTrue("WAV file should have header + audio data", bytes.size > 1024)
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))

        // Verify non-zero audible signal in PCM payload
        var nonZeroPeak = 0
        var i = 44
        while (i + 1 < bytes.size) {
            val lo = bytes[i].toInt() and 0xFF
            val hi = bytes[i + 1].toInt()
            val sample = (hi shl 8) or lo
            if (abs(sample) > nonZeroPeak) nonZeroPeak = abs(sample)
            i += 2
        }
        assertTrue("Rendered audio should contain audible signal", nonZeroPeak > 100)
    }

    @Test
    fun `standard midi export generates valid SMF header and track chunks`() {
        val demo = DemoProjectFactory.createAfterHoursInTokyo()
        val out = ByteArrayOutputStream()
        MidiAndBackupExporter.exportStandardMidi(demo, out)
        val midi = out.toByteArray()
        assertTrue(midi.size > 64)
        assertEquals("MThd", String(midi, 0, 4, Charsets.US_ASCII))
        assertEquals("MTrk", String(midi, 14, 4, Charsets.US_ASCII))
    }

    @Test
    fun `project json serialization round trips cleanly`() {
        val demo = DemoProjectFactory.createAfterHoursInTokyo()
        val json = MidiAndBackupExporter.projectToJson(demo)
        val restored = MidiAndBackupExporter.jsonToProject(json)
        assertNotNull(restored)
        assertEquals(demo.name, restored?.name)
        assertEquals(demo.bpm, restored?.bpm)
        assertEquals(demo.tracks.size, restored?.tracks?.size)
    }
}
