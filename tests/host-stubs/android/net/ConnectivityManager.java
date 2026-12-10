package android.net; import java.util.*; public class ConnectivityManager {
 private Network network; private final Map<Network,NetworkCapabilities> caps=new IdentityHashMap<>();
 public NetworkCallback callback;
 public Network getActiveNetwork(){return network;} public void setActiveNetwork(Network n){network=n;}
 public void setCapabilities(Network n,NetworkCapabilities c){caps.put(n,c);}
 public NetworkCapabilities getNetworkCapabilities(Network n){return caps.get(n);}
 public void registerDefaultNetworkCallback(NetworkCallback c){callback=c;}
 public static class NetworkCallback {
  public void onAvailable(Network n){} public void onLost(Network n){}
  public void onCapabilitiesChanged(Network n,NetworkCapabilities c){} public void onLinkPropertiesChanged(Network n,LinkProperties p){}
 }
}
