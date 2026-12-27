package com.cronch.wpkeyboard

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.os.Parcel
import android.os.ParcelFileDescriptor
import android.os.Process
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

// Only loaded inside :whisper_gpu, never by the keyboard process.
object WhisperGpuNative {
    val available = try { System.loadLibrary("cronchwhispervk"); true }
        catch (_: LinkageError) { false }
    external fun transcribe(modelPath: String, samples: FloatArray, prompt: String, language: String): String?
}

internal object WhisperGpuProtocol {
    const val DESCRIPTOR = "com.cronch.wpkeyboard.private.WhisperGpu"
    const val DECODE = IBinder.FIRST_CALL_TRANSACTION
    const val MAX_SAMPLES = 16_000 * 60
    const val MAX_PROMPT = 4096
    const val DEADLINE_MS = 45_000L
}

/** Same-UID, unexported process boundary isolates native aborts and driver loss.
 * Audio moves through an anonymous pipe, not Binder's 1MB transaction or disk.
 * The service has no permissions beyond the original (offline) application.
 */
class WhisperGpuService : Service() {
    // The framework may destroy an unbound Service while keeping its process
    // cached. Share watchdog/idle state across Service instances, so a new bind
    // cancels the *previous* instance's idle kill, not a different timer.
    companion object {
        private val timer = Handler(Looper.getMainLooper())
        private val idleStop = Runnable { Process.killProcess(Process.myPid()) }
        private val decodeStop = Runnable { Process.killProcess(Process.myPid()) }
        private val lock = Any()
        @Volatile private var poisoned = false
    }
    private val binder = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code != WhisperGpuProtocol.DECODE) return super.onTransact(code, data, reply, flags)
            if (getCallingUid() != applicationInfo.uid || reply == null) return false
            data.enforceInterface(WhisperGpuProtocol.DESCRIPTOR)
            val path = data.readString() ?: return false
            val prompt = data.readString() ?: return false
            val lang = data.readString() ?: return false
            val n = data.readInt()
            val fd = ParcelFileDescriptor.CREATOR.createFromParcel(data)
            val result = synchronized(lock) {
                // A hung native call must not retain a GPU forever. The client
                // has its own deadline and independently retries the CPU path.
                timer.removeCallbacks(idleStop)
                timer.removeCallbacks(decodeStop)
                timer.postDelayed(decodeStop, WhisperGpuProtocol.DEADLINE_MS)
                try {
                    val model = File(path).canonicalFile
                    val ownDir = File(filesDir, "whisper").canonicalFile
                    val valid = model.parentFile == ownDir && VoiceModels.all.any {
                        it.fileName == model.name && it.sizeBytes == model.length()
                    }
                    if (poisoned || !valid || n !in 1..WhisperGpuProtocol.MAX_SAMPLES ||
                        prompt.length > WhisperGpuProtocol.MAX_PROMPT || lang.length > 16 ||
                        !WhisperGpuNative.available) null
                    else {
                        val pcm = DataInputStream(ParcelFileDescriptor.AutoCloseInputStream(fd)).use {
                            FloatArray(n) { _ -> it.readFloat() }
                        }
                        try { WhisperGpuNative.transcribe(model.path, pcm, prompt, lang) }
                        finally { pcm.fill(0f) }
                    }
                } catch (_: Exception) { null }
                catch (_: LinkageError) { null }
                finally {
                    try { fd.close() } catch (_: Exception) {}
                    timer.removeCallbacks(decodeStop)
                }
            }
            reply.writeNoException()
            reply.writeString(result)
            // After a failed GPU result, never trust that context again. Give
            // the reply time to reach the caller, then discard the worker.
            if (result == null) {
                poisoned = true
                timer.postDelayed(idleStop, 1000L)
            }
            return true
        }
    }
    override fun onBind(intent: Intent?): IBinder {
        if (!poisoned) timer.removeCallbacks(idleStop)
        return binder
    }
    override fun onUnbind(intent: Intent?): Boolean {
        // Warm cache across closely spaced utterances, bounded idle lifetime.
        timer.postDelayed(idleStop, 30_000L)
        return true
    }
    override fun onRebind(intent: Intent?) { if (!poisoned) timer.removeCallbacks(idleStop) }
}

internal inline fun <T> whisperGpuOrCpu(requestGpu: Boolean, gpu: () -> T?, cpu: () -> T?): T? {
    if (requestGpu) {
        val result = try { gpu() } catch (_: Exception) { null } catch (_: LinkageError) { null }
        // Empty transcript is a successful decode of silence, not a failure.
        if (result != null) return result
    }
    return cpu()
}

