package android.os;
/** Host process identity. */
public final class Process {
    public static final int THREAD_PRIORITY_BACKGROUND=10; // android-36, no host priority emulation
    public static int myPid(){return Math.toIntExact(ProcessHandle.current().pid());}
    public static int myTid(){return Math.toIntExact(Thread.currentThread().getId());}
}
