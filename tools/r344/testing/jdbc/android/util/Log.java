package android.util;
public final class Log {
    public static int w(String tag,String message){
        System.err.println("HOST WARN "+tag+" "+message);
        return message.length();
    }
    public static int i(String tag,String message){
        System.out.println("HOST "+tag+" "+message);
        return message.length();
    }
}
