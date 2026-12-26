package android.system;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;

/** JVM test adapter for the directory synchronization and file identity calls. Throws on failure. */
public final class Os {
    public static StructStat stat(String path)throws ErrnoException{
        try{
            var attrs=Files.readAttributes(Paths.get(path),"unix:dev,ino");
            return new StructStat(((Number)attrs.get("dev")).longValue(),((Number)attrs.get("ino")).longValue());
        }catch(IOException failure){throw new UncheckedIOException(failure);}
    }
    private static final java.util.Map<FileDescriptor,FileChannel> channels=new java.util.IdentityHashMap<>();
    public static synchronized FileDescriptor open(String path,int flags,int mode)throws ErrnoException{
        try{
            FileDescriptor key=new FileDescriptor();
            channels.put(key,FileChannel.open(Paths.get(path),StandardOpenOption.READ));
            return key;
        }catch(IOException failure){throw new UncheckedIOException(failure);}
    }
    public static synchronized void fsync(FileDescriptor descriptor)throws ErrnoException{
        try{channels.get(descriptor).force(true);}
        catch(IOException failure){throw new UncheckedIOException(failure);}
    }
    public static synchronized void close(FileDescriptor descriptor)throws ErrnoException{
        try{channels.remove(descriptor).close();}
        catch(IOException failure){throw new UncheckedIOException(failure);}
    }
}
