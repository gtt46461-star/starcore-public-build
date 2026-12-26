package android.os;
/** Host process identity. */
public final class Process {
    public static int myPid(){return Math.toIntExact(ProcessHandle.current().pid());}
    public static int myTid(){return Math.toIntExact(Thread.currentThread().getId());}
}
