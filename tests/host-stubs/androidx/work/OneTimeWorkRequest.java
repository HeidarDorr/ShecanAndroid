package androidx.work; import java.util.concurrent.TimeUnit;
public class OneTimeWorkRequest {
 public final Class<? extends ListenableWorker> workerClass; public final Data inputData; public final long delayMs;
 private OneTimeWorkRequest(Builder b){workerClass=b.workerClass;inputData=b.data;delayMs=b.delay;}
 public static class Builder {
 final Class<? extends ListenableWorker> workerClass; Data data=Data.EMPTY; long delay;
 public Builder(Class<? extends ListenableWorker> c){workerClass=c;}
 public Builder setInputData(Data d){data=d;return this;} public Builder setInitialDelay(long d,TimeUnit u){delay=u.toMillis(d);return this;}
 public Builder setBackoffCriteria(BackoffPolicy p,long d,TimeUnit u){return this;}
 public OneTimeWorkRequest build(){return new OneTimeWorkRequest(this);}
 }
}
