package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.io.*;
import java.util.*;
import java.util.function.Supplier;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.hash;
import static com.ethk3.novaonepro.strategyv2.EvolutionPublicationStoreR31.CursorState;

/**
 * Private calculations for a single pinned evolution cursor. The ordered
 * gate, lineage, budget admissions, RNG, counts, SELECT decisions and cursor
 * publication still run in their original owners. Only completed probe or
 * replay computations may survive a worker yield. A draft never writes a
 * candidate. Replaying a prefix re-applies every admission and stale check.
 */
public final class EvolutionEvaluationR24 {
    public static final String STEP="R24_EVOLUTION_WORK_1";
    static final String TABLE="r24_evolution_calculation";
    static final int PAGE=24,MAX_BYTES=524288,MAX_ROWS=5000;
    // The high bit adds one start index and an exact loss per SELECT
    // row before the final vectors. Replace the redundant deterministic
    // action utility so a page never needs a larger payload allowance.
    // Pre-R35 tapes retain their original layout and make no loss claim.
    private static final int WITH_LOSS_R35=Integer.MIN_VALUE;
    static final int WRITE_PAGE=128*1024,RECLAIM_PAGE=64*1024;
    static final long TIME_NS=4_000_000_000L;
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(scope TEXT,program TEXT,phase INTEGER NOT NULL,"
                +"owner_cursor TEXT NOT NULL,dataset TEXT NOT NULL,revision INTEGER NOT NULL,"
                +"value BLOB NOT NULL,proof TEXT NOT NULL,completed INTEGER NOT NULL,"
                +"PRIMARY KEY(scope,program),CHECK(phase IN(3,4) AND length(value) BETWEEN 1 AND 524288))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_evolution_progress ON "+TABLE+"(completed)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_evolution_result BEFORE UPDATE ON "+TABLE
                +" BEGIN SELECT RAISE(ABORT,'R24_CALCULATION_IMMUTABLE'); END");
    }
    static final class Pause extends RuntimeException {
        Pause(){super("R24_EVOLUTION_PREFIX_READY",null,false,false);}
    }
    static final class Entry {
        final String policy,proof;
        final byte[] bytes;
        final Object value;
        Entry(String scope,String policy,byte[] bytes,Object value){
            this.policy=policy;this.bytes=bytes;this.value=value;
            proof=hash(scope,policy,HashingSU1.bytes(bytes));
        }
    }
    /** Contains only exact objects from a previous *committed* page. Confirm
     * their row proofs again on the next claim before avoiding decompression. */
    static final class Memory {
        final String modelSession=UUID.randomUUID().toString();
        final Map<String,Entry> entries=new HashMap<>();
        String scope="";
        void clear(){entries.clear();scope="";}
        void begin(String active){if(!scope.equals(active)){clear();scope=active;}}
    }
    private final SQLiteDatabase db;
    private final Memory memory;
    private final String expected,scope,dataset,loop;
    private final CursorState preparedOn;
    private final long revision;
    private long until;
    private final int phase,limit;
    private final Map<String,String> committed=new HashMap<>();
    private final Map<String,Entry> pending=new LinkedHashMap<>();
    private int bytes;
    private final int size,from,to,selectFrom;
    EvolutionEvaluationR24(SQLiteDatabase db,Memory memory,CursorState cursor,long revision,
                           EvalContextR27 ctx,int limit,long until){
        this.db=db;this.memory=memory;this.revision=revision;this.limit=limit;this.until=until;
        preparedOn=cursor;phase=Math.toIntExact(cursor.step);expected=cursor.hash();dataset=cursor.dataset;loop=cursor.loop;
        require(cursor.exists&&dataset.equals(ctx.data.datasetHash)&&revision>=0&&(phase==3||phase==4)
                &&ctx.labels==ctx.data.draws&&limit>0&&limit<=PAGE,"INPUT");
        size=ctx.data.size();from=ctx.split.trainFrom;to=ctx.split.selectTo;selectFrom=ctx.split.selectFrom;
        scope=hash(STEP,BuildConfig.SOURCE_COMMIT_R26,expected,dataset,revision,phase,size,from,to,
                ctx.data.provenanceHashR31,ctx.cache.modelSourceVersion(),ctx.cache.sourceForCreditR35(to));
        CooperativeContinuationR26.poll();
        memory.begin(scope);
        try(Cursor c=db.rawQuery("SELECT program,proof FROM "+TABLE+" WHERE scope=? AND owner_cursor=? AND dataset=?"
                +" AND revision=? AND phase=?",new String[]{scope,expected,dataset,Long.toString(revision),Integer.toString(phase)})){
            while(c.moveToNext()){
                if((committed.size()&31)==0)CooperativeContinuationR26.poll();
                committed.put(c.getString(0),c.getString(1));
            }
        }
        memory.entries.keySet().retainAll(committed.keySet());
    }
    static EvolutionEvaluationR24 open(SQLiteDatabase db,Memory memory,CursorState cursor,EvalContextR27 ctx){
        if(!cursor.exists||cursor.step<3||cursor.step>4||ctx.data.size()>MAX_ROWS
                ||!cursor.dataset.equals(ctx.data.datasetHash)){memory.clear();return null;}
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='"+TABLE+"'",null)){
            if(!c.moveToFirst())return null;
        }
        return new EvolutionEvaluationR24(db,memory,cursor,ResearchInputPinR30R1.revision(db,cursor.dataset),
                ctx,PAGE,CooperativeContinuationR26.computeClockR24()+TIME_NS);
    }
    private static void require(boolean ok,String code){
        if(!ok)throw new IllegalStateException("R24_CALCULATION_"+code);
    }

    static byte[] encodeGate(BirthGateR27.Verdict v)throws IOException{return encodeGate(v,false);}
    static byte[] encodeGate(BirthGateR27.Verdict v,boolean dynamic)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        try(DataOutputStream d=new DataOutputStream(b)){
            d.writeInt(dynamic?0x52324732:0x52324731);d.writeBoolean(v.ok);d.writeUTF(v.detail==null?"":v.detail);
            if(!v.ok)d.writeUTF(v.reason.name());
            else{
                d.writeInt(v.signature.length);for(int x:v.signature)d.writeInt(x);
                d.writeUTF(v.behavior.probabilitySha256);d.writeUTF(v.behavior.decisionSha256);
                d.writeInt(v.behavior.supported);
            }
        }
        return b.toByteArray();
    }
    static BirthGateR27.Verdict decodeGate(byte[] bytes)throws IOException{return decodeGate(bytes,false);}
    static BirthGateR27.Verdict decodeGate(byte[] bytes,boolean dynamic)throws IOException{
        int stride=dynamic?10000:1000;
        try(DataInputStream d=new DataInputStream(new ByteArrayInputStream(bytes))){
            require(d.readInt()==(dynamic?0x52324732:0x52324731),"GATE_ABI");
            boolean ok=d.readBoolean();String detail=d.readUTF();
            if(!ok){
                BirthGateR27.Reason reason=BirthGateR27.Reason.valueOf(d.readUTF());
                require(d.read()==-1,"GATE_TAIL");
                return new BirthGateR27.Verdict(false,reason,detail,null);
            }
            int n=d.readInt();require(n>=0&&n<=BirthGateR27.PROBE,"GATE_SIZE");
            int[] sig=new int[n];
            for(int i=0;i<n;i++){
                sig[i]=d.readInt();
                int start=dynamic?1000000:0;
                require(sig[i]>=start&&sig[i]<start+BirthGateR27.PROBE*stride&&(i==0||sig[i-1]/stride<sig[i]/stride),"GATE_ORDER");
                if(dynamic){
                    int row=sig[i]%1000;
                    require(row/100<row/10%10&&row/10%10<row%10,"GATE_FIELD_K3");
                }
            }
            String probability=d.readUTF(),decision=d.readUTF();int support=d.readInt();
            require(support>=n&&support<=BirthGateR27.PROBE&&ResearchDutyR24.hex(probability)
                    &&ResearchDutyR24.hex(decision)&&d.read()==-1,"GATE_PROOF");
            return new BirthGateR27.Verdict(true,null,detail,sig,
                    new FormulaIdentityR341.Behavior(probability,decision,support));
        }
    }
    static byte[] encodeReplay(EvolutionLoopR27.ReplayResultR31 r)throws IOException{
        ReplayEvaluatorR27.Trace t=r.trace;
        require(t.probabilityRows==null&&t.to<=MAX_ROWS,"REPLAY_SIZE");
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        try(DataOutputStream d=new DataOutputStream(b)){
            int code=BoardOrderAuditR24.current(t)?BoardOrderAuditR24.CODE:t.position==0?0x52325233:0x52325232;
            d.writeInt(t.selectLossR35==null?code:code|WITH_LOSS_R35);d.writeDouble(r.tau);d.writeLong(r.millis);
            d.writeInt(t.fittedSamplesR24);d.writeInt(t.changedTrainingStepsR24);
            d.writeInt(t.from);d.writeInt(t.to);d.writeInt(t.position);d.writeInt(t.act.length);
            for(int i=t.from;i<t.to;i++){
                if((i&63)==0)CooperativeContinuationR26.poll();
                d.writeBoolean(t.skipped[i]);if(t.skipped[i])continue;
                if(t.position==0)d.writeByte(t.at(i));
                d.writeBoolean(t.act[i]);d.writeByte(t.hit[i]);
                for(int k=0;k<3;k++)d.writeByte(t.k3[i*3+k]);
                d.writeDouble(t.pHit[i]);d.writeDouble(t.pActual[i]);
                if(t.selectLossR35==null)d.writeDouble(t.u[i]);
                else require(t.u[i]==(t.act[i]?t.hit[i]-StatsR27.BASE:0.),"REPLAY_UTILITY");
            }
            if(t.selectLossR35!=null){
                require(t.auditFrom>=t.from&&t.auditFrom<t.to&&t.selectLossR35.length==t.to-t.auditFrom,"LOSS_RANGE");
                d.writeInt(t.auditFrom);
                for(int row=t.auditFrom;row<t.to;row++)d.writeDouble(checkedLossR35(t,row,t.selectLossR35[row-t.auditFrom]));
            }
            for(double v:t.bias)d.writeDouble(v);
            for(double v:t.lastProbs)d.writeDouble(v);
            if(BoardOrderAuditR24.current(t))BoardOrderAuditR24.write(d,t);
        }
        return b.toByteArray();
    }
    private static double checkedLossR35(ReplayEvaluatorR27.Trace t,int i,double value){
        double miss=1-t.pActual[i];
        // Given p(actual), the other nine probabilities split the
        // residual mass. Its smallest norm is attained at equal weights.
        require(t.skipped[i]?value==0:value>=5.*miss*miss/9.-1e-10&&value<=miss*miss+1e-10&&value<=1,
                "LOSS_VALUE");
        return value;
    }
    static EvolutionLoopR27.ReplayResultR31 decodeReplay(byte[] bytes,int size,int from,int to,int pos)throws IOException{
        try(DataInputStream d=new DataInputStream(new ByteArrayInputStream(bytes))){
            int wire=d.readInt(),version=wire&~WITH_LOSS_R35;
            boolean loss=(wire&WITH_LOSS_R35)!=0;
            require(!loss||version!=0x52325231,"REPLAY_ABI");
            require(pos==0?version==0x52325233||version==BoardOrderAuditR24.CODE:version==0x52325231||version==0x52325232,"REPLAY_ABI");
            double tau=d.readDouble();long ms=d.readLong();
            int fitted=version!=0x52325231?d.readInt():-1,changed=version!=0x52325231?d.readInt():-1;
            require(fitted>=-1&&changed>=-1&&fitted<=to-from&&changed<=to-from,"REPLAY_FIT");
            require(ms>=0&&tau>0&&Double.isFinite(tau)&&from>=0&&size<=MAX_ROWS&&to<=size&&from<to
                    &&d.readInt()==from&&d.readInt()==to&&d.readInt()==pos&&d.readInt()==size,"REPLAY_DOMAIN");
            ReplayEvaluatorR27.Trace t=new ReplayEvaluatorR27.Trace(size,from,to,pos,tau);
            for(int i=from;i<to;i++){
                if((i&63)==0)CooperativeContinuationR26.poll();
                if(d.readBoolean())continue;
                if(pos==0){
                    int selected=d.readUnsignedByte();require(selected>=1&&selected<=10,"BOARD_POSITION");
                    t.bind(i,selected);
                }
                t.skipped[i]=false;t.act[i]=d.readBoolean();t.hit[i]=d.readByte();
                int last=-1;
                for(int k=0;k<3;k++){
                    int digit=d.readUnsignedByte();require(digit>last&&digit<10,"REPLAY_K3");
                    t.k3[i*3+k]=digit;last=digit;
                }
                t.pHit[i]=d.readDouble();t.pActual[i]=d.readDouble();
                t.u[i]=loss?(t.act[i]?t.hit[i]-StatsR27.BASE:0.):d.readDouble();
                require((t.hit[i]==0||t.hit[i]==1)&&t.pHit[i]>=0&&t.pHit[i]<=1&&t.pActual[i]>=0&&t.pActual[i]<=1
                        &&t.u[i]==(t.act[i]?t.hit[i]-StatsR27.BASE:0),"REPLAY_ACT");
            }
            if(loss){
                t.auditFrom=d.readInt();
                require(t.auditFrom>=from&&t.auditFrom<to,"LOSS_RANGE");
                t.selectLossR35=new double[to-t.auditFrom];
                for(int i=t.auditFrom;i<to;i++)t.selectLossR35[i-t.auditFrom]=checkedLossR35(t,i,d.readDouble());
            }
            for(int i=0;i<10;i++){t.bias[i]=d.readDouble();require(Double.isFinite(t.bias[i]),"BIAS");}
            for(int i=0;i<10;i++){t.lastProbs[i]=d.readDouble();require(Double.isFinite(t.lastProbs[i]),"LAST");}
            if(version==BoardOrderAuditR24.CODE)BoardOrderAuditR24.read(d,t);
            require(!loss||t.selectLossR35.length==to-t.auditFrom,"LOSS_AUDIT_RANGE");
            require(d.read()==-1,"REPLAY_TAIL");
            t.fittedSamplesR24=fitted;t.changedTrainingStepsR24=changed;
            return new EvolutionLoopR27.ReplayResultR31(tau,t,ms);
        }
    }

    private Entry read(String key,int position){
        Entry own=pending.get(key);
        if(own!=null)return own;
        String proof=committed.get(key);
        if(proof==null)return null;
        Entry warm=memory.entries.get(key);
        if(warm!=null&&warm.proof.equals(proof))return warm;
        final byte[] encoded;
        try(Cursor row=db.rawQuery("SELECT value FROM "+TABLE+" WHERE scope=? AND program=? AND proof=?",
                new String[]{scope,key,proof})){
            require(row.moveToFirst(),"LOST_ORIGINAL");
            encoded=row.getBlob(0);
        }
        // Never park on a retained SQLite cursor. The immutable copy and
        // its digest remain bound to the exact program and owner.
        try{
            CooperativeContinuationR26.poll();
            require(proof.equals(hash(scope,key,HashingSU1.bytes(encoded))),"DIGEST");
            Object v=phase==3?decodeGate(encoded,position==0):decodeReplay(encoded,size,from,to,position);
            if(phase==4){
                var tape=((EvolutionLoopR27.ReplayResultR31)v).trace;
                require(tape.selectLossR35==null||tape.auditFrom==selectFrom,"LOSS_ROLE");
            }
            Entry restored=new Entry(scope,key,encoded,v);
            memory.entries.put(key,restored);
            return restored;
        }catch(IOException invalid){throw new IllegalStateException("R24_CALCULATION_DECODE",invalid);}
    }
    interface PageWriter {
        void publish(ResearchWriteQueueR27.Batch batch,String identity) throws InterruptedException;
    }
    private PageWriter writer;
    void stream(PageWriter receiver){
        require(writer==null&&pending.isEmpty(),"STREAM_ALREADY_OPEN");
        writer=Objects.requireNonNull(receiver);
    }
    // Keep a single private generation fork across page commits. The
    // writer still checks the complete original cursor and input revision
    // for every page. Only numerical receipts survive a cancellation.
    private void publishOrPause(){
        if(writer==null)throw new Pause();
        CooperativeContinuationR26.poll();
        try{writer.publish(prepare(),identity());}
        catch(InterruptedException interrupted){
            Thread.currentThread().interrupt();
            throw new java.util.concurrent.CancellationException("R24_PAGE_INTERRUPTED");
        }
        accepted();
        for(Entry entry:pending.values())committed.put(entry.policy,entry.proof);
        pending.clear();
        bytes=0;
        until=CooperativeContinuationR26.computeClockR24()+TIME_NS;
        CooperativeContinuationR26.poll();
    }
    private void checkCapacity(int position){
        if(!pending.isEmpty()&&(pending.size()>=limit||bytes+(phase==4?4+(position==0?329+31*(to-from):204+30*(to-from)):8192)>WRITE_PAGE
                ||CooperativeContinuationR26.computeClockR24()>=until))publishOrPause();
    }
    private void add(String key,Object value,byte[] encoded){
        require(encoded.length<=MAX_BYTES,"SIZE");
        bytes+=encoded.length;
        pending.put(key,new Entry(scope,key,encoded,value));
    }
    // This is only a scheduling hint. Admission still calls read() and
    // validates the receipt against its exact program and source identity.
    boolean scheduled(PolicySpecR27 spec,String configuration){
        require(phase==3,"PHASE");
        String id=key(spec,configuration);
        return committed.containsKey(id)||pending.containsKey(id);
    }
    BirthGateR27.Verdict gate(PolicySpecR27 spec,BirthGateR27 gate,String configuration){
        require(phase==3,"PHASE");
        String key=key(spec,configuration);
        Entry old=read(key,spec.position);
        if(old!=null)return (BirthGateR27.Verdict)old.value;
        checkCapacity(spec.position);
        BirthGateR27.Verdict verdict=gate.check(spec);
        try{add(key,verdict,encodeGate(verdict,spec.position==0));}
        catch(IOException bad){throw new IllegalStateException("R24_GATE_PACK",bad);}
        return verdict;
    }
    EvolutionLoopR27.ReplayResultR31 replay(PolicySpecR27 spec,Supplier<EvolutionLoopR27.ReplayResultR31> compute){
        require(phase==4,"PHASE");
        ReplayEvaluatorR27.checkEvolutionRangeR30(to);
        String key=key(spec,SplitR27.SELECT);
        Entry old=read(key,spec.position);
        if(old==null)checkCapacity(spec.position);
        EvolutionLoopR27.ReplayResultR31 v=old==null?compute.get():(EvolutionLoopR27.ReplayResultR31)old.value;
        if(BoardOrderAuditR24.current(v.trace)){
            require(v.trace.auditFrom==selectFrom&&spec.position==0&&!BoardBlendR24.blend(spec.ast)
                    &&(v.trace.routing==null||BoardRoutingR24.member(spec.ast))
                    &&(v.trace.order==null||BoardAssignmentR24.covers(spec.ast)),"REPLAY_ROLE");
        }
        if(old!=null)return v;
        try{add(key,v,encodeReplay(v));}
        catch(IOException bad){throw new IllegalStateException("R24_REPLAY_PACK",bad);}
        return v;
    }
    private String key(PolicySpecR27 spec,String configuration){
        // Model surfaces have a process-local binding. A cold process may
        // reuse fixed-graph receipts, but must re-evaluate a model input.
        return hash(spec.policyHash(),configuration,spec.ast.modelPositions==0?"FIXED":memory.modelSession);
    }
    void reservePublicationTime(){
        if(!pending.isEmpty()&&CooperativeContinuationR26.computeClockR24()>=until)publishOrPause();
    }
    int prepared(){return pending.size();}
    int covered(){return committed.size()+prepared();}
    // Each claim starts its own chunk counter. Pages share the loop
    // cursor, so bind the concrete unsaved inputs as well. A conflicting
    // value for this same ordered set must still collide, not get a new id.
    String identity(){return hash(scope,new ArrayList<>(pending.keySet()));}
    ResearchWriteQueueR27.Batch prepare(){
        require(prepared()>0&&prepared()<=limit,"EMPTY");
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        final String input=dataset,ownerLoop=loop;
        final CursorState ownerCursor=preparedOn;
        final long inputRevision=revision;
        b.guardBefore(w->{
            // Compare every cursor field, including the full snapshot, in the same writer.
            // Avoid escaping and hashing the whole program tree again inside this critical section.
            require(ownerLoop.equals(ownerCursor.loop)&&ownerCursor.currentR24(w),"STALE_CURSOR");
            ResearchInputPinR30R1.require(w,input,inputRevision);
            return 0;
        });
        // Choose the completed obsolete records before taking the writer.
        // Never scan a long live prefix, hash programs or inspect BLOBs in
        // the transaction. Recheck each identity and protect the live cursor.
        List<Object> stale=new ArrayList<>();int reclaimed=0;
        try(Cursor q=db.rawQuery("SELECT rowid,scope,program,length(value) FROM "+TABLE+
                " WHERE owner_cursor<>? ORDER BY completed,rowid LIMIT 16",new String[]{expected})){
            while(q.moveToNext()){
                CooperativeContinuationR26.poll();
                int payload=q.getInt(3);
                if(!stale.isEmpty()&&reclaimed+payload>RECLAIM_PAGE)break;
                stale.add(q.getLong(0));stale.add(q.getString(1));stale.add(q.getString(2));
                reclaimed+=payload;
            }
        }
        if(!stale.isEmpty()){
            String where=String.join(" OR ",Collections.nCopies(stale.size()/3,"(rowid=? AND scope=? AND program=?)"));
            stale.add(expected);
            b.add("DELETE FROM "+TABLE+" WHERE ("+where+") AND owner_cursor<>?",stale.toArray());
        }
        long now=System.currentTimeMillis();
        List<Object> args=new ArrayList<>(pending.size()*9);
        for(Entry e:pending.values())Collections.addAll(args,scope,e.policy,phase,expected,dataset,revision,e.bytes,e.proof,now);
        b.add("INSERT INTO "+TABLE+" VALUES"+String.join(",",Collections.nCopies(pending.size(),"(?,?,?,?,?,?,?,?,?)")),args.toArray());
        return b;
    }
    void accepted(){memory.entries.putAll(pending);}
}
