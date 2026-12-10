package ir.personal.shecan; import android.content.Context;
final class Vault {
 static String load(Context c) throws Exception {
  if(Store.prefs(c).getBoolean("simulate_vault_failure",false)) throw new Exception("HOST_TEST_SECRET must never be logged");
  return "https://ddns.shecan.ir/update?password=HOST_TEST_SECRET";
 }
}
