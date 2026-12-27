package com.cronch.wpkeyboard

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.app.AlertDialog
import android.widget.Toast

/** Bridge from the IME service to helper-activity results. */
object HelperBridge {
    var onVoiceText: ((String) -> Unit)? = null
    var onVoiceError: ((String) -> Unit)? = null
    var onImagePicked: ((Uri) -> Unit)? = null
    var onImageError: ((String) -> Unit)? = null
    var onMicPermission: ((Boolean) -> Unit)? = null
}

/**
 * Transparent helper for things an IME cannot do directly:
 * on-device voice dictation (SpeechRecognizer + RECORD_AUDIO permission) and
 * gallery image picking (photo picker with fallback). No UI of its own.
 */
class HelperActivity : Activity() {

    companion object {
        const val EXTRA_MODE = "mode"
        const val MODE_VOICE = "voice"
        const val MODE_GALLERY = "gallery"
        const val MODE_MIC = "mic"
        private const val REQ_GALLERY = 42
        private const val REQ_MIC_PERMISSION = 43
    }

    private var screenshotMark: Any? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        screenshotMark = ScreenshotMark.register(this)
        when (intent.getStringExtra(EXTRA_MODE)) {
            MODE_VOICE -> startVoice()
            MODE_MIC -> requestMicOnly()
            MODE_GALLERY -> startGallery()
            else -> finish()
        }
    }

    // ---------- voice ----------
    private fun startVoice() {
        // Runtime permissions start at API 23; before that the mic
        // permission was granted at install time.
        if (android.os.Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC_PERMISSION)
            return
        }
        launchRecognizer()
    }

    /** Ask for mic permission only; Whisper recording stays in the IME. */
    private fun requestMicOnly() {
        if (android.os.Build.VERSION.SDK_INT < 23 ||
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED) {
            HelperBridge.onMicPermission?.invoke(true)
            finish()
            return
        }
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC_PERMISSION)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_MIC_PERMISSION) {
            val granted = grantResults.firstOrNull() ==
                PackageManager.PERMISSION_GRANTED
            if (intent.getStringExtra(EXTRA_MODE) == MODE_MIC) {
                HelperBridge.onMicPermission?.invoke(granted)
                if (!granted) toast("Microphone permission denied.")
                finish()
                return
            }
            if (granted) {
                launchRecognizer()
            } else {
                HelperBridge.onVoiceError?.invoke("microphone permission denied")
                toast("microphone permission denied")
                finish()
            }
        }
    }

    private var offlineRecognizer: SpeechRecognizer? = null
    private var offlineVoiceDialog: AlertDialog? = null
    private var voiceFinished = false

    private fun endOfflineVoice(text: String?, error: String?) {
        if (voiceFinished) return
        voiceFinished = true
        if (!text.isNullOrBlank()) HelperBridge.onVoiceText?.invoke(text)
        else if (error != null) {
            HelperBridge.onVoiceError?.invoke(error); toast(error)
        }
        offlineVoiceDialog?.dismiss(); offlineVoiceDialog = null
        offlineRecognizer?.destroy(); offlineRecognizer = null
        finish()
    }

    private fun launchRecognizer() {
        // A PREFER_OFFLINE intent alone is only a hint on Android; never
        // use an unrestricted recognizer that could send audio off-device.
        if (Build.VERSION.SDK_INT < 31 ||
            !SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            endOfflineVoice(null, "On-device Android speech unavailable. Use Modern Whisper.")
            return
        }
        try {
            val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            offlineRecognizer = recognizer
            val dialog = AlertDialog.Builder(this)
                .setTitle("Offline voice typing")
                .setMessage("Speak now. No cloud transcription.")
                .setNegativeButton("Cancel") { _, _ -> endOfflineVoice(null, null) }
                .setOnCancelListener { endOfflineVoice(null, null) }
                .create()
            offlineVoiceDialog = dialog
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    endOfflineVoice(null, "Offline speech unavailable or not installed. Use Modern Whisper.")
                }
                override fun onResults(results: Bundle?) {
                    endOfflineVoice(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull(), null)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            dialog.show()
            val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(request)
        } catch (_: Exception) {
            endOfflineVoice(null, "On-device Android speech unavailable. Use Modern Whisper.")
        }
    }

    // ---------- gallery ----------
    private fun startGallery() {
        val intent = if (Build.VERSION.SDK_INT >= 33) {
            Intent("android.provider.action.PICK_IMAGES").apply { type = "image/*" }
        } else {
            Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
                addCategory(Intent.CATEGORY_OPENABLE)
            }
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQ_GALLERY)
        } catch (e: Exception) {
            try {
                @Suppress("DEPRECATION")
                startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "image/*"; addCategory(Intent.CATEGORY_OPENABLE)
                }, REQ_GALLERY)
            } catch (e2: Exception) {
                HelperBridge.onImageError?.invoke("no photo picker on this phone")
                toast("no photo picker on this phone")
                finish()
            }
        }
    }

    @Deprecated("helper activity result routing")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_GALLERY -> {
                val uri = if (resultCode == RESULT_OK) data?.data else null
                if (uri != null) {
                    // Keep read access long enough to copy + commit.
                    try {
                        contentResolver.takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (_: Exception) { /* picker grants are temporary; copy happens now */ }
                    HelperBridge.onImagePicked?.invoke(uri)
                }
            }
        }
        finish()
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        offlineVoiceDialog?.dismiss(); offlineVoiceDialog = null
        offlineRecognizer?.destroy(); offlineRecognizer = null
        ScreenshotMark.unregister(this, screenshotMark)
        screenshotMark = null
        super.onDestroy()
    }
}
