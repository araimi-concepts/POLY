package com.example.audio

import com.example.model.DrumLane
import com.example.model.InstrumentShape
import com.example.model.PolyProject
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object MidiAndBackupExporter {

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()
    }

    private val projectAdapter by lazy { moshi.adapter(PolyProject::class.java) }

    fun projectToJson(project: PolyProject): String = projectAdapter.toJson(project)

    fun jsonToProject(json: String): PolyProject? = try {
        projectAdapter.fromJson(json)
    } catch (_: Exception) {
        null
    }

    /**
     * Exports a valid Type-1 Standard MIDI File (.mid) with tempo meta-events
     * and note events for all pitched and drum tracks.
     */
    fun exportStandardMidi(project: PolyProject, outputStream: OutputStream) {
        val ppq = 480 // ticks per quarter note
        val ticksPer16th = ppq / 4
        val activeTracks = project.tracks.filter { it.shape != InstrumentShape.HEXAGON }
        val totalTracks = 1 + activeTracks.size

        val header = ByteBuffer.allocate(14).order(ByteOrder.BIG_ENDIAN)
        header.put("MThd".toByteArray(Charsets.US_ASCII))
        header.putInt(6)
        header.putShort(1) // SMF Type 1
        header.putShort(totalTracks.toShort())
        header.putShort(ppq.toShort())
        outputStream.write(header.array())

        // Track 0: Tempo & Time Signature
        val tempoTrack = ByteArrayOutputStream()
        val usPerQuarter = (60_000_000 / project.bpm.coerceIn(40, 240))
        writeVarLen(tempoTrack, 0)
        tempoTrack.write(byteArrayOf(0xFF.toByte(), 0x51, 0x03))
        tempoTrack.write((usPerQuarter shr 16) and 0xFF)
        tempoTrack.write((usPerQuarter shr 8) and 0xFF)
        tempoTrack.write(usPerQuarter and 0xFF)
        writeVarLen(tempoTrack, 0)
        tempoTrack.write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
        writeMidiTrackChunk(outputStream, tempoTrack.toByteArray())

        // Instrument tracks
        activeTracks.forEachIndexed { idx, track ->
            val channel = if (track.shape == InstrumentShape.SQUARE) 9 else (idx % 15).let { if (it >= 9) it + 1 else it }
            data class RawEvent(val tick: Int, val status: Int, val data1: Int, val data2: Int)
            val events = mutableListOf<RawEvent>()

            if (track.shape == InstrumentShape.SQUARE) {
                track.drumSteps.filter { it.active }.forEach { ds ->
                    val midiPitch = DrumLane.entries.getOrNull(ds.lane)?.midiNote ?: 36
                    val startTick = ds.step * ticksPer16th
                    events.add(RawEvent(startTick, 0x90 or channel, midiPitch, ds.velocity.coerceIn(1, 127)))
                    events.add(RawEvent(startTick + ticksPer16th, 0x80 or channel, midiPitch, 0))
                }
            } else {
                track.notes.forEach { n ->
                    val startTick = n.startStep * ticksPer16th
                    val endTick = startTick + n.durationSteps.coerceAtLeast(1) * ticksPer16th
                    events.add(RawEvent(startTick, 0x90 or channel, n.pitch.coerceIn(0, 127), n.velocity.coerceIn(1, 127)))
                    events.add(RawEvent(endTick, 0x80 or channel, n.pitch.coerceIn(0, 127), 0))
                }
            }

            events.sortBy { it.tick }
            val trackData = ByteArrayOutputStream()
            var lastTick = 0
            for (ev in events) {
                val delta = (ev.tick - lastTick).coerceAtLeast(0)
                lastTick = ev.tick
                writeVarLen(trackData, delta)
                trackData.write(ev.status)
                trackData.write(ev.data1)
                trackData.write(ev.data2)
            }
            writeVarLen(trackData, 0)
            trackData.write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
            writeMidiTrackChunk(outputStream, trackData.toByteArray())
        }
        outputStream.flush()
    }

    private fun writeMidiTrackChunk(out: OutputStream, bytes: ByteArray) {
        val chunkHeader = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN)
        chunkHeader.put("MTrk".toByteArray(Charsets.US_ASCII))
        chunkHeader.putInt(bytes.size)
        out.write(chunkHeader.array())
        out.write(bytes)
    }

    private fun writeVarLen(out: ByteArrayOutputStream, value: Int) {
        var v = value
        var buffer = v and 0x7F
        while ((v shr 7).also { v = it } > 0) {
            buffer = buffer shl 8
            buffer = buffer or ((v and 0x7F) or 0x80)
        }
        while (true) {
            out.write(buffer and 0xFF)
            if ((buffer and 0x80) != 0) {
                buffer = buffer shr 8
            } else {
                break
            }
        }
    }
}
