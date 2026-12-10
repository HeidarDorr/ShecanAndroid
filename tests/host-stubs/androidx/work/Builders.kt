package androidx.work
import java.util.concurrent.Executor
inline fun <reified W: ListenableWorker> OneTimeWorkRequestBuilder() = OneTimeWorkRequest.Builder(W::class.java)
fun workDataOf(vararg values: Pair<String, Any>): Data = Data(values.toMap())
class Configuration {
 interface Provider { val workManagerConfiguration: Configuration }
 class Builder { fun setExecutor(executor: Executor): Builder = this; fun build() = Configuration() }
}

