package com.cronch.wpkeyboard

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Whisper voice: FOSS whisper.cpp (MIT) on-device. Multilingual base
 * model is bundled in the APK so voice works offline out of the
 * box; tiny is an optional smaller download from the official
 * HuggingFace whisper.cpp repo, only when Kyle taps Download.
 * Audio is processed on this phone and never saved or sent.
 */
object WhisperNative {
    /** Load failure reason for the diagnostics log, else null. */
    var loadError: String? = null
        private set
    val available: Boolean = try {
        System.loadLibrary("cronchwhisper")
        true
    } catch (e: Throwable) {
        // 1.1.3 shipped without libc++_shared.so, so this failed on
        // device and the panel wrongly said "no model". Native is
        // now linked with static STL; keep the reason if it recurs.
        loadError = e.javaClass.simpleName + ": " +
            (e.message ?: "").take(160)
        false
    }

    external fun transcribe(
        modelPath: String, samples: FloatArray, prompt: String, language: String
    ): String?
}

object VoiceModelsStore {
    fun dir(ctx: Context): File = File(ctx.filesDir, "whisper").apply { mkdirs() }
    fun fileFor(ctx: Context, model: VoiceModel): File =
        File(dir(ctx), model.fileName)

    /** Downloaded tiny, or extracted bundled base. Null if absent. */
    fun presentFile(ctx: Context, model: VoiceModel): File? {
        val f = fileFor(ctx, model)
        return if (f.exists() && f.length() == model.sizeBytes) f else null
    }

    fun anyPresent(ctx: Context): Boolean =
        VoiceModels.all.any { it.bundled || presentFile(ctx, it) != null }

    /** Bundled asset present in the APK at the expected path. */
    fun bundledAssetPresent(ctx: Context, model: VoiceModel): Boolean =
        try {
            ctx.assets.list("")?.contains(model.fileName) == true
        } catch (_: Exception) { false }

    private val verifiedCache = HashMap<String, Boolean>()

