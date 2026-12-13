package android.util;

/** Host-only bridge for the exact non-wrapped encodings used by matrix manifests. */
public final class Base64 {
    public static final int NO_PADDING=1,NO_WRAP=2,URL_SAFE=8;
    private static boolean url(int flags){
        if((flags&NO_WRAP)==0||(flags&~(URL_SAFE|NO_WRAP|NO_PADDING))!=0)
            throw new IllegalArgumentException("HOST_REQUIRES_NONWRAPPED_BASE64");
        return (flags&URL_SAFE)!=0;
    }
    public static String encodeToString(byte[] data,int flags){
        java.util.Base64.Encoder encoder=url(flags)?java.util.Base64.getUrlEncoder():java.util.Base64.getEncoder();
        if((flags&NO_PADDING)!=0)encoder=encoder.withoutPadding();
        return encoder.encodeToString(data);
    }
    public static byte[] decode(String text,int flags){
        return (url(flags)?java.util.Base64.getUrlDecoder():java.util.Base64.getDecoder()).decode(text);
    }
}
