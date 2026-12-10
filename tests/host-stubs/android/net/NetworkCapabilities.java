package android.net; import java.util.*; public class NetworkCapabilities {
 public static final int NET_CAPABILITY_INTERNET=12,NET_CAPABILITY_CAPTIVE_PORTAL=17;
 public static final int TRANSPORT_VPN=4,TRANSPORT_WIFI=1,TRANSPORT_CELLULAR=0,TRANSPORT_ETHERNET=3;
 private final Set<Integer> capabilities=new HashSet<>(),transports=new HashSet<>();
 public NetworkCapabilities addCapability(int c){capabilities.add(c);return this;}
 public NetworkCapabilities addTransport(int t){transports.add(t);return this;}
 public boolean hasCapability(int c){return capabilities.contains(c);} public boolean hasTransport(int t){return transports.contains(t);}
}
