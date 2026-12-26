package android.os;
import java.io.File;
public final class StatFs {
    private final File file;
    public StatFs(String path){file=new File(path);}
    public long getAvailableBytes(){return file.getUsableSpace();}
    public long getTotalBytes(){return file.getTotalSpace();}
}
