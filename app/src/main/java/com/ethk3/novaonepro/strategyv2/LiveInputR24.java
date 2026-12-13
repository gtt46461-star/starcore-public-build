package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DrawDependencyInputCP12;
import com.ethk3.novaonepro.DrawDependencyInputCP12.OriginalR24;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;

/** Shared by the settlement, qualification, late recovery and paired observation
 * readers. This scope never changes latest-head or historical-training queries. */
final class LiveInputR24 {
    final boolean retained;
    LiveInputR24(SQLiteDatabase db) {
        int flags=0;
        try(Cursor c=db.rawQuery("SELECT name FROM sqlite_master WHERE name IN (?,?,'app_state')",
                new String[]{DrawDependencyInputCP12.TABLE,DrawDependencyInputCP12.SOURCE})){
            while(c.moveToNext()){
                String name=c.getString(0);
                flags|=DrawDependencyInputCP12.TABLE.equals(name)?1:DrawDependencyInputCP12.SOURCE.equals(name)?2:4;
            }
        }
        retained=(flags&3)==3;
        // Only pre-CP12, stand-alone research projections lack all three objects.
        // An incomplete live database must fail closed, never switch readers.
        if(!retained&&flags!=0)throw new IllegalStateException("SCHEMA_PENDING:CP12_DRAW_ORIGINAL");
    }
    String query(String sql){
        return retained?sql.replace("FROM draws d ","FROM "+DrawDependencyInputCP12.SOURCE+" d ")
                .replace("JOIN draws d ","JOIN "+DrawDependencyInputCP12.SOURCE+" d "):sql;
    }
    Map<String,OriginalR24> page(SQLiteDatabase db,Collection<String> keys){
        return retained?DrawDependencyInputCP12.originalsR24(db,keys):Collections.emptyMap();
    }
    static boolean exact(String issue,long ordinal){
        if(!TargetIssueResolver.isValid(issue))return false;
        try{return ordinal==TargetIssueResolver.sequenceOrdinalSU1(issue);}
        catch(IllegalArgumentException invalid){return false;}
    }
    static String label(OriginalR24 d,long ordinal,int position,int number){
        return d!=null&&exact(d.issue,ordinal)&&number>0&&d.at(position)==number?d.hash:null;
    }
    boolean matches(SQLiteDatabase db,List<Object[]> expected,boolean compare){
        if(!retained)return true;
        List<String> keys=new ArrayList<>();
        for(Object[] row:expected)keys.add((String)row[2]);
        Map<String,OriginalR24> draws=page(db,keys);
        for(Object[] row:expected){
            String hash=label(draws.get((String)row[2]),(Long)row[1],(Integer)row[3],(Integer)row[9]);
            if(compare){if(hash==null||!hash.equals(row[11]))return false;}
            else row[11]=hash;
        }
        return true;
    }
}
