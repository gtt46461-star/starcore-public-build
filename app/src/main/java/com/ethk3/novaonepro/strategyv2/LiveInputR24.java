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
    String settleQuery(String sql){
        return !retained?sql:query(sql).replace("f.hit IN(-1,-2)",
                "f.hit IN(-1,-2) AND NOT EXISTS(SELECT 1 FROM "+FreezeReturnR24.RESULT+
                " v WHERE v.policy_hash=f.policy_hash AND v.target_ordinal=f.target_ordinal)");
    }
    boolean matches(SQLiteDatabase db,List<Object[]> expected,boolean compare,long now){
        if(!retained)return true;
        List<String> keys=new ArrayList<>();
        List<FreezeReturnR24.Key> ids=new ArrayList<>();
        for(Object[] row:expected){
            keys.add((String)row[2]);
            ids.add(new FreezeReturnR24.Key((String)row[0],(Long)row[1]));
        }
        Map<String,OriginalR24> draws=page(db,keys);
        var facts=FreezeReturnR24.facts(db,ids);
        var owners=new BoardOriginalR24.Owners(db);
        for(int i=0;i<expected.size();i++){
            Object[] row=expected.get(i);
            OriginalR24 d=draws.get(keys.get(i));
            FreezeReturnR24.Fact f=facts.get(ids.get(i).key());
            if(d==null||f==null||f.verdict!=null||d.at((Integer)row[3])!=(Integer)row[9]
                    ||!d.issue.equals(f.f.issue)||!owners.accepts(f.f)||f.f.hit!=(Integer)row[10]||f.f.settled!=0){
                if(compare)return false;
                continue;
            }
            if(compare){
                FreezeReturnR24.Verdict previous=(FreezeReturnR24.Verdict)row[12];
                if(previous==null||!new FreezeReturnR24.Verdict(f,d,previous.settled).seal.equals(previous.seal))return false;
            }else{
                row[11]=d.hash;row[12]=new FreezeReturnR24.Verdict(f,d,now);row[13]=f;
            }
        }
        return true;
    }
}
