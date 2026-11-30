package com.mayaai.assistant.network

/**
 * Centralised, user-facing error model.
 *
 * [uiMessage] is shown on screen (English, precise).
 * [spokenMessage] is what MAYA AI says aloud (Hinglish, as specified in the product brief).
 * [fatal] errors end the voice session (retrying cannot help until the user changes something).
 * [involvesVoiceService] errors come from ElevenLabs, so they are spoken with the system voice.
 */
sealed class MayaError(
    val uiMessage: String,
    val spokenMessage: String,
    val fatal: Boolean = false,
    val retryable: Boolean = false,
    val involvesVoiceService: Boolean = false,
) {
    // ---- Gemini ----
    class GeminiMissingKey : MayaError(
        "Gemini API key is not set. Open Settings and add your key.",
        "Sir, pehle Settings mein Gemini API key daaliye.",
        fatal = true,
    )

    class GeminiInvalidKey : MayaError(
        "Gemini rejected the API key (invalid, expired or not permitted). Check it in Settings.",
        "Sir, Gemini API key sahi nahi hai. Settings mein check kijiye.",
        fatal = true,
    )

    class GeminiQuota : MayaError(
        "Gemini quota or rate limit exceeded. Try again later or check your plan.",
        "Sir, Gemini ka quota khatam ho gaya hai.",
    )

    class GeminiModelNotFound(model: String) : MayaError(
        "Gemini model '$model' is not available for this key. Pick another model in Settings.",
        "Sir, Gemini model available nahi hai. Settings mein model badaliye.",
        fatal = true,
    )

    class GeminiBlocked(reason: String) : MayaError(
        "Gemini blocked the request ($reason).",
        "Sir, Gemini ne yeh request block kar di hai.",
    )

    class GeminiBadResponse(detail: String) : MayaError(
        "Gemini returned an unreadable response ($detail).",
        "Sir, Gemini se response nahi aa raha.",
    )

    class GeminiUnavailable(detail: String, retryable: Boolean = false) : MayaError(
        "Gemini is not responding ($detail).",
        "Sir, Gemini se response nahi aa raha.",
        retryable = retryable,
    )

    // ---- ElevenLabs ----
    class ElevenMissingCredentials : MayaError(
        "ElevenLabs API key or Voice ID is not set.",
        "Sir, ElevenLabs voice set up nahi hai.",
        involvesVoiceService = true,
    )

    class ElevenInvalidKey : MayaError(
        "ElevenLabs rejected the API key. Check it in Settings.",
        "Sir, ElevenLabs API key sahi nahi hai.",
        involvesVoiceService = true,
    )

    class ElevenInvalidVoice : MayaError(
        "ElevenLabs could not find that Voice ID. Check it in Settings.",
        "Sir, Voice ID sahi nahi hai.",
        involvesVoiceService = true,
    )

    class ElevenQuota : MayaError(
        "ElevenLabs quota exceeded (characters or credits used up).",
        "Sir, ElevenLabs ka quota khatam ho gaya hai.",
        involvesVoiceService = true,
    )

    class ElevenUnavailable(detail: String, retryable: Boolean = false) : MayaError(
        "ElevenLabs voice service failed ($detail).",
        "Sir, voice service temporarily unavailable hai.",
        retryable = retryable,
        involvesVoiceService = true,
    )

    // ---- Connectivity ----
    class Offline : MayaError(
        "No internet connection.",
        "Internet connection check kijiye.",
    )

    class Timeout : MayaError(
        "The request timed out. Check your connection and try again.",
        "Sir, request time out ho gayi. Internet connection check kijiye.",
    )

    // ---- Device / permissions ----
    class MicPermission : MayaError(
        "Microphone permission required hai.",
        "Microphone permission required hai.",
        fatal = true,
    )

    class SpeechUnavailable : MayaError(
        "Speech recognition is not available on this device (install or enable Google speech services).",
        "Sir, is device par speech recognition available nahi hai.",
        fatal = true,
    )

    class SpeechFailure(detail: String) : MayaError(
        "Speech recognition problem ($detail).",
        "Sir, awaaz samajhne mein dikkat aa rahi hai.",
    )

    class AudioPlayback(detail: String) : MayaError(
        "Audio playback failed ($detail).",
        "Sir, audio play nahi ho pa raha.",
    )

    class CameraPermission : MayaError(
        "Camera permission required hai.",
        "Camera permission required hai.",
    )

    class ContactsPermission : MayaError(
        "Contacts permission required hai.",
        "Contacts permission required hai. Permissions screen se allow kijiye.",
    )

    class AppMissing(name: String) : MayaError(
        "No installed app matches '$name'.",
        "Sir, $name naam ka app mujhe nahi mila.",
    )

    class Database(detail: String) : MayaError(
        "Local database error ($detail).",
        "Sir, memory save karne mein dikkat aayi.",
    )

    class Unknown(detail: String) : MayaError(
        "Unexpected error ($detail).",
        "Sir, kuch gadbad ho gayi.",
    )
}
