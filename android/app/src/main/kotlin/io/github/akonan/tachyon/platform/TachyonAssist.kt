package io.github.akonan.tachyon.platform

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * Tachyon as the device's digital assistant app (optional; the user picks it under Default apps).
 *
 * Why it exists: the system lets the active assistant start an activity whose task transitions it
 * may override, and LauncherActivity uses that to make HOME a cut instead of the 225 ms system
 * animation (LauncherActivity.adoptJumpCut, `home.jumpCut`). Nothing here listens, records or
 * reads the screen: the assist gesture just opens Home. Three components are needed only because
 * the system refuses a voice-interaction service without a session and a recognition service.
 */
class TachyonAssistService : VoiceInteractionService() {
    companion object {
        /** True when Tachyon is the active voice-interaction (assistant) service. One settings read. */
        fun isActive(context: Context): Boolean = try {
            Settings.Secure.getString(context.contentResolver, "voice_interaction_service")
                ?.startsWith(context.packageName + "/") == true
        } catch (_: Exception) {
            false
        }
    }
}

class TachyonAssistSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession = object : VoiceInteractionSession(this) {
        override fun onShow(args: Bundle?, showFlags: Int) {
            // The assist gesture: go Home (nothing is shown by the session itself).
            try {
                context.startActivity(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                        .setPackage(context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (_: Exception) {
            }
            hide()
        }
    }
}

/** Required by the system for an assistant; speech recognition is not offered. */
class TachyonRecognitionService : RecognitionService() {
    override fun onStartListening(recognizerIntent: Intent?, listener: Callback?) {
        try {
            listener?.error(SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
        } catch (_: Exception) {
        }
    }

    override fun onCancel(listener: Callback?) = Unit

    override fun onStopListening(listener: Callback?) = Unit
}
