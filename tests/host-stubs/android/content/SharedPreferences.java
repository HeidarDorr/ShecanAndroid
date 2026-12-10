package android.content;
import java.util.Map;
public interface SharedPreferences {
 boolean contains(String k); boolean getBoolean(String k,boolean d); long getLong(String k,long d);
 int getInt(String k,int d); String getString(String k,String d); Map<String,?> getAll(); Editor edit();
 interface Editor { Editor putBoolean(String k,boolean v); Editor putLong(String k,long v); Editor putInt(String k,int v);
 Editor putString(String k,String v); Editor remove(String k); boolean commit(); void apply(); }
}
