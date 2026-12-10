package ir.personal.shecan

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.work.Worker
import androidx.work.WorkerParameters
import ir.personal.shecan.core.Endpoint
import ir.personal.shecan.core.Reply
import ir.personal.shecan.core.UpdateEngine.Phase
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException

/** All exported values are fixed categories, never server text or exception messages. */
enum class FailureCategory { NONE, NO_NETWORK, VPN_PAUSED, VAULT_ERROR, URL_INVALID,
    DNS, TIMEOUT, TLS, NETWORK_IO, BODY_TOO_LARGE, AUTH, HTTP_STATUS,
    SERVER_RETRY, RESPONSE_UNKNOWN, INTERNAL_ERROR, COOLDOWN }
enum class MediaKind { UNSPECIFIED, PLAIN, HTML, JSON, OTHER }
private class BodyTooLarge : IOException("response limit")
private class BodyDeadline : IOException("response deadline")

/** One bounded request per unique job; no periodic job, busy loop or foreground service. */
class ShecanUpdateWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    @Volatile private var activeConnection: HttpsURLConnection? = null

    override fun onStopped() {
        // Cancellation must not leave the old connection delivering a fresh success state.
        try { activeConnection?.disconnect() } catch (_: Exception) { }
        super.onStopped()
    }

    override fun doWork(): Result {
        val c = applicationContext
        if (!Store.enabled(c) || !Store.configured(c) || isStopped) return Result.success()
        val generation = Store.generation(c)
        val cm = c.getSystemService(ConnectivityManager::class.java)
        val network = cm.activeNetwork
        val caps = network?.let { cm.getNetworkCapabilities(it) }
        if (network == null || caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            WorkerState.publish(c, generation, Phase.NO_NETWORK, 0, FailureCategory.NO_NETWORK,
                networkKind = "NONE")
            // The network callback, next app resume, or a manual action can reschedule.
            return Result.success()
        }
        val kind = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "CELLULAR"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETHERNET"
            else -> "OTHER"
        }
        if (Store.pauseVpn(c) && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
            WorkerState.publish(c, generation, Phase.VPN_PAUSED, 0, FailureCategory.VPN_PAUSED, networkKind = kind)
            return Result.success()
        }
        val raw = try { Vault.load(c) } catch (_: Exception) { null }
        if (raw == null) {
            WorkerState.publish(c, generation, Phase.CONFIG_ERROR, 0, FailureCategory.VAULT_ERROR, networkKind = kind)
            return Result.failure()
        }
        val url = try { Endpoint.normalize(raw) } catch (_: IllegalArgumentException) {
            WorkerState.publish(c, generation, Phase.CONFIG_ERROR, 0, FailureCategory.URL_INVALID, networkKind = kind)
            return Result.failure()
        }
        var code = 0
        var media = MediaKind.UNSPECIFIED
        var bytes = -1
        try {
            if (!current(generation, cm, network)) return discarded()
            val delay = Store.reserveRequest(c)
            if (delay > 0) {
                val failures = inputData.getInt("failures", 0).coerceIn(0, 4)
                WorkerState.publish(c, generation, Phase.RETRY_WAIT, 0, FailureCategory.COOLDOWN,
                    failures = failures, nextWall = Reply.addSaturated(System.currentTimeMillis(), delay), networkKind = kind)
                NetworkEvents.enqueueDelayed(c, delay, failures)
                return Result.success()
            }
            if (!current(generation, cm, network)) return discarded()
            WorkerState.recordAttempt(c, generation, kind)
            val conn = network.openConnection(URL(url)) as HttpsURLConnection
            activeConnection = conn
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.useCaches = false
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", "ShecanAndroid/${BuildConfig.VERSION_NAME} (unofficial personal IP updater)")
            conn.setRequestProperty("Cache-Control", "no-cache, no-store")
            conn.setRequestProperty("Accept", "text/plain")
            code = conn.responseCode
            val retryAfter = conn.getHeaderField("Retry-After")
            val wait = Reply.parseRetryAfter(retryAfter, System.currentTimeMillis())
            if (wait > 0) Store.serverLimit(c, wait)
            // Persist only a category, not an arbitrary (potentially secret-bearing) header.
            media = when (conn.contentType?.substringBefore(';')?.trim()?.lowercase()) {
                null, "" -> MediaKind.UNSPECIFIED
                "text/plain" -> MediaKind.PLAIN
                "text/html", "application/xhtml+xml" -> MediaKind.HTML
                "application/json" -> MediaKind.JSON
                else -> MediaKind.OTHER
            }
            val body = if (code in 200..299) {
                val read = conn.inputStream.use { it.readBytesLimited(4096, SystemClock.elapsedRealtime()) }
                bytes = read.second
                read.first
            } else ""
            if (!current(generation, cm, network)) return discarded()
            val reply = Reply.parse(code, body, retryAfter, System.currentTimeMillis())
            return when (reply.kind) {
                Reply.Kind.SUCCESS -> {
                    WorkerState.publish(c, generation, Phase.CONFIRMED, code, evidence = reply.evidence,
                        media = media, bytes = bytes, networkKind = kind)
                    Result.success()
                }
                Reply.Kind.AUTH_ERROR -> {
                    WorkerState.publish(c, generation, Phase.AUTH_ERROR, code, FailureCategory.AUTH,
                        reply.evidence, media, bytes, networkKind = kind)
                    Result.failure()
                }
                Reply.Kind.RETRY -> retryOrExhausted(generation, code, FailureCategory.SERVER_RETRY,
                    reply.evidence, media, bytes, kind, wait)
                else -> {
                    // Repeating an unrecognized HTTP 200 wastes battery and does not make it valid.
                    WorkerState.publish(c, generation, Phase.RESPONSE_ERROR, code,
                        if (code in 200..299) FailureCategory.RESPONSE_UNKNOWN else FailureCategory.HTTP_STATUS,
                        reply.evidence, media, bytes, networkKind = kind)
                    Result.failure()
                }
            }
        } catch (e: Exception) {
            if (!current(generation, cm, network)) return discarded()
            val category = when (e) {
                is UnknownHostException -> FailureCategory.DNS
                is SocketTimeoutException, is BodyDeadline -> FailureCategory.TIMEOUT
                is SSLException -> FailureCategory.TLS
                is BodyTooLarge -> FailureCategory.BODY_TOO_LARGE
                is IOException -> FailureCategory.NETWORK_IO
                else -> FailureCategory.INTERNAL_ERROR
            }
            if (category == FailureCategory.BODY_TOO_LARGE || category == FailureCategory.INTERNAL_ERROR) {
                WorkerState.publish(c, generation, Phase.RESPONSE_ERROR, code, category,
                    if (category == FailureCategory.BODY_TOO_LARGE) Reply.Evidence.TOO_LARGE else Reply.Evidence.NOT_INSPECTED,
                    media, bytes, networkKind = kind)
                return Result.failure()
            }
            return retryOrExhausted(generation, code, category, Reply.Evidence.NOT_INSPECTED, media, bytes, kind)
        } finally {
            try { activeConnection?.disconnect() } catch (_: Exception) { }
            activeConnection = null
        }
    }

    private fun current(generation: Long, cm: ConnectivityManager, network: Network): Boolean =
        !isStopped && Store.enabled(applicationContext) && Store.configured(applicationContext) &&
            Store.generation(applicationContext) == generation && cm.activeNetwork == network

    private fun discarded(): Result {
        WorkerState.recordDiscarded(applicationContext)
        return Result.success()
    }

    private fun retryOrExhausted(generation: Long, code: Int, error: FailureCategory,
        evidence: Reply.Evidence, media: MediaKind, bytes: Int, kind: String, serverDelay: Long = 0): Result {
        val c = applicationContext
        val failures = (inputData.getInt("failures", 0).coerceIn(0, 4) + runAttemptCount.coerceIn(0, 4) + 1)
            .coerceAtMost(4)
        if (failures >= 4) {
            WorkerState.publish(c, generation, Phase.RETRY_EXHAUSTED, code, error, evidence, media, bytes,
                failures = failures, networkKind = kind)
            return Result.failure()
        }
        val delay = maxOf(30_000L shl (failures - 1), serverDelay, Store.delayRemaining(c))
        WorkerState.publish(c, generation, Phase.RETRY_WAIT, code, error, evidence, media, bytes,
            failures = failures, nextWall = Reply.addSaturated(System.currentTimeMillis(), delay), networkKind = kind)
        // Carry the budget into the replacement job. 429/5xx must not retry forever.
        if (!isStopped && Store.generation(c) == generation) NetworkEvents.enqueueDelayed(c, delay, failures)
        return Result.success()
    }

    private fun java.io.InputStream.readBytesLimited(max: Int, started: Long): Pair<String, Int> {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(512)
        while (true) {
            if (isStopped) throw IOException("cancelled")
            if (SystemClock.elapsedRealtime() - started > 15_000) throw BodyDeadline()
            val n = read(buf)
            if (n < 0) break
            if (out.size() + n > max) throw BodyTooLarge()
            out.write(buf, 0, n)
        }
        return Pair(out.toString(Charsets.UTF_8.name()), out.size())
    }
}

