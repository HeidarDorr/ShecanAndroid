package androidx.work; import java.util.*; public class Data {
 public static final Data EMPTY=new Data(Map.of()); private final Map<String,Object> data;
 public Data(Map<String,Object> data){this.data=new HashMap<>(data);}
 public int getInt(String k,int d){return (Integer)data.getOrDefault(k,d);} public String getString(String k){return (String)data.get(k);}
}
