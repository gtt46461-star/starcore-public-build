package android.util;
import java.io.*;
import java.nio.file.*;
/** Host-only copy-on-write adapter. Use atomic rename and real fsync inside the fixture. */
public final class AtomicFile {
    private final File base, staging;
    public AtomicFile(File path){base=path;staging=new File(path+".new");}
    public FileOutputStream startWrite()throws IOException {return new FileOutputStream(staging);}
    public void finishWrite(FileOutputStream stream){
        try(stream){
            stream.getFD().sync();
            Files.move(staging.toPath(),base.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        }catch(IOException error){throw new UncheckedIOException(error);}
    }
    public void failWrite(FileOutputStream stream){
        try(stream){Files.deleteIfExists(staging.toPath());}catch(IOException error){throw new UncheckedIOException(error);}
    }
    public FileInputStream openRead()throws FileNotFoundException {return new FileInputStream(base);}
    public void delete(){
        try{Files.deleteIfExists(base.toPath());Files.deleteIfExists(staging.toPath());}
        catch(IOException error){throw new UncheckedIOException(error);}
    }
}