    /**
     * Verified bundled model: asset present AND expected size.
     * Stored uncompressed, so openFd gives the length without
     * reading 60 MB; compressed fallback counts bytes once.
     * Cached per process. This gates every "bundled" claim.
     */
    fun bundledVerified(ctx: Context, model: VoiceModel): Boolean {
        verifiedCache[model.fileName]?.let { return it }
        val ok = try {
            if (!bundledAssetPresent(ctx, model)) false
            else try {
                ctx.assets.openFd(model.fileName).use {
                    it.length == model.sizeBytes
                }
            } catch (_: Exception) {
                // Compressed asset: count bytes once, then cache.
                var total = 0L
                ctx.assets.open(model.fileName).use { input ->
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                    }
                }
                total == model.sizeBytes
            }
        } catch (_: Exception) { false }
        verifiedCache[model.fileName] = ok
        Diag.log(ctx, "voice bundled verified=$ok ${model.fileName}")
        return ok
    }

    /** Availability truth for settings + panel display. */
    fun availability(ctx: Context, model: VoiceModel): VoiceAvailability =
        voiceAvailability(
            nativeAvailable = WhisperNative.available,
            selectedBundled = model.bundled,
            bundledVerified = model.bundled && bundledVerified(ctx, model),
            extractedPresent = presentFile(ctx, model) != null,
            tinyDownloaded = !model.bundled &&
                presentFile(ctx, model) != null)

    /** Result of making a model file ready: file, or plain reason. */
    data class EnsureResult(val file: File?, val error: String?)

    /**
     * Model file ready for whisper.cpp. Bundled base is extracted
     * from assets to app-private storage once (native code needs a
     * real path): size + SHA-256 verified, atomic rename, reused
     * after. Background thread only. Logs resolve/extract events
     * (no audio, no transcript) so a failure names its cause.
     */
    fun ensureModelFileResult(ctx: Context, model: VoiceModel): EnsureResult {
        presentFile(ctx, model)?.let {
            Diag.log(ctx, "voice model ready ${model.id} extracted")
            return EnsureResult(it, null)
        }
        if (!model.bundled) {
            Diag.log(ctx, "voice model missing ${model.id} not downloaded")
            return EnsureResult(null, "not_downloaded")
        }
        if (!bundledVerified(ctx, model)) {
            Diag.log(ctx, "voice model bundled asset missing ${model.fileName}")
            return EnsureResult(null, "bundled_missing")
        }
        val dir = dir(ctx)
        // Extraction needs the model size plus headroom.
        if (dir.usableSpace in 1 until model.sizeBytes + 10_000_000L) {
            Diag.log(ctx, "voice model extract low storage " +
                "free=${dir.usableSpace} need=${model.sizeBytes}")
            return EnsureResult(null, "low_storage")
        }
        return try {
            Diag.log(ctx, "voice model extract start ${model.id}")
            val out = fileFor(ctx, model)
            val tmp = File(dir, model.fileName + ".tmp")
            if (tmp.exists()) tmp.delete()
            ctx.assets.open(model.fileName).use { input ->
                tmp.outputStream().use { input.copyTo(it, 256 * 1024) }
            }
            if (tmp.length() != model.sizeBytes) {
                Diag.log(ctx, "voice model extract bad size " +
                    "${tmp.length()} want ${model.sizeBytes}")
                tmp.delete(); return EnsureResult(null, "bad_size")
            }
            if (sha256(tmp) != model.sha256) {
                Diag.log(ctx, "voice model extract bad sha")
                tmp.delete(); return EnsureResult(null, "bad_sha")
            }
            if (out.exists()) out.delete()
            if (!tmp.renameTo(out)) {
                Diag.log(ctx, "voice model extract rename failed")
                tmp.delete(); return EnsureResult(null, "rename_failed")
            }
            Diag.log(ctx, "voice model extract ok ${model.id} " +
                "${out.length()} bytes")
            EnsureResult(out, null)
        } catch (e: Exception) {
            Diag.log(ctx, "voice model extract failed " +
                e.javaClass.simpleName + ": " + (e.message ?: "").take(120))
            try { File(dir, model.fileName + ".tmp").delete() }
            catch (_: Exception) { }
            EnsureResult(null, "extract_failed")
        }
    }

    fun ensureModelFile(ctx: Context, model: VoiceModel): File? =
        ensureModelFileResult(ctx, model).file

    /** Plain panel text for an ensure failure. */
    fun ensureErrorMessage(error: String?): String = when (error) {
        "low_storage" ->
            "Not enough free space to prepare the voice model. Free about 70 MB and retry."
        "bundled_missing" -> voiceModelMessage(VoiceModelState.BUNDLED_MISSING)
        "not_downloaded" ->
            voiceModelMessage(VoiceModelState.TINY_NOT_DOWNLOADED)
        else -> "Voice model could not be prepared. Retry, or pick Android voice in Typing settings."
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Download a model with progress (0..100, -1 on error). Verifies
     * size + SHA-256 before keeping it. Background thread only.
     * This is the app's only network use, and only on Kyle's tap.
     */
    fun download(
        ctx: Context, model: VoiceModel, onProgress: (Int) -> Unit
    ): Boolean {
        val tmp = File(dir(ctx), model.fileName + ".tmp")
        return try {
            val conn = URL(model.url).openConnection() as HttpURLConnection
            conn.connectTimeout = 20_000
            conn.readTimeout = 60_000
            conn.instanceFollowRedirects = true
            if (conn.responseCode !in 200..299) return false
            conn.inputStream.use { input ->
                tmp.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var lastPct = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        val pct = (done * 100 / model.sizeBytes).toInt()
                            .coerceIn(0, 100)
                        if (pct != lastPct) { lastPct = pct; onProgress(pct) }
                    }
                }
            }
            if (tmp.length() != model.sizeBytes || sha256(tmp) != model.sha256) {
                tmp.delete(); onProgress(-1); return false
            }
            val out = fileFor(ctx, model)
            if (out.exists()) out.delete()
            val ok = tmp.renameTo(out)
            if (!ok) tmp.delete()
            onProgress(if (ok) 100 else -1)
            ok
        } catch (_: Exception) {
            tmp.delete(); onProgress(-1); false
        }
    }

    fun delete(ctx: Context, model: VoiceModel) {
        fileFor(ctx, model).delete()
    }
}

/**
 * Diagnostics log storage. Events only, no typed text. Local,
 * capped, copyable from About so a repro names its cause.
 */
object Diag {
    // Async batched writer (1.1.11): log() only enqueues. One
    // background drain decodes/appends/persists a batch at a
    // time, so typing never pays whole-log decode+encode per
    // event. Events only; contents are never logged.
    private val queue = DiagEventQueue()
    private val lock = Any()
    private var generation = 0
    private val draining = java.util.concurrent.atomic.AtomicBoolean(false)
    private val executor =
        java.util.concurrent.Executors.newSingleThreadExecutor { r ->
            Thread(r, "diag-writer").apply { isDaemon = true }
        }

    fun log(ctx: Context, event: String) = log(ctx, "IME", event)

    fun log(ctx: Context, tag: String, event: String) {
        try {
            if (!Prefs.diagnostics(Prefs.get(ctx))) return
            val line = "[" + (if (tag in DiagTags.all) tag else "IME") +
                "] " + event
            queue.offer(System.currentTimeMillis(), line)
            scheduleDrain(ctx.applicationContext)
        } catch (_: Exception) { /* diagnostics never break typing */ }
    }

