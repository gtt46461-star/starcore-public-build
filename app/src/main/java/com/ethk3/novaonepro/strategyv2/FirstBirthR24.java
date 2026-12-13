package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DatabaseCoordinator;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** The two probes surround the actual policy writer. A detached pre-read
 * cannot be reused by another write attempt, even with the same page key. */
final class FirstBirthR24 {
    static final String KEY="firstBirthR24", VERSION="ABSENT_TO_BORN_1";
    private static final ThreadLocal<Object> BATCH=new ThreadLocal<>();
    static void execute(SQLiteDatabase db,ResearchWriteQueueR27.Batch logical,String phase)throws Exception{
        Object old=BATCH.get();
        BATCH.set(new Object());
        try{ResearchWriteQueueR27.executeLogicalR24(db,logical,phase);}
        finally{if(old==null)BATCH.remove();else BATCH.set(old);}
    }
    private static Object token(){
        Object attempt=DatabaseCoordinator.transactionAttemptR24();
        return attempt==null?BATCH.get():attempt;
    }
    final String proposal,child;
    final int generation;
    private Object transaction;
    private SQLiteDatabase owner;
    private String program,dataset,writeKey,evidence;
    FirstBirthR24(String proposal,String child,int generation){
        this.proposal=proposal;this.child=child;this.generation=generation;
    }
    void probe(SQLiteDatabase db,Map<?,?> payload){
        transaction=null;owner=null;program=null;
        if(!(payload.get("actionContractR31") instanceof Map))return;
        Map<?,?> action=map(payload.get("actionContractR31"));
        if(!VERSION.equals(action.get(KEY)))return;
        transaction=token();owner=db;
        check(transaction!=null&&db.inTransaction(),"BIRTH_TRANSACTION");
        program=(String)payload.get("candidate");
        PolicySpecR27 planned=PolicySpecR27.parse(program);
        check(planned.meta!=null&&planned.meta.parents.isEmpty(),"BIRTH_HAS_PARENT");
        equal(child,planned.policyHash(),"BIRTH_PLAN");
        dataset=hash(action.get("datasetHash"));
        DatabaseCoordinator.CommitIdentityR31 id=DatabaseCoordinator.activeCommitIdentityR344();
        writeKey=id==null?"LOCAL_TRANSACTION_NO_COMMIT_AUTHORITY":id.commitKey;
        evidence=id==null?UUID.randomUUID().toString():id.payloadHash;
        try(Cursor before=db.rawQuery("SELECT 1 FROM r27_policy WHERE policy_hash=? LIMIT 1",new String[]{child})){
            check(!before.moveToFirst(),"BIRTH_NOT_ABSENT");
        }
    }
    void attach(SQLiteDatabase db,String run,String receipt,Map<String,Object> link){
        if(program==null)return;
        check(db==owner&&token()==transaction&&db.inTransaction(),"BIRTH_CROSSED_TRANSACTION");
        try(Cursor c=db.rawQuery("SELECT state,spec_json,dataset_hash,birth_generation FROM r27_policy WHERE policy_hash=? LIMIT 2",new String[]{child})){
            check(c.moveToFirst()&&"BORN".equals(c.getString(0))&&dataset.equals(c.getString(2))
                  &&generation==c.getInt(3),"BIRTH_RESULT_MISSING");
            equal(program,c.getString(1),"BIRTH_PROGRAM_CHANGED");
            check(!c.moveToNext(),"BIRTH_RESULT_AMBIGUOUS");
        }
        link.put(KEY,body(proposal,child,generation,program,dataset,run,receipt,writeKey,evidence));
    }
    private static Map<String,Object> body(String proposal,String child,int generation,String program,
            String dataset,String run,String receipt,String writeKey,String evidence){
        Map<String,Object> before=new LinkedHashMap<>(),after=new LinkedHashMap<>(),out=new LinkedHashMap<>();
        before.put("candidateKey",child);before.put("state","ABSENT");before.put("rows",0L);
        after.put("candidateKey",child);after.put("state","CREATED");after.put("rows",1L);
        after.put("policyHash",child);after.put("policyState","BORN");after.put("datasetHash",dataset);
        after.put("generation",(long)generation);after.put("programHash",StatsR27.sha256(program));
        String tx=StatsR27.sha256(JsonR27.write(Arrays.asList(writeKey,evidence,child,proposal,generation,run,receipt)));
        before.put("transaction",tx);after.put("transaction",tx);
        out.put("version",VERSION);out.put("before",before);out.put("after",after);
        out.put("writeKey",writeKey);out.put("payloadIdentity",evidence);
        out.put("sourceRun",run);out.put("proposal",proposal);out.put("receipt",receipt);
        out.put("binding",StatsR27.sha256(JsonR27.write(out)));
        return out;
    }
    static void verify(Map<String,Object> row,Map<?,?> payload,Map<?,?> link,PolicySpecR27 actual){
        Map<?,?> action=map(payload.get("actionContractR31")),proof=map(link.get(KEY));
        equal(VERSION,action.get(KEY),"BIRTH_NO_PROBE");
        String program=(String)row.get("policy_spec");
        equal(program,payload.get("candidate"),"BIRTH_ORIGINAL_PROGRAM");
        check(actual.meta!=null&&actual.meta.parents.isEmpty(),"BIRTH_PARENT");
        String key=(String)proof.get("writeKey"),evidence=(String)proof.get("payloadIdentity");
        check(key!=null&&!key.isEmpty()&&evidence!=null&&!evidence.isEmpty(),"BIRTH_COMMIT");
        Map<String,Object> expected=body((String)row.get("proposal"),actual.policyHash(),
            Math.toIntExact(number(row.get("generation"))),program,(String)row.get("dataset"),
            (String)row.get("run"),(String)row.get("receipt"),key,evidence);
        equal(JsonR27.write(expected),JsonR27.write(proof),"BIRTH_EVIDENCE");
    }
}
