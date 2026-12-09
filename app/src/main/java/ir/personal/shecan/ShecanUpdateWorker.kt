package ir.personal.shecan

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import androidx.work.Worker
import androidx.work.WorkerParameters
import ir.personal.shecan.core.Endpoint
import ir.personal.shecan.core.Reply
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** One bounded request per unique WorkManager job. WorkManager owns deferred retry. */
class ShecanUpdateWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        if (!Store.enabled(applicationContext) || !Store.configured(applicationContext)) return Result.success()
        val cm = applicationContext.getSystemService(ConnectivityManager::class.java)
        val network = cm.activeNetwork ?: return retryOrExhausted(0)
        val caps = cm.getNetworkCapabilities(network) ?: return retryOrExhausted(0)
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return retryOrExhausted(0)
        if (Store.pauseVpn(applicationContext) && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
            WorkerState.publish(applicationContext, "VPN_PAUSED", 0)
            return Result.success()
        }
        val raw = try { Vault.load(applicationContext) } catch (_: Exception) { null }
            ?: return Result.failure()
        var conn: HttpsURLConnection? = null
        return try {
            val delay = Store.reserveRequest(applicationContext)
            if (delay > 0) {
                NetworkEvents.enqueueDelayed(applicationContext, delay)
                return Result.success()
            }
            val url = Endpoint.normalize(raw)
            WorkerState.recordAttempt(applicationContext)
            conn = network.openConnection(URL(url)) as HttpsURLConnection
            conn!!.instanceFollowRedirects = false
            conn!!.connectTimeout = 10_000; conn!!.readTimeout = 10_000
            conn!!.useCaches = false
            conn!!.requestMethod = "GET"
            conn!!.setRequestProperty("User-Agent", "ShecanAndroid/0.2.0 (unofficial personal IP updater)")
            conn!!.setRequestProperty("Cache-Control", "no-cache, no-store")
            conn!!.setRequestProperty("Accept", "text/plain")
            val code = conn!!.responseCode
            val retryAfter = conn!!.getHeaderField("Retry-After")
            val wait = Reply.parseRetryAfter(retryAfter, System.currentTimeMillis())
            if (wait > 0) Store.serverLimit(applicationContext, wait)
            if (code == 429 || code >= 500) {
                NetworkEvents.enqueueDelayed(applicationContext, if (wait > 0) wait else 30_000L)
                WorkerState.publish(applicationContext, "RETRYING", code)
                return Result.success()
            }
            if (code in 200..299) {
                val started = SystemClock.elapsedRealtime()
                val body = conn!!.inputStream.use { it.readBytesLimited(4096, started) }
                val reply = Reply.parse(code, body, retryAfter, System.currentTimeMillis())
                when (reply.kind) {
                    Reply.Kind.SUCCESS -> {
                        Store.recordSuccess(applicationContext, System.currentTimeMillis())
                        WorkerState.recordSuccess(applicationContext)
                        WorkerState.publish(applicationContext, "CONFIRMED", code)
                        Result.success()
                    }
                    Reply.Kind.AUTH_ERROR -> { WorkerState.publish(applicationContext, "AUTH_ERROR", code); Result.failure() }
                    else -> retryOrExhausted(code)
                }
            } else {
                val reply = Reply.parse(code, "", retryAfter, System.currentTimeMillis())
                if (reply.kind == Reply.Kind.AUTH_ERROR || code in 300..499) {
                    WorkerState.publish(applicationContext, "AUTH_ERROR", code); Result.failure()
                } else retryOrExhausted(code)
            }
        } catch (_: Exception) {
            // Never expose exception messages: they may contain the credential URL.
            retryOrExhausted(0)
        } finally { try { conn?.disconnect() } catch (_: Exception) {} }
    }

    private fun retryOrExhausted(code: Int): Result {
        return if (runAttemptCount < 3) {
            WorkerState.publish(applicationContext, "RETRYING", code)
            Result.retry()
        } else {
            WorkerState.publish(applicationContext, "RETRY_EXHAUSTED", code)
            Result.failure()
        }
    }

    private fun java.io.InputStream.readBytesLimited(max: Int, started: Long): String {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(512)
        while (true) {
            if (isStopped) throw java.io.IOException("cancelled")
            if (SystemClock.elapsedRealtime() - started > 15_000) throw java.io.IOException("timeout")
            val n = read(buf)
            if (n < 0) break
            if (out.size() + n > max) throw java.io.IOException("response too large")
            out.write(buf, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }
}

object WorkerState {
    fun recordAttempt(context: Context) {
        val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        p.edit().putLong("worker_attempt_wall", System.currentTimeMillis())
            .putLong("worker_attempts", p.getLong("worker_attempts", 0) + 1).apply()
    }
    fun recordSuccess(context: Context) {
        val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        p.edit().putLong("worker_successes", p.getLong("worker_successes", 0) + 1).apply()
    }
    fun publish(context: Context, phase: String, http: Int) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
            .putString("worker_phase", phase).putInt("worker_http", http)
            .putLong("worker_updated_wall", System.currentTimeMillis()).apply()
        Handler(Looper.getMainLooper()).post {
            val hub = StateHub.get(context)
            hub.refresh()
        }
    }
}