object WhisperGpu {
    // Disable GPU for this IME process on the first failure; explicit opt-in
    // does not repeatedly crash a worker on every utterance.
    @Volatile private var failed = false
    // In-memory, non-content diagnostics for controlled benchmark pairs.
    // Successful GPU selection indicates backend initialization; individual
    // operations may still run on CPU in ggml's hybrid scheduler.
    @Volatile var lastRoute: String = "not tested"
        private set
    @Volatile var lastElapsedMs: Long = 0L
        private set
    fun failedThisProcess(): Boolean = failed
    fun eligible(context: Context): Boolean = Edition.MODERN &&
        android.os.Build.VERSION.SDK_INT >= 28 && Process.is64Bit() &&
        context.packageManager.hasSystemFeature("android.hardware.vulkan.version", (1 shl 22) or (2 shl 12)) &&
        File(context.applicationInfo.nativeLibraryDir, "libcronchwhispervk.so").isFile

    /** Called on existing final-transcription worker, never the IME UI thread.
     * Partial/tiny decoding intentionally remains CPU-only in this experiment.
     */
    fun transcribe(context: Context, path: String, samples: FloatArray, prompt: String, language: String): String? {
        val enabled = Prefs.get(context).getBoolean(Prefs.VOICE_GPU, false) && eligible(context) && !failed
        val started = android.os.SystemClock.elapsedRealtime()
        lastRoute = if (enabled) "Vulkan attempt" else "CPU"
        try { return whisperGpuOrCpu(enabled, {
            val result = try { workerDecode(context.applicationContext, path, samples, prompt, language) }
                catch (_: Exception) { null } catch (_: LinkageError) { null }
            if (result == null) {
                failed = true
                lastRoute = "CPU retry after Vulkan failure"
            } else lastRoute = "Vulkan backend selected"
            result
        }, { WhisperNative.transcribe(path, samples, prompt, language) }) }
        finally { lastElapsedMs = android.os.SystemClock.elapsedRealtime() - started }
    }

    private fun workerDecode(context: Context, path: String, samples: FloatArray, prompt: String, language: String): String? {
        if (Looper.myLooper() == Looper.getMainLooper() || samples.size !in 1..WhisperGpuProtocol.MAX_SAMPLES ||
            prompt.length > WhisperGpuProtocol.MAX_PROMPT) return null
        val start = android.os.SystemClock.elapsedRealtime()
        fun remaining() = (WhisperGpuProtocol.DEADLINE_MS - (android.os.SystemClock.elapsedRealtime() - start)).coerceAtLeast(0L)
        val ready = CountDownLatch(1)
        val remote = java.util.concurrent.atomic.AtomicReference<IBinder?>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, service: IBinder) { remote.set(service); ready.countDown() }
            override fun onServiceDisconnected(name: ComponentName) { remote.set(null); ready.countDown() }
            override fun onNullBinding(name: ComponentName) { ready.countDown() }
            override fun onBindingDied(name: ComponentName) { remote.set(null); ready.countDown() }
        }
        if (!context.bindService(Intent(context, WhisperGpuService::class.java), connection, Context.BIND_AUTO_CREATE)) return null
        try {
            if (!ready.await(minOf(5000L, remaining()), TimeUnit.MILLISECONDS)) return null
            val service = remote.get() ?: return null
            val pipe = ParcelFileDescriptor.createPipe()
            val writer = Thread {
                try { DataOutputStream(ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).buffered()).use { out ->
                    samples.forEach { out.writeFloat(it) }
                } } catch (_: Exception) {}
            }.apply { isDaemon = true }
            val rpc = FutureTask<String?> {
                val data = Parcel.obtain(); val reply = Parcel.obtain()
                try {
                    data.writeInterfaceToken(WhisperGpuProtocol.DESCRIPTOR)
                    data.writeString(path); data.writeString(prompt); data.writeString(language)
                    data.writeInt(samples.size); pipe[0].writeToParcel(data, 0)
                    // Parcel owns a duplicate; do not retain a client read end.
                    pipe[0].close()
                    if (!service.transact(WhisperGpuProtocol.DECODE, data, reply, 0)) null
                    else { reply.readException(); reply.readString() }
                } finally { data.recycle(); reply.recycle() }
            }
            writer.start()
            Thread(rpc).apply { isDaemon = true; start() }
            return try { rpc.get(remaining(), TimeUnit.MILLISECONDS) }
            finally {
                try { pipe[0].close() } catch (_: Exception) {}
                try { pipe[1].close() } catch (_: Exception) {}
            }
        } finally { try { context.unbindService(connection) } catch (_: Exception) {} }
    }
}
