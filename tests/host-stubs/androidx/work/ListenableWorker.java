package androidx.work; import android.content.Context;
public abstract class ListenableWorker {
 protected final Context context; protected final WorkerParameters params; private volatile boolean stopped;
 public ListenableWorker(Context c,WorkerParameters p){context=c;params=p;}
 public Context getApplicationContext(){return context;} public Data getInputData(){return params.data;}
 public int getRunAttemptCount(){return params.attempts;} public boolean isStopped(){return stopped;}
 public void stopForTest(){stopped=true;onStopped();} public void onStopped(){}
 public static class Result {public final String outcome; private Result(String o){outcome=o;}
 public static Result success(){return new Result("SUCCESS");} public static Result failure(){return new Result("FAILURE");}
 public static Result retry(){return new Result("RETRY");}}
}
