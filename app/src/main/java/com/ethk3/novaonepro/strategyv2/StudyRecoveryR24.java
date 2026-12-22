package com.ethk3.novaonepro.strategyv2;

import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

/**
 * A terminal failure is not eligible for the normal half-open circuit.
 * Two legacy call sites treated position 0 (whole board) as a one-based
 * site. Re-admit only these exact old failures to the SAME quarantine
 * after a package upgrade. No lease, grant, cursor or result is created.
 */
final class StudyRecoveryR24 {
    private StudyRecoveryR24(){}
    static final String STUDY="r27-study-r1",EVOLUTION="r27-evolution";
    static final String DETAIL="R24_MOVING_SITE_FIX_AWAIT_FENCED_REVIEW";
    private static final String TYPE="java.lang.ArrayIndexOutOfBoundsException";
    static long updated(Context context){
        try{
            String name=context.getPackageName();
            return context.getPackageManager().getPackageInfo(name,0).lastUpdateTime;
        }catch(PackageManager.NameNotFoundException|SecurityException unavailable){return 0;}
    }
    private static String top(String name,String method,int line){
        return "  at com.ethk3.novaonepro.strategyv2."+name+"."+method+"("+name+".java:"+line+")\n";
    }
    static boolean legacy(String task,String type,String message,String stack,String fingerprint){
        if(!TYPE.equals(type)||stack==null||!("length=10; index=-1".equals(message)||
                "Index -1 out of bounds for length 10".equals(message)))return false;
        String path;
        if(STUDY.equals(task)){
            path=top("PairedReplayRunnerR30R1","arm",33)+top("PairedReplayRunnerR30R1","advance",46);
        }else if(EVOLUTION.equals(task)){
            path=top("FusionStudyR30R1","gain",152)+top("EvolutionLoopR27","stepHalving",1563);
        }else return false;
        if(!stack.startsWith(TYPE+": "+message+"\n"+path))return false;
        var fault=RuntimeFaultEvidenceR31.capture(new ArrayIndexOutOfBoundsException(message),"TASK");
        return fault.fingerprint.equals(fingerprint)&&"FAULT".equals(fault.category);
    }
    static int register(SQLiteDatabase db,long installed,long now){
        if(installed<=0||installed>now)return 0;
        return admit(db,STUDY,installed)+admit(db,EVOLUTION,installed);
    }
    private static int admit(SQLiteDatabase db,String task,long installed){
        final String owner,fingerprint;final long fence;
        try(Cursor c=db.rawQuery("SELECT t.owner,t.fence,c.fingerprint FROM r26_task t "+
                "JOIN r31_task_control c ON c.task_id=t.task_id "+
                "WHERE t.task_id=? AND t.mechanism=t.task_id AND t.lane='R27' AND t.status='NEEDS_FIX' "+
                "AND t.wait_kind='NEEDS_FIX' AND t.owner IS NOT NULL AND length(t.owner)>0 AND t.fence>0 "+
                "AND t.lease_until=0 AND c.level>=6 AND c.fault_rounds>=6 AND c.quarantine_deadline_elapsed_ms>0 "+
                "AND c.half_open_owner IS NULL AND c.half_open_fence=0 "+
                "AND t.blocked_reason='FAULT:FAULT:'||c.fingerprint",new String[]{task})){
            if(!c.moveToFirst())return 0;
            owner=c.getString(0);fence=c.getLong(1);fingerprint=c.getString(2);
            if(c.moveToNext())return 0;
        }
        // The latest recorded error must predate this installed binary.
        // No matching by a substring from the exception message alone.
        try(Cursor c=db.rawQuery("SELECT error_class,message,stack,recorded_at FROM r27_task_error "+
                "WHERE task_id=? ORDER BY recorded_at DESC,error_id DESC LIMIT 1",new String[]{task})){
            if(!c.moveToFirst()||c.getLong(3)<=0||c.getLong(3)>=installed||
                    !legacy(task,c.getString(0),c.getString(1),c.getString(2),fingerprint))return 0;
        }
        db.execSQL("UPDATE r26_task SET status='QUARANTINED',wait_kind='QUARANTINED',wait_detail=? "+
                        "WHERE task_id=? AND lane='R27' AND status='NEEDS_FIX' AND owner=? AND fence=? "+
                        "AND wait_kind='NEEDS_FIX' AND lease_until=0 AND blocked_reason=?",
                new Object[]{DETAIL,task,owner,fence,"FAULT:FAULT:"+fingerprint});
        try(Cursor c=db.rawQuery("SELECT changes()",null)){
            if(!c.moveToFirst()||c.getInt(0)>1)throw new IllegalStateException("R24_UPGRADE_TASK_CONFLICT");
            return c.getInt(0);
        }
    }
}
