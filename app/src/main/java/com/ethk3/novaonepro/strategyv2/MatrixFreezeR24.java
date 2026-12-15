package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.io.IOException;
import java.util.*;

/** Frozen checkpoint association for F15. Only the existing SU2 decision owner
 * writes a binding. A later settlement may evaluate it, never choose a new one. */
final class MatrixFreezeR24 {
    private MatrixFreezeR24(){}
    static final String ORIGIN="su2_matrix_origin_r24",FREEZE="su2_matrix_freeze_r24";
    private static final String SOURCE=BuildConfig.SOURCE_COMMIT_R26;
    private static final String[] DDL={
        "CREATE TABLE IF NOT EXISTS "+ORIGIN+"(genome_key TEXT NOT NULL,checkpoint_sequence INTEGER NOT NULL,"
        +"matrix_hash TEXT NOT NULL CHECK(length(matrix_hash)=64),source_commit TEXT NOT NULL CHECK(length(source_commit)=40),"
        +"abi TEXT NOT NULL,progress_hash TEXT NOT NULL CHECK(length(progress_hash)=64),through_ordinal INTEGER NOT NULL,"
        +"available_at INTEGER,PRIMARY KEY(genome_key,checkpoint_sequence),CHECK(through_ordinal>=checkpoint_sequence)) WITHOUT ROWID",
        "CREATE TABLE IF NOT EXISTS "+FREEZE+"(genome_key TEXT NOT NULL,sequence_ordinal INTEGER NOT NULL,"
        +"checkpoint_sequence INTEGER NOT NULL,matrix_hash TEXT NOT NULL CHECK(length(matrix_hash)=64),"
        +"frozen_at INTEGER NOT NULL,target_open_time INTEGER NOT NULL,position INTEGER NOT NULL,number_mask INTEGER NOT NULL,"
        +"available_at INTEGER NOT NULL,consumer_source TEXT NOT NULL,hit INTEGER,settled_at INTEGER,consumed_at INTEGER,"
        +"effect TEXT,support_hash TEXT,proof_hash TEXT,PRIMARY KEY(genome_key,sequence_ordinal),"
        +"CHECK(checkpoint_sequence<sequence_ordinal AND position BETWEEN 1 AND 10 AND number_mask BETWEEN 7 AND 896),"
        +"CHECK(available_at>0 AND available_at<=frozen_at AND frozen_at<target_open_time),"
        +"CHECK((proof_hash IS NULL AND hit IS NULL AND settled_at IS NULL AND consumed_at IS NULL AND effect IS NULL AND support_hash IS NULL)"
        +" OR (hit IS NOT NULL AND hit IN (0,1) AND settled_at IS NOT NULL AND settled_at>=target_open_time "
        +" AND consumed_at IS NOT NULL AND consumed_at>=settled_at AND effect IS NOT NULL AND support_hash IS NOT NULL "
        +" AND length(support_hash)=64 AND proof_hash IS NOT NULL AND length(proof_hash)=64))) WITHOUT ROWID",
        "CREATE INDEX IF NOT EXISTS su2_matrix_wait_r24 ON "+FREEZE+"(genome_key,checkpoint_sequence,sequence_ordinal) WHERE proof_hash IS NULL",
        "CREATE TRIGGER IF NOT EXISTS su2_matrix_origin_fixed_r24 BEFORE UPDATE ON "+ORIGIN
        +" WHEN OLD.genome_key IS NOT NEW.genome_key OR OLD.checkpoint_sequence IS NOT NEW.checkpoint_sequence "
        +" OR OLD.matrix_hash IS NOT NEW.matrix_hash OR OLD.source_commit IS NOT NEW.source_commit OR OLD.abi IS NOT NEW.abi "
        +" OR OLD.through_ordinal>NEW.through_ordinal OR (OLD.available_at IS NOT NULL AND OLD.available_at IS NOT NEW.available_at)"
        +" BEGIN SELECT RAISE(ABORT,'SU2_ORIGIN_IMMUTABLE'); END",
        "CREATE TRIGGER IF NOT EXISTS su2_matrix_freeze_fixed_r24 BEFORE UPDATE ON "+FREEZE
        +" WHEN OLD.proof_hash IS NOT NULL OR NEW.proof_hash IS NULL OR OLD.genome_key IS NOT NEW.genome_key "
        +" OR OLD.sequence_ordinal IS NOT NEW.sequence_ordinal OR OLD.checkpoint_sequence IS NOT NEW.checkpoint_sequence "
        +" OR OLD.matrix_hash IS NOT NEW.matrix_hash OR OLD.frozen_at IS NOT NEW.frozen_at OR OLD.target_open_time IS NOT NEW.target_open_time "
        +" OR OLD.position IS NOT NEW.position OR OLD.number_mask IS NOT NEW.number_mask OR OLD.available_at IS NOT NEW.available_at "
        +" OR OLD.consumer_source IS NOT NEW.consumer_source BEGIN SELECT RAISE(ABORT,'SU2_FREEZE_IMMUTABLE'); END"
    };
    static void ensure(SQLiteDatabase db){
        if(!db.inTransaction())throw new IllegalStateException("SU2_SCHEMA_WRITER_TRANSACTION");
        for(String sql:DDL)db.execSQL(sql);
    }
    static boolean ready(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE "
                +"(type='table' AND name IN ('"+ORIGIN+"','"+FREEZE+"')) "
                +"OR (type='index' AND name='su2_matrix_wait_r24') "
                +"OR (type='trigger' AND name IN ('su2_matrix_origin_fixed_r24','su2_matrix_freeze_fixed_r24'))",null)){
            return c.moveToFirst()&&c.getInt(0)==DDL.length;
        }
    }
    static String progress(String digest,long graded,byte[] state,String stats,long consumed){
        return HashingSU1.fields("R24_SU2_PROGRESS",digest,Long.toString(graded),HashingSU1.bytes(state),stats,Long.toString(consumed));
    }
    static void project(SQLiteDatabase db,ModelPublicationR31.Plan plan){
        String page=ModelPublicationR31.select(plan,"MATRIX","c0,c1,c2,c3,c4,c12,c13,c14,c15");
        // c12..15 belong to the same checked publication manifest as c0..4.
        // An older or conflicting INSERT OR IGNORE may never take a fresh identity.
        db.execSQL("INSERT OR IGNORE INTO "+ORIGIN+" SELECT p.c0,p.c1,p.c12,p.c13,p.c14,p.c15,p.c1,NULL FROM ("+page+") p "
                +"JOIN su2_matrix_snapshot s ON s.genome_key=p.c0 AND s.checkpoint_sequence=p.c1 "
                +"AND s.graded_through=p.c1 AND s.input_through_ordinal=p.c1 AND s.snapshot_json=p.c2 "
                +"AND s.factors_blob=p.c3 AND s.reason_state=p.c4 AND s.stats_json='{}' AND s.consumed_actions=0 "
                +"WHERE p.c12 IS NOT NULL AND s.available_at IS NULL");
    }
    static void record(SQLiteDatabase db,String key,long seq,MatrixSnapshotSU2.Data data){
        if(!data.json.contains("\""+MatrixEvidenceSU2R24.KEY+"\""))return;
        MatrixEvidenceSU2R24.Product p=MatrixEvidenceSU2R24.initial(key,seq,data);
        db.execSQL("INSERT OR IGNORE INTO "+ORIGIN+" SELECT genome_key,checkpoint_sequence,?,?,?,?,graded_through,NULL"
                +" FROM su2_matrix_snapshot WHERE genome_key=? AND checkpoint_sequence=? AND snapshot_json=? "
                +"AND factors_blob=? AND reason_state=? AND available_at IS NULL AND consumed_actions=0",
                new Object[]{p.digest,p.source,p.abi,progress(p.digest,seq,data.stream,"{}",0),key,seq,data.json,data.factors,data.stream});
    }
    static void available(SQLiteDatabase db,String key,long seq,long now){
        if(!db.inTransaction()||now<=0)throw new IllegalStateException("SU2_AVAILABILITY_WRITER");
        db.execSQL("UPDATE su2_matrix_snapshot SET available_at=? WHERE genome_key=? AND checkpoint_sequence=? "
                +"AND available_at IS NULL AND updated_at<=? AND input_through_ordinal=checkpoint_sequence",new Object[]{now,key,seq,now});
        db.execSQL("UPDATE "+ORIGIN+" SET available_at=? WHERE genome_key=? AND checkpoint_sequence=? "
                +"AND available_at IS NULL AND EXISTS(SELECT 1 FROM su2_matrix_snapshot WHERE genome_key=? AND checkpoint_sequence=? AND available_at=?)",
                new Object[]{now,key,seq,key,seq,now});
    }
    /** Immediately after INSERT OR IGNORE. A duplicate action, even the same one,
     * must not gain an association which did not exist when it originally froze. */
    static void bindNewDecision(SQLiteDatabase db,String key,long seq,long frozenAt){
        db.execSQL("INSERT INTO "+FREEZE+"(genome_key,sequence_ordinal,checkpoint_sequence,matrix_hash,frozen_at,"
                +"target_open_time,position,number_mask,available_at,consumer_source) "
                +"SELECT d.genome_key,d.sequence_ordinal,s.checkpoint_sequence,o.matrix_hash,d.frozen_at,d.target_open_time,"
                +"d.position,d.number_mask,o.available_at,? FROM su2_live_decision d "
                +"JOIN su2_matrix_snapshot s ON s.genome_key=d.genome_key JOIN "+ORIGIN+" o ON o.genome_key=s.genome_key "
                +"AND o.checkpoint_sequence=s.checkpoint_sequence AND o.available_at=s.available_at "
                +"AND s.input_through_ordinal=s.checkpoint_sequence AND s.graded_through=o.through_ordinal "
                +"WHERE changes()=1 AND d.genome_key=? AND d.sequence_ordinal=? AND d.frozen_at=? AND d.act=1 "
                +"AND d.hit IS NULL AND d.settled_at IS NULL AND s.graded_through<d.sequence_ordinal "
                +"AND o.available_at<=d.frozen_at AND o.available_at>0 AND o.abi=? "
                +"AND s.checkpoint_sequence=(SELECT max(x.checkpoint_sequence) FROM su2_matrix_snapshot x "
                +"WHERE x.genome_key=d.genome_key AND x.checkpoint_sequence<d.sequence_ordinal AND x.available_at<=d.frozen_at)",
                new Object[]{SOURCE,key,seq,frozenAt,FrozenConfirmationR30.currentSemantics()});
    }
    static final String KEEP_PENDING=" AND NOT EXISTS(SELECT 1 FROM "+FREEZE+" f WHERE f.genome_key=su2_matrix_snapshot.genome_key "
            +"AND f.checkpoint_sequence=su2_matrix_snapshot.checkpoint_sequence AND f.proof_hash IS NULL)";
    private static void require(boolean ok,String reason){
        if(!ok)throw new IllegalArgumentException("R24_SU2_"+reason);
    }
    static final class Snapshot {
        final String key,json,stats,progress;
        final long sequence,graded,available,consumed;
        final MatrixEvidenceSU2R24.Product product;
        Snapshot(SQLiteDatabase db,Cursor c)throws IOException{
            key=c.getString(0);sequence=c.getLong(1);graded=c.getLong(2);available=c.getLong(3);
            consumed=c.getLong(4);stats=c.getString(5);progress=c.getString(6);
            json=ModelPublicationR31.resolveText(db,c.getString(7));
            byte[] factors=ModelPublicationR31.resolve(db,c.getBlob(8)),state=ModelPublicationR31.resolve(db,c.getBlob(9));
            require(sequence>0&&available>0&&graded>=sequence&&consumed>=0&&consumed<=graded-sequence,"CURSOR");
            product=MatrixEvidenceSU2R24.open(key,sequence,json,factors,state,graded);
            require(product.digest.equals(c.getString(10))&&product.source.equals(c.getString(11))
                    &&product.abi.equals(c.getString(12)),"ORIGIN");
            require(progress(product.digest,graded,state,stats,consumed).equals(progress),"STATE_DIGEST");
        }
    }
    static Snapshot load(SQLiteDatabase db,String key,long sequence)throws IOException{
        try(Cursor c=db.rawQuery("SELECT s.genome_key,s.checkpoint_sequence,s.graded_through,s.available_at,"
                +"s.consumed_actions,s.stats_json,o.progress_hash,s.snapshot_json,s.factors_blob,s.reason_state,"
                +"o.matrix_hash,o.source_commit,o.abi FROM su2_matrix_snapshot s JOIN "+ORIGIN+" o "
                +"ON o.genome_key=s.genome_key AND s.checkpoint_sequence=o.checkpoint_sequence "
                +"AND o.through_ordinal=s.graded_through AND o.available_at=s.available_at "
                +"WHERE s.genome_key=? AND s.checkpoint_sequence=? AND s.input_through_ordinal=s.checkpoint_sequence",
                new String[]{key,String.valueOf(sequence)})){
            return c.moveToFirst()?new Snapshot(db,c):null;
        }
    }
    static final class Action {
        final long sequence,frozen,open,available,settled;
        final int position,mask,hit;
        final String source;
        String effect,support;
        boolean hasSupportR24;
        Action(Cursor c,long available){
            sequence=c.getLong(0);position=c.getInt(1);mask=c.getInt(2);frozen=c.getLong(3);open=c.getLong(4);
            this.available=available;source=c.getString(5);
            require(c.getInt(8)==1&&c.getLong(9)==available&&available<=frozen&&frozen<open,"DECISION_SUBSTITUTION");
            require(Integer.bitCount(mask)==3&&(mask&~1023)==0&&position>=1&&position<=10,"DECISION_SHAPE");
            hit=c.isNull(6)?-1:c.getInt(6);settled=c.isNull(7)?-1:c.getLong(7);
            require((hit==-1&&settled==-1)||((hit==0||hit==1)&&settled>=open),"SETTLEMENT_CLOCK");
        }
        void measure(Snapshot base,int[] original,Map<String,long[]> stats){
            require(hit==((mask>>(original[position-1]-1))&1),"LABEL_CHANGED");
            MatrixEvidenceSU2R24.Product p=base.product;
            Map<String,Double> evidence=MatrixSnapshotSU2.support(p.factors,p.stream,position,mask);
            // Equal-size, predeclared contrast, same checkpoint and position. Never use
            // the outcome to choose a mask. A flat explanation gets no attribution.
            int alternate=((mask<<3)|(mask>>>7))&1023;
            Map<String,Double> other=MatrixSnapshotSU2.support(p.factors,p.stream,position,alternate);
            boolean changed=false;
            hasSupportR24=false;
            for(Map.Entry<String,Double> entry:evidence.entrySet()){
                double value=entry.getValue(),contrast=other.get(entry.getKey());
                require(Double.isFinite(value)&&Double.isFinite(contrast),"NONFINITE_FACTOR");
                hasSupportR24|=value!=0D;
                if(Math.abs(value-contrast)<=1e-12)continue;
                changed=true;
                long[] count=stats.computeIfAbsent(entry.getKey(),k->new long[4]);
                int sign=value>0?0:2;count[sign]++;count[sign+1]+=hit;
            }
            effect=changed?"FACTOR_SUPPORT_CHANGED":evidence.isEmpty()?"NO_ATOMNET_FACTORS":"NO_K3_SUPPORT_CONTRAST";
            support=StatsR27.sha256(JsonR27.write(Arrays.asList(p.digest,position,mask,evidence,alternate,other)));
        }
        String proof(Snapshot base){
            return proofHash(base.key,base.sequence,base.product.digest,sequence,position,mask,frozen,open,
                    available,source,hit,settled,effect,support);
        }
    }
    private static String proofHash(String key,long checkpoint,String digest,long seq,int position,int mask,long frozen,
                                    long open,long available,String source,int hit,long settled,String effect,String support){
        return StatsR27.sha256(JsonR27.write(Arrays.asList("R24_SU2_BOUND_SUPPORT_1",key,checkpoint,digest,
                seq,position,mask,frozen,open,available,source,hit,settled,effect,support)));
    }
    static final class Page {
        final Snapshot base;
        final long end;
        final List<Action> actions;
        final String status,stats;
        final byte[] state;
        final int used;
        Page(Snapshot base,String status){
            this.base=base;this.status=status;end=base.graded;state=null;stats=null;actions=Collections.emptyList();used=0;
        }
        Page(Snapshot base,long end,List<Action> actions,String stats){
            this.base=base;this.end=end;this.actions=actions;this.stats=stats;
            state=MatrixSnapshotSU2.streamBytes(base.product.stream);
            used=base.product.factors.isEmpty()?0:actions.size();
            status="SU2_MATRIX_GRADED:"+used;
        }
        boolean advances(){return end>base.graded;}
        void write(SQLiteDatabase db,long at){
            require(db.inTransaction()&&advances(),"GRADE_OWNER");
            String digest=base.product.digest;
            String next=progress(digest,end,state,stats,base.consumed+used);
            db.execSQL("UPDATE "+ORIGIN+" SET through_ordinal=?,progress_hash=? WHERE genome_key=? "
                    +"AND checkpoint_sequence=? AND through_ordinal=? AND matrix_hash=? AND progress_hash=? AND available_at=?",
                    new Object[]{end,next,base.key,base.sequence,base.graded,digest,base.progress,base.available});
            changed(db);
            for(Action a:actions){
                require(at>=a.settled,"EARLY_CONSUMPTION");
                db.execSQL("UPDATE "+FREEZE+" SET hit=?,settled_at=?,consumed_at=?,effect=?,support_hash=?,proof_hash=? "
                        +"WHERE genome_key=? AND sequence_ordinal=? AND checkpoint_sequence=? AND matrix_hash=? AND proof_hash IS NULL "
                        +"AND consumer_source=? AND frozen_at=? AND target_open_time=? AND position=? AND number_mask=? AND available_at=? "
                        +"AND EXISTS(SELECT 1 FROM su2_live_decision d WHERE d.genome_key=? AND d.sequence_ordinal=? AND act=1 "
                        +"AND d.hit=? AND d.settled_at=? AND d.frozen_at=? AND d.target_open_time=? AND d.position=? AND d.number_mask=?)",
                        new Object[]{a.hit,a.settled,at,a.effect,a.support,a.proof(base),base.key,a.sequence,base.sequence,
                            digest,a.source,a.frozen,a.open,a.position,a.mask,a.available,
                            base.key,a.sequence,a.hit,a.settled,a.frozen,a.open,a.position,a.mask});
                changed(db);
            }
            db.execSQL("UPDATE su2_matrix_snapshot SET stats_json=?,reason_state=?,graded_through=?,updated_at=?,"
                    +"consumed_actions=consumed_actions+?,last_consumed_at=coalesce(?,last_consumed_at) "
                    +"WHERE genome_key=? AND checkpoint_sequence=? AND graded_through=? AND consumed_actions=? AND available_at=? "
                    +"AND NOT EXISTS(SELECT 1 FROM "+FREEZE+" f WHERE f.genome_key=? AND f.checkpoint_sequence=? "
                    +"AND f.sequence_ordinal<=? AND f.proof_hash IS NULL)",
                    new Object[]{stats,state,end,at,used,used>0?at:null,base.key,base.sequence,base.graded,base.consumed,
                            base.available,base.key,base.sequence,end});
            changed(db);
            if(used>0){
                int supported=0;
                for(Action action:actions)if(action.hasSupportR24)supported++;
                CapabilityMeterR24.graded(db,supported,used-supported);
            }
        }
        private static void changed(SQLiteDatabase db){
            try(Cursor c=db.rawQuery("SELECT changes()",null)){require(c.moveToFirst()&&c.getInt(0)==1,"STALE_OR_CHANGED");}
        }
    }
    static Page prepare(SQLiteDatabase db,Snapshot base,EventFrameSU1 frame,int[][] history)throws org.json.JSONException{
        if(!FrozenConfirmationR30.currentSemantics().equals(base.product.abi))return new Page(base,"SU2_MATRIX_HISTORICAL_ABI");
        long first=base.graded+1;
        long issue=Long.parseLong(com.ethk3.novaonepro.TargetIssueResolver.fromSequenceOrdinalSU1(first));
        int low=0,high=frame.size();
        while(low<high){int mid=(low+high)>>>1;if(frame.issue(mid)<issue)low=mid+1;else high=mid;}
        if(low==frame.size())return new Page(base,"SU2_MATRIX_UP_TO_DATE");
        if(frame.issue(low)!=issue)return new Page(base,"SU2_MATRIX_WAITING_CONTIGUOUS_HISTORY");
        int start=low;
        long end=base.graded;
        for(int i=start;i<frame.size()&&i<start+64;i++){
            long seq=com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1(Long.toString(frame.issue(i)));
            if(seq!=end+1)break;
            end=seq;
        }
        Map<Long,Action> actions=new LinkedHashMap<>();
        String sql="SELECT f.sequence_ordinal,f.position,f.number_mask,f.frozen_at,f.target_open_time,f.consumer_source,"
                +"d.hit,d.settled_at,d.act,f.available_at,f.matrix_hash,f.proof_hash FROM "+FREEZE+" f "
                +"LEFT JOIN su2_live_decision d ON d.genome_key=f.genome_key AND d.sequence_ordinal=f.sequence_ordinal "
                +"AND d.position=f.position AND d.number_mask=f.number_mask AND d.frozen_at=f.frozen_at AND d.target_open_time=f.target_open_time "
                +"WHERE f.genome_key=? AND f.checkpoint_sequence=? AND f.sequence_ordinal BETWEEN ? AND ? ORDER BY f.sequence_ordinal";
        try(Cursor c=db.rawQuery(sql,new String[]{base.key,String.valueOf(base.sequence),String.valueOf(first),String.valueOf(end)})){
            while(c.moveToNext()){
                Action a=new Action(c,base.available);
                require(c.isNull(11)&&base.product.digest.equals(c.getString(10)),"FROZEN_CHECKPOINT");
                if(a.hit<0){end=a.sequence-1;break;}
                actions.put(a.sequence,a);
            }
        }
        if(end<=base.graded)return new Page(base,"SU2_MATRIX_WAITING_SETTLEMENT");
        Map<String,long[]> stats=MatrixStoreSU2.readStats(base.stats);
        for(int i=start;i<start+(int)(end-base.graded);i++){
            ExecutionBudgetR26.poll();
            Action a=actions.get(first+i-start);
            if(a!=null){
                require(frame.availableAt(i)>=a.open,"EARLY_SOURCE");
                a.measure(base,history[i],stats);
            }
            base.product.stream.update(history[i]);
        }
        return new Page(base,end,new ArrayList<>(actions.values()),MatrixStoreSU2.statsJson(stats));
    }
    static String maintain(com.ethk3.novaonepro.DbStore store,EventFrameSU1 frame)throws IOException,org.json.JSONException{
        SQLiteDatabase db=store.readable();
        long last=com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1(Long.toString(frame.issue(frame.size()-1)));
        Map<String,List<Long>> heads=new LinkedHashMap<>();
        String query="SELECT s.genome_key,s.checkpoint_sequence FROM su2_matrix_snapshot s JOIN "+ORIGIN+" o "
                +"ON s.genome_key=o.genome_key AND s.checkpoint_sequence=o.checkpoint_sequence "
                +"WHERE s.available_at IS NOT NULL AND s.graded_through<? ORDER BY EXISTS(SELECT 1 FROM "+FREEZE+" f "
                +"WHERE f.genome_key=s.genome_key AND f.checkpoint_sequence=s.checkpoint_sequence AND f.proof_hash IS NULL) DESC,"
                +"s.updated_at,s.checkpoint_sequence,s.genome_key LIMIT 8";
        try(Cursor c=db.rawQuery(query,new String[]{String.valueOf(last)})){
            while(c.moveToNext())heads.computeIfAbsent(c.getString(0),k->new ArrayList<>()).add(c.getLong(1));
        }
        String pending="SU2_MATRIX_UP_TO_DATE";int[][] history=frame.history();
        for(Map.Entry<String,List<Long>> group:heads.entrySet())for(long sequence:group.getValue()){
            final Page page;
            try{
                Snapshot base=load(db,group.getKey(),sequence);
                if(base==null){pending="SU2_MATRIX_ORIGINAL_MISSING";continue;}
                page=prepare(db,base,frame,history);
            }catch(IllegalArgumentException|IOException|org.json.JSONException bad){
                pending="SU2_MATRIX_INVALID_ORIGINAL:"+bad.getClass().getSimpleName();continue;
            }
            if(!page.advances()){pending=page.status;continue;}
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SU2_MATRIX_GRADES",w->{
                if(EventFrameBuilderSU1.generation(w)!=frame.sourceGeneration)throw new IllegalStateException("SU2_MATRIX_SOURCE_CHANGED");
                page.write(w,System.currentTimeMillis());return 1;
            });
            return page.status;
        }
        return pending;
    }
    /** Verify recent original actions, not the mutable cumulative counter. */
    static Map<String,Object> readActions(SQLiteDatabase db,Snapshot s){
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("matrixHash",s.product.digest);result.put("campaign",s.product.campaign);
        result.put("sourceCommit",s.product.source);result.put("checkpoint",s.sequence);
        result.put("role","FROZEN_FACTOR_OBSERVATION");result.put("historyRows",s.product.rows);
        result.put("factorCount",s.product.factors.size());result.put("teacherCells",s.product.teachers);
        result.put("positionWeightVariation",s.product.variable);result.put("permission",false);
        result.put("independentFutureQuality",null);result.put("gradeScope","POST_FREEZE_ASSOCIATION_ONLY");
        int examined=0,verified=0,changed=0,pending=0,inert=0;boolean complete=true;
        List<Object> sample=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT f.sequence_ordinal,f.position,f.number_mask,f.frozen_at,f.target_open_time,"
                +"f.consumer_source,d.hit,d.settled_at,d.act,f.available_at,f.matrix_hash,f.proof_hash,f.hit,f.settled_at,"
                +"f.effect,f.support_hash,f.consumed_at FROM "+FREEZE+" f LEFT JOIN su2_live_decision d ON "
                +"d.genome_key=f.genome_key AND d.sequence_ordinal=f.sequence_ordinal AND d.position=f.position "
                +"AND d.number_mask=f.number_mask AND d.frozen_at=f.frozen_at AND d.target_open_time=f.target_open_time "
                +"WHERE f.genome_key=? AND f.checkpoint_sequence=? ORDER BY f.sequence_ordinal DESC LIMIT 65",
                new String[]{s.key,String.valueOf(s.sequence)})){
            while(c.moveToNext()){
                if(examined==64){complete=false;break;}
                examined++;
                Action a=new Action(c,s.available);
                require(s.product.digest.equals(c.getString(10))&&a.sequence>s.sequence,"WRONG_MATRIX");
                if(c.isNull(11)){require(a.sequence>s.graded,"MISSED_ACTION");pending++;continue;}
                require(a.hit>=0&&a.hit==c.getInt(12)&&a.settled==c.getLong(13)
                        &&a.sequence<=s.graded&&a.settled<=c.getLong(16),"WRONG_SETTLEMENT");
                a.effect=c.getString(14);a.support=c.getString(15);
                require(a.proof(s).equals(c.getString(11)),"RECEIPT_DIGEST");
                if("NO_ATOMNET_FACTORS".equals(a.effect)){inert++;continue;}
                verified++;
                if("FACTOR_SUPPORT_CHANGED".equals(a.effect))changed++;
                else require("NO_K3_SUPPORT_CONTRAST".equals(a.effect),"UNKNOWN_EFFECT");
                if(sample.size()<2){
                    Map<String,Object> row=new LinkedHashMap<>();
                    row.put("ordinal",a.sequence);row.put("frozenAt",a.frozen);row.put("availableAt",s.available);
                    row.put("source",a.source);row.put("settledAt",a.settled);row.put("consumedAt",c.getLong(16));
                    row.put("supportHash",a.support);row.put("effect",a.effect);row.put("proof",c.getString(11));
                    sample.add(row);
                }
            }
        }
        if(complete)require(verified==s.consumed,"CONSUMED_COUNTER");
        result.put("sample",sample);result.put("scanComplete",complete);
        result.put("checkedActions",verified);result.put("changedSupport",changed);result.put("inert",inert);
        result.put("unchangedSupport",verified-changed);result.put("waitingForGrade",pending);
        return result;
    }
    static Map<String,Object> inventory(SQLiteDatabase db){
        Map<String,Object> out=new LinkedHashMap<>();int originals=0,active=0,checked=0,changed=0,pending=0;
        boolean complete=true;
        List<Object> rows=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT genome_key,checkpoint_sequence FROM su2_matrix_snapshot "
                +"ORDER BY checkpoint_sequence DESC,genome_key LIMIT 9",null)){
            while(c.moveToNext()){
                if(rows.size()==8){complete=false;break;}
                try{
                    Snapshot s=load(db,c.getString(0),c.getLong(1));
                    if(s==null){complete=false;rows.add("HISTORICAL_OR_UNBOUND");continue;}
                    Map<String,Object> receipt=readActions(db,s);rows.add(receipt);originals++;
                    if(!SOURCE.equals(s.product.source)||!FrozenConfirmationR30.currentSemantics().equals(s.product.abi))continue;
                    if(s.product.factors.isEmpty()&&s.product.teachers==0)continue;
                    active++;
                    checked+=(Integer)receipt.get("checkedActions");changed+=(Integer)receipt.get("changedSupport");
                    pending+=(Integer)receipt.get("waitingForGrade");
                    complete&=Boolean.TRUE.equals(receipt.get("scanComplete"));
                }catch(IOException|IllegalArgumentException rejected){complete=false;rows.add("ORIGINAL_REJECTED");}
            }
        }
        out.put("verifiedOriginalCountR24",originals);out.put("currentValidProductsR24",active);
        out.put("verifiedActionLowerBoundR24",checked);out.put("changedSupportLowerBoundR24",changed);
        out.put("pendingGradesLowerBoundR24",pending);out.put("matrixScopeCompleteR24",complete);
        out.put("currentConsumedActionsR24",complete||checked>0?checked:null);out.put("verifiedSnapshotsR24",rows);
        return out;
    }
}