object WorkerState {
    fun recordAttempt(context: Context, generation: Long, networkKind: String) {
        synchronized(Store::class.java) {
            if (!Store.enabled(context) || Store.generation(context) != generation) return
            val p = Store.prefs(context)
            p.edit().putLong("worker_attempt_wall", System.currentTimeMillis())
                .putLong("worker_attempts", p.getLong("worker_attempts", 0) + 1).apply()
            publish(context, generation, Phase.UPDATING, 0, networkKind = networkKind)
        }
    }
    fun recordDiscarded(context: Context) {
        synchronized(Store::class.java) {
            val p = Store.prefs(context)
            p.edit().putLong("worker_discarded", p.getLong("worker_discarded", 0) + 1).apply()
        }
    }
    fun publish(context: Context, generation: Long, phase: Phase, http: Int,
        error: FailureCategory = FailureCategory.NONE, evidence: Reply.Evidence = Reply.Evidence.NOT_INSPECTED,
        media: MediaKind = MediaKind.UNSPECIFIED, bytes: Int = -1, failures: Int = 0,
        nextWall: Long = 0, networkKind: String = "OTHER") {
        synchronized(Store::class.java) {
            if (!Store.enabled(context) || Store.generation(context) != generation) return
            val p = Store.prefs(context)
            val now = System.currentTimeMillis()
            val result = if (phase == Phase.CONFIRMED) "SUCCESS"
                else if (evidence != Reply.Evidence.NOT_INSPECTED) evidence.name else error.name
            val safeNetwork = if (networkKind in setOf("WIFI", "CELLULAR", "VPN", "ETHERNET", "NONE")) networkKind else "OTHER"
            val event = "$now ${phase.name} HTTP=$http ${error.name} ${evidence.name}"
            val events = ((p.getString("worker_safe_events", "") ?: "").lineSequence()
                .filter { it.isNotBlank() }.toList() + event).takeLast(32).joinToString("\n")
            val edit = p.edit().putString("worker_phase", phase.name).putInt("worker_http", http)
                .putLong("worker_updated_wall", now).putString("worker_error", error.name)
                .putString("worker_response_shape", evidence.name).putString("worker_media", media.name)
                .putString("worker_result", result).putInt("worker_body_bytes", bytes)
                .putInt("worker_failures", failures).putLong("worker_next_wall", nextWall)
                .putString("worker_network", safeNetwork).putString("worker_safe_events", events)
            if (phase == Phase.CONFIRMED) edit.putLong("last_success_wall", now)
                .putLong("worker_successes", p.getLong("worker_successes", 0) + 1)
            edit.apply()
        }
        Handler(Looper.getMainLooper()).post { StateHub.get(context).refresh() }
    }
}
