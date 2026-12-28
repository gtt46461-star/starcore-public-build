package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.r952.PostQueueR24;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.SourceHistory35Test.*;
import static com.ethk3.novaonepro.SettlementReceipt35Test.TASK;
import static org.junit.Assert.*;

public final class SettlementRepair35Test {
    static final String OBS=DbHelper.TABLE_R35_SHADOW_OBSERVATION;
    static void install(SQLiteDatabase db){
        schema(db);SettlementReceipt35Test.setup(db);
        tx(db,()->{
            db.execSQL("CREATE TABLE IF NOT EXISTS "+DbHelper.TABLE_OOS_ACTION_LOG+"(target_issue TEXT PRIMARY KEY)");
            DbHelper.ensureR811CriticalSchema(db);
            PostQueueR24.install(db);
            db.execSQL("CREATE TABLE IF NOT EXISTS research_row_revision_v2(source_table,source_rowid,generation)");
            db.execSQL("CREATE TABLE IF NOT EXISTS v57_research_input_pin_r967(task_id,source_table,source_issue)");
            db.execSQL("CREATE TABLE IF NOT EXISTS v57_research_task_r967(task_id,status)");
            db.execSQL("CREATE TABLE IF NOT EXISTS r952_candidate_predraw(target_issue,settled)");
            db.execSQL("CREATE TABLE IF NOT EXISTS r958_frozen_predraw(target_issue,settled)");
            db.execSQL("CREATE TABLE IF NOT EXISTS r952_research_outbox(target_issue,state)");
        });
        SettlementReconcileR35.DOMAIN.ensure(db);
    }
    static void pending(SQLiteDatabase db,Models.Draw d){
        db.execSQL("INSERT INTO "+TASK+"(target_issue,draw_issue,status,created_at,updated_at,task_class,draw_hash,last_error,attempts)"
            +" VALUES(?,?,'RETRY_WAIT',?,?,'LIVE_RETRY',?,'R344_WAIT_FROZEN_ORIGINAL',27)",
            new Object[]{d.issue,d.issue,d.fetchTime,d.fetchTime,DrawHashR36.sha256V2(d)});
    }
    static void freeze(SQLiteDatabase db,Models.Draw d,long at){
        String base=TargetIssueResolver.previous(d.issue);
        db.execSQL("INSERT INTO "+OBS+"(target_issue,game_code,base_issue,position,n1,n2,n3,lane,decision_action,reject_code,"
                +"bundle_hash,contract_hash,authorization_hash,record_hash,created_at,commit_at,request_at,deadline_at,history_hash,"
                +"snapshot_hash,action_space_hash,history_max_issue,selected_hit_p)"
                +" VALUES(?,?,?,1,1,2,3,'SHADOW','NO_BET','NO_AUTH','','','',?,?,?,?,?,?,?,?,?,0.33)",
                new Object[]{d.issue,V51Repository.GAME_CODE,base,sha("frozen:"+d.issue),at-10,at,at-100,d.openTime,
                sha("history:"+base),sha("snapshot:"+d.issue),sha("actions:"+d.issue),base});
    }
    static boolean prunable(SQLiteDatabase db,String table,String issue)throws Exception{
        Class<?> clazz=Class.forName(DataRetentionGovernorR900.class.getName()+"$Cutoff");
        var ctor=clazz.getDeclaredConstructor(String.class,long.class);ctor.setAccessible(true);
        var probe=DataRetentionGovernorR900.class.getDeclaredMethod("eligibleVersionCP12",SQLiteDatabase.class,
                RetentionTableRegistryCP12.Rule.class,long.class,long.class,clazz);probe.setAccessible(true);
        long row=Long.parseLong(text(db,"SELECT rowid FROM "+table+" WHERE target_issue='"+issue+"'"));
        return (Boolean)probe.invoke(null,db,RetentionTableRegistryCP12.require(table),row,0L,ctor.newInstance(TARGET,P+60000L));
    }
    @Test public void unfinishedRetryCannotLoseItsOwnTaskOrCanonicalSourceToRetention()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            install(db);var d=rows(BASE,1).get(0);
            tx(db,()->{add(db,d,true);pending(db,d);});
            boolean task=prunable(db,TASK,d.issue),canonical=prunable(db,C,d.issue);
            System.out.println("SYNTHETIC CP12 RETRY_WAIT pruneTask="+task+" pruneCanonical="+canonical);
            assertFalse(task);assertFalse(canonical);
            tx(db,()->db.execSQL("UPDATE "+TASK+" SET status='COMPLETED'"));
            assertTrue(prunable(db,TASK,d.issue));assertTrue(prunable(db,C,d.issue));
            tx(db,()->freeze(db,d,d.openTime-50000));
            assertFalse(prunable(db,TASK,d.issue));assertFalse(prunable(db,C,d.issue));
        }
    }

    static final String STATUS=SettlementReconcileR35.REVIEW+" r JOIN "+SettlementReconcileR35.HEAD+" h USING(target,digest)";
    static int page(SQLiteDatabase db,boolean reverse,int limit){
        int[] affected={0};
        tx(db,()->affected[0]=SettlementReconcileR35.page(db,reverse,limit,P+60000));
        return affected[0];
    }
    static void backlog(SQLiteDatabase db,List<Models.Draw> all){
        tx(db,()->{
            for(int i=0;i<183;i++){
                Models.Draw d=all.get(i);
                if(i<168){
                    pending(db,d);
                    if(i<6)add(db,d,true);
                    else db.execSQL("INSERT INTO "+C+" VALUES(?,'CONFIRMED_CANONICAL_DRAW',?,?,1,0,?)",new Object[]{
                        d.issue,DrawHashR36.sha256V2(d),sha("evidence-"+d.issue),d.fetchTime+1});
                }else freeze(db,d,d.openTime-55000);
            }
        });
    }
    @Test public void all168OpenTasksAnd15IsolatedFreezesReconcileAcrossRestartWithoutInventedLabels()throws Exception{
        var all=rows(BASE,183);File file=File.createTempFile("review35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                install(db);backlog(db,all);
                for(int n=0;n<9;n++)page(db,false,4);
                page(db,true,4);
                assertEquals("40",text(db,"SELECT COUNT(*) FROM "+STATUS));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                SettlementReconcileR35.DOMAIN.ensure(db);
                for(int n=9;n<43;n++)page(db,false,4);
                for(int n=1;n<4;n++)page(db,true,4);
                assertEquals("183",text(db,"SELECT COUNT(*) FROM "+STATUS));
                assertEquals("162",text(db,"SELECT COUNT(*) FROM "+STATUS+" WHERE resolution='WAIT_BOTH' AND hot=0 AND retained=0"));
                assertEquals("6",text(db,"SELECT COUNT(*) FROM "+STATUS+" WHERE resolution='WAIT_FROZEN' AND hot=1"));
                assertEquals("15",text(db,"SELECT COUNT(*) FROM "+STATUS+" WHERE resolution='WAIT_DRAW' AND freeze_state='FROZEN'"));
                assertEquals("168",text(db,"SELECT COUNT(*) FROM "+TASK+" WHERE last_error='R344_WAIT_FROZEN_ORIGINAL' AND attempts=27"));
                assertEquals("0",text(db,"SELECT COUNT(*) FROM r26_feedback"));
                tx(db,()->{
                    for(int n=168;n<183;n++){
                        var d=all.get(n);
                        add(db,d,true);
                        if(n%2==1){
                            SettlementSource35Test.retain(db,d.issue,true);
                            db.execSQL("DELETE FROM draws WHERE issue=?",new Object[]{d.issue});
                        }
                    }
                });
                // Power loss after task, before the cursor and acknowledgement.
                db.beginTransaction();
                try{assertEquals(4,SettlementReconcileR35.page(db,true,4,P+60000));}
                finally{db.endTransaction();}
                assertEquals("168",text(db,"SELECT COUNT(*) FROM "+TASK));
                assertEquals("0",text(db,"SELECT COUNT(*) FROM r26_feedback"));
                assertEquals("15",text(db,"SELECT COUNT(*) FROM "+STATUS+" WHERE resolution='WAIT_DRAW'"));
                assertEquals(4,page(db,true,4));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                SettlementReconcileR35.DOMAIN.ensure(db);
                int dispatched=4;
                for(int n=0;n<6;n++)dispatched+=page(db,true,4);
                assertEquals(15,dispatched);
                assertEquals("183",text(db,"SELECT COUNT(*) FROM "+TASK));
                assertEquals("15",text(db,"SELECT COUNT(*) FROM "+TASK+" WHERE source='R35_FROZEN_ORIGINAL' AND status='PENDING'"));
                assertEquals("15",text(db,"SELECT COUNT(*) FROM r26_feedback"));
                assertEquals("7",text(db,"SELECT COUNT(*) FROM "+STATUS+" WHERE resolution='DISPATCHED' AND draw_state='RETAINED'"));
                assertEquals("8",text(db,"SELECT COUNT(*) FROM "+STATUS+" WHERE resolution='DISPATCHED' AND draw_state='HOT'"));
                assertEquals("15",text(db,"SELECT COUNT(*) FROM "+OBS+" WHERE settled=0 AND hit_label=-1"));
                assertEquals("0",text(db,"SELECT COUNT(*) FROM "+DbHelper.TABLE_R35_OOS_LABEL));
                assertEquals("0",text(db,"SELECT COUNT(*) FROM r24_post_retry"));
                assertEquals("198",text(db,"SELECT COUNT(*) FROM "+SettlementReconcileR35.REVIEW));
                assertThrows(android.database.sqlite.SQLiteException.class,()->db.execSQL("DELETE FROM "+SettlementReconcileR35.REVIEW));
                assertEquals("ok",text(db,"PRAGMA integrity_check"));
                System.out.println("SYNTHETIC tasks=168 noDrawAndNoFreeze=162 noFreeze=6 orphans=15 hot=8 retained=7 dispatched=15 rollback=4 newLabels=0 trainingInputs=15");
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

    @Test public void conflictAndLateEvidenceDoNotStarveTheNextOriginal(){
        try(var db=SQLiteDatabase.create(null)){
            install(db);var all=rows(BASE,6);
            tx(db,()->{
                for(int n=0;n<6;n++){
                    var d=all.get(n);add(db,d,true);
                    freeze(db,d,d.openTime-(n==0?0:50000));
                    if(n==1)db.execSQL("UPDATE "+C+" SET conflict_count=1 WHERE target_issue=?",new Object[]{d.issue});
                    if(n==2)db.execSQL("UPDATE "+OBS+" SET snapshot_hash='missing' WHERE target_issue=?",new Object[]{d.issue});
                    if(n==3)db.execSQL("UPDATE draws SET dirty=1 WHERE issue=?",new Object[]{d.issue});
                }
            });
            assertEquals(0,page(db,true,4));assertEquals(2,page(db,true,4));
            assertEquals("3",text(db,"SELECT COUNT(*) FROM "+STATUS+" WHERE resolution='ISOLATE'"));
            assertEquals("1",text(db,"SELECT COUNT(*) FROM "+STATUS+" WHERE resolution='EXCLUDE_LATE'"));
            assertEquals("2",text(db,"SELECT COUNT(*) FROM "+TASK));
            assertEquals(0,page(db,true,4));assertEquals(0,page(db,true,4));
            assertEquals("6",text(db,"SELECT COUNT(*) FROM "+SettlementReconcileR35.REVIEW));
            assertEquals("0",text(db,"SELECT COUNT(*) FROM "+OBS+" WHERE settled=1"));
        }
    }

    @Test public void protectedOpeningNeverSkipsAnUnpaidSeekKey()throws Exception{
        var all=rows(BASE,183);
        File file=File.createTempFile("review35-yield",".db");
        String progress="SELECT last_issue||'/'||visited||'/'||cycles FROM "+SettlementReconcileR35.PAGE;
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                install(db);BaselineShadowR34.schema(db);backlog(db,all);
                tx(db,()->{
                    for(int i=168;i<183;i++)add(db,all.get(i),true);
                    assertEquals(0,SettlementReconcileR35.page(db,true,4,P+60000,()->false));
                    int[] tries={0};
                    assertEquals(0,SettlementReconcileR35.page(db,false,4,P+60000,()->++tries[0]<3));
                });
                assertEquals("0",text(db,"SELECT count(*) FROM "+SettlementReconcileR35.PAGE));
                assertEquals("0",text(db,"SELECT count(*) FROM "+STATUS));
                tx(db,()->{
                    assertEquals(0,SettlementReconcileR35.page(db,false,4,P+60000,
                            ()->Integer.parseInt(text(db,"SELECT count(*) FROM "+STATUS))<2));
                    assertEquals(2,SettlementReconcileR35.page(db,true,16,P+60000,
                            ()->Integer.parseInt(text(db,"SELECT count(*) FROM "+TASK))<170));
                });
                assertEquals(all.get(1).issue+"/2/0",text(db,progress+" WHERE direction='TASK'"));
                assertEquals(all.get(169).issue+"/2/0",text(db,progress+" WHERE direction='FROZEN'"));
                assertEquals("2",text(db,"SELECT count(*) FROM r26_feedback"));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                SettlementReconcileR35.DOMAIN.ensure(db);
                assertEquals(13,page(db,true,16));
                assertEquals("/15/1",text(db,progress+" WHERE direction='FROZEN'"));
                page(db,false,4);
                assertEquals(all.get(5).issue+"/6/0",text(db,progress+" WHERE direction='TASK'"));
                assertEquals("21",text(db,"SELECT count(*) FROM "+STATUS));
                assertEquals("183",text(db,"SELECT count(*) FROM "+TASK));
                assertEquals("15",text(db,"SELECT count(*) FROM r26_feedback"));
                assertEquals("0",text(db,"SELECT count(*) FROM "+OBS+" WHERE hit_label!=-1"));
                assertEquals("ok",text(db,"PRAGMA integrity_check"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
