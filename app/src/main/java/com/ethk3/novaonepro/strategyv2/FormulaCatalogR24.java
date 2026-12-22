package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/**
 * Point lookups across the full accepted R27 library, including retired
 * entries. Structural lineage survives an input roll. Action equivalence
 * is local to one probe role, exact dataset, interval and position.
 * Registration and the original evolution cursor commit together.
 */
public final class FormulaCatalogR24 {
    public static final String STEP="R24_FORMULA_CATALOG_1";
    public static final String INSTALL_STEP="R24_FORMULA_CATALOG_EXECUTION_4";
    static final String TABLE="r24_formula_catalog",MIGRATION="r24_formula_import";
    static final int PAGE=24;
    static final String FIELDS="policy,program,idea,strategy,structure,probe,actions,source,proof";
    static final String INSERT="INSERT INTO "+TABLE+"("+FIELDS+") VALUES(?,?,?,?,?,?,?,?,?)";
    private final SQLiteDatabase read;
    private final long boundary,corrections;
    private final Set<String> newIdeas=new HashSet<>(),newStrategies=new HashSet<>();
    public static void install(SQLiteDatabase db){
        FormulaExecutionR24.install(db);
        FormulaCurveR24.install(db);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(policy TEXT PRIMARY KEY,program TEXT NOT NULL,"
                +"idea TEXT NOT NULL,strategy TEXT NOT NULL,structure TEXT NOT NULL,probe TEXT NOT NULL,"
                +"actions TEXT NOT NULL,source TEXT NOT NULL,proof TEXT NOT NULL)");
        for(String col:new String[]{"program","idea","strategy","actions"})
            db.execSQL("CREATE INDEX IF NOT EXISTS r24_catalog_"+col+" ON "+TABLE+"("+col+")");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+MIGRATION+"(owner TEXT PRIMARY KEY,until_hash TEXT NOT NULL,"
                +"visited INTEGER NOT NULL,indexed INTEGER NOT NULL,closed INTEGER NOT NULL,proof TEXT NOT NULL)");
        SourceArchiveR24.install(db);
    }
    static final class Entry {
        final String policy,program,idea,strategy,structure,probe,actions,source,proof;
        Entry(PolicySpecR27 s,FormulaMechanismR24 kind,String scope,int[] signature){
            this(s.policyHash(),FormulaIdentityR341.programR24(s),kind.idea,kind.strategy,
                    FormulaIdentityR341.structure(s),scope,behavior(scope,s.position,signature),
                    signature==null?"LEGACY_EXECUTABLE_ONLY":"OBSERVED_PROBE");
        }
        private Entry(String h,String p,String i,String s,String shape,String scope,String a,String from){
            policy=h;program=p;idea=i;strategy=s;structure=shape;probe=scope;actions=a;source=from;
            proof=HashingSU1.fields(STEP,h,p,i,s,shape,scope,a,from);
        }
        static Entry read(Cursor c){
            Entry e=new Entry(c.getString(0),c.getString(1),c.getString(2),c.getString(3),
                    c.getString(4),c.getString(5),c.getString(6),c.getString(7));
            if(!e.proof.equals(c.getString(8)))throw new IllegalStateException("R24_CATALOG_CORRUPT");
            return e;
        }
        void append(ResearchWriteQueueR27.Batch b){
            b.add(INSERT,policy,program,idea,strategy,structure,probe,actions,source,proof);
        }
    }
    static String behavior(String scope,int position,int[] signature){
        if(signature==null||signature.length==0)return "";
        if(position==0){
            int last=-1;
            for(int k:signature){
                if(k<1000000||k>=1000000+BirthGateR27.PROBE*10000||k/10000<=last)
                    throw new IllegalArgumentException("R24_CATALOG_FIELD_ORDER");
                last=k/10000;
            }
        }
        if(scope==null||scope.isEmpty()||position<0||position>10)
            throw new IllegalArgumentException("R24_CATALOG_PROBE_SCOPE");
        // The original signature encodes actual period and selected digit,
        // unlike ranked probabilities on rows with no action.
        return HashingSU1.fields(STEP,scope,Integer.toString(position),Arrays.toString(signature));
    }
    private static long boundary(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT coalesce(max(rowid),0) FROM "+TABLE,null)){
            if(!c.moveToFirst())throw new IllegalStateException("R24_CATALOG_BOUNDARY");
            return c.getLong(0);
        }
    }
    static final class Progress {
        final String last,seal;
        final long visited,indexed;
        final boolean closed;
        Progress(String last,long visited,long indexed,boolean closed){
            this.last=last;this.visited=visited;this.indexed=indexed;this.closed=closed;
            seal=HashingSU1.fields(STEP,last,Long.toString(visited),Long.toString(indexed),Boolean.toString(closed));
        }
        static Progress read(SQLiteDatabase db){
            try(Cursor c=db.rawQuery("SELECT until_hash,visited,indexed,closed,proof FROM "+MIGRATION+" WHERE owner=?",new String[]{STEP})){
                if(!c.moveToFirst())return new Progress("",0,0,false);
                Progress p=new Progress(c.getString(0),c.getLong(1),c.getLong(2),c.getInt(3)!=0);
                if(!p.seal.equals(c.getString(4))||p.visited<p.indexed||p.indexed<0)
                    throw new IllegalStateException("R24_CATALOG_PROGRESS_CORRUPT");
                return p;
            }
        }
    }
    static final class Page {
        final ResearchWriteQueueR27.Batch batch;
        final Progress end;
        Page(ResearchWriteQueueR27.Batch b,Progress p){batch=b;end=p;}
    }
    private static List<String> old(SQLiteDatabase db,String last){
        List<String> values=new ArrayList<>();
        String query="SELECT policy_hash,state,CASE WHEN state='REJECTED' THEN '' ELSE spec_json END"
                +" FROM r27_policy WHERE policy_hash>? ORDER BY policy_hash LIMIT "+PAGE;
        try(Cursor c=db.rawQuery(query,new String[]{last})){
            while(c.moveToNext()){
                values.add(c.getString(0));values.add(c.getString(1));values.add(c.getString(2));
            }
        }
        return values;
    }
    // Single owner, before the first gate on upgrade. Canonicalization
    // never runs under a cursor, writer lock or Android transaction.
    static Page prepareImport(SQLiteDatabase db){
        Page rebound=SourceArchiveR24.prepare(db);
        if(rebound!=null)return rebound;
        Progress start=Progress.read(db);
        if(start.closed)return null;
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        List<String> source=old(db,start.last);
        String last=start.last;long count=start.indexed;
        for(int i=0;i<source.size();i+=3){
            CooperativeContinuationR26.poll();
            last=source.get(i);
            if("REJECTED".equals(source.get(i+1)))continue;
            PolicySpecR27 s=PolicySpecR27.parse(source.get(i+2));
            if(!last.equals(s.policyHash()))throw new IllegalStateException("R24_LEGACY_PROGRAM_MISMATCH");
            new Entry(s,new FormulaMechanismR24(s),"",null).append(b);count++;
        }
        Progress end=new Progress(last,start.visited+source.size()/3,count,source.size()<PAGE*3);
        b.add("INSERT OR REPLACE INTO "+MIGRATION+"(owner,until_hash,visited,indexed,closed,proof) VALUES(?,?,?,?,?,?)",
                STEP,end.last,end.visited,end.indexed,end.closed?1:0,end.seal);
        b.guardBefore(writer->{
            if(!start.seal.equals(Progress.read(writer).seal)||!source.equals(old(writer,start.last)))
                throw new ResearchStoreR30R1.StaleResearch();
            return 0;
        });
        return new Page(b,end);
    }
    FormulaCatalogR24(SQLiteDatabase db){
        read=db;boundary=boundary(db);corrections=SourceArchiveR24.adjusted(db);
        if(!Progress.read(db).closed)throw new IllegalStateException("R24_CATALOG_NOT_IMPORTED");
    }
    void protect(ResearchWriteQueueR27.Batch batch){
        batch.guardBefore(db->{
            if(boundary!=boundary(db)||corrections!=SourceArchiveR24.adjusted(db))throw new ResearchStoreR30R1.StaleResearch();
            return 0;
        });
    }
    private Entry prior(String field,String key){
        if(key.isEmpty())return null;
        if(corrections>0&&("strategy".equals(field)||"program".equals(field)))
            return SourceArchiveR24.find(read,field,key);
        try(Cursor c=read.rawQuery("SELECT "+FIELDS+" FROM "+TABLE+" WHERE "+field+"=? LIMIT 1",new String[]{key})){
            return c.moveToFirst()?Entry.read(c):null;
        }
    }
    String program(PolicySpecR27 s){
        Entry e=prior("program",FormulaIdentityR341.programR24(s));
        return e==null?null:e.policy;
    }
    String duplicate(String scope,int position,int[] signature){
        Entry e=prior("actions",behavior(scope,position,signature));
        return e==null?null:e.policy;
    }
    boolean firstIdea(Entry e){
        return !e.idea.isEmpty()&&newIdeas.add(e.idea)&&prior("idea",e.idea)==null;
    }
    boolean firstStrategy(Entry e){
        return !e.strategy.isEmpty()&&newStrategies.add(e.strategy)&&prior("strategy",e.strategy)==null;
    }
}
