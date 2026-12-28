package android.util;
public final class Log {
    public static int w(String tag,String message){
        System.err.println("HOST WARN "+tag+" "+message);
        return message.length();
    }
    public static int e(String tag,String message,Throwable error){
        System.err.println("HOST ERROR "+tag+" "+message+" "+error);
        return message.length();
    }
    public static int i(String tag,String message){
        System.out.println("HOST "+tag+" "+message);
        return message.length();
    }
}
