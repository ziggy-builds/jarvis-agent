# Jarvis Agent: Milestone 1

Typed command -> on-device Gemma -> JSON tool call -> alarm / open app / flashlight.

## Setup
1. Build the APK (GitHub Actions, see below) and install it.
2. Download `gemma-4-E2B-it.litertlm` (about 2.6 GB) from Hugging Face: litert-community/gemma-4-E2B-it-litert-lm
   (accept the Gemma license if asked). E4B (`gemma-4-E4B-it.litertlm`, ~3.7 GB) is the smarter option.
3. Open the app, tap **Import model**, and pick the downloaded file. Wait for the copy, then status shows "Ready (GPU)".
4. Try: "wake me at 6:45", "open youtube", "flashlight on".

## Notes
- Runtime is LiteRT-LM (Kotlin API). GPU init falls back to CPU automatically.
- Add tools: implement `Tool`, register in `ToolRegistry`.

## Next milestones
2. Voice in/out (SpeechRecognizer + TTS)  3. Wake word + foreground service  4. Whisper  5. AccessibilityService actions

## Build in the cloud (no Android Studio)
1. Create a GitHub repo and upload this folder's contents (the .github folder must be included).
2. Open the Actions tab -> "Build APK" -> wait for the green check (or click Run workflow).
3. Open the finished run, download the `jarvis-debug-apk` artifact, unzip it, and install app-debug.apk on the phone.
