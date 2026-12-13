package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.AtomReplayR27;
import java.util.*;

/** Each row receipt is committed with its ten staged samples and owning checkpoint.
 * Reopen by the new namespace only. Never reinterpret a pre-v6 physical cursor. */
public final class AtomInputStoreR24 {
    private AtomInputStoreR24(){}
    static final String INSERT="INSERT INTO r24_atom_input VALUES(?,?,?,?,?,?,?,?,?,?,?)";
    static final String BEGIN="INSERT INTO r24_atom_input_plan VALUES(?,?,?,?,?,?,?,?,?,?,?)";
    public static void install(SQLiteDatabase db){
        RankLedgerR24.install(db);
        db.execSQL("CREATE TABLE IF NOT EXISTS r24_atom_replacement(state_hash TEXT PRIMARY KEY,archived_owner TEXT NOT NULL,"
            +"invalid_namespace TEXT NOT NULL,invalid_pin TEXT NOT NULL,replacement_pin TEXT NOT NULL,"
            +"replacement_revision INTEGER NOT NULL,archived_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS r24_atom_input_plan(namespace TEXT PRIMARY KEY,raw_hash TEXT NOT NULL,"
            +"plan_hash TEXT NOT NULL,as_of INTEGER NOT NULL,source_revision INTEGER NOT NULL,manifest TEXT NOT NULL,"
            +"train_rows INTEGER NOT NULL,select_rows INTEGER NOT NULL,train_cutoff INTEGER NOT NULL,"
            +"select_cutoff INTEGER NOT NULL,short_or_late INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS r24_atom_input(namespace TEXT NOT NULL,dense INTEGER NOT NULL,"
            +"source_row INTEGER NOT NULL,issue TEXT NOT NULL,role TEXT NOT NULL,depth INTEGER NOT NULL,"
            +"cutoff INTEGER NOT NULL,history_hash TEXT NOT NULL,clock_sha TEXT NOT NULL,"
            +"ten_hashes TEXT NOT NULL CHECK(length(ten_hashes)=640),receipt TEXT NOT NULL,"
            +"PRIMARY KEY(namespace,dense),UNIQUE(namespace,source_row),UNIQUE(namespace,issue))");
        for(String table:new String[]{"r24_atom_input","r24_atom_input_plan"}){
            for(String command:new String[]{"UPDATE","DELETE"})
                db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_no_"+command+" BEFORE "+command+" ON "+table+
                    " BEGIN SELECT RAISE(ABORT,'R24_ATOM_IMMUTABLE'); END");
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_no_replace BEFORE INSERT ON "+table+" WHEN EXISTS"
                +"(SELECT 1 FROM "+table+" WHERE namespace=NEW.namespace"+
                (table.endsWith("_plan")?"":" AND (dense=NEW.dense OR source_row=NEW.source_row OR issue=NEW.issue)")+
                ") BEGIN SELECT RAISE(ABORT,'R24_ATOM_DUPLICATE'); END");
        }
    }
    static boolean admitted(SQLiteDatabase db,AtomNetSessionR30 s){
        return admitted(db,s.originalDataset,s.sourceRevision,s.planAt);
    }
    private static boolean admitted(SQLiteDatabase db,String dataset,long revision,long at){
        if(!SchemaR27.liveSourceTriggersValid(db))return false;
        try(Cursor c=db.rawQuery("SELECT source_revision,recorded_at FROM r30r1_analysis_run WHERE "
                +"dataset_hash=? AND status='INPUT_DATASET_PINNED' ORDER BY source_revision DESC LIMIT 1",
                new String[]{dataset})){
            if(!c.moveToFirst()||c.getLong(0)!=revision||at>0&&c.getLong(1)!=at)return false;
        }
        return !ResearchInputPinR30R1.invalid(db,dataset);
    }
    static void guard(ResearchWriteQueueR27.Batch b,AtomNetSessionR30 s){
        String dataset=s.originalDataset;
        long revision=s.sourceRevision,at=s.planAt;
        b.guardBefore(tx->admitted(tx,dataset,revision,at)?0:-1);
    }
    static ResearchWriteQueueR27.Batch invalidate(AtomNetSessionR30 s,String expected,String replacement,long revision){
        String archived=AtomNetSessionR30.OWNER+"_INVALIDATED_"+HashingSU1.sha(expected);
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        b.guardBefore(tx->expected.equals(AtomNetPublicationR31.currentStateHash(tx))&&
                ResearchInputPinR30R1.currentSourceState(tx,s.originalDataset)==ResearchInputPinR30R1.LoadState.SOURCE_INVALIDATED
                &&admitted(tx,replacement,revision,-1)?0:-1);
        b.add("UPDATE r29_model_checkpoint SET owner=? WHERE owner=? AND state_hash=? AND dataset_hash=?",
                archived,AtomNetSessionR30.OWNER,expected,s.datasetHash);
        b.add("INSERT INTO r24_atom_replacement VALUES(?,?,?,?,?,?,?)",expected,archived,s.datasetHash,
                s.originalDataset,replacement,revision,System.currentTimeMillis());
        b.guardAfter(tx->{
            try(Cursor c=tx.rawQuery("SELECT state_hash FROM r29_model_checkpoint WHERE owner=?",new String[]{archived})){
                return c.moveToFirst()&&expected.equals(c.getString(0))&&AtomNetPublicationR31.currentStateHash(tx).isEmpty()?0:-1;
            }
        });
        return b;
    }
    static void begin(ResearchWriteQueueR27.Batch b,AtomInputPlanR23 p,AtomNetSessionR30 state,long now){
        state.requirePlanR24(p);
        b.add(BEGIN,state.datasetHash,p.source,p.planHash,p.asOf,state.sourceRevision,AtomInputPlanR23.MANIFEST,
                p.trainRows,p.selectRows,p.trainBoundary,p.boundary,p.shortOrLate);
        AtomNetStoreR30.dataset(b,state.datasetHash,p.payload(),now);
    }
    static String rawHash(SQLiteDatabase db,String namespace){
        try(Cursor c=db.rawQuery("SELECT raw_hash FROM r24_atom_input_plan WHERE namespace=?",new String[]{namespace})){
            if(!c.moveToFirst())throw new IllegalStateException("R24_ATOM_PLAN_MISSING");
            return HashingSU1.sha(c.getString(0));
        }
    }
    static AtomInputPlanR23 reopen(SQLiteDatabase db,ReplayDatasetR27 data,AtomNetSessionR30 s){
        AtomInputPlanR23 p=AtomInputPlanR23.prepare(data,s.planAt);
        s.requirePlanR24(p);
        try(Cursor c=db.rawQuery("SELECT raw_hash,plan_hash,as_of,source_revision,manifest,train_rows,select_rows,"
                +"train_cutoff,select_cutoff,short_or_late FROM r24_atom_input_plan WHERE namespace=?",new String[]{s.datasetHash})){
            if(!c.moveToFirst()||!p.source.equals(c.getString(0))||!p.planHash.equals(c.getString(1))
                    ||p.asOf!=c.getLong(2)||s.sourceRevision!=c.getLong(3)||!s.featureManifest.equals(c.getString(4))
                    ||p.trainRows!=c.getInt(5)||p.selectRows!=c.getInt(6)||p.trainBoundary!=c.getLong(7)
                    ||p.boundary!=c.getLong(8)||p.shortOrLate!=c.getInt(9))
                throw new IllegalStateException("R24_ATOM_PLAN_READBACK");
        }
        try(Cursor c=db.rawQuery("SELECT count(*),min(dense),max(dense) FROM r24_atom_input WHERE namespace=?",
                new String[]{s.datasetHash})){
            if(!c.moveToFirst()||s.cachePeriod!=c.getInt(0)||s.cachePeriod>0&&(c.getInt(1)!=0||c.getInt(2)!=s.cachePeriod-1))
                throw new IllegalStateException("R24_ATOM_INCOMPLETE_INDEX");
        }
        return p;
    }
    static int append(ResearchWriteQueueR27.Batch b,AtomInputPlanR23 plan,AtomNetSessionR30 s){
        s.requirePlanR24(plan);
        int d=s.cachePeriod;
        AtomReplayR27.VisibleFrame visible=plan.frame(d);
        AtomReplayR27.Frame frame=visible.frame;
        StringBuilder hashes=new StringBuilder(640);
        for(int i=0;i<10;i++){
            if(frame.values[i]==null||frame.position[i]!=i+1||frame.periodRow[i]!=plan.depth(d))
                throw new IllegalStateException("R24_ATOM_BAD_POSITION");
            double[] x=AtomNetR27.positionedInput(AtomReplayR27.features(frame.values[i],frame.present[i],true),i+1);
            AtomNetStoreR30.sample(b,s.datasetHash,d*10+i,plan.issue(d),i+1,x,frame.hit[i],frame.actual[i]-1);
            hashes.append(AtomNetPublicationR31.sampleHash(b.ops.get(b.ops.size()-1).args));
        }
        String clock=plan.clock(d),values=hashes.toString();
        String proof=plan.receipt(s.datasetHash,d,visible.historyHash,clock,values);
        b.add(INSERT,s.datasetHash,d,plan.sourceRow(d),plan.issue(d),plan.role(d),plan.depth(d),plan.cutoff(d),
                visible.historyHash,clock,values,proof);
        return 10;
    }

    /** A 64-sample page is verified by one bounded query, including archived samples. */
    static Map<Integer,String> hashes(SQLiteDatabase db,AtomNetSessionR30 state,AtomInputPlanR23 p,Collection<Integer> indices){
        state.requirePlanR24(p);
        Set<Integer> rows=new LinkedHashSet<>();
        for(int i:indices)rows.add(i/10);
        Map<Integer,String> expected=new HashMap<>();
        if(rows.isEmpty())return expected;
        String[] args=new String[rows.size()+1];args[0]=state.datasetHash;
        StringBuilder sql=new StringBuilder("SELECT dense,source_row,issue,role,depth,cutoff,history_hash,clock_sha,ten_hashes,receipt"
                +" FROM r24_atom_input WHERE namespace=? AND dense IN (");
        int a=1;
        for(int d:rows){if(a>1)sql.append(',');sql.append('?');args[a++]=""+d;}
        try(Cursor c=db.rawQuery(sql.append(')').toString(),args)){
            while(c.moveToNext()){
                int d=c.getInt(0);
                String history=c.getString(6),clock=c.getString(7),hashes=c.getString(8);
                if(!rows.contains(d)||d>=state.cachePeriod||p.sourceRow(d)!=c.getInt(1)||!p.issue(d).equals(c.getString(2))
                        ||!p.role(d).equals(c.getString(3))||p.depth(d)!=c.getInt(4)||p.cutoff(d)!=c.getLong(5)
                        ||hashes.length()!=640||!p.receipt(state.datasetHash,d,history,clock,hashes).equals(c.getString(9))
                        ||expected.put(d,hashes)!=null)
                    throw new IllegalStateException("R24_ATOM_INPUT_TORN");
            }
        }
        if(expected.size()!=rows.size())throw new IllegalStateException("R24_ATOM_INPUT_MISSING");
        return expected;
    }
    static void verify(AtomInputPlanR23 plan,Map<Integer,String> rows,int i,String issue,String payload){
        String all=rows.get(i/10);
        if(!plan.issue(i/10).equals(issue)||all==null||payload==null||payload.length()!=64
                ||!all.regionMatches(i%10*64,payload,0,64))
            throw new IllegalStateException("R24_ATOM_POSITION_MISMATCH");
    }
}
