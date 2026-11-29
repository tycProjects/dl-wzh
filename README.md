# IQ Edit — Complete Personal AI Assistant (Android)

**Think Smarter. Create Better.**

IQ Edit is a native Android personal AI assistant built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, **Room**, **DataStore**, and **Android Keystore AES-256-GCM** encryption.

## Features

- **Adaptive Multi-Screen Interface**:
  - Responsive `ModalNavigationDrawer` on mobile phones and `PermanentNavigationDrawer` on tablets/foldables.
  - Custom obsidian-emerald brand identity (`#16C784`, `#087A4B`, `#080B09`, `#101510`) with Obsidian Dark, Crisp Light, and System themes.
- **AI Chat Workspace**:
  - Multi-turn conversation memory persisted locally in Room (`conversations` & `chat_messages`).
  - Automatic conversation titles, rename, delete, and live search across chat history.
  - Formatted Markdown rendering with `JetBrains Mono` code blocks and one-tap Copy buttons.
  - Copy response, Edit & Resend user messages, and Regenerate assistant replies.
  - Bilingual English and Bengali (বাংলা) support.
- **8 Specialized AI Tools**:
  - Writing Assistant, Code Assistant, Translation Assistant, Story Generator, Summarizer, Brainstorming, Educational Tutor, and Image Creator.
- **Image Studio**:
  - Text-to-image generation with style presets, aspect ratios (`1:1`, `16:9`, `9:16`, `4:5`), preview, gallery export (`MediaStore`), regenerate, and persistent history.
- **Secure API Settings**:
  - Supports **OpenAI**, **OpenRouter**, **Groq**, and any **Custom OpenAI-Compatible** `/v1` endpoint, plus **IQ Edit Cloud (Firebase AI Logic)** mode.
  - User-entered API keys are encrypted with **Android Keystore AES-256-GCM** before persistence—never stored in plaintext or source code.
  - Live **Test Connection** verification and transparent HTTP/network error reporting.

## AI Backend Configuration

1. **Built-in Gemini Mode (Firebase AI Logic)**:
   - Requires enabling Firebase in AI Studio so `Firebase.ai` and App Check debug tokens can be provisioned. While Firebase is disabled, built-in Gemini mode operates in clearly labeled placeholder preview mode.
2. **Live OpenAI-Compatible API Mode**:
   - Open **API Settings** from the sidebar.
   - Choose **OpenAI**, **OpenRouter**, **Groq**, or **Custom OpenAI-Compatible**.
   - Enter your Base URL, API Key, Chat Model, and optional Image Model (e.g., `dall-e-3`).
   - Tap **Save** and **Test** to verify live connectivity.
