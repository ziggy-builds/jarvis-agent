package com.jarvis.agent.brain

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import java.io.File

/**
 * Wraps the on-device LLM. Tries the GPU first, falls back to CPU.
 * Model file: push it to  /sdcard/Android/data/com.jarvis.agent/files/model.task
 */
class Brain(private val context: Context) {

    private var llm: LlmInference? = null
    var backendUsed: String = "none"; private set

    fun modelFile(): File = File(context.getExternalFilesDir(null), MODEL_NAME)

    fun load(): Result<Unit> = runCatching {
        val file = modelFile()
        require(file.exists()) { "Model not found at ${file.absolutePath}" }
        llm = try {
            create(file, LlmInference.Backend.GPU).also { backendUsed = "GPU" }
        } catch (e: Throwable) {
            create(file, LlmInference.Backend.CPU).also { backendUsed = "CPU" }
        }
    }

    private fun create(file: File, backend: LlmInference.Backend): LlmInference {
        val options = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(file.absolutePath)
            .setMaxTokens(1024)
            .setPreferredBackend(backend)
            .build()
        return LlmInference.createFromOptions(context, options)
    }

    /** Blocking call: run it off the main thread. */
    fun generate(prompt: String): String =
        (llm ?: error("Model not loaded")).generateResponse(prompt)

    fun close() { llm?.close(); llm = null }

    companion object { const val MODEL_NAME = "model.task" }
}
