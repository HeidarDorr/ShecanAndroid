package android.os; public class SystemClock {
 private static long now=1000; public static long elapsedRealtime(){return now;}
 public static void advance(long delta){now+=delta;} public static void reset(){now=1000;}
}
