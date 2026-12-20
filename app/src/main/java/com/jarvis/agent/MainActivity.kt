package com.jarvis.agent

import android.net.Uri
import android.os.Bundle
import android.os.StatFs
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val log = remember { mutableStateListOf<String>() }
    var input by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Loading model...") }
    var busy by remember { mutableStateOf(true) }

    fun loadModel() {
        busy = true; status = "Loading model (can take ~10-30s)..."
        scope.launch {
            val r = withContext(Dispatchers.Default) { brain.load() }
            status = r.fold(
                onSuccess = { "Ready (${brain.backendUsed})" },
                onFailure = { "Error: ${it.message}" }
            )
            busy = r.isFailure
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; status = "Copying model... keep the app open and the screen on"
        scope.launch {
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    var total = -1L
                    resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                        if (c.moveToFirst() && !c.isNull(0)) total = c.getLong(0)
                    }
                    val dest = brain.modelFile()
                    // Copy to a .part file first: a wrong/partial pick or an interrupted
                    // copy must never destroy a model that already works.
                    val part = java.io.File(dest.parentFile, dest.name + ".part")
                    if (total > 0) {
                        val free = StatFs(dest.parentFile!!.absolutePath).availableBytes
                        require(free > total + 200_000_000L) {
                            "Not enough free space: need about ${(total + 200_000_000L) / 1_000_000_000.0} GB free"
                        }
                    }
                    var copied = 0L
                    var lastReport = 0L
                    resolver.openInputStream(uri)!!.use { ins ->
                        part.outputStream().use { out ->
                            val buf = ByteArray(1 shl 20)
                            while (true) {
                                val n = ins.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                copied += n
                                if (copied - lastReport > 128_000_000L) {
                                    lastReport = copied
                                    val pct = if (total > 0) " ${copied * 100 / total}%" else ""
                                    withContext(Dispatchers.Main) {
                                        status = "Copying model...$pct (${copied / 1_000_000} MB) — keep the app open"
                                    }
                                }
                            }
                        }
                    }
                    // Gemma 4 E2B is ~2.6 GB, E4B ~3.7 GB. Anything far smaller is the
                    // wrong file or a partial download.
                    if (copied < 1_000_000_000L) {
                        part.delete()
                        error("That file is only ${copied / 1_000_000} MB — pick the .litertlm model (about 2.6 GB)")
                    }
                    if (dest.exists()) dest.delete()
                    check(part.renameTo(dest)) { "Could not move the copied model into place" }
                }
            }
            if (ok.isSuccess) loadModel() else { status = "Copy failed: ${ok.exceptionOrNull()?.message}"; busy = false }
        }
    }

    LaunchedEffect(Unit) { loadModel() }

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp)) {
        Text("Jarvis", style = MaterialTheme.typography.headlineMedium)
        Text(status, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(enabled = !busy || status.startsWith("Error") || status.startsWith("Copy failed"),
            onClick = { picker.launch(arrayOf("*/*")) }) { Text("Import model") }
        Spacer(Modifier.height(12.dp))

        LazyColumn(Modifier.weight(1f)) { items(log) { Text(it); Spacer(Modifier.height(8.dp)) } }

        Row(verticalAlignment = Alignment.CenterVertically) {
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
                    val out = withContext(Dispatchers.Default) {
                        runCatching { agent.handle(text) }
                    }
                    out.onSuccess { log += "Jarvis: ${it.result}"; log += "(raw: ${it.raw.take(160)})" }
                       .onFailure { log += "Error: ${it.message}" }
                    busy = false
                }
            }) { Text("Send") }
        }
    }
}
