package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.*;
import java.util.*;
import java.util.function.Supplier;
import static com.ethk3.novaonepro.strategyv2.FamilyContrastR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyIdentityR26.sha256;
import static com.ethk3.novaonepro.strategyv2.OnlineModelsSU2.Model;

/**
 * Counterfactual samples of individual members before calibration and pooling.
 * The foundry owner captures at SELECT indices 0,16,... before observing the
 * draw, seals only with the completed learner checkpoint, then reopens one
 * private copy under its own existing cooperative budget. No promotion path.
 */
public final class FamilyReviewR24 {
    private FamilyReviewR24(){}
    public static final String STEP="R24_FAMILY_CONTROL_1",TABLE="r24_member_control",RESULT="r24_member_result";
    static final int STRIDE=16,DETAIL_LIMIT=2048,INFLIGHT=16,MAX_PAYLOAD=4<<20;
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(seq INTEGER PRIMARY KEY AUTOINCREMENT,id TEXT UNIQUE NOT NULL,"
                +"campaign TEXT NOT NULL,snapshot TEXT NOT NULL,policy TEXT NOT NULL,program TEXT NOT NULL,abi TEXT NOT NULL,"
                +"member INTEGER NOT NULL,family TEXT NOT NULL,arm TEXT NOT NULL,at_index INTEGER NOT NULL,selection_from INTEGER NOT NULL,"
                +"target INTEGER NOT NULL,base_ordinal INTEGER NOT NULL,target_ordinal INTEGER NOT NULL,"
                +"checkpoint TEXT NOT NULL,prior TEXT NOT NULL,member_hash TEXT NOT NULL,input_hash TEXT NOT NULL,"
                +"truth TEXT NOT NULL,baseline TEXT NOT NULL,raw_state BLOB,status TEXT NOT NULL,why TEXT NOT NULL,created INTEGER NOT NULL,"
                +"UNIQUE(campaign,policy,at_index),CHECK(at_index>=selection_from AND (at_index-selection_from)%16=0),"
                +"CHECK(status IN('PENDING','MEASURED','UNAVAILABLE','INVALID','WAIT_RESOURCE')),"
                +"CHECK((status='PENDING')=(raw_state IS NOT NULL)),CHECK(raw_state IS NULL OR length(raw_state) BETWEEN 1 AND 1048576))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_member_pending ON "+TABLE+"(status,seq)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+RESULT+"(id TEXT PRIMARY KEY,payload TEXT NOT NULL,proof TEXT NOT NULL,"
                +"full_hash TEXT NOT NULL,control_hash TEXT NOT NULL,full_k INTEGER NOT NULL,control_k INTEGER NOT NULL,"
                +"full_ce REAL NOT NULL,control_ce REAL NOT NULL,full_hit INTEGER NOT NULL,control_hit INTEGER NOT NULL,"
                +"full_ns INTEGER NOT NULL,control_ns INTEGER NOT NULL,measured INTEGER NOT NULL,"
                +"CHECK(full_k BETWEEN 0 AND 1199 AND control_k BETWEEN 0 AND 1199))");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_member_bound BEFORE INSERT ON "+TABLE+
                " WHEN EXISTS(SELECT 1 FROM "+TABLE+" WHERE seq=NEW.seq OR id=NEW.id OR (campaign=NEW.campaign AND policy=NEW.policy"
                +" AND at_index=NEW.at_index)) BEGIN SELECT RAISE(ABORT,'R24_REPEAT_SELECT'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_member_immutable BEFORE UPDATE OF seq,id,campaign,snapshot,policy,"
                +"program,abi,member,family,arm,at_index,selection_from,target,base_ordinal,target_ordinal,checkpoint,prior,"
                +"member_hash,input_hash,truth,baseline,created ON "+TABLE+" BEGIN SELECT RAISE(ABORT,'R24_SELECT_SEALED'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_member_once BEFORE UPDATE ON "+TABLE+
                " WHEN OLD.status<>'PENDING' OR NEW.status='PENDING' OR ((NEW.status='MEASURED')<>EXISTS("
                +"SELECT 1 FROM "+RESULT+" WHERE id=OLD.id)) BEGIN SELECT RAISE(ABORT,'R24_SELECT_STATE'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_member_result_once BEFORE INSERT ON "+RESULT+
                " WHEN EXISTS(SELECT 1 FROM "+RESULT+" WHERE id=NEW.id) OR NOT EXISTS(SELECT 1 FROM "+TABLE+
                " WHERE id=NEW.id AND status='PENDING') BEGIN SELECT RAISE(ABORT,'R24_RESULT_OWNER'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_member_result_seal BEFORE UPDATE ON "+RESULT+
                " BEGIN SELECT RAISE(ABORT,'R24_RESULT_SEALED'); END");
    }
    static boolean installed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN(?,?)",
                new String[]{TABLE,RESULT})){return c.moveToFirst()&&c.getInt(0)==2;}
    }
    private static void check(boolean good,String error){
        if(!good)throw new IllegalArgumentException(error);
    }
    static String truth(int[] draw){
        OnlineModelsSU2.requireDraw(draw);
        StringBuilder s=new StringBuilder();for(int n:draw)s.append((char)('0'+n-1));return s.toString();
    }
    static int[] decode(String label){
        check(label.length()==10,"R24_SELECT_TRUTH");
        int[] d=new int[10];for(int i=0;i<d.length;i++)d[i]=label.charAt(i)-'0'+1;
        OnlineModelsSU2.requireDraw(d);return d;
    }
    static String tableHash(float[][] table)throws IOException{
        return sha256(wire(table));
    }
    static String wire(float[][] table)throws IOException{
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(buf)){
            for(int i=0;i<10;i++)for(int j=0;j<10;j++)out.writeFloat(table[i][j]);
        }
        return Base64.getEncoder().encodeToString(buf.toByteArray());
    }
    static float[][] frequency(int[][] past,int exclusive){
        int n=Math.min(120,exclusive);
        check(n>0&&exclusive<=past.length,"R24_HISTORY_LENGTH");
        int[][] counts=new int[10][10];
        for(int i=exclusive-n;i<exclusive;i++){
            OnlineModelsSU2.requireDraw(past[i]);
            for(int p=0;p<10;p++)counts[p][past[i][p]-1]++;
        }
        float[][] p=new float[10][10];
        for(int i=0;i<10;i++)for(int d=0;d<10;d++)p[i][d]=(counts[i][d]+1f)/(n+10);
        return p;
    }
    static final class Sample {
        final int index,from,member;
        final String family,arm,program,prior,modelHash,inputHash,baseline,reason;
        final byte[] state;
        final long base,target,issue;
        Sample(FoundryCampaignR26.Snapshot s,int index,int from,int member,String family,String arm,String program,
               String prior,byte[] state,String input,String reason)throws IOException{
            this.index=index;this.from=from;this.member=member;this.family=family;this.arm=arm;this.program=program;
            this.prior=prior;this.state=state;this.modelHash=state==null?"":digest(state);
            this.inputHash=input;this.reason=reason;this.target=s.ordinal[index];this.base=s.ordinal[index-1];
            this.issue=s.issues[index];baseline=wire(frequency(s.draws,index));
        }
    }
    // Before settle. Do not read draws[index] or include it in a control decision.
    static Sample capture(ModelGenomeSU2 g,ModelLiveSU2.Hub hub,FoundryCampaignR26.Snapshot s,int index,int from,
                          byte[] prior)throws IOException{
        if(index<from||index<1||(index-from)%STRIDE!=0)return null;
        List<Integer> pool=new ArrayList<>();
        for(int i=0;i<g.members.size();i++){
            String family=family(g.members.get(i).kind);
            if(!family.isEmpty()&&!family.equals("F23"))pool.add(i);
        }
        if(pool.isEmpty())return null;
        int turn=(index-from)/STRIDE,member=pool.get(turn%pool.size());
        ModelGenomeSU2.Member m=g.members.get(member);
        String family=family(m.kind),key=m.modelKey();
        Model model=hub.models.get(key);
        String reason="";
        if(s.ordinal[index-1]+1!=s.ordinal[index])reason="GAP_BEFORE_TARGET";
        else if(model==null||!hub.predicted||hub.p.get(key)==null)reason="MEMBER_PREDICTION_MISSING";
        else if(StructuralProposalR26.control(g))reason="CONTROL_POLICY";
        String[] arms=reason.isEmpty()?controls(family,model):new String[0];
        if(arms.length==0&&reason.isEmpty())reason=family.equals("F22")?"PARENT_NOT_FROZEN":"GRAPH_HAS_NO_MATCHING_CONTROL";
        String arm=arms.length==0?"":arms[(turn/pool.size())%arms.length];
        byte[] memberState=null;String input="";
        if(reason.isEmpty()){
            try{
                memberState=bytes(model);
                input=tableHash(hub.p.get(key));
            }catch(IOException unavailable){reason="MEMBER_CODEC";memberState=null;}
        }
        return new Sample(s,index,from,member,family,arm,g.text(),LiveStateR26.hash(prior),memberState,input,reason);
    }
    static String proof(String campaign,String snapshot,String policy,String abi,String checkpoint,int at,int from,
                        int member,String family,String arm,long issue,long base,long target,String prior,String state,
                        String input,String truth,String baseline){
        return sha256(PolicyIdentityR26.canonical(Arrays.asList(ABI,campaign,snapshot,policy,abi,checkpoint,at,from,member,
                family,arm,issue,base,target,prior,state,input,truth,baseline)));
    }
    static final class Queue {
        final int count;final long bytes;
        Queue(SQLiteDatabase db){
            try(Cursor c=db.rawQuery("SELECT count(*),coalesce(sum(length(raw_state)),0) FROM "+TABLE+
                    " WHERE status='PENDING'",null)){
                check(c.moveToFirst(),"R24_REVIEW_QUEUE");
                count=c.getInt(0);bytes=c.getLong(1);
            }
        }
        // Reserve room ahead of a slow learner. A review remains preemptible
        // and must never be required for the foundry checkpoint to advance.
        boolean serviceFirst(){return count>=INFLIGHT/4||bytes>=MAX_PAYLOAD/4;}
        boolean fits(int size){return count<INFLIGHT&&bytes+size<=MAX_PAYLOAD;}
    }
    // Requires the exact checkpoint receipt in the same foundry transaction.
    static void offer(SQLiteDatabase db,Sample s,String campaign,String snapshot,String policy,String abi,
                      String checkpoint,int[] label,long at){
        if(s==null)return;
        check(db.inTransaction(),"R24_SELECT_WRITER");
        try(Cursor c=db.rawQuery("SELECT 1 FROM r26_checkpoint_receipt WHERE checkpoint_hash=? AND snapshot_hash=?"
                +" AND policy_hash=? AND through_sample>? AND scope='EXPOSED_HISTORY'",
                new String[]{checkpoint,campaign,policy,""+s.index})){
            check(c.moveToFirst(),"R24_SELECT_CHECKPOINT_MISSING");
        }
        String truth=truth(label),reason=s.reason,status=reason.isEmpty()?"PENDING":"UNAVAILABLE";
        String id=proof(campaign,snapshot,policy,abi,checkpoint,s.index,s.from,s.member,s.family,s.arm,s.issue,s.base,
                s.target,s.prior,s.modelHash,s.inputHash,truth,s.baseline);
        if(reason.isEmpty()&&memoryBytes(s.family,s.state.length)>RuntimeMemoryGuardR811.algorithmModelBudget().limit){
            status="WAIT_RESOURCE";reason="REVIEW_EXCEEDS_MODEL_BUDGET_REPLAY_REQUIRED";
        }
        if(reason.isEmpty()&&!new Queue(db).fits(s.state.length)){
            status="WAIT_RESOURCE";reason="CAPTURE_QUEUE_FULL_REPLAY_REQUIRED";
        }
        db.execSQL("INSERT INTO "+TABLE+"(id,campaign,snapshot,policy,program,abi,member,family,arm,at_index,selection_from,"
                +"target,base_ordinal,target_ordinal,checkpoint,prior,member_hash,input_hash,truth,baseline,raw_state,status,why,created)"
                +" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{id,campaign,snapshot,policy,s.program,abi,s.member,s.family,s.arm,s.index,s.from,s.issue,
                        s.base,s.target,checkpoint,s.prior,s.modelHash,s.inputHash,truth,s.baseline,
                        reason.isEmpty()?s.state:null,status,reason,at});
        // Retire old paired evidence as a unit. Pending payloads are separately bounded.
        String retired="SELECT id FROM "+TABLE+" WHERE seq<=(SELECT max(seq)-"+DETAIL_LIMIT+" FROM "+TABLE+
                ") AND status<>'PENDING' ORDER BY seq LIMIT 8";
        db.execSQL("DELETE FROM "+RESULT+" WHERE id IN ("+retired+")");
        db.execSQL("DELETE FROM "+TABLE+" WHERE id IN ("+retired+")");
    }
    static final class Job {
        final String id,campaign,snapshot,policy,program,abi,family,arm,checkpoint,prior,stateHash,input,truth,baseline;
        final int member,at,from;
        final long base,target,issue;
        final byte[] raw;
        Job(Cursor c){
            id=c.getString(0);campaign=c.getString(1);snapshot=c.getString(2);policy=c.getString(3);program=c.getString(4);
            abi=c.getString(5);member=c.getInt(6);family=c.getString(7);arm=c.getString(8);at=c.getInt(9);from=c.getInt(10);
            issue=c.getLong(11);base=c.getLong(12);target=c.getLong(13);checkpoint=c.getString(14);prior=c.getString(15);
            stateHash=c.getString(16);input=c.getString(17);truth=c.getString(18);baseline=c.getString(19);raw=c.getBlob(20);
        }
        Measured evaluate(String currentAbi)throws IOException{
            check(abi.equals(currentAbi),"R24_SELECT_ABI_CHANGED");
            check(base+1==target&&TargetIssueResolver.sequenceOrdinalSU1(Long.toString(issue))==target,"R24_SELECT_ISSUE");
            check(digest(raw).equals(stateHash)&&id.equals(proof(campaign,snapshot,policy,abi,checkpoint,at,from,member,
                    family,arm,issue,base,target,prior,stateHash,input,truth,baseline)),"R24_SELECT_DIGEST");
            ModelGenomeSU2 g=ModelGenomeSU2.parse(program);
            check(g.key().equals(policy)&&g.text().equals(program)&&member>=0&&member<g.members.size(),"R24_SELECT_PROGRAM");
            ModelGenomeSU2.Member selected=g.members.get(member);
            check(!family.equals("F23")&&family.equals(family(selected.kind)),"R24_SELECT_FAMILY");
            Model copy=ModelReplaySU2.build(selected.kind,selected.params);
            Pair pair;
            try{
                restore(copy,raw);
                pair=new Pair(copy,family,arm,raw);
                check(pair.full.input.equals(input),"R24_MEMBER_DID_NOT_REPLAY");
            }finally{FamilyRegistryR26.closeR31(copy);}
            float[][] f=new float[10][10];
            try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(baseline)))){
                for(int p=0;p<10;p++)for(int n=0;n<10;n++)f[p][n]=in.readFloat();
                check(in.read()==-1,"R24_FREQUENCY_TRAILING");
            }
            Prediction reference=new Prediction(null,f,new float[]{Math.min(at,120)},false,System.nanoTime());
            return new Measured(id,pair,reference,decode(truth));
        }
    }
    static final class Measured {
        final Pair pair;
        final double fullCE,controlCE;
        final int fullHit,controlHit;
        final String id,payload;
        static Map<String,Object> describe(Prediction p,int[] label){
            Map<String,Object> v=new LinkedHashMap<>();
            v.put("beforeProjection",p.input);v.put("legal",p.marginals);v.put("tableFloat32BE",p.raw);
            v.put("state",Arrays.toString(p.auxiliary));v.put("globalK3",p.ordinal);
            SetReadoutR26.Action a=p.action;
            v.put("position",a.position+1);v.put("numbers",Arrays.asList(a.a+1,a.b+1,a.c+1));
            v.put("probability",a.probability);v.put("utility",a.utility);
            v.put("meanLogLoss",p.loss(label));v.put("hit",p.hit(label));
            return v;
        }
        Measured(String id,Pair p,Prediction frequency,int[] target){
            this.id=id;
            pair=p;fullCE=p.full.loss(target);controlCE=p.control.loss(target);
            fullHit=p.full.hit(target)?1:0;controlHit=p.control.hit(target)?1:0;
            Map<String,Object> v=new LinkedHashMap<>();
            v.put("scope","EXPOSED_SELECT_ONLY_SINGLE_MEMBER_BEFORE_CALIBRATION_OR_POOLING");
            v.put("contract",ABI);v.put("memberState",p.state);v.put("intervention",p.arm);v.put("family",p.family);
            v.put("familyDetail",p.extra);v.put("full",describe(p.full,target));
            v.put("control",describe(p.control,target));v.put("frequency",describe(frequency,target));
            payload=JsonR27.write(v);
        }
    }
    static long memoryBytes(String family,int size){
        check(family.matches("F(0[1-9]|1[0-9]|2[0124])")&&size>0&&size<=1<<20,"R24_REVIEW_SHAPE");
        long constructor=FeatureCacheR27.memberConstructorR24(Integer.parseInt(family.substring(1)));
        // Snapshot, digest and codec copies plus legal projection and the result wire.
        return constructor+6L*size+(768L<<10);
    }
    static final class Pick {
        final String id;final long bytes;
        Pick(String id,long bytes){this.id=id;this.bytes=bytes;}
    }
    static Pick pick(SQLiteDatabase db,long ceiling){
        // Read metadata before BLOBs. A large pending member must not block a
        // smaller admissible one on a device with a lower memory class.
        try(Cursor c=db.rawQuery("SELECT id,family,length(raw_state) FROM "+TABLE+
                " WHERE status='PENDING' ORDER BY seq LIMIT "+INFLIGHT,null)){
            while(c.moveToNext()){
                long need=memoryBytes(c.getString(1),c.getInt(2));
                if(need<=ceiling)return new Pick(c.getString(0),need);
            }
            return null;
        }
    }
    static Job next(SQLiteDatabase db){return load(db,null);}
    private static Job load(SQLiteDatabase db,Pick selected){
        try(Cursor c=db.rawQuery("SELECT id,campaign,snapshot,policy,program,abi,member,family,arm,at_index,selection_from,"
                +"target,base_ordinal,target_ordinal,checkpoint,prior,member_hash,input_hash,truth,baseline,raw_state"
                +" FROM "+TABLE+" WHERE status='PENDING'"+(selected==null?"":" AND id=?")+" ORDER BY seq LIMIT 1",
                selected==null?null:new String[]{selected.id})){
            return c.moveToFirst()?new Job(c):null;
        }
    }
    static boolean complete(SQLiteDatabase db,Job job,Measured m,String problem,long now){
        check(db.inTransaction()&&(m==null)!=problem.isEmpty(),"R24_REVIEW_VERDICT");
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+TABLE+" WHERE id=? AND status='PENDING' AND checkpoint=? AND member_hash=?",
                new String[]{job.id,job.checkpoint,job.stateHash})){
            if(!c.moveToFirst())return false;
        }
        if(m!=null){
            Pair p=m.pair;
            check(job.id.equals(m.id)&&job.stateHash.equals(p.state)&&job.family.equals(p.family)&&job.input.equals(p.full.input)
                    &&p.arm.equals(job.arm),"R24_CONTROL_SUBSTITUTION");
            db.execSQL("INSERT INTO "+RESULT+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{job.id,m.payload,sha256(job.id+'|'+m.payload),p.full.marginals,p.control.marginals,
                        p.full.ordinal,p.control.ordinal,m.fullCE,m.controlCE,m.fullHit,m.controlHit,p.full.nanos,p.control.nanos,now});
        }
        db.execSQL("UPDATE "+TABLE+" SET status=?,why=?,raw_state=NULL WHERE id=? AND status='PENDING'",
                new Object[]{m==null?"INVALID":"MEASURED",problem,job.id});
        return true;
    }
    static void review(DbStore store,Supplier<RuntimeCoordinatorR26.Claim> claims,BudgetTokenSU1 token,String abi){
        if(RealtimePressureGateR811.hasActiveCriticalWork()||SettlementExecutionGateR819.isActive())return;
        SQLiteDatabase db=store.readable();
        if(!installed(db))return;
        Pick selected=pick(db,RuntimeMemoryGuardR811.algorithmModelBudget().limit);
        if(selected==null)return;
        try{
            if(!token.tryConsume(12000))return;
            Job job;Measured measured=null;String problem="";
            try(com.ethk3.novaonepro.r952.MemoryBudgetCP4.Lease memory=
                        RuntimeMemoryGuardR811.algorithmModelBudget().acquire(selected.bytes)){
                job=load(db,selected);if(job==null)return;
                try{measured=job.evaluate(abi);}
                catch(IOException|IllegalArgumentException invalid){
                    String why=String.valueOf(invalid.getMessage());
                    problem=why.matches("R24_[A-Z0-9_]{1,96}")?why:"R24_REOPEN_"+invalid.getClass().getSimpleName();
                }
            }catch(IllegalStateException pressure){
                if("ALGORITHM_MEMORY_BUDGET".equals(pressure.getMessage()))return;
                throw pressure;
            }
            token.checkpointOrYield();final Measured outcome=measured;final String reason=problem;
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_FAMILY_REVIEW",tx->{
                RuntimeCoordinatorR26.requireFence(tx,claims.get());
                boolean applied=complete(tx,job,outcome,reason,System.currentTimeMillis());
                RuntimeCoordinatorR26.requireFence(tx,claims.get());
                return applied;
            });
        }catch(BudgetTokenSU1.Yield pause){
            // The earlier foundry checkpoint is committed. Leave this sample pending.
        }
    }
}
