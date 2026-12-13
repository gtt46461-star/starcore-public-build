package android.os;

import java.lang.management.BufferPoolMXBean;
import java.lang.management.ManagementFactory;

/** Host-only subset. Counts the JVM direct buffer pool. Never use this number as Android
 * native heap, device resource evidence, or an input to any qualification comparison. */
public final class Debug {
    public static long threadCpuTimeNanos(){
        return ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
    }
    public static long getNativeHeapAllocatedSize(){
        for(BufferPoolMXBean pool:ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class))
            if("direct".equals(pool.getName())&&pool.getMemoryUsed()>=0)return pool.getMemoryUsed();
        throw new UnsupportedOperationException("JVM_BUFFER_MEASURE_UNAVAILABLE");
    }
}
