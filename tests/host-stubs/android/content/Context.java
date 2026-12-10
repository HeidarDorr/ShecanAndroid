package android.content;
import java.util.*;
import android.content.pm.ApplicationInfo;
public class Context {
 public static final int MODE_PRIVATE=0;
 private final Map<String,SharedPreferences> prefs=new HashMap<>();
 private final Map<Class<?>,Object> services=new HashMap<>();
 public Context getApplicationContext(){return this;}
 public <T> T getSystemService(Class<T> k){return k.cast(services.get(k));}
 public <T> void setService(Class<T> k,T v){services.put(k,v);}
 public SharedPreferences getSharedPreferences(String k,int mode){return prefs.computeIfAbsent(k,x->new MemoryPrefs());}
 public Object getContentResolver(){return this;}
 public String getPackageName(){return "ir.personal.shecan.debug";}
 public ApplicationInfo getApplicationInfo(){return new ApplicationInfo();}
 private static final class MemoryPrefs implements SharedPreferences {
  private final Map<String,Object> map=new HashMap<>();
  public boolean contains(String k){return map.containsKey(k);}
  public boolean getBoolean(String k,boolean d){return (Boolean)map.getOrDefault(k,d);}
  public long getLong(String k,long d){return (Long)map.getOrDefault(k,d);}
  public int getInt(String k,int d){return (Integer)map.getOrDefault(k,d);}
  public String getString(String k,String d){return (String)map.getOrDefault(k,d);}
  public Map<String,?> getAll(){return new HashMap<>(map);}
  public Editor edit(){return new Editor(){
   final Map<String,Object> changes=new HashMap<>(); final Set<String> removals=new HashSet<>();
   public Editor putBoolean(String k,boolean v){changes.put(k,v);return this;}
   public Editor putLong(String k,long v){changes.put(k,v);return this;}
   public Editor putInt(String k,int v){changes.put(k,v);return this;}
   public Editor putString(String k,String v){changes.put(k,v);return this;}
   public Editor remove(String k){removals.add(k);return this;}
   public boolean commit(){apply();return true;}
   public void apply(){removals.forEach(map::remove);map.putAll(changes);}
  };}
 }
}
