package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.Map;

/** Cold admission only. Never rebase a partially trained network, rewrite
 * a replay pin or move a development label across an existing boundary. */
final class AtomSourceR35 {
    final AtomInputPlanR23 plan;
    final long revision;
    private AtomSourceR35(ReplayDatasetR27 d,long revision,long recorded){
        plan=AtomInputPlanR23.prepare(d,recorded);
        this.revision=revision;
    }
    private static boolean verified(ReplayDatasetR27 d,Map<String,Object> pin){
        return pin!=null&&d.datasetHash.equals(pin.get("dataset"))&&pin.get("revision") instanceof Number
                &&pin.get("originalRecordedAt") instanceof Number&&revision(pin)>=0&&recorded(pin)>0;
    }
    private static long revision(Map<String,Object> pin){return ((Number)pin.get("revision")).longValue();}
    private static long recorded(Map<String,Object> pin){return ((Number)pin.get("originalRecordedAt")).longValue();}
    static AtomSourceR35 cold(SQLiteDatabase db,ReplayDatasetR27 d,FeatureCacheR27 original,FeatureCacheR27 next){
        Map<String,Object> pin=original==null?null:original.readbackR24();
        if(!verified(d,pin)||!d.datasetHash.equals(original.data.datasetHash))return null;
        try{return new AtomSourceR35(d,revision(pin),recorded(pin));}
        catch(IllegalStateException wait){
            String cause=wait.getMessage();
            if(cause==null||!cause.startsWith("R23_WAIT_")&&!"R23_UNRECORDED_TARGET_CLOCK".equals(cause))throw wait;
            // The evolution cursor may still own the first pin. Its immutable
            // successor must already have its own independent publication.
            if(next==null||next==original)throw wait;
            ReplayDatasetR27 replacement=next.data;
            Map<String,Object> receipt=next.readbackR24();
            if(!replacement.foldsR35||replacement.size()==0||replacement.datasetHash.equals(d.datasetHash)
                    ||!verified(replacement,receipt)||recorded(receipt)<recorded(pin)||revision(receipt)<revision(pin)
                    ||replacement.ordinals[replacement.size()-1]<d.ordinals[d.size()-1])throw wait;
            // Inspect the old raw pin too. Identity failure is not a reason
            // to change datasets. Invalidated sources take the repair path.
            Map<String,Object> prior=ReplayPinReadbackR24.verify(db,d,revision(pin),false);
            Map<String,Object> committed=ReplayPinReadbackR24.verify(db,replacement,revision(receipt));
            if(recorded(prior)!=recorded(pin)||recorded(committed)!=recorded(receipt))
                throw new IllegalStateException("R23_WAIT_RECORDED_PIN_CHANGED");
            return new AtomSourceR35(replacement,revision(committed),recorded(committed));
        }
    }
    /** A clock present in the original hot draw can unblock a legacy
     * pinned input even without a new issue. Trigger a full normal rebuild
     * under its revision fence. Never splice this row into the old pin. */
    static boolean newClockAvailable(SQLiteDatabase db,ReplayDatasetR27 d){
        if(d.foldsR35||d.size()==0)return false;
        SplitR27 s=SplitR27.of(d,null);
        int i=s.selectFrom;
        if(i<0||i>=s.selectTo||i>=d.size()||d.openTimeR31[i]>5000)return false;
        try(Cursor c=db.rawQuery("SELECT open_time,first_seen_at,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 "+
                "FROM draws WHERE dirty=0 AND issue=?",new String[]{d.issues[i]})){
            if(!c.moveToFirst()||c.isNull(0)||c.isNull(1)||c.getLong(0)<=5000
                    ||c.getLong(1)<c.getLong(0)||c.getLong(1)>System.currentTimeMillis())return false;
            for(int p=0;p<10;p++)if(c.getInt(2+p)!=d.draws[i][p])return false;
            return !c.moveToNext();
        }
    }
}
