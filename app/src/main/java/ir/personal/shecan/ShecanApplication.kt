package ir.personal.shecan

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.work.*
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Process-scoped observer only. No timer, polling, wake lock or permanent service. */
class ShecanApplication : Application(), Configuration.Provider {
    override val workManagerConfiguration: Configuration
        get() {
            // Serialize worker execution and let the sole worker thread exit after idle.
            val executor = ThreadPoolExecutor(0, 1, 15, TimeUnit.SECONDS,
                LinkedBlockingQueue(), ThreadFactory { task ->
                    Thread(task, "shecan-work").apply { priority = Thread.MIN_PRIORITY }
                })
            executor.allowCoreThreadTimeOut(true)
            return Configuration.Builder().setExecutor(executor).build()
        }

    override fun onCreate() {
        super.onCreate()
        NetworkEvents.install(this)
        if (Store.enabled(this) && Store.configured(this)) NetworkEvents.enqueue(this, "process-start", false)
    }
}

object NetworkEvents {
    @Volatile private var registered = false
    @Synchronized fun install(context: Context) {
        if (registered) return
        val cm = context.getSystemService(ConnectivityManager::class.java)
        try {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                private var active: Network? = null
                override fun onAvailable(network: Network) {
                    if (active != network) { active = network; enqueue(context, "network", true) }
                }
                override fun onLost(network: Network) {
                    if (active == network) { active = null; enqueue(context, "network-lost", true) }
                }
                private var lastLinkSignature = ""
                private var lastCapabilitiesSignature = ""
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    if (network != active) return
                    val signature = listOf(
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL),
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                    ).joinToString("|")
                    if (signature != lastCapabilitiesSignature) {
                        lastCapabilitiesSignature = signature
                        enqueue(context, "capabilities", true)
                    }
                }
                override fun onLinkPropertiesChanged(network: Network, lp: android.net.LinkProperties) {
                    if (network != active) return
                    val signature = listOf(lp.interfaceName, lp.linkAddresses, lp.routes, lp.dnsServers,
                        lp.isPrivateDnsActive, lp.privateDnsServerName, lp.httpProxy).joinToString("|")
                    if (signature != lastLinkSignature) {
                        lastLinkSignature = signature
                        enqueue(context, "link", true)
                    }
                }
            })
            registered = true
        } catch (_: RuntimeException) { /* App can retry registration on next process start. */ }
    }
    @JvmOverloads fun enqueue(context: Context, reason: String, replace: Boolean = false, failures: Int = 0) {
        if (!Store.enabled(context) || !Store.configured(context)) return
        WorkManager.getInstance(context).cancelUniqueWork("shecan-delayed")
        val req = OneTimeWorkRequestBuilder<ShecanUpdateWorker>()
            .setInitialDelay(if (reason == "network" || reason == "link" || reason == "network-lost" || reason == "capabilities") 1_500L else 0L, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("reason" to reason, "failures" to failures))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "shecan-update", if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, req
        )
    }
    @JvmOverloads fun enqueueDelayed(context: Context, delayMs: Long, failures: Int = 0) {
        if (!Store.enabled(context) || !Store.configured(context)) return
        val safeDelay = delayMs.coerceAtLeast(30_000L).coerceAtMost(7L * 24 * 60 * 60 * 1000)
        val req = OneTimeWorkRequestBuilder<ShecanDelayedWorker>()
            .setInitialDelay(safeDelay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("failures" to failures)).build()
        WorkManager.getInstance(context).enqueueUniqueWork("shecan-delayed", ExistingWorkPolicy.REPLACE, req)
    }
    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork("shecan-update")
        WorkManager.getInstance(context).cancelUniqueWork("shecan-delayed")
    }
}

class ShecanDelayedWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        NetworkEvents.enqueue(applicationContext, "deferred-retry", false, inputData.getInt("failures", 0))
        return Result.success()
    }
}
