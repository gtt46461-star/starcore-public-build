package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.TrainingScanR24.*;
import static com.ethk3.novaonepro.r952.PreparedTurnsR24AndroidTest.open;

/** Two different immutable inputs. Stop after the actual first read and
 * reopen both cursors. Every target has a ten-number legal permutation. */
public final class ScanResume35Test {
    static final String KIND="TRAIN_CANDIDATE";
    static final int ROWS=1672;
    static final class Case {
        final String candidate;
        final File root,source;
        final Request q;
        final List<Models.Draw> history=new ArrayList<>();
        int pages;
        Case(SQLiteDatabase db,File directory,int start)throws Exception{
            candidate="STALE_SCAN_"+start;root=directory;
            Map<String,Object> h=new TreeMap<>();
            h.put("revision","SCDEV1");h.put("game","PK10");h.put("build","inspection");
            h.put("scheduleRevision","controlled");h.put("bindings",Collections.emptyList());
            h.put("sourceManifestHash",sha(candidate));
            var header=new DevelopmentInputCP9.Header(StrictCanonicalJson.writeContext(h));
            for(int i=0;i<ROWS;i++){
                var d=row(i+start);
                d.openTime=StageClock.due(d.issue);d.fetchTime=d.openTime+725;
                history.add(d);
            }
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            var input=DevelopmentInputCP9.write(out,header,history);
            source=new File(root,input.inputHash+TrainingCasCP12.INPUT_SUFFIX);
            try(var stream=new FileOutputStream(source)){out.writeTo(stream);stream.getFD().sync();}
            var s=DevelopmentInputCP9.splitR24(ROWS,24);
            Map<String,Object> m=new TreeMap<>();
            m.put("inputHash",input.inputHash);m.put("header",header.canonical);
            m.put("trainFirst",issue(start+s.trainFirst));m.put("trainLast",issue(start+s.trainEnd-1));
            m.put("validationFirst",issue(start+s.validationFirst));m.put("validationLast",issue(start+s.validationEnd-1));
            String protocol=sha(StrictCanonicalJson.writeContext(m));
            String[] task=new String[1];
            tx(db,()->{
                ResearchTaskQueueR967.schema(db);TrainingSliceR24.install(db);TrainingScanR24.install(db);
                task[0]=ResearchTaskQueueR967.enqueue(db,KIND,candidate,issue(start+ROWS),protocol,input.inputHash,"source-"+start);
            });
            q=new Request(task[0],input.inputHash,protocol,input.byteCount,24,s.trainN,m);
        }
        Progress page(SQLiteDatabase db)throws Exception{
            Lease[] token=new Lease[1];
            tx(db,()->token[0]=ResearchTaskQueueR967.claimFor(db,KIND,candidate,System.currentTimeMillis()));
            Lease l=token[0];assertNotNull(l);assertEquals(q.task,l.id);
            Progress prior=load(db,q),next=TrainingCasCP12.scanR24(root,q,prior,Long.MAX_VALUE);
            assertTrue(prior.rows<next.rows);
            if(prior.rows==128){
                assertEquals(prior.offset,next.block.begin);assertEquals(prior.rows,next.block.lo);
                db.beginTransaction();
                try{commit(db,q,prior,next,l);}finally{db.endTransaction();}
                assertEquals(prior.hash,load(db,q).hash);
            }
            tx(db,()->{
                commit(db,q,prior,next,l);
                try{commit(db,q,prior,next,l);fail("duplicate page");}
                catch(IllegalArgumentException expected){assertTrue(expected.getMessage().contains("CAS"));}
                assertTrue(ResearchTaskQueueR967.yield(db,l,l.cursor,"TRAIN_VERIFY_INPUT_PAGE",0));
            });
            pages++;return next;
        }
        void verify(SQLiteDatabase db)throws Exception{
            var p=load(db,q);assertTrue(p.complete());assertEquals(q.bytes,p.offset);
            assertEquals(ROWS,p.rows);assertEquals(14,pages);
            assertEquals(pages,ScdevBlocksR24.load(db,q,p).size());
            try(var raw=TrainingCasCP12.open(root,q.input,TrainingCasCP12.INPUT_SUFFIX);
                var original=ScdevBlocksR24.open(db,raw,q,p,new MemoryBudgetCP4(8L<<20))){
                for(int i=0;i<ROWS;i++){
                    assertEquals(history.get(i).issue,original.issue(i));
                    assertEquals(history.get(i).openTime,original.openTime(i));
                    for(int j=1;j<=10;j++)assertEquals(history.get(i).numbers[j-1],original.actual(i,j));
                }
            }
            System.out.println("SCAN_RESUME35 task="+q.task+" original="+q.input+" rows="+p.rows+" pages="+pages+" bytes="+p.offset);
        }
    }
    static void run(int fault)throws Exception{
        File file=PreparedTurnsR24AndroidTest.fresh(),root=new File(file.getParentFile(),file.getName()+"-scan");
        assertTrue(root.mkdir());
        List<Case> cases=new ArrayList<>();
        try{
            try(SQLiteDatabase db=open(file)){
                for(int shift:new int[]{0,3000}){
                    var input=new Case(db,root,shift);cases.add(input);
                    var first=input.page(db);
                    assertEquals(128,first.rows);assertEquals(ROWS,first.count);assertFalse(first.complete());
                    System.out.println("SCAN_PAUSE35 task="+input.q.task+" offset="+first.offset+" prefix="+first.hash);
                }
            }
            if(fault>0){
                var input=cases.get(0);
                try(SQLiteDatabase db=open(file)){
                    Progress p=load(db,input.q);
                    Progress bad=new Progress(input.q,p.count,p.rows,p.offset,
                            fault==1?issue(126):p.prior,fault==2?p.time+1:p.time,p.checkpoint());
                    if(fault<3)db.execSQL("UPDATE "+TABLE+" SET prior_issue=?,prior_open=?,state_hash=? WHERE task_id=?",
                            new Object[]{bad.prior,bad.time,bad.hash,input.q.task});
                    else db.execSQL("UPDATE "+TABLE+" SET state=? WHERE task_id=?",
                            new Object[]{load(db,cases.get(1).q).checkpoint(),input.q.task});
                }
                try(SQLiteDatabase db=open(file)){
                    try{load(db,input.q);fail("wrong block accepted "+fault);}
                    catch(IllegalArgumentException expected){assertTrue(expected.toString(),expected.getMessage().contains("SCDEV"));}
                    assertEquals(128,load(db,cases.get(1).q).rows);
                }
                return;
            }
            for(int i=1;i<14;i++)for(Case input:cases)try(SQLiteDatabase db=open(file)){input.page(db);}
            try(SQLiteDatabase db=open(file)){for(Case input:cases)input.verify(db);}
        }finally{
            SQLiteDatabase.deleteDatabase(file);
            File[] generated=root.listFiles();
            if(generated!=null)for(File output:generated)assertTrue(output.delete());
            assertTrue(root.delete());
        }
    }
    @Test public void twoInterruptedSnapshots()throws Exception{run(0);}
    @Test public void precedingIssue()throws Exception{run(1);}
    @Test public void precedingTime()throws Exception{run(2);}
    @Test public void switchedState()throws Exception{run(3);}
}
