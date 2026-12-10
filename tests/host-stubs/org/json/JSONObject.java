package org.json; import java.util.*;
/** Host-only serializer for the fixed data used by Diagnostics; not an Android JSON implementation. */
public class JSONObject {
 private final Map<String,Object> items=new LinkedHashMap<>();
 public JSONObject put(String k,Object v){items.put(k,v);return this;}
 public static String quote(String s){return "\""+s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n")+"\"";}
 static String value(Object v){return v instanceof String?quote((String)v):String.valueOf(v);}
 public String toString(int indent){return toString();}
 public String toString(){StringJoiner out=new StringJoiner(",","{","}");items.forEach((k,v)->out.add(quote(k)+":"+value(v)));return out.toString();}
}
