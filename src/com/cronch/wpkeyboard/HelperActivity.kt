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
    var requestId: Long = 0L
    fun clear() {
        requestId = 0L
        onVoiceText = null; onVoiceError = null
        onImagePicked = null; onImageError = null; onMicPermission = null
    }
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
        const val EXTRA_REQUEST = "helper_request"
        const val EXTRA_LANGUAGE = "helper_language"
        const val MODE_VOICE = "voice"
        const val MODE_GALLERY = "gallery"
        const val MODE_GIF_GALLERY = "gif_gallery"
        const val MODE_MIC = "mic"
        private const val REQ_GALLERY = 42
        private const val REQ_MIC_PERMISSION = 43
    }

    private var screenshotMark: Any? = null
    private val validRequest get() = intent.getLongExtra(EXTRA_REQUEST, -1L) == HelperBridge.requestId &&
        HelperBridge.requestId != 0L
    private fun closeHelper() {
        if (Build.VERSION.SDK_INT >= 21 && isTaskRoot) finishAndRemoveTask() else finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        screenshotMark = ScreenshotMark.register(this)
        if (!validRequest) { closeHelper(); return }
        when (intent.getStringExtra(EXTRA_MODE)) {
            MODE_VOICE -> startVoice()
            MODE_MIC -> requestMicOnly()
            MODE_GALLERY -> startGallery()
            MODE_GIF_GALLERY -> startGallery(gifOnly = true)
            else -> closeHelper()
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
            if (validRequest) HelperBridge.onMicPermission?.invoke(true)
            closeHelper()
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
                if (validRequest) HelperBridge.onMicPermission?.invoke(granted)
                if (!granted) toast("Microphone permission denied.")
                closeHelper()
                return
            }
            if (granted) {
                launchRecognizer()
            } else {
                if (validRequest) HelperBridge.onVoiceError?.invoke("microphone permission denied")
                toast("microphone permission denied")
                closeHelper()
            }
        }
    }

    private var offlineRecognizer: SpeechRecognizer? = null
    private var offlineVoiceDialog: AlertDialog? = null
    private var voiceFinished = false

    private fun endOfflineVoice(text: String?, error: String?) {
        if (voiceFinished) return
        voiceFinished = true
        if (!text.isNullOrBlank()) {
            if (validRequest) HelperBridge.onVoiceText?.invoke(text)
        } else {
            if (validRequest) HelperBridge.onVoiceError?.invoke(error ?: "cancelled")
            if (error != null) toast(error)
        }
        offlineVoiceDialog?.dismiss(); offlineVoiceDialog = null
        offlineRecognizer?.destroy(); offlineRecognizer = null
        closeHelper()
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
                putExtra(RecognizerIntent.EXTRA_LANGUAGE,
                    this@HelperActivity.intent.getStringExtra(EXTRA_LANGUAGE) ?: "en-US")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(request)
        } catch (_: Exception) {
            endOfflineVoice(null, "On-device Android speech unavailable. Use Modern Whisper.")
        }
    }

    // ---------- gallery ----------
    private val gifOnly get() = intent.getStringExtra(EXTRA_MODE) == MODE_GIF_GALLERY

    private fun startGallery(gifOnly: Boolean = false) {
        if ((java.io.File(filesDir,"clip_images").listFiles()?.count { it.name.startsWith("picked-") } ?: 0) >= 12) {
            if (validRequest) HelperBridge.onImageError?.invoke("temporary transfers full")
            toast("Temporary photo transfers are full. Clear temporary transfers in Typing → Clipboard.")
            closeHelper()
            return
        }
        val intent = if (gifOnly) {
            // Local-only Android document picker: no cloud search, accounts,
            // provider SDKs, or network permission in the keyboard.
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "image/gif"
                addCategory(Intent.CATEGORY_OPENABLE)
                putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            }
        } else if (Build.VERSION.SDK_INT >= 33) {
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
                    type = if (gifOnly) "image/gif" else "image/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                    if (gifOnly) putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                }, REQ_GALLERY)
            } catch (e2: Exception) {
                if (validRequest) HelperBridge.onImageError?.invoke("no photo picker on this phone")
                toast("no photo picker on this phone")
                closeHelper()
            }
        }
    }

    @Deprecated("helper activity result routing")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_GALLERY) { closeHelper(); return }
        val uri = if (resultCode == RESULT_OK) data?.data else null
        if (uri == null || !validRequest) {
            if (validRequest) HelperBridge.onImageError?.invoke("picker cancelled")
            closeHelper(); return
        }
        // Copy while the temporary picker grant is still live, without taking
        // persistent broad photo access. Only explicit picked content is read.
        Thread {
            val staged = stagePickedImage(uri)
            runOnUiThread {
                if (validRequest && staged != null && !isFinishing)
                    HelperBridge.onImagePicked?.invoke(ClipImageProvider.uriFor(staged.name))
                else {
                    staged?.delete()
                    if (validRequest) {
                        HelperBridge.onImageError?.invoke("Photo could not be read.")
                        toast("Photo could not be read.")
                    }
                }
                closeHelper()
            }
        }.start()
    }

    private fun stagePickedImage(uri: Uri): java.io.File? {
        val dir = java.io.File(filesDir, "clip_images").apply { mkdirs() }
        // Never silently remove clipboard-history files or a transfer
        // just to make space: Android
        // receiver URI grants may still be in use. Refuse past the cap.
        if ((dir.listFiles()?.count { it.name.startsWith("picked-") } ?: 0) >= 12)
            return null
        var file: java.io.File? = null
        return try {
            val mime = contentResolver.getType(uri)?.lowercase() ?: return null
            if (gifOnly && (uri.scheme != "content" || mime != "image/gif")) return null
            val ext = when (mime) {
                "image/jpeg", "image/jpg" -> "jpg"
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/gif" -> "gif"
                "image/heic" -> "heic"
                "image/heif" -> "heif"
                "image/avif" -> "avif"
                "image/bmp" -> "bmp"
                else -> return null
            }
            val bytes = contentResolver.openInputStream(uri)?.use {
                readBoundedImage(it, 24 * 1024 * 1024)
            } ?: return null
            if (bytes.isEmpty() || (mime == "image/gif" && !validLocalGifHeader(bytes))) return null
            file = java.io.File(dir, "picked-" + java.util.UUID.randomUUID() + "." + ext)
            file.writeBytes(bytes)
            file
        } catch (_: Exception) {
            file?.delete()
            null
        }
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
