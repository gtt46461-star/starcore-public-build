package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.research.slowstage.Calendar35Test;
import com.ethk3.novaonepro.research.slowstage.StageClock.Lane;
import java.io.File;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.SourceHistory35Test.*;

public final class ShadowPipeline35Test {
    static final String GAME=StageClock.PROTOCOL;
    static final class Fixture implements AutoCloseable,ServiceLoopTicketR341.Queue{
        final File f;
        final AtomicLong clock=new AtomicLong(P-22000L);
        final SQLiteDatabase main;
        final String owner;
        final StageSessionR35 live;
        final List<Runnable> q=new ArrayList<>();
        final Models.Draw d;
        StageClock connection;
        long delay;
        public boolean post(Runnable x,long millis){delay=millis;q.add(x);return true;}
        public void remove(Runnable x){q.remove(x);}
        Fixture(int n)throws Exception{this(n,null);}
        Fixture(int n,File primary)throws Exception{
            main=primary==null?SQLiteDatabase.create(null):SQLiteDatabase.openOrCreateDatabase(primary,null);
            f=File.createTempFile("stage-live",".db").getCanonicalFile();
            schema(main);
            var all=rows(BASE,n);
            d=all.remove(n-1);
            tx(main,()->{for(var row:all)add(main,row,true);});
            owner=RuntimeObservationScopeR341.databaseIdentity(main);
            live=new StageSessionR35(this,g->g==1,()->connection=open(),clock::get,
                    ()->clock.get()-P+500000,()->0L,()->"process",()->"boot",()->main);
            live.reset(1,false);run(-22000);
        }
        StageClock open(){return Calendar35Test.fixture(f,owner,clock::get);}
        void insert(){tx(main,()->add(main,d,true));}
        Map<String,Object> run(long elapsed){
            clock.set(P+elapsed);
            live.signal(1);
            assertEquals(1,q.size());q.remove(0).run();return live.snapshot();
        }
        void stop(){
            if(connection!=null){live.reset(2,true);q.remove(0).run();connection=null;}
        }
        String sql(String sql){
            try(var db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                return text(db,sql);
            }
        }
        public void close(){stop();if(main.isOpen())main.close();SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void serviceFreezesOnlyTheLegalShortShadowAndRestartUsesOriginalBytes()throws Exception{
        try(var f=new Fixture(13)){
            assertEquals(12,f.live.snapshot().get("preparedDepth"));
            f.insert();
            assertEquals("SAME_TICK",f.run(3999).get("shadowWait"));
            assertEquals(1L,f.delay);
            var proof=f.run(4000);
            assertEquals(proof.toString(),"DURABLE",proof.get("actionAck"));
            assertEquals(f.connection.status(GAME,TARGET,Lane.EARLY),proof.get("early"));
            assertEquals(13,proof.get("shadowDepth"));assertEquals("DURABLE",proof.get("frameAck"));
            String hash=(String)proof.get("frameId");assertEquals(64,hash.length());
            var first=ShadowFrameR35.read(f.connection,GAME,TARGET,Lane.EARLY);
            assertFalse(first.source.alarmAvailable());
            assertEquals(P+3999,first.source.latest);assertEquals(P+80,first.source.first);
            assertEquals("seed",first.version);
            assertEquals("0",text(f.main,"SELECT COUNT(*) FROM sqlite_master WHERE name GLOB 's35_*'"));
            f.run(4620);f.stop();
            tx(f.main,()->f.main.execSQL("UPDATE draws SET dirty=1"));
            try(var c=f.open()){
                var obtained=ShadowFrameR35.read(c,GAME,TARGET,Lane.EARLY);
                assertEquals(hash,obtained.id);assertArrayEquals(first.source.body(),obtained.source.body());
                assertEquals(13,obtained.source.depth);
                assertEquals("1",f.sql("SELECT count(*) FROM s35_frame"));
                assertEquals("1",f.sql("SELECT count(*) FROM s35_end"));
                assertEquals(proof.get("shadowProof"),ResearchSurfaceR35.replay(c,obtained).digest);
                assertEquals("0",f.sql("SELECT count(*) FROM s35_learn"));
                System.out.println("SYNTHETIC live shadow depth="+obtained.source.depth+" frame="+hash+" latest="+first.source.latest);
            }
        }
    }
    @Test public void cutoffEqualityAndLateBackfillCanOnlyEnterBackground()throws Exception{
        try(var f=new Fixture(24)){
            f.insert();
            f.run(4000);f.run(4001);
            assertNull(f.connection.frame(GAME,TARGET,Lane.EARLY));
            assertEquals("MISSED",f.run(5001).get("early"));
            var late=f.run(5002);
            assertEquals(late.toString(),"DURABLE",late.get("actionAck"));
            assertEquals(f.connection.status(GAME,TARGET,Lane.BACKGROUND),late.get("background"));
            var read=ShadowFrameR35.read(f.connection,GAME,TARGET,Lane.BACKGROUND);
            assertEquals(P+5001,read.source.latest);
            assertEquals(24,read.source.depth);
            assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_selected WHERE lane='BACKGROUND' AND real_allowed=0 AND depth24_review=0"));
            assertEquals(late.get("shadowProof"),ResearchSurfaceR35.replay(f.connection,read).digest);
        }
        try(var f=new Fixture(11)){
            f.insert();
            assertEquals(11,f.run(1000).get("shadowDepth"));
            f.run(2000);f.run(4001);
            assertEquals("0",f.sql("SELECT COUNT(*) FROM s35_frame"));
            assertEquals("0",f.sql("SELECT COUNT(*) FROM s35_selected"));
        }
    }
    @Test public void sameTickRevisionChangedOrTargetOpenedCannotSlipIntoTheFrame()throws Exception{
        for(int when:new int[]{0,1,2})try(var f=new Fixture(24)){
            f.insert();
            if(when>0)assertEquals("SAME_TICK",f.run(3100).get("shadowWait"));
            if(when!=2)tx(f.main,()->f.main.execSQL("UPDATE draws SET dirty=1 WHERE _id=20"));
            else tx(f.main,()->f.main.execSQL("INSERT INTO draws(_id,issue) VALUES(25,?)",new Object[]{TARGET}));
            f.run(3200);f.run(3500);
            assertEquals(f.live.snapshot().toString(),"0",f.sql("SELECT count(*) FROM s35_frame"));
            assertEquals("0",f.sql("SELECT count(*) FROM s35_selected"));
        }
    }
    @Test public void publishedSeedAndLedgerOwnerAreVerified()throws Exception{
        try(var f=new Fixture(48)){
            byte[] changed=ShadowFrameR35.seed();changed[20]++;
            assertThrows(IllegalStateException.class,()->f.connection.seed(GAME,ShadowFrameR35.ABI,changed));
            assertEquals("1",f.sql("SELECT count(*) FROM s35_seed WHERE game='"+GAME+"'"));
            assertEquals("1",f.sql("SELECT count(*) FROM s35_seed WHERE game='"+TrialStateR35.SCOPE+"'"));
            assertEquals("2",f.sql("SELECT COUNT(DISTINCT digest) FROM s35_seed"));
            assertEquals(ShadowFrameR35.SEED_HASH,f.sql("SELECT digest FROM s35_seed WHERE game='"+GAME+"'"));
            assertEquals(new TrialStateR35.Models().digest(),f.sql("SELECT digest FROM s35_seed WHERE game='"+TrialStateR35.SCOPE+"'"));
            assertThrows(IllegalStateException.class,()->f.connection.seed(TrialStateR35.SCOPE,
                    TrialStateR35.ABI,ShadowFrameR35.seed()));
            assertThrows(IllegalStateException.class,()->Calendar35Test.fixture(f.f,DB,f.clock::get));
            assertFalse(f.connection.quarantined(GAME));
            assertEquals("0",f.sql("SELECT COUNT(*) FROM s35_frame"));
        }
    }
}
