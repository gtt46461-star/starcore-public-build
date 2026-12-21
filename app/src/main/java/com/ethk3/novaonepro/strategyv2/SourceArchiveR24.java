package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.FormulaCatalogR24.*;

/**
 * Correct the lookup keys of pre-binding catalog entries without
 * rewriting their programs, actions, historical receipts or policy IDs.
 * Freeze the old high-water mark once. New rows are already bound.
 */
final class SourceArchiveR24 {
    static final String MAP="r24_bound_formula",STATE="r24_bound_formula_scan";
    private static final String OWNER="R24_TARGET_BINDING_1";
    private static final String WRITE="INSERT OR REPLACE INTO "+STATE+
            "(owner,upper_id,through_id,corrected,proof) VALUES(?,?,?,?,?)";
    private static final class Scan {
        final long upper,through,count;
        final String seal;
        Scan(long top,long last,long changed){
            if(changed<0||changed>last||last>top)throw new IllegalStateException("R24_SCOPE_BOUNDS");
            upper=top;through=last;count=changed;
            seal=HashingSU1.fields(OWNER,""+upper,""+through,""+count);
        }
        Object[] values(){return new Object[]{OWNER,upper,through,count,seal};}
        boolean done(){return upper==through;}
    }
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+MAP+"(policy TEXT PRIMARY KEY,program TEXT NOT NULL,"+
                "strategy TEXT NOT NULL,proof TEXT NOT NULL)");
        for(String k:new String[]{"program","strategy"})
            db.execSQL("CREATE INDEX IF NOT EXISTS "+MAP+"_"+k+" ON "+MAP+"("+k+")");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+STATE+"(owner TEXT PRIMARY KEY,upper_id INTEGER NOT NULL,"+
                "through_id INTEGER NOT NULL,corrected INTEGER NOT NULL,proof TEXT NOT NULL)");
        long top;
        try(var c=db.rawQuery("SELECT coalesce(max(rowid),0) FROM "+TABLE,null)){
            if(!c.moveToFirst())throw new IllegalStateException("R24_SCOPE_INPUT");
            top=c.getLong(0);
        }
        db.execSQL(WRITE.replace("OR REPLACE","OR IGNORE"),new Scan(top,0,0).values());
        scan(db);
    }
    private static Scan scan(SQLiteDatabase db){
        try(var c=db.rawQuery("SELECT upper_id,through_id,corrected,proof FROM "+STATE+" WHERE owner=?",new String[]{OWNER})){
            if(!c.moveToFirst())throw new IllegalStateException("R24_SCOPE_STATE");
            var s=new Scan(c.getLong(0),c.getLong(1),c.getLong(2));
            if(!s.seal.equals(c.getString(3)))throw new IllegalStateException("R24_SCOPE_PROOF");
            return s;
        }
    }
    static boolean ready(SQLiteDatabase db){return scan(db).done();}
    static long adjusted(SQLiteDatabase db){
        Scan s=scan(db);
        if(!s.done())throw new IllegalStateException("R24_SCOPE_PENDING");
        return s.count;
    }
    private static final class Original {
        final Entry entry;
        final String json;
        final long row;
        Original(Cursor c){
            entry=Entry.read(c);row=c.getLong(9);json=c.getString(10);
            if(json==null)throw new IllegalStateException("R24_SCOPE_BODY");
        }
    }
    private static List<Original> read(SQLiteDatabase db,Scan s){
        String sql="SELECT f."+FIELDS.replace(",",",f.")+",f.rowid,"+
                "CASE WHEN length(CAST(p.spec_json AS BLOB)) BETWEEN 2 AND 65536 THEN p.spec_json END"+
                " FROM "+TABLE+" f LEFT JOIN r27_policy p ON p.policy_hash=f.policy"+
                " WHERE f.rowid>? AND f.rowid<=? ORDER BY f.rowid LIMIT "+PAGE;
        List<Original> rows=new ArrayList<>();
        try(var c=db.rawQuery(sql,new String[]{""+s.through,""+s.upper})){
            while(c.moveToNext())rows.add(new Original(c));
        }
        return rows;
    }
    static boolean matches(PolicySpecR27 p,Entry e,FormulaMechanismR24 kind){
        if(!p.policyHash().equals(e.policy)||!FormulaIdentityR341.structure(p).equals(e.structure)
                ||!kind.idea.equals(e.idea))return false;
        if(kind.strategy.equals(e.strategy)&&e.program.equals(FormulaIdentityR341.programR24(p)))return true;
        return FormulaMechanismR24.replay(p,FormulaMechanismR24.KEY).strategy.equals(e.strategy)
                &&e.program.equals(FormulaIdentityR341.originalProgramR24(p));
    }
    private static String proof(String origin,String program,String strategy){
        return HashingSU1.fields(OWNER,origin,program,strategy);
    }
    static Page prepare(SQLiteDatabase db){
        Scan start=scan(db);
        if(start.done())return null;
        var batch=new ResearchWriteQueueR27.Batch();
        var rows=read(db,start);
        long last=start.through,n=start.count;
        // The full AST is parsed with neither a cursor nor writer lock.
        for(Original source:rows){
            CooperativeContinuationR26.poll();
            var p=PolicySpecR27.parse(source.json);
            var kind=new FormulaMechanismR24(p);
            var e=source.entry;
            if(!matches(p,e,kind))throw new IllegalStateException("R24_SCOPE_REBOUND");
            String key=FormulaIdentityR341.programR24(p);
            last=source.row;
            if(key.equals(e.program)&&kind.strategy.equals(e.strategy))continue;
            batch.add("INSERT INTO "+MAP+"(policy,program,strategy,proof) VALUES(?,?,?,?)",
                    e.policy,key,kind.strategy,proof(e.proof,key,kind.strategy));
            n++;
        }
        if(last<=start.through||rows.size()<PAGE&&last!=start.upper)
            throw new IllegalStateException("R24_SCOPE_LOST_INPUT");
        Scan end=new Scan(start.upper,last,n);
        batch.add(WRITE,end.values());
        batch.guardBefore(writer->{
            if(!scan(writer).seal.equals(start.seal))throw new ResearchStoreR30R1.StaleResearch();
            var check=read(writer,start);
            if(rows.size()!=check.size())throw new ResearchStoreR30R1.StaleResearch();
            for(int i=0;i<rows.size();i++){
                var a=rows.get(i);var b=check.get(i);
                if(a.row!=b.row||!a.entry.proof.equals(b.entry.proof)||!a.json.equals(b.json))
                    throw new ResearchStoreR30R1.StaleResearch();
            }
            return 0;
        });
        return new Page(batch,new Progress(OWNER+"."+end.seal,last,n,end.done()));
    }
    static Entry find(SQLiteDatabase db,String field,String value){
        if(!"strategy".equals(field)&&!"program".equals(field))throw new IllegalArgumentException("R24_SCOPE_INDEX");
        // Suppress the stale key even when it alone would match.
        String src="f."+FIELDS.replace(",",",f.");
        String sql="SELECT "+src+" FROM "+TABLE+" f WHERE f."+field+"=? AND NOT EXISTS"+
                "(SELECT 1 FROM "+MAP+" b WHERE b.policy=f.policy) LIMIT 1";
        try(var c=db.rawQuery(sql,new String[]{value})){
            if(c.moveToFirst())return Entry.read(c);
        }
        sql="SELECT "+src+",b.program,b.strategy,b.proof FROM "+MAP+" b JOIN "+TABLE+
                " f ON f.policy=b.policy WHERE b."+field+"=? LIMIT 1";
        try(var c=db.rawQuery(sql,new String[]{value})){
            if(!c.moveToFirst())return null;
            var e=Entry.read(c);
            if(!proof(e.proof,c.getString(9),c.getString(10)).equals(c.getString(11)))
                throw new IllegalStateException("R24_SCOPE_ALIAS_PROOF");
            return e;
        }
    }
    private SourceArchiveR24(){}
}
