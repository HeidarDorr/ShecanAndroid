package android.net; import java.util.*; public class LinkProperties {
 public String getInterfaceName(){return "test-interface";} public List<Object> getLinkAddresses(){return List.of();}
 public List<Object> getRoutes(){return List.of();} public List<Object> getDnsServers(){return List.of();}
 public boolean isPrivateDnsActive(){return false;} public String getPrivateDnsServerName(){return null;}
 public Object getHttpProxy(){return null;}
}
