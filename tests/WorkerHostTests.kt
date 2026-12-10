package ir.personal.shecan

import android.content.Context
import android.net.*
import android.os.PowerManager
import android.os.SystemClock
import androidx.work.*
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLConnection
import java.net.UnknownHostException
import java.nio.file.Files
import java.nio.file.Path
import java.security.cert.Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLHandshakeException

/** Runs production Kotlin workers against deterministic host-only Android/WorkManager fakes.
 * It does NOT validate Android lifecycle/Doze/scheduling, TLS, APK packaging or device battery. */
private var assertions = 0
private var scenarios = 0
private fun verify(value: Boolean, label: String) {
    assertions++
    if (!value) error(label)
}
private fun scenario(name: String, test: () -> Unit) {
    test(); scenarios++; println("PASS scenario: $name")
}
private class TestConnection(var code: Int, var body: String, var media: String?) :
    HttpsURLConnection(URL("https://ddns.shecan.ir/update?password=HOST_TEST_SECRET")) {
    var failure: Exception? = null
    var afterRead: (() -> Unit)? = null
    var retryAfter: String? = null
    var disconnects = 0
    override fun getResponseCode(): Int { failure?.let { throw it }; return code }
    override fun getContentType(): String? = media
    override fun getHeaderField(name: String): String? = if (name == "Retry-After") retryAfter else null
    override fun getInputStream(): InputStream = object : ByteArrayInputStream(body.toByteArray(Charsets.UTF_8)) {
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n >= 0) { val hook = afterRead; afterRead = null; hook?.invoke() }
            return n
        }
    }
    override fun connect() { }
    override fun disconnect() { disconnects++ }
    override fun usingProxy() = false
    override fun getCipherSuite() = "HOST_TEST_ONLY"
    override fun getLocalCertificates(): Array<Certificate>? = null
    override fun getServerCertificates(): Array<Certificate> = emptyArray()
}
private class TestNetwork(val response: TestConnection) : Network() {
    var opens = 0
    override fun openConnection(url: URL): URLConnection {
        opens++
        verify(url.toString() == "https://ddns.shecan.ir/update?password=HOST_TEST_SECRET", "opaque credential preserved")
        return response
    }
}
private class Env(code: Int = 200, body: String = "192.0.2.1", media: String? = "text/plain") {
    val c = Context()
    val cm = ConnectivityManager()
    val conn = TestConnection(code, body, media)
    val net = TestNetwork(conn)
    val prefs get() = Store.prefs(c)
    val work get() = WorkManager.getInstance(c)
    init {
        StateHub::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        NetworkEvents::class.java.getDeclaredField("registered").apply { isAccessible = true }.setBoolean(null, false)
        SystemClock.reset()
        c.setService(ConnectivityManager::class.java, cm)
        c.setService(PowerManager::class.java, PowerManager())
        cm.activeNetwork = net
        // Deliberately no validation capability; the real request decides success.
        cm.setCapabilities(net, NetworkCapabilities().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addTransport(NetworkCapabilities.TRANSPORT_WIFI))
        Store.saveCredential(c, "HOST_CIPHERTEXT")
        Store.setEnabled(c, true)
    }
    fun worker(data: Data = Data.EMPTY, attempts: Int = 0) = ShecanUpdateWorker(c, WorkerParameters(data, attempts))
    fun phase() = prefs.getString("worker_phase", "")
    fun diagnostic() = Diagnostics.create(c)
    fun nextRetry(): ListenableWorker.Result {
        val delayed = work.queued.remove("shecan-delayed") ?: error("expected deferred work")
        SystemClock.advance(delayed.delayMs + 1)
        val bridge = ShecanDelayedWorker(c, WorkerParameters(delayed.inputData, 0))
        bridge.doWork()
        val next = work.queued.remove("shecan-update") ?: error("expected update job")
        return worker(next.inputData).doWork()
    }
}
fun main() {
    scenario("bare IPv4 is confirmed by the production worker") {
        val e = Env(); verify(e.worker().doWork().outcome == "SUCCESS", "work succeeded")
        verify(e.phase() == "CONFIRMED", "IPv4 confirmed")
        verify(e.prefs.getString("worker_response_shape", "") == "IPV4_LITERAL", "safe response category")
        verify(e.prefs.getLong("worker_successes", 0) == 1L, "success counted once")
        verify(StateHub.get(e.c).phase.name == "CONFIRMED", "UI hub updated")
        verify(e.prefs.getString("worker_network", "") == "WIFI", "network recorded")
        verify(e.conn.disconnects == 1, "connection closed")
        verify(!e.conn.instanceFollowRedirects, "no credential redirects")
        verify(e.work.queued.isEmpty(), "no idle retry after success")
    }
    scenario("exact OK and existing success tokens") {
        for (body in listOf("ok", " OK \r\n", "\ufeff192.0.2.1", "good", "success", "updated", "nochg",
                "good 192.0.2.1", "nochg 2001:db8::1")) {
            val e = Env(body = body); e.worker().doWork(); verify(e.phase() == "CONFIRMED", "accepted supported response")
        }
    }
    scenario("HTML, JSON, IP substrings and empty HTTP 200 are not false successes") {
        for (body in listOf("<html>success 192.0.2.1</html>", "{\"success\":true}", "", "192.0.2.1 error", "not ok")) {
            val e = Env(body = body); verify(e.worker().doWork().outcome == "FAILURE", "unsupported body fails")
            verify(e.phase() == "RESPONSE_ERROR", "clear response phase")
            verify(e.prefs.getInt("worker_http", 0) == 200, "HTTP status retained")
            verify(e.prefs.getLong("worker_successes", 0) == 0L, "no invented success")
            verify(e.work.queued.isEmpty(), "no repeating the same unsupported reply")
        }
    }
    scenario("authentication response is not retried") {
        for ((code, body) in listOf(200 to "invalid", 200 to "badauth", 403 to "ok", 401 to "192.0.2.1")) {
            val e = Env(code, body); e.worker().doWork()
            verify(e.phase() == "AUTH_ERROR", "auth classified")
            verify(e.work.queued.isEmpty(), "auth not retried")
        }
    }
    scenario("redirect and 404 are not mislabeled as bad credentials") {
        for (code in listOf(301, 302, 307, 308, 404)) {
            val e = Env(code, "ok"); e.worker().doWork()
            verify(e.phase() == "RESPONSE_ERROR", "non-auth HTTP error")
            verify(e.prefs.getString("worker_error", "") == "HTTP_STATUS", "HTTP diagnosis")
        }
    }
    scenario("429 respects Retry-After and terminates after four attempts") {
        val e = Env(429, "ok"); e.conn.retryAfter = "120"; e.worker().doWork()
        verify(e.work.queued["shecan-delayed"]!!.delayMs >= 120_000L, "server delay respected")
        repeat(3) { e.nextRetry() }
        verify(e.net.opens == 4, "bounded 429 requests")
        verify(e.phase() == "RETRY_EXHAUSTED", "429 budget exhausted")
        verify(e.work.queued.isEmpty(), "no infinite delayed-worker loop")
        verify(e.prefs.getInt("worker_failures", 0) == 4, "retry budget carried through jobs")
    }
    scenario("5xx retries also terminate after four attempts") {
        val e = Env(503, "ok"); e.worker().doWork(); repeat(3) { e.nextRetry() }
        verify(e.net.opens == 4, "bounded 5xx requests")
        verify(e.phase() == "RETRY_EXHAUSTED", "5xx exhausted")
        verify(e.work.queued.isEmpty(), "no remaining retry")
    }
    scenario("HTTP 408 is a transient error") {
        val e = Env(408, ""); e.worker().doWork()
        verify(e.phase() == "RETRY_WAIT", "408 retry")
        verify(e.prefs.getInt("worker_http", 0) == 408, "408 retained")
    }
    scenario("DNS, timeout, TLS and IO have safe distinct error categories") {
        for ((failure, name) in listOf(
            UnknownHostException("HOST_TEST_SECRET") to "DNS",
            SocketTimeoutException("HOST_TEST_SECRET") to "TIMEOUT",
            SSLHandshakeException("HOST_TEST_SECRET") to "TLS",
            IOException("HOST_TEST_SECRET") to "NETWORK_IO")) {
            val e = Env(); e.conn.failure = failure; e.worker().doWork()
            verify(e.prefs.getString("worker_error", "") == name, "exception category")
            verify(!e.diagnostic().contains("HOST_TEST_SECRET"), "exception message never exported")
        }
    }
    scenario("response over 4096 bytes is rejected") {
        val e = Env(body = "x".repeat(4097)); e.worker().doWork()
        verify(e.phase() == "RESPONSE_ERROR", "oversized response fails")
        verify(e.prefs.getString("worker_response_shape", "") == "TOO_LARGE", "bounded read reported")
        verify(e.work.queued.isEmpty(), "no large-body retry loop")
    }
    scenario("canceled worker cannot publish a success") {
        val e = Env(); val w = e.worker(); e.conn.afterRead = { w.stopForTest() }; w.doWork()
        verify(e.prefs.getLong("worker_successes", 0) == 0L, "canceled success discarded")
        verify(e.prefs.getLong("worker_discarded", 0) == 1L, "discard counted")
    }
    scenario("network handover discards the old reply") {
        val e = Env(); e.conn.afterRead = { e.cm.activeNetwork = Network() }; e.worker().doWork()
        verify(e.prefs.getLong("worker_successes", 0) == 0L, "old network not green")
        verify(e.prefs.getLong("worker_discarded", 0) == 1L, "stale network discarded")
    }
    scenario("replacement credential invalidates in-flight results") {
        val e = Env(); e.conn.afterRead = { Store.saveCredential(e.c, "DIFFERENT_CIPHERTEXT") }; e.worker().doWork()
        verify(e.prefs.getLong("worker_successes", 0) == 0L, "old credential not green")
        verify(e.prefs.getLong("worker_discarded", 0) == 1L, "credential generation guard")
    }
    scenario("disable then reenable cannot resurrect an old success") {
        val e = Env(); e.conn.afterRead = { Store.setEnabled(e.c, false); Store.setEnabled(e.c, true) }; e.worker().doWork()
        verify(e.prefs.getLong("worker_successes", 0) == 0L, "old toggle generation ignored")
    }
    scenario("disabled app does not open a connection") {
        val e = Env(); Store.setEnabled(e.c, false); e.worker().doWork()
        verify(e.net.opens == 0, "disabled no HTTP")
        verify(e.work.queued.isEmpty(), "disabled no job")
    }
    scenario("VPN pause does not change VPN or send a request") {
        val e = Env(); e.cm.setCapabilities(e.net, NetworkCapabilities()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).addTransport(NetworkCapabilities.TRANSPORT_VPN))
        e.worker().doWork(); verify(e.phase() == "VPN_PAUSED", "VPN paused")
        verify(e.net.opens == 0, "no VPN request")
    }
    scenario("no network waits for an event instead of an idle timer") {
        val e = Env(); e.cm.activeNetwork = null; e.worker().doWork()
        verify(e.phase() == "NO_NETWORK", "waiting for network")
        verify(e.net.opens == 0 && e.work.queued.isEmpty(), "no polling")
    }
    scenario("minimum request interval schedules once without an extra HTTP request") {
        val e = Env(); e.worker().doWork(); e.worker().doWork()
        verify(e.net.opens == 1, "minimum gap preserved")
        verify(e.work.queued.size == 1, "one deferred job")
        verify(e.work.queued["shecan-delayed"]!!.delayMs >= 30_000L, "minimum 30 seconds")
    }
    scenario("result evidence survives switching monitoring off") {
        val e = Env(); e.worker().doWork(); Store.setEnabled(e.c, false)
        val diagnostic = e.diagnostic()
        verify(diagnostic.contains("\"phase\":\"DISABLED\""), "off accurately shown")
        verify(diagnostic.contains("\"last_http_code\":200"), "HTTP retained while off")
        verify(diagnostic.contains("IPV4_LITERAL"), "safe shape retained while off")
        verify(diagnostic.contains("\"total_attempts\":1"), "counter retained while off")
        Files.writeString(Path.of("build/worker-host-tests/reports/sample-safe-diagnostics.json"), diagnostic)
    }
    scenario("diagnostics never export body, IP, token, or content-type parameters") {
        val e = Env(media = "text/plain; password=HEADER_SECRET; charset=UTF-8"); e.worker().doWork()
        val d = e.diagnostic()
        for (secret in listOf("192.0.2.1", "HOST_TEST_SECRET", "HOST_CIPHERTEXT", "HEADER_SECRET", "https://ddns"))
            verify(!d.contains(secret), "private material absent: test canary")
        verify(d.contains("\"last_content_type_category\":\"PLAIN\""), "only media category")
    }
    scenario("safe worker history has a fixed upper bound") {
        val e = Env(); val g = Store.generation(e.c)
        repeat(50) { WorkerState.publish(e.c, g, ir.personal.shecan.core.UpdateEngine.Phase.RETRY_WAIT,
            503, FailureCategory.SERVER_RETRY) }
        verify(e.prefs.getString("worker_safe_events", "")!!.lines().size == 32, "history bounded at 32")
    }
    scenario("network event burst coalesces into one delayed job") {
        val e = Env(); NetworkEvents.install(e.c); val cb = e.cm.callback!!
        cb.onAvailable(e.net)
        val caps = e.cm.getNetworkCapabilities(e.net)!!
        cb.onCapabilitiesChanged(e.net, caps); cb.onLinkPropertiesChanged(e.net, LinkProperties())
        val n = e.work.enqueues
        repeat(1000) { cb.onCapabilitiesChanged(e.net, caps); cb.onLinkPropertiesChanged(e.net, LinkProperties()) }
        verify(e.work.enqueues == n, "duplicate network properties do not enqueue")
        verify(e.work.queued.size == 1, "unique coalesced work")
        verify(e.work.queued["shecan-update"]!!.delayMs == 1500L, "single-shot debounce")
        verify(e.net.opens == 0, "callback itself never opens HTTP")
    }
    scenario("unknown response is distinguishable from connection failure") {
        val e = Env(body = "unrecognized body", media = "text/plain"); e.worker().doWork()
        verify(e.prefs.getString("worker_error", "") == "RESPONSE_UNKNOWN", "response error category")
        verify(e.prefs.getString("worker_response_shape", "") == "TEXT_UNRECOGNIZED", "shape category")
    }
    scenario("huge Retry-After is not truncated into an early authenticated request") {
        val e = Env(429); e.conn.retryAfter = "999999999999999999999999"; e.worker().doWork()
        verify(Store.delayRemaining(e.c) > 7L * 24 * 60 * 60 * 1000, "server cooldown persisted in full")
        e.nextRetry()
        verify(e.net.opens == 1, "capped scheduler hop does not bypass server cooldown")
    }
    scenario("successful retry clears transient failure count and leaves no recurring work") {
        val e = Env(503); e.worker().doWork(); e.conn.code = 200; e.conn.body = "ok"; e.nextRetry()
        verify(e.phase() == "CONFIRMED", "retry recovered")
        verify(e.prefs.getInt("worker_failures", -1) == 0, "failure count reset")
        verify(e.work.queued.isEmpty(), "success no recurring work")
    }
    scenario("vault failure is explicit and never launches HTTP") {
        val e = Env(); e.prefs.edit().putBoolean("simulate_vault_failure", true).apply(); e.worker().doWork()
        verify(e.phase() == "CONFIG_ERROR", "vault phase")
        verify(e.prefs.getString("worker_error", "") == "VAULT_ERROR", "vault category")
        verify(e.net.opens == 0, "no request without credential")
    }
    println("PASS: $scenarios production-worker host scenarios; $assertions assertions.")
    println("Scope: actual Kotlin worker/scheduler and Java state/diagnostics with fake platform APIs. Not Android APK compilation, real HTTP, device lifecycle, Doze, or battery measurement.")
}
