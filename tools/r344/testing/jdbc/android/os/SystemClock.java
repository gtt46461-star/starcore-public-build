package android.os;
public final class SystemClock {
    public static long elapsedRealtime(){return System.nanoTime()/1000000L;}
    public static long elapsedRealtimeNanos(){return System.nanoTime();}
    public static long uptimeMillis(){return elapsedRealtime();}
    public static long currentThreadTimeMillis(){
        long nanos=java.lang.management.ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
        if(nanos<0)throw new IllegalStateException("Host JVM thread CPU time unavailable");
        return nanos/1000000L;
    }
    public static void sleep(long ms){
        try{Thread.sleep(ms);}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}
    }
}