    private fun scheduleDrain(app: Context) {
        if (!draining.compareAndSet(false, true)) return
        executor.execute {
            try {
                while (true) {
                    val batch = queue.drainAll()
                    if (batch.isEmpty()) break
                    val gen = generation
                    synchronized(lock) {
                        val p = Prefs.get(app)
                        val log = DiagLog.decode(
                            p.getString(Prefs.DIAG_LOG, null))
                        for ((atMs, line) in batch) log.add(atMs, line)
                        if (gen == generation) {
                            p.edit().putString(Prefs.DIAG_LOG,
                                log.text()).apply()
                        }
                    }
                }
            } catch (_: Exception) { /* never break typing */ }
            draining.set(false)
            if (queue.size > 0) scheduleDrain(app)
        }
    }

    /** Synchronous append for the crash handler: process is dying. */
    fun logSync(ctx: Context, tag: String, event: String) {
        try {
            synchronized(lock) {
                val p = Prefs.get(ctx)
                if (!Prefs.diagnostics(p)) return
                val log = DiagLog.decode(p.getString(Prefs.DIAG_LOG, null))
                for ((atMs, line) in queue.drainAll()) log.add(atMs, line)
                log.add(System.currentTimeMillis(),
                    "[" + (if (tag in DiagTags.all) tag else "IME") +
                        "] " + event)
                p.edit().putString(Prefs.DIAG_LOG, log.text()).commit()
            }
        } catch (_: Exception) { }
    }

    /** Flush pending events, then read. Export/copy path only. */
    fun text(ctx: Context): String {
        try {
            scheduleDrain(ctx.applicationContext)
            val latch = java.util.concurrent.CountDownLatch(1)
            executor.execute { latch.countDown() }
            latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
        } catch (_: Exception) { }
        return Prefs.get(ctx).getString(Prefs.DIAG_LOG, "") ?: ""
    }

    /** Extractable export: header + events, contents never logged. */
    fun exportText(ctx: Context): String = diagExport(
        version = "1.1.13", edition = Edition.NAME,
        api = android.os.Build.VERSION.SDK_INT,
        device = android.os.Build.MODEL ?: "unknown",
        logText = text(ctx))

    fun clear(ctx: Context) {
        synchronized(lock) {
            generation++
            queue.clear()
            Prefs.get(ctx).edit().remove(Prefs.DIAG_LOG).apply()
        }
    }

    private var crashInstalled = false
    /** Record uncaught exceptions (stack heads) then rethrow. */
    @Synchronized
    fun installCrashHandler(ctx: Context) {
        if (crashInstalled) return
        crashInstalled = true
        val app = ctx.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            try {
                val stack = e.stackTrace.take(8)
                    .joinToString(" <- ") {
                        it.className.substringAfterLast('.') +
                            "." + it.methodName + ":" + it.lineNumber
                    }
                logSync(app, "CRASH", e.javaClass.simpleName + " on " +
                    thread.name + " at " + stack)
            } catch (_: Exception) { }
            prev?.uncaughtException(thread, e)
        }
    }
}

/**
 * Android 14+ screen-capture callback, registered reflectively so
 * Legacy (minSdk 14) never touches API 34 types. The callback is
 * Activity-only in Android: an IME service cannot register it, so
 * our activities mark screenshots positively (timestamp in prefs +
 * diagnostics log) and the keyboard service reads the mark. When
 * the keyboard is over another app, no activity of ours is visible
 * and the service falls back to transient-hide heuristics
 * (ImeVisibilityGuard signals + same-editor restart).
 */
object ScreenshotMark {
    /** Returns an opaque registration handle, or null if unsupported. */
    fun register(activity: android.app.Activity): Any? {
        if (android.os.Build.VERSION.SDK_INT < 34) return null
        return try {
            val cbClass = Class.forName(
                "android.app.Activity\$ScreenCaptureCallback")
            val proxy = java.lang.reflect.Proxy.newProxyInstance(
                cbClass.classLoader, arrayOf(cbClass)
            ) { _, method, _ ->
                if (method.name == "onScreenCaptured") {
                    val now = System.currentTimeMillis()
                    Prefs.get(activity).edit()
                        .putLong(Prefs.SCREENSHOT_AT, now).apply()
                    Diag.log(activity, "screen capture callback (screenshot)")
                }
                null
            }
            val executor = java.util.concurrent.Executor { r -> r.run() }
            activity.javaClass.getMethod("registerScreenCaptureCallback",
                java.util.concurrent.Executor::class.java, cbClass)
                .invoke(activity, executor, proxy)
            proxy
        } catch (_: Throwable) { null }
    }

    fun unregister(activity: android.app.Activity, handle: Any?) {
        if (handle == null ||
            android.os.Build.VERSION.SDK_INT < 34) return
        try {
            val cbClass = Class.forName(
                "android.app.Activity\$ScreenCaptureCallback")
            activity.javaClass.getMethod("unregisterScreenCaptureCallback",
                cbClass).invoke(activity, handle)
        } catch (_: Throwable) { }
    }

    /** Last positively marked screenshot time, or -1. */
    fun lastScreenshotAt(ctx: Context): Long =
        Prefs.get(ctx).getLong(Prefs.SCREENSHOT_AT, -1L)
}
