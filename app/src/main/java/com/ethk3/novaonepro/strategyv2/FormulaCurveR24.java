package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;

import java.util.Arrays;

/**
 * Observations of completed H_SELECT evaluations, including candidates lost
 * before the final halving round. Never a replay score, qualification input,
 * live freeze or settlement. One two-bit observation per scheduled row and
 * one immutable issue vector shared by every policy on the same interval.
 */
public final class FormulaCurveR24 {
    public static final String OWNER=FormulaExecutionR24.TABLE;
    public static final String SERIES="r24_formula_curve", INTERVAL="r24_formula_interval";
    public static final int GAP=0, PASS=1, MISS=2, HIT=3;
    static final int MAX_COUNT=65536, MAX_BYTES=1024*1024;
    private static final String VERSION="R24_SELECT_TAPE_1";

    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+INTERVAL+
                "(scope TEXT PRIMARY KEY NOT NULL,issues TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+SERIES+
                "(execution TEXT PRIMARY KEY NOT NULL,scope TEXT NOT NULL,n INTEGER NOT NULL,"+
                "outcomes BLOB NOT NULL,proof TEXT NOT NULL)");
        BoardTimelineR24.install(db);
        for(String table:new String[]{INTERVAL,SERIES}){
            String id=INTERVAL.equals(table)?"scope":"execution";
            String changed=INTERVAL.equals(table)?"x.issues<>NEW.issues":
                    "x.scope<>NEW.scope OR x.n<>NEW.n OR x.outcomes<>NEW.outcomes OR x.proof<>NEW.proof";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_seal BEFORE INSERT ON "+table+
                    " WHEN EXISTS(SELECT 1 FROM "+table+" x WHERE x."+id+"=NEW."+id+" AND ("+changed+
                    ")) BEGIN SELECT RAISE(ABORT,'R24_CURVE_CONFLICT'); END");
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_closed BEFORE UPDATE ON "+table+
                    " BEGIN SELECT RAISE(ABORT,'R24_CURVE_CLOSED'); END");
        }
    }
    private static void check(boolean value){
        if(!value)throw new IllegalArgumentException("R24_SELECT_CURVE_MISMATCH");
    }
    private static String scope(String dataset,String issues){
        return HashingSU1.fields(VERSION,dataset,issues);
    }
    private static String digest(String execution,String scope,int n,byte[] outcomes){
        return HashingSU1.fields(VERSION,execution,scope,Integer.toString(n),HashingSU1.bytes(outcomes));
    }
    private static String[] keys(String raw,int n,String first,String last){
        check(raw!=null&&raw.length()<=MAX_BYTES&&raw.length()>=2*n-1);
        String[] result=raw.split("\n",n+1);
        check(result.length==n&&result[0].equals(first)&&result[n-1].equals(last));
        for(int i=0;i<n;i++)check(!result[i].isEmpty()&&result[i].length()<=64
                &&(i==0||result[i-1].compareTo(result[i])<0));
        return result;
    }

    static final class Interval {
        final int from,to;
        final String dataset,scope,issues;
        Interval(EvalContextR27 ctx){
            dataset=ctx.data.datasetHash;
            from=ctx.split.selectFrom;
            to=ctx.split.selectTo;
            check(from==ctx.split.trainTo&&to<=ctx.split.holdoutFrom&&from>=0&&to<=ctx.data.size()
                    &&to>from&&to-from<=MAX_COUNT);
            StringBuilder b=new StringBuilder();
            for(int i=from;i<to;i++){
                if((i&127)==0)CooperativeContinuationR26.poll();
                String issue=ctx.data.issues[i];
                check(issue!=null&&!issue.isEmpty()&&issue.length()<=64&&issue.indexOf('\n')<0
                        &&(i==from||ctx.data.issues[i-1].compareTo(issue)<0));
                if(i!=from)b.append('\n');
                b.append(issue);
            }
            issues=b.toString();
            check(issues.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=MAX_BYTES);
            scope=scope(dataset,issues);
        }
        void append(ResearchWriteQueueR27.Batch batch){
            batch.add("INSERT OR IGNORE INTO "+INTERVAL+"(scope,issues) VALUES(?,?)",scope,issues);
        }
        void record(ResearchWriteQueueR27.Batch batch,FormulaExecutionR24.Record ref,
                    EvalContextR27 ctx,ReplayEvaluatorR27.Trace trace){
            check(dataset.equals(ref.dataset)&&dataset.equals(ctx.data.datasetHash)&&from==ctx.split.selectFrom
                    &&to==ctx.split.selectTo&&ref.first.equals(ctx.data.issues[from])&&ref.last.equals(ctx.data.issues[to-1]));
            int count=to-from;
            byte[] bits=pack(trace,from,to);
            Outcomes actual=new Outcomes(count,bits);
            actual.checkAgainst(ref);
            String proof=digest(ref.proof,scope,count,bits);
            batch.add("INSERT OR IGNORE INTO "+SERIES+"(execution,scope,n,outcomes,proof) VALUES(?,?,?,?,?)",
                    ref.proof,scope,count,bits,proof);
            if(trace.position==0)BoardTimelineR24.from(trace,from,to).append(batch,ref,proof);
        }
    }

    static byte[] pack(ReplayEvaluatorR27.Trace trace,int from,int to){
        check(from>=trace.from&&to<=trace.to&&to>from&&to-from<=MAX_COUNT);
        byte[] bits=new byte[(to-from+3)/4];
        for(int t=from;t<to;t++){
            if((t&127)==0)CooperativeContinuationR26.poll();
            int code;
            if(trace.skipped[t])code=GAP;
            else if(!trace.act[t])code=PASS;
            else{
                check(trace.hit[t]==0||trace.hit[t]==1);
                code=trace.hit[t]==1?HIT:MISS;
            }
            int row=t-from;
            bits[row/4]|=(byte)(code<<(2*(row%4)));
        }
        return bits;
    }

    static final class Outcomes {
        final byte[] bits;
        final int n,scored,acts,hits,worst;
        Outcomes(int n,byte[] bytes){
            check(n>0&&n<=MAX_COUNT&&bytes!=null&&bytes.length==(n+3)/4);
            if((n&3)!=0)check(((bytes[bytes.length-1]&255)>>(2*(n&3)))==0);
            this.n=n;bits=bytes;
            int valid=0,active=0,hit=0,loss=0,maximum=0;
            for(int i=0;i<n;i++){
                int state=code(i);
                if(state==GAP)continue;
                valid++;
                if(state==PASS)continue;
                active++;
                if(state==HIT){hit++;loss=0;}
                else maximum=Math.max(maximum,++loss);
            }
            scored=valid;acts=active;hits=hit;worst=maximum;
        }
        int code(int index){
            check(index>=0&&index<n);
            return (bits[index/4]>>((index%4)*2))&3;
        }
        void checkAgainst(FormulaExecutionR24.Record owner){
            check(owner.scored==scored&&owner.acts==acts&&owner.hits==hits);
        }
    }

    public final int train,fit,changed,scored,acts,hits,n,worst;
    public final String start,cut,first,last,execution;
    public final String stability;
    private final String[] issues;
    private final Outcomes outcomes;
    private String verifiedCurve;
    String outcomeProof(){return verifiedCurve;}
    private FormulaCurveR24(FormulaExecutionR24.Record ref,String[] issues,Outcomes outcomes){
        this.issues=issues;this.outcomes=outcomes;
        start=ref.start;cut=ref.cut;first=ref.first;last=ref.last;execution=ref.proof;
        train=ref.train;fit=ref.fit;changed=ref.changed;scored=ref.scored;acts=ref.acts;hits=ref.hits;
        n=outcomes==null?0:outcomes.n;worst=outcomes==null?-1:outcomes.worst;
        if(outcomes==null)stability="只有汇总，无法核对分窗表现";
        else{
            var pane=new WinEnvelopeR24();
            for(int i=0;i<n;i++){
                int result=state(i);
                if(result==HIT||result==MISS)pane.add(result==HIT);
            }
            stability=pane.progress(acts,hits);
        }
    }
    public boolean complete(){return outcomes!=null;}
    public String issue(int index){return issues[index];}
    public int state(int index){return outcomes.code(index);}
    public int before(String issue){
        if(issue.isEmpty())return n;
        int i=Arrays.binarySearch(issues,issue);
        check(i>=0);
        return i;
    }
    public boolean matches(long scheduled,long gap,long active,long correct,long longest){
        return scheduled>=gap&&gap>=0&&scheduled-gap==scored&&acts==active&&hits==correct
                &&(!complete()||scheduled==n&&longest==worst);
    }

    public static FormulaCurveR24 reopen(SQLiteDatabase db,CancellationSignal cancel,String policy,
            String dataset,long generation,boolean withSeries){
        FormulaExecutionR24.Record ref;
        try(Cursor c=db.rawQuery("SELECT "+FormulaExecutionR24.COLUMNS+" FROM "+OWNER+
                " WHERE policy=? AND dataset=? AND generation=?",
                new String[]{policy,dataset,Long.toString(generation)},cancel)){
            if(!c.moveToFirst()){
                // An execution exists for this policy but the current row
                // no longer identifies its dataset or generation.
                try(Cursor other=db.rawQuery("SELECT 1 FROM "+OWNER+" WHERE policy=? LIMIT 1",
                        new String[]{policy},cancel)){check(!other.moveToFirst());}
                return null;
            }
            try{ref=FormulaExecutionR24.Record.read(c);}
            catch(IllegalStateException|NullPointerException bad){
                throw new IllegalArgumentException("R24_CURVE_EXECUTION",bad);
            }
            check(policy.equals(ref.policy)&&dataset.equals(ref.dataset)&&generation==ref.generation&&!c.moveToNext());
        }
        if(!withSeries)return new FormulaCurveR24(ref,null,null);
        try(Cursor c=db.rawQuery("SELECT s.scope,s.n,CASE WHEN length(s.outcomes)<=16384 THEN s.outcomes END,"+
                "s.proof,CASE WHEN length(CAST(i.issues AS BLOB))<=1048576 THEN i.issues END FROM "+SERIES+
                " s LEFT JOIN "+INTERVAL+" i ON i.scope=s.scope WHERE s.execution=?",new String[]{ref.proof},cancel)){
            if(!c.moveToFirst())return new FormulaCurveR24(ref,null,null);
            check(c.getType(1)==Cursor.FIELD_TYPE_INTEGER&&c.getLong(1)==c.getInt(1)
                    &&c.getType(2)==Cursor.FIELD_TYPE_BLOB&&c.getType(4)==Cursor.FIELD_TYPE_STRING);
            String scope=c.getString(0),raw=c.getString(4);
            int count=c.getInt(1);
            byte[] bits=c.getBlob(2);
            check(scope(dataset,raw).equals(scope)&&digest(ref.proof,scope,count,bits).equals(c.getString(3)));
            Outcomes result=new Outcomes(count,bits);
            result.checkAgainst(ref);
            if(cancel!=null)cancel.throwIfCanceled();
            String[] issues=keys(raw,count,ref.first,ref.last);
            check(!c.moveToNext());
            var loaded=new FormulaCurveR24(ref,issues,result);
            loaded.verifiedCurve=digest(ref.proof,scope,count,bits);
            return loaded;
        }
    }
}
