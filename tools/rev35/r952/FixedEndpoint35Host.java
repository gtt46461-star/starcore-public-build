package com.ethk3.novaonepro.r952;
import com.ethk3.novaonepro.*;
import java.util.concurrent.*;
import java.nio.file.*;
import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Always clone a pinned, synthetic 120th predraw fixture. Phase 1 exports
 * a post-abort DB+WAL. Phase 2 reopens it in a second native SQLite process.
 * Phase 0 checks the other scenarios with an in-process store re-open. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,shadows={HostBlocks35.class,ShadowReopenR24Host.RealDirectorySync.class,
        ShadowReopenR24Host.RealHostElapsed.class,AuthorityR24Host.CpuClock.class,AuthorityR24Host.HostJce.class})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class FixedEndpoint35Host {
    static String scalar(SQLiteDatabase db,String sql) {
        try(var c=db.rawQuery(sql,null)){
            assertTrue(c.moveToFirst());
            String s=c.getString(0);
            assertFalse(c.moveToNext());return s;
        }
    }
    @Test public void resumeFormalEndpoint() throws Exception {
        var app=RuntimeEnvironment.getApplication();
        var worker=Executors.newSingleThreadExecutor();
        try{
            worker.submit(()->{
                AuthorityR24Host.prepare(app);
                var base=Path.of(System.getProperty("r35.base"));
                var out=Path.of(System.getProperty("r35.trial"));
                var path=app.getDatabasePath(AppConfig.DB_NAME).toPath();
                Files.createDirectories(path.getParent());
                for(String suf:new String[]{"","-wal"}){
                    Path p=base.resolve("owner.db"+suf);
                    if(Files.exists(p))Files.copy(p,Path.of(path+suf));
                }
                int scenario=Integer.getInteger("r35.scenario"),phase=Integer.getInteger("r35.phase");
                assertTrue(phase>=0&&phase<=2);
                DbStore store=new DbStore(app);
                try{
                    var db=store.readable();
                    assertEquals(System.getProperty("r35.identity"),RuntimeObservationScopeR341.databaseIdentity(db));
                    if(phase==2){
                        FixedEndpoint35.restart(store,scenario);
                        assertEquals("ok",scalar(db,"PRAGMA integrity_check"));
                        return true;
                    }
                    FixedEndpoint35.execute(store,scenario);
                }finally{store.close();}
                if(phase==1){
                    for(String suf:new String[]{"","-wal"}){
                        Path orig=Path.of(path+suf);
                        if(Files.exists(orig))Files.copy(orig,out.resolve("owner.db"+suf));
                    }
                    return true;
                }
                DbStore store2=new DbStore(app);try{
                    FixedEndpoint35.restart(store2,scenario);
                    assertEquals("ok",scalar(store2.readable(),"PRAGMA integrity_check"));
                }finally{store2.close();}
                return true;
            }).get();
        }finally{worker.shutdownNow();}
    }
}
