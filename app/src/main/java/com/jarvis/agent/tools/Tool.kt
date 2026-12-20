package com.jarvis.agent.tools

import org.json.JSONObject

/** One action Jarvis can perform. Add new tools by implementing this and registering in ToolRegistry. */
interface Tool {
    val name: String
    /** One-line description + args, shown to the model in the system prompt. */
    val spec: String
    fun run(args: JSONObject): String
}
