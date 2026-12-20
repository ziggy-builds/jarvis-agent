package com.jarvis.agent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jarvis.agent.agent.Agent
import com.jarvis.agent.brain.Brain
import com.jarvis.agent.tools.ToolRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private lateinit var brain: Brain

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        brain = Brain(applicationContext)
        val agent = Agent(brain, ToolRegistry(applicationContext))

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) { JarvisScreen(brain, agent) }
            }
        }
    }

    override fun onDestroy() { brain.close(); super.onDestroy() }
}

@Composable
fun JarvisScreen(brain: Brain, agent: Agent) {
    val scope = rememberCoroutineScope()
    val log = remember { mutableStateListOf<String>() }
    var input by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Loading model...") }
    var busy by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val r = withContext(Dispatchers.Default) { brain.load() }
        status = r.fold(
            onSuccess = { "Ready (${brain.backendUsed})" },
            onFailure = { "Error: ${it.message}" }
        )
        busy = r.isFailure
    }

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp)) {
        Text("Jarvis", style = MaterialTheme.typography.headlineMedium)
        Text(status, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))

        LazyColumn(Modifier.weight(1f)) { items(log) { Text(it); Spacer(Modifier.height(8.dp)) } }

        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            OutlinedTextField(
                value = input, onValueChange = { input = it },
                modifier = Modifier.weight(1f), singleLine = true,
                placeholder = { Text("e.g. wake me at 6:45") }
            )
            Spacer(Modifier.width(8.dp))
            Button(enabled = !busy && input.isNotBlank(), onClick = {
                val text = input; input = ""; busy = true
                log += "You: $text"
                scope.launch {
                    val out = withContext(Dispatchers.Default) { agent.handle(text) }
                    log += "Jarvis: ${out.result}"
                    log += "(raw: ${out.raw.take(160)})"
                    busy = false
                }
            }) { Text("Send") }
        }
    }
}
