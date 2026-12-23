package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Real file and SQLite transactions, isolated from the running app and operator accounts. */
@RunWith(AndroidJUnit4.class)
public final class CheckpointGraphR24AndroidTest {
    private static final class Fixture implements AutoCloseable {
        final SQLiteDatabase db=SQLiteDatabase.create(null);
        final File home;
        final CheckpointArtifactsR26 files;
        int calls;
        boolean rollBack;
        Fixture()throws Exception{
            home=Files.createTempDirectory("learner-graph-").toFile();
            for(String sql:CheckpointGcStoreR31.DDL)db.execSQL(sql);
            assertTrue(CheckpointGcStoreR31.ready(db));
            files=new CheckpointArtifactsR26(home,db,(op,commit)->{
                assertEquals("R31_GC_REGISTER_PREPARED",op);
                assertFalse(db.inTransaction());
                ++calls;db.beginTransaction();
                try{
                    long n=commit.run(db);
                    if(rollBack)throw new IllegalStateException("INJECTED_METADATA_ROLLBACK");
                    db.setTransactionSuccessful();return n;
                }finally{db.endTransaction();}
            });
        }
        long count(String table){
            try(var c=db.rawQuery("SELECT COUNT(*) FROM "+table,null)){
                assertTrue(c.moveToFirst());return c.getLong(0);
            }
        }
        byte[] reopen(byte[] ref)throws IOException{
            try(InputStream stream=files.openState(ref);var out=new ByteArrayOutputStream()){
                byte[] b=new byte[8192];int n;
                while((n=stream.read(b))!=-1)out.write(b,0,n);
                return out.toByteArray();
            }
        }
        void verify(CheckpointArtifactsR26.Prepared root,byte[] src)throws IOException{
            assertArrayEquals(src,reopen(root.reference()));
            var m=new CheckpointGcStoreR31(db,Collections.emptyMap());
            Set<String> children=ChunkedCheckpointR26.children(files.resolve(root.reference()));
            assertTrue(children.size()>=2);
            assertEquals(children,m.edgesFrom(root.hash()));
            assertEquals("LIVE",m.state(root.hash()).name());
            for(String child:children){
                assertEquals("LIVE",m.state(child).name());
                assertEquals(CheckpointArtifactsR26.sha(files.readHash(child)),child);
            }
        }
        public void close(){
            db.close();File[] paths=home.listFiles();assertNotNull(paths);
            for(File f:paths)assertTrue(f.isFile()&&f.delete());
            assertTrue(home.delete());
        }
    }
    static byte[] sample()throws Exception{
        var s=new AtomNetSessionR30(StatsR27.sha256("offline"),"202611010001",1,182,640,300,0);
        s.work(i->{
            double[] values=new double[s.input];
            for(int j=0;j<values.length;j++)values[j]=(i+j)%37/37.;
            return new AtomNetTrainerR27.Sample(values,i%2,i%10,"batch-"+i);
        });
        s.trainingMs=0;
        return s.encode();
    }
    @Test public void singleGraphTransactionKeepsManifestAndPartIdentity()throws Exception{
        byte[] bytes=sample();
        try(var old=new Fixture();var joined=new Fixture();
            var first=old.files.prepareState(out->out.write(bytes));
            var next=joined.files.prepareLearnerStateR24(bytes)){
            assertArrayEquals(first.reference(),next.reference());
            old.verify(first,bytes);joined.verify(next,bytes);
            assertTrue(old.calls>2);assertEquals(1,joined.calls);
            for(String name:List.of("r31_gc_artifact","r31_gc_edge"))
                assertEquals(old.count(name),joined.count(name));
            System.out.println("PROBE LEARNER_GRAPH bytes="+bytes.length+
                    " previous="+old.calls+" grouped="+joined.calls+" artifacts="+joined.count("r31_gc_artifact"));
            try(var overlap=joined.files.prepareLearnerStateR24(bytes)){
                assertEquals(2,joined.calls);
                assertEquals(next.hash(),overlap.hash());
                assertEquals(0,joined.files.prune(Collections.emptySet(),System.currentTimeMillis()+5000,0,300));
            }
            assertEquals(0,joined.files.prune(Collections.emptySet(),System.currentTimeMillis()+5000,0,300));
            joined.verify(next,bytes);
        }
    }
    @Test public void metadataAbortRetainsOldOwnerAndRetryReusesExactBytes()throws Exception{
        try(var r=new Fixture()){
            byte[] bytes=sample();
            try(var old=r.files.prepareLearnerStateR24(bytes)){
                long files=r.count("r31_gc_artifact"),edges=r.count("r31_gc_edge");
                byte[] other=bytes.clone();
                new Random(134).nextBytes(other);
                r.rollBack=true;
                var e=assertThrows(IllegalStateException.class,()->r.files.prepareLearnerStateR24(other));
                assertEquals("INJECTED_METADATA_ROLLBACK",e.getMessage());
                assertEquals(files,r.count("r31_gc_artifact"));assertEquals(edges,r.count("r31_gc_edge"));
                r.verify(old,bytes);
                r.rollBack=false;
                // Uncommitted leases must have gone away. The old live graph stays pinned.
                assertTrue(r.files.prune(Collections.emptySet(),System.currentTimeMillis()+5000,0,300)>0);
                r.verify(old,bytes);
                try(var accepted=r.files.prepareLearnerStateR24(other)){
                    assertEquals(3,r.calls);
                    r.verify(accepted,other);r.verify(old,bytes);
                }
            }
        }
    }
    @Test public void retiredPartBlocksGraphRegistrationAndOwnershipChange()throws Exception{
        byte[] bytes=sample();
        try(var r=new Fixture()){
            String part;
            try(var x=r.files.prepareLearnerStateR24(bytes)){
                part=ChunkedCheckpointR26.children(r.files.resolve(x.reference())).iterator().next();
            }
            r.db.execSQL("UPDATE r31_gc_artifact SET state='DELETING' WHERE artifact_hash=?",new Object[]{part});
            IOException refused=assertThrows(IOException.class,()->r.files.prepareLearnerStateR24(bytes));
            assertTrue(refused.getMessage().contains("DELETING"));
            assertEquals(1,r.calls);
            assertEquals("DELETING",CheckpointGcStoreR31.storedState(r.db,part).name());
        }
    }
}
