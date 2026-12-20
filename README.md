# Jarvis Agent: Milestone 1

Typed command -> on-device Gemma -> JSON tool call -> alarm / open app / flashlight.

## Setup
1. Open this folder in Android Studio (it will sync Gradle and create the wrapper).
2. Download a Gemma 4 E2B (or E4B) MediaPipe/LiteRT-LM `.task` model from Hugging Face (litert-community)
   and name it `model.task`.
3. Install the app once (Run), then push the model:
   adb push model.task /sdcard/Android/data/com.jarvis.agent/files/model.task
4. Launch the app. Status should read "Ready (GPU)". Try: "wake me at 6:45", "open youtube", "flashlight on".

## Notes
- If GPU init fails it falls back to CPU automatically.
- Bump `tasks-genai` in app/build.gradle.kts to the latest version. Newer Gemma 4 builds may need it,
  and may ship as `.litertlm` (point MODEL_NAME in Brain.kt at the right file).
- Prompt uses Gemma turn markers (Agent.buildPrompt). Adjust if your model's template differs.
- Add tools: implement `Tool`, register in `ToolRegistry`.

## Next milestones
2. Voice in/out (SpeechRecognizer + TTS)  3. Wake word + foreground service  4. Whisper  5. AccessibilityService actions

## Build in the cloud (no Android Studio)
1. Create a GitHub repo and upload this folder's contents (the .github folder must be included).
2. Open the Actions tab -> "Build APK" -> wait for the green check (or click Run workflow).
3. Open the finished run, download the `jarvis-debug-apk` artifact, unzip it, and install app-debug.apk on the phone.
