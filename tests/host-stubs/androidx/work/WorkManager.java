package androidx.work; import android.content.Context; import java.util.*;
public class WorkManager {
 private static final Map<Context,WorkManager> instances=new IdentityHashMap<>();
 public final Map<String,OneTimeWorkRequest> queued=new HashMap<>(); public int enqueues;
 public static WorkManager getInstance(Context c){return instances.computeIfAbsent(c.getApplicationContext(),k->new WorkManager());}
 public void cancelUniqueWork(String n){queued.remove(n);}
 public void enqueueUniqueWork(String n,ExistingWorkPolicy p,OneTimeWorkRequest r){
  if(p==ExistingWorkPolicy.REPLACE||!queued.containsKey(n)){queued.put(n,r);enqueues++;}
 }
}
