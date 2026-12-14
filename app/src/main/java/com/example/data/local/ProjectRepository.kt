package com.example.data.local

import android.content.Context
import androidx.room.Room
import com.example.audio.MidiAndBackupExporter
import com.example.audio.SampleBufferStore
import com.example.demo.DemoProjectFactory
import com.example.model.ImportedSampleMeta
import com.example.model.PolyProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

class ProjectRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db: PolyDatabase = Room.databaseBuilder(
        appContext,
        PolyDatabase::class.java,
        "poly_studio.db"
    ).build()

    private val dao = db.polyDao()
    private val samplesDir = File(appContext.filesDir, "samples").apply { mkdirs() }

    val projectsFlow: Flow<List<PolyProject>> = dao.observeProjects().map { list ->
        list.mapNotNull { entity -> MidiAndBackupExporter.jsonToProject(entity.projectJson) }
    }

    val importedSamplesFlow: Flow<List<ImportedSampleMeta>> = dao.observeSamples().map { list ->
        list.map { e ->
            ImportedSampleMeta(
                id = e.id,
                name = e.name,
                durationMs = e.durationMs,
                sampleRate = e.sampleRate,
                filePath = e.filePath,
                waveformPeaks = e.peaksCsv.split(",").mapNotNull { it.toFloatOrNull() }.ifEmpty { List(32) { 0.3f } },
                isMicRecording = e.isMicRecording
            )
        }
    }

    suspend fun ensureDemoSeeded(): PolyProject = withContext(Dispatchers.IO) {
        preloadStoredSamples()
        val count = dao.countProjects()
        if (count == 0) {
            val demo = DemoProjectFactory.createAfterHoursInTokyo()
            saveProject(demo)
            demo
        } else {
            val demoEntity = dao.getProjectById(DemoProjectFactory.DEMO_PROJECT_ID)
            val loaded = demoEntity?.let { MidiAndBackupExporter.jsonToProject(it.projectJson) }
            loaded ?: dao.getProjectById(DemoProjectFactory.DEMO_PROJECT_ID)
                ?.let { MidiAndBackupExporter.jsonToProject(it.projectJson) }
                ?: DemoProjectFactory.createAfterHoursInTokyo().also { saveProject(it) }
        }
    }

    suspend fun saveProject(project: PolyProject) = withContext(Dispatchers.IO) {
        val updated = project.copy(updatedAtMillis = System.currentTimeMillis())
        val json = MidiAndBackupExporter.projectToJson(updated)
        dao.upsertProject(
            ProjectEntity(
                id = updated.id,
                name = updated.name,
                subtitle = updated.subtitle,
                bpm = updated.bpm,
                trackCount = updated.tracks.size,
                updatedAtMillis = updated.updatedAtMillis,
                isDemo = updated.isDemo,
                projectJson = json
            )
        )
    }

    suspend fun loadProject(id: String): PolyProject? = withContext(Dispatchers.IO) {
        dao.getProjectById(id)?.let { MidiAndBackupExporter.jsonToProject(it.projectJson) }
    }

    suspend fun deleteProject(id: String) = withContext(Dispatchers.IO) {
        dao.deleteProjectById(id)
    }

    suspend fun saveImportedSample(
        id: String,
        name: String,
        samples: FloatArray,
        sampleRate: Int,
        peaks: List<Float>,
        isMicRecording: Boolean
    ): ImportedSampleMeta = withContext(Dispatchers.IO) {
        SampleBufferStore.putSample(id, samples)
        val file = File(samplesDir, "$id.pcm")
        DataOutputStream(file.outputStream().buffered()).use { dos ->
            dos.writeInt(samples.size)
            for (s in samples) {
                dos.writeFloat(s)
            }
        }
        val durationMs = (samples.size * 1000L) / sampleRate.coerceAtLeast(1)
        val entity = ImportedSampleEntity(
            id = id,
            name = name,
            durationMs = durationMs,
            sampleRate = sampleRate,
            filePath = file.absolutePath,
            peaksCsv = peaks.joinToString(",") { "%.3f".format(it) },
            isMicRecording = isMicRecording,
            createdAtMillis = System.currentTimeMillis()
        )
        dao.upsertSample(entity)
        ImportedSampleMeta(
            id = id,
            name = name,
            durationMs = durationMs,
            sampleRate = sampleRate,
            filePath = file.absolutePath,
            waveformPeaks = peaks,
            isMicRecording = isMicRecording
        )
    }

    suspend fun preloadStoredSamples() = withContext(Dispatchers.IO) {
        dao.getAllSamples().forEach { e ->
            if (SampleBufferStore.getSample(e.id) == null) {
                val file = File(e.filePath)
                if (file.exists()) {
                    try {
                        DataInputStream(file.inputStream().buffered()).use { dis ->
                            val len = dis.readInt().coerceIn(0, 44100 * 35)
                            val arr = FloatArray(len)
                            for (i in 0 until len) {
                                arr[i] = dis.readFloat()
                            }
                            SampleBufferStore.putSample(e.id, arr)
                        }
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }
}
