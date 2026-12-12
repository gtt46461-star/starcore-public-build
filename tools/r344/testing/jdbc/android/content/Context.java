package android.content;
import android.content.res.AssetManager;
import java.io.File;
public class Context {
    public File getCacheDir(){return new File(System.getProperty("java.io.tmpdir"));}
    public AssetManager getAssets(){return new AssetManager();}
}
