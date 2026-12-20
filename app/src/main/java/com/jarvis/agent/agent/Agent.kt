package com.jarvis.agent.agent

import com.jarvis.agent.brain.Brain
import com.jarvis.agent.tools.ToolRegistry
import org.json.JSONObject

/**
 * The agent loop for Milestone 1:  text -> model -> JSON tool call -> run tool -> result.
 * The model must answer ONLY with JSON:
 *   {"tool":"<name>","args":{...}}   or   {"tool":"reply","args":{"text":"..."}}
 */
class Agent(private val brain: Brain, private val registry: ToolRegistry) {

    private fun systemPrompt(): String = buildString {
        appendLine("You are Jarvis, an assistant running on the user's phone.")
        appendLine("Respond with ONLY one JSON object, no other text, no markdown.")
        appendLine("""Format: {"tool":"<name>","args":{...}}""")
        appendLine("Available tools:")
        registry.tools.forEach { appendLine("- ${it.spec}") }
        appendLine("""- reply {"text":"message"}  (use for chat or when no tool fits)""")
        appendLine("Examples:")
        appendLine("""User: wake me at 7:30 -> {"tool":"set_alarm","args":{"hour":7,"minute":30,"label":"Wake up"}}""")
        appendLine("""User: open spotify -> {"tool":"open_app","args":{"app":"spotify"}}""")
        appendLine("""User: turn the light on -> {"tool":"flashlight","args":{"on":true}}""")
        appendLine("""User: how are you -> {"tool":"reply","args":{"text":"Doing well, how can I help?"}}""")
    }

    /** Gemma chat format. If you switch models, adjust the turn markers. */
    private fun buildPrompt(user: String) =
        "<start_of_turn>user\n${systemPrompt()}\nUser: $user<end_of_turn>\n<start_of_turn>model\n"

    data class Outcome(val raw: String, val result: String)

    fun handle(userText: String): Outcome {
        val raw = brain.generate(buildPrompt(userText))
        val json = extractJson(raw) ?: return Outcome(raw, "Couldn't parse a command from the model output.")
        return try {
            val name = json.getString("tool")
            val args = json.optJSONObject("args") ?: JSONObject()
            if (name == "reply") return Outcome(raw, args.optString("text", raw))
            val tool = registry.find(name) ?: return Outcome(raw, "Unknown tool: $name")
            Outcome(raw, tool.run(args))
        } catch (e: Exception) {
            Outcome(raw, "Tool failed: ${e.message}")
        }
    }

    /** Pulls the first {...} block out of the model output (models sometimes add stray text). */
    private fun extractJson(text: String): JSONObject? {
        val start = text.indexOf('{'); val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching { JSONObject(text.substring(start, end + 1)) }.getOrNull()
    }
}
