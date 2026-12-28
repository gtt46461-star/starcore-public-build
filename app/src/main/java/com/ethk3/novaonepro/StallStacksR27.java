package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.OwnerFramesR35;

/** R27.3 diagnostics (debug builds only): for the first 30 minutes after the research runtime starts, logs the stacks of
 * the app's business and research threads every 60 s under tag STARCORE_STACK. The CI emulator prints these lines into
 * the job log. Only the sampled thread publishes frames; the log identifies their age. */
public final class StallStacksR27 {
    private static volatile boolean started;
    private StallStacksR27() {}

    public static synchronized void start() {
        if (started || !BuildConfig.DEBUG) return;
        started = true;
        Thread t = new Thread(() -> {
            long end = System.currentTimeMillis() + 30 * 60_000L;
            int round = 0;
            while (System.currentTimeMillis() < end) {
                OwnerFramesR35.request();
                try { Thread.sleep(60_000L); } catch (InterruptedException e) { return; }
                round++;
                String samples=OwnerFramesR35.threads(true,18,200000);
                for(String record:samples.split("(?m)(?=^THREAD\\|)")){
                    if(!record.isEmpty())android.util.Log.w("STARCORE_STACK","round="+round+'|'+record);
                }
            }
        }, "starcore-stall-stacks");
        t.setDaemon(true);
        t.start();
    }
}
