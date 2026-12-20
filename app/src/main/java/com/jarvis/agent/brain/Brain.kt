package com.jarvis.agent.brain

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File

/**
 * Wraps the on-device LLM (LiteRT-LM + Gemma 4). Tries GPU first, falls back to CPU.
 * Model file lives in the app's own storage: <externalFilesDir>/model.litertlm
 * (use the in-app "Import model" button to put it there).
 */
class Brain(private val context: Context) {

    private var engine: Engine? = null
    var backendUsed: String = "none"; private set

    fun modelFile(): File = File(context.getExternalFilesDir(null), MODEL_NAME)

    fun load(): Result<Unit> = runCatching {
        close()
        val file = modelFile()
        require(file.exists()) { "No model yet. Tap 'Import model' and pick the .litertlm file." }
        engine = try {
            init(file, Backend.GPU()).also { backendUsed = "GPU" }
        } catch (e: Throwable) {
            init(file, Backend.CPU()).also { backendUsed = "CPU" }
        }
    }

    private fun init(file: File, backend: Backend): Engine {
        val e = Engine(
            EngineConfig(
                modelPath = file.absolutePath,
                backend = backend,
                cacheDir = context.cacheDir.path
            )
        )
        try { e.initialize() } catch (t: Throwable) { e.close(); throw t }
        return e
    }

    /**
     * Blocking: run off the main thread. Fresh conversation per call (stateless for Milestone 1).
     * GPU can initialise fine and still fail at generation time (driver/OpenCL quirks);
     * if that happens, reload on CPU and retry once instead of erroring every command.
     */
    fun generate(system: String, user: String): String =
        try {
            generateOnce(system, user)
        } catch (t: Throwable) {
            if (backendUsed != "GPU") throw t
            close()
            engine = init(modelFile(), Backend.CPU()).also { backendUsed = "CPU" }
            generateOnce(system, user)
        }

    private fun generateOnce(system: String, user: String): String {
        val eng = engine ?: error("Model not loaded")
        val config = ConversationConfig(
            systemInstruction = Contents.of(system),
            samplerConfig = SamplerConfig(topK = 10, topP = 0.95, temperature = 0.2)
        )
        return eng.createConversation(config).use { it.sendMessage(user).toString() }
    }

    fun close() { engine?.close(); engine = null }

    companion object { const val MODEL_NAME = "model.litertlm" }
}
