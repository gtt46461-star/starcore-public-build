package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class HealthWindowR24AndroidTest {
    @Test public void activeLeaseIsNotAnExpiredLeaseAndNoEventIsNotNeverScheduled(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            long now=System.currentTimeMillis();
            db.execSQL("CREATE TABLE r26_task(task_id,wait_kind,wait_detail,wait_since,registered_at,cursor,last_progress,"+
                    "status,lease_until,last_served,fence,steps)");
            db.execSQL("INSERT INTO r26_task VALUES('new','','',0,1,0,0,'READY',0,0,0,0),"+
                    "('wait','NO_NEW_EVENT','',1,1,0,0,'YIELDED',0,4,1,0),"+
                    "('model','DEPENDENCY','',1,1,0,0,'BLOCKED',0,4,1,0),"+
                    "('acting','DEPENDENCY','',1,1,0,0,'RUNNING',?,4,2,0),"+
                    "('old','PROGRESS','',0,1,2,9,'RUNNING',?,4,3,2),"+
                    "('empty',NULL,'',0,1,0,0,'RUNNING',NULL,4,1,0)",new Object[]{now+600000,now-1});
            GenerationWindowR24.Page p=HealthWindowR24.read(db,"",new CancellationSignal());
            assertEquals(6,p.axes.size());
            for(int i:new int[]{0,1,2,3,4,9})assertEquals(p.body,1,p.axes.get(1).points.get(i).value,0);
            assertFalse(p.axes.get(4).canDraw());
            assertTrue(p.body.contains("SOURCE_MISSING"));assertTrue(p.body.contains("old · 租约过期"));
            db.execSQL("CREATE TABLE r27_write_wait(hour_start INTEGER,waits_over_200ms INTEGER)");
            db.execSQL("INSERT INTO r27_write_wait VALUES(?,0)",new Object[]{now});
            p=HealthWindowR24.read(db,"model",new CancellationSignal());
            assertEquals(0,p.axes.get(1).points.get(0).value,0);
            assertEquals(1,p.axes.get(1).points.get(2).value,0);
            assertEquals(0,p.axes.get(4).points.get(0).value,0);
            assertTrue(p.axes.get(4).canDraw());
            assertFalse(HealthWindowR24.read(db,"not-registered",new CancellationSignal()).axes.get(1).canDraw());
        }
    }
    private static SQLiteDatabase legacyFault(String id){
        var db=SQLiteDatabase.create(null);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_task("))db.execSQL(sql);
        for(var col:SchemaR27.COLUMNS)if(col[0].equals("r26_task"))SchemaR27.column(db,col[0],col[1],col[2]);
        for(String sql:SchemaR27.R31_DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r31_task_control("))db.execSQL(sql);
        for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_task_error("))db.execSQL(sql);
        boolean study=id.equals("r27-study-r1");
        String first=study?"PairedReplayRunnerR30R1":"FusionStudyR30R1";
        String second=study?first:"EvolutionLoopR27",p="com.ethk3.novaonepro.strategyv2.";
        Throwable fault=new ArrayIndexOutOfBoundsException("length=10; index=-1");
        fault.setStackTrace(new StackTraceElement[]{
                new StackTraceElement(p+first,study?"arm":"gain",first+".java",study?33:152),
                new StackTraceElement(p+second,study?"advance":"stepHalving",second+".java",study?46:1563)});
        var record=RuntimeFaultEvidenceR31.capture(fault,"TASK");
        db.execSQL("INSERT INTO r26_task(task_id,mechanism,lane,status,wait_kind,blocked_reason,fence,owner,cursor,steps) "+
                "VALUES(?,?,'R27','NEEDS_FIX','NEEDS_FIX',?,5,'old',42,175)",
                new Object[]{id,id,"FAULT:"+record.category+":"+record.fingerprint});
        db.execSQL("INSERT INTO r31_task_control(task_id,fingerprint,level,fault_rounds,quarantine_deadline_elapsed_ms) "+
                "VALUES(?,?,6,6,440000)",new Object[]{id,record.fingerprint});
        db.execSQL("INSERT INTO r27_task_error(task_id,error_class,message,stack,recorded_at) VALUES(?,?,?,?,?)",
                new Object[]{id,fault.getClass().getName(),fault.getMessage(),record.stack,12200L});
        return db;
    }
    private static SQLiteDatabase calendarFailure(String name,int line){
        String id="r27-abi";
        var db=legacyFault(id);
        String message="R27_GOLDEN_SAMPLE:"+name+":RANGE:BOARD_WORD";
        var ex=new IllegalArgumentException(message);
        String p="com.ethk3.novaonepro.strategyv2.",o=p+"OperatorGoldenR27",file="OperatorGoldenR27.java";
        ex.setStackTrace(new StackTraceElement[]{
                new StackTraceElement(o,"verifySampleRanges",file,143),
                new StackTraceElement(o,"hash",file,148),
                new StackTraceElement(o,"fingerprints",file,19),
                new StackTraceElement(p+"RuntimeR27","ensureGolden","RuntimeR27.java",line)});
        var rec=RuntimeFaultEvidenceR31.capture(ex,"TASK");
        db.execSQL("UPDATE r26_task SET blocked_reason=?",new Object[]{"FAULT:"+rec.category+":"+rec.fingerprint});
        db.execSQL("UPDATE r31_task_control SET fingerprint=?",new Object[]{rec.fingerprint});
        db.execSQL("UPDATE r27_task_error SET error_class=?,message=?,stack=?",
                new Object[]{ex.getClass().getName(),message,rec.stack});
        return db;
    }
    @Test public void calendarProbeFaultOfPreviousPackageOnlyOpensQuarantine(){
        for(int line:new int[]{1282,1315})try(var db=calendarFailure(BoardMotionTreeR24.OP,line)){
            assertEquals(0,StudyRecoveryR24.register(db,12200,15500));
            assertEquals(1,StudyRecoveryR24.register(db,12500,15500));
            assertEquals(0,StudyRecoveryR24.register(db,12500,15500));
            try(var c=db.rawQuery("SELECT status,wait_detail,fence,owner,cursor,steps FROM r26_task",null)){
                assertTrue(c.moveToFirst());
                assertEquals("QUARANTINED",c.getString(0));assertEquals(StudyRecoveryR24.ABI_DETAIL,c.getString(1));
                assertEquals(5,c.getLong(2));assertEquals("old",c.getString(3));
                assertEquals(42,c.getLong(4));assertEquals(175,c.getLong(5));
            }
        }
        try(var db=calendarFailure(BoardInteractionR24.OP,1315)){
            assertEquals(1,StudyRecoveryR24.register(db,12500,15500));
        }
        for(String other:new String[]{"field_transport",BoardInteractionR24.OP})try(var db=calendarFailure(other,1282)){
            assertEquals(0,StudyRecoveryR24.register(db,12500,15500));
        }
        try(var db=calendarFailure(BoardMotionTreeR24.OP,1316)){
            assertEquals(0,StudyRecoveryR24.register(db,12500,15500));
        }
    }
    @Test public void fixedVersionAuthorizesOnlyQuarantineAfterTheTwoOriginalBoardFaults(){
        for(String task:new String[]{"r27-study-r1","r27-evolution"})try(var db=legacyFault(task)){
            db.beginTransaction();
            try{
                assertEquals(1,StudyRecoveryR24.register(db,12201,15000));
                assertEquals(0,StudyRecoveryR24.register(db,12201,15000));
            }finally{db.endTransaction();}
            assertEquals(1,StudyRecoveryR24.register(db,12201,15000)); // rollback retained the terminal state
            assertEquals(0,StudyRecoveryR24.register(db,13300,15000));
            try(var c=db.rawQuery("SELECT status,wait_kind,wait_detail,fence,cursor,steps,owner,level,fault_rounds,"+
                    "quarantine_deadline_elapsed_ms,half_open_owner,(SELECT COUNT(*) FROM r27_task_error) "+
                    "FROM r26_task JOIN r31_task_control USING(task_id)",null)){
                assertTrue(c.moveToFirst());assertEquals("QUARANTINED",c.getString(0));
                assertEquals("QUARANTINED",c.getString(1));assertEquals(StudyRecoveryR24.DETAIL,c.getString(2));
                assertEquals(5,c.getInt(3));assertEquals(42,c.getInt(4));assertEquals(175,c.getInt(5));
                assertEquals("old",c.getString(6));assertEquals(6,c.getInt(7));assertEquals(6,c.getInt(8));
                assertEquals(440000,c.getInt(9));assertNull(c.getString(10));assertEquals(1,c.getInt(11));
            }
        }
    }
    @Test public void noRecoveryOfCurrentFaultsOrUnrelatedOrAmbiguousOwners(){
        try(var db=legacyFault("r27-live")){assertEquals(0,StudyRecoveryR24.register(db,12201,15000));}
        for(String sql:new String[]{
                "UPDATE r26_task SET lease_until=9","UPDATE r26_task SET status='RUNNING'",
                "UPDATE r26_task SET wait_kind='DISABLED_BY_USER'",
                "UPDATE r26_task SET blocked_reason='FAULT:INTEGRITY:other'",
                "UPDATE r31_task_control SET fault_rounds=2","UPDATE r31_task_control SET half_open_owner='now'",
                "UPDATE r31_task_control SET fingerprint='wrong'",
                "UPDATE r27_task_error SET stack=replace(stack,'java:33','java:37')",
                "UPDATE r27_task_error SET error_class='java.lang.IllegalArgumentException'",
                "UPDATE r27_task_error SET message='other'",
                "INSERT INTO r27_task_error(task_id,error_class,message,stack,recorded_at) VALUES('r27-study-r1','x','y','z',12300)",
                "DELETE FROM r27_task_error"}){
            try(var db=legacyFault("r27-study-r1")){
                assertEquals(0,StudyRecoveryR24.register(db,12200,15000));
                assertEquals(0,StudyRecoveryR24.register(db,0,15000));
                assertEquals(0,StudyRecoveryR24.register(db,17000,15000));
                db.execSQL(sql);
                assertEquals(sql,0,StudyRecoveryR24.register(db,13000,15000));
            }
        }
    }
}
