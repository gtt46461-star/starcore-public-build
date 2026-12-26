package android.content;
import android.content.res.AssetManager;
import java.io.File;
public class Context {
    public Context getApplicationContext(){return this;}
    public File getCacheDir(){return new File(System.getProperty("java.io.tmpdir"));}
    public File getNoBackupFilesDir(){throw new UnsupportedOperationException("supply fixture directory");}
    public File getFilesDir(){throw new UnsupportedOperationException("supply fixture directory");}
    public File getDatabasePath(String name){throw new UnsupportedOperationException("supply fixture database");}
    public AssetManager getAssets(){return new AssetManager();}
}
