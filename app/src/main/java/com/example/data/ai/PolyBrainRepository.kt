package com.example.data.ai

import android.util.Log
import com.example.model.DrumLane
import com.example.model.DrumStep
import com.example.model.MidiNote
import com.example.model.PolyProject
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "PolyBrainRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class PolyBrainSuggestion(
    val title: String,
    val explanation: String,
    val targetKind: String, // "NOTES", "DRUMS", "ADVICE"
    val suggestedNotes: List<MidiNote> = emptyList(),
    val suggestedDrums: List<DrumStep> = emptyList(),
    val suggestedBpm: Int? = null
)

sealed interface PolyBrainUiState {
    data object Idle : PolyBrainUiState
    data object Loading : PolyBrainUiState
    data class Streaming(val partialText: String) : PolyBrainUiState
    data class Ready(val suggestion: PolyBrainSuggestion) : PolyBrainUiState
    data class Error(val message: String) : PolyBrainUiState
}

class PolyBrainRepository {

    private val patternSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short musical title for the generated idea"),
            "explanation" to Schema.string(description = "Concise music theory, mixing, or arrangement explanation"),
            "targetKind" to Schema.enumeration(
                values = listOf("NOTES", "DRUMS", "ADVICE"),
                description = "Whether this outputs editable melodic/chord/bass notes, drum steps, or pure advice"
            ),
            "suggestedBpm" to Schema.integer(description = "Optional recommended BPM between 40 and 240", nullable = true),
            "notes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "pitch" to Schema.integer(description = "MIDI pitch 36..84"),
                        "startStep" to Schema.integer(description = "16th note step 0..31"),
                        "durationSteps" to Schema.integer(description = "Length in 16th steps 1..16"),
                        "velocity" to Schema.integer(description = "Velocity 50..127")
                    )
                ),
                description = "Editable MIDI notes for chords, basslines, or melodies"
            ),
            "drumHits" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "lane" to Schema.integer(description = "Drum lane 0=Kick,1=Snare,2=Clap,3=ClosedHat,4=OpenHat,5=Perc,6=Rim,7=Crash"),
                        "step" to Schema.integer(description = "16th step 0..15"),
                        "velocity" to Schema.integer(description = "Velocity 60..127")
                    )
                ),
                description = "Editable drum pattern steps"
            )
        ),
        optionalProperties = listOf("suggestedBpm")
    )

    private val systemPrompt = content {
        text(
            "You are POLY BRAIN, an expert music producer, composer, and audio mixing assistant inside POLY. DAW. " +
                "Generate genuinely musical, harmonically cohesive patterns (chords, basslines, melodies, drum grooves, genre transforms, " +
                "arrangement structures, and mixing advice) matching the project's BPM, time signature, and scale. " +
                "Keep explanations concise, practical, and encouraging."
        )
    }

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = patternSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryPatternModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackPatternModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateMusicalPattern(
        userRequest: String,
        project: PolyProject,
        selectedTrackName: String,
        selectedTrackRole: String
    ): PolyBrainSuggestion {
        val contextSummary = buildString {
            append("Project: ${project.name}, BPM: ${project.bpm}, Time Signature: ${project.timeSignature.label}, ")
            append("Scale: ${project.scaleType.label}, Selected Track: '$selectedTrackName' ($selectedTrackRole). ")
            append("Tracks in session: ${project.tracks.joinToString { "${it.name} (${it.shape.roleLabel})" }}. ")
            append("User Request: $userRequest")
        }

        val jsonStr = runWithFallback(primaryPatternModel, fallbackPatternModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(contextSummary).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        if (jsonStr.isBlank()) {
            throw IllegalStateException("POLY BRAIN returned an empty response.")
        }

        val root = JSONObject(jsonStr)
        val title = root.optString("title", "POLY BRAIN Idea")
        val explanation = root.optString("explanation", "")
        val kind = root.optString("targetKind", "ADVICE")
        val bpm = if (root.has("suggestedBpm") && !root.isNull("suggestedBpm")) {
            root.optInt("suggestedBpm").takeIf { it in 40..240 }
        } else null

        val notesArr = root.optJSONArray("notes")
        val notes = mutableListOf<MidiNote>()
        if (notesArr != null) {
            for (i in 0 until notesArr.length()) {
                val obj = notesArr.getJSONObject(i)
                notes.add(
                    MidiNote(
                        pitch = obj.optInt("pitch", 60).coerceIn(24, 96),
                        startStep = obj.optInt("startStep", 0).coerceIn(0, 31),
                        durationSteps = obj.optInt("durationSteps", 2).coerceIn(1, 16),
                        velocity = obj.optInt("velocity", 96).coerceIn(30, 127)
                    )
                )
            }
        }

        val drumsArr = root.optJSONArray("drumHits")
        val drums = mutableListOf<DrumStep>()
        if (drumsArr != null) {
            for (i in 0 until drumsArr.length()) {
                val obj = drumsArr.getJSONObject(i)
                drums.add(
                    DrumStep(
                        lane = obj.optInt("lane", 0).coerceIn(0, DrumLane.entries.lastIndex),
                        step = obj.optInt("step", 0).coerceIn(0, 31),
                        active = true,
                        velocity = obj.optInt("velocity", 105).coerceIn(30, 127)
                    )
                )
            }
        }

        return PolyBrainSuggestion(
            title = title,
            explanation = explanation,
            targetKind = kind,
            suggestedNotes = notes,
            suggestedDrums = drums,
            suggestedBpm = bpm
        )
    }

    suspend fun streamStudioAdvice(
        question: String,
        project: PolyProject,
        onChunk: (String) -> Unit
    ): String {
        val prompt = "Project '${project.name}' (${project.bpm} BPM, ${project.timeSignature.label}, " +
            "tracks: ${project.tracks.joinToString { it.name }}). Question: $question"
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buf.append(delta)
                    onChunk(buf.toString())
                }
            }
            buf.toString()
        }
    }
}
