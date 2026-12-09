package ir.personal.shecan;

import android.os.Process;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

final class Tasks {
    private Tasks() {}
    static ThreadPoolExecutor pool(String name) {
        ThreadPoolExecutor e=new ThreadPoolExecutor(1,1,15,TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(),r -> new Thread(() -> {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); r.run();
            },name));
        e.allowCoreThreadTimeOut(true);
        return e;
    }
    static final ThreadPoolExecutor IO=pool("shecan-settings");
}
