package com.ethk3.novaonepro;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;

public final class ShadowCapacity35Test {
    @Test public void contentAddressedPrefixIsRecheckedAndReassembledAfterRestart()throws Exception{
        try(var f=new Fixture(5000)){
            assertEquals(4999,f.live.snapshot().get("preparedDepth"));
            int chunks=Integer.parseInt(f.sql("SELECT count(*) FROM s35_slice"));
            assertTrue(chunks>=77);
            f.insert();
            long before=System.nanoTime();
            var result=f.run(3000);
            assertEquals(result.toString(),5000,result.get("shadowDepth"));
            long prepare=System.nanoTime();
            result=f.run(3001);
            long after=System.nanoTime();
            assertEquals(result.toString(),"DURABLE",result.get("actionAck"));
            String original=VisibleHistoryR35.capture(f.main,TARGET,5000,P+4000,()->P+3000,()->503000L).id;
            int wire=Integer.parseInt(f.sql("SELECT length(snapshot) FROM s35_input"));
            int blocks=Integer.parseInt(f.sql("SELECT count(*) FROM s35_slice"));
            assertTrue(wire<24000);assertTrue(blocks>=chunks&&blocks<=chunks+1);
            f.stop();
            try(var c=f.open()){
                var frame=ShadowFrameR35.read(c,GAME,TARGET,StageClock.Lane.EARLY);
                assertEquals(5000,frame.source.depth);
                var replay=ResearchSurfaceR35.replay(c,frame);
                assertEquals(replay.action,result.get("early"));
                assertEquals(replay.digest,result.get("shadowProof"));
                assertEquals(original,frame.source.id);
                assertEquals(5000,frame.source.support(5000));
                System.out.println("SYNTHETIC live frame packed="+wire+" full="+frame.source.body().length+
                        " cachedBlocks="+chunks+" extraBlocks="+(blocks-chunks)+" refreshMs="+(prepare-before)/1e6+
                        " sameTickRecheckMs="+(after-prepare)/1e6+" original="+original);
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f.f,null)){
                assertThrows(android.database.sqlite.SQLiteException.class,()->db.execSQL("UPDATE s35_slice SET body=x'00'"));
                assertThrows(android.database.sqlite.SQLiteException.class,()->db.execSQL("DELETE FROM s35_slice"));
            }
        }
    }
}
