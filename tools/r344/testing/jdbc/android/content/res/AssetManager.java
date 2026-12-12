package android.content.res;
import java.io.*;
import java.nio.file.*;
public final class AssetManager {
    public InputStream open(String name)throws IOException{
        Path root=Paths.get("app/src/main/assets").toRealPath(),p=root.resolve(name).toRealPath();
        if(!p.startsWith(root))throw new IOException("outside application assets");
        return Files.newInputStream(p);
    }
}
