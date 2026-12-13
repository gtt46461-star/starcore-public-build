package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.r952.LongCandidateLifecycleR81.*;
import static com.ethk3.novaonepro.r952.LongParentR24.check;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** One RESEARCH seat shared with the earlier foundation wheel. No lease,
 * training or freeze owner is introduced. The physical trace cursor is a
 * bounded scan hint only. It wraps, and is never an identity or a target. */
final class LongOpenR24 {
    private LongOpenR24(){}
    static final String OPEN="r24_long_open",TURN="r24_long_turn",TRIED="r24_long_attempt";
    static final String PREFIX="R24-LONG-";
    static List<String> schemaDefinitions(){
        List<String> ddl=new ArrayList<>();
        ddl.add("CREATE TABLE "+TURN+"(singleton INTEGER PRIMARY KEY CHECK(singleton=1),"
                +"next_open INTEGER NOT NULL CHECK(next_open IN(0,1)),after_row INTEGER NOT NULL CHECK(after_row>=0))");
        ddl.add("CREATE TABLE "+TRIED+"(epoch_hash TEXT NOT NULL,protocol TEXT NOT NULL,abi TEXT NOT NULL,"
                +"issue TEXT NOT NULL,state TEXT NOT NULL CHECK(state IN ('WAIT','BLOCKED','PROPOSED')),"
                +"reason TEXT NOT NULL,updated_at INTEGER NOT NULL,PRIMARY KEY(epoch_hash,protocol,abi))");
        ddl.add("CREATE INDEX r24_long_last ON "+TRIED+"(updated_at)");
        ddl.add("CREATE TABLE "+OPEN+"(source_hash TEXT PRIMARY KEY NOT NULL CHECK(length(source_hash)=64),"
                +"epoch_hash TEXT NOT NULL CHECK(length(epoch_hash)=64),family TEXT NOT NULL CHECK(family IN"
                +"('LINEAR','LOGISTIC','TREE','NEURAL','HYBRID')),digit INTEGER NOT NULL CHECK(digit BETWEEN 0 AND 9),"
                +"parent_id TEXT NOT NULL,parent_hash TEXT NOT NULL CHECK(length(parent_hash)=64),"
                +"ast_hash TEXT NOT NULL CHECK(length(ast_hash)=64),ast TEXT NOT NULL CHECK(length(CAST(ast AS BLOB)) BETWEEN 1 AND 32768),"
                +"source_issue TEXT NOT NULL,intent_id TEXT NOT NULL,action_id TEXT NOT NULL UNIQUE REFERENCES research_action_v2(action_id),"
                +"candidate_id TEXT NOT NULL UNIQUE,coverage_hash TEXT NOT NULL CHECK(length(coverage_hash)=64),"
                +"state TEXT NOT NULL CHECK(state IN('PROPOSED','REGISTERED','NO_OP','HELD')),last_reason TEXT NOT NULL,"
                +"generation INTEGER NOT NULL CHECK(generation>=0),created_at INTEGER NOT NULL,updated_at INTEGER NOT NULL,"
                +"mechanism TEXT NOT NULL,recipe TEXT NOT NULL,definition TEXT NOT NULL,evidence TEXT NOT NULL,"
                +"work TEXT NOT NULL,protocol TEXT NOT NULL,leaf TEXT NOT NULL,artifact TEXT NOT NULL,abi TEXT NOT NULL,"
                +"UNIQUE(epoch_hash,parent_id,parent_hash,recipe,definition,evidence))");
        ddl.add("CREATE UNIQUE INDEX r24_long_seat ON "+OPEN+"((1)) WHERE state='PROPOSED'");
        ddl.add("CREATE INDEX r24_long_parent ON "+OPEN+"(epoch_hash,protocol,abi)");
        ddl.add("CREATE INDEX r24_long_updated ON "+OPEN+"(updated_at)");
        for(String table:new String[]{OPEN,CREATION}){
            String peer=OPEN.equals(table)?CREATION:OPEN;
            ddl.add("CREATE TRIGGER "+table+"_shared_seat BEFORE INSERT ON "+table
                    +" WHEN NEW.state='PROPOSED' AND (EXISTS(SELECT 1 FROM "+peer+" WHERE state='PROPOSED')"
                    +" OR EXISTS(SELECT 1 FROM "+table+" WHERE state='PROPOSED'))"
                    +" BEGIN SELECT RAISE(ABORT,'LONG_PROPOSAL_CAPACITY'); END");
        }
        ddl.add("CREATE TRIGGER r24_long_no_replace BEFORE INSERT ON "+OPEN
                +" WHEN NEW.state<>'PROPOSED' OR NEW.generation<>0 OR EXISTS(SELECT 1 FROM "+OPEN
                +" WHERE source_hash=NEW.source_hash OR candidate_id=NEW.candidate_id OR action_id=NEW.action_id OR"
                +" (epoch_hash=NEW.epoch_hash AND parent_id=NEW.parent_id AND parent_hash=NEW.parent_hash"
                +" AND recipe=NEW.recipe AND definition=NEW.definition AND evidence=NEW.evidence))"
                +" BEGIN SELECT RAISE(ABORT,'LONG_OPEN_REPLACE'); END");
        ddl.add("CREATE TRIGGER r24_long_identity BEFORE UPDATE OF source_hash,epoch_hash,family,digit,parent_id,"
                +"parent_hash,ast_hash,ast,source_issue,intent_id,action_id,candidate_id,coverage_hash,created_at,mechanism,"
                +"recipe,definition,evidence,work,protocol,leaf,artifact,abi ON "+OPEN
                +" BEGIN SELECT RAISE(ABORT,'LONG_OPEN_IMMUTABLE'); END");
        ddl.add("CREATE TRIGGER r24_long_transition BEFORE UPDATE ON "+OPEN
                +" WHEN OLD.state<>'PROPOSED' OR NEW.generation<>OLD.generation+1 OR NEW.state='PROPOSED'"
                +" BEGIN SELECT RAISE(ABORT,'LONG_OPEN_TERMINAL'); END");
        ddl.add("CREATE TRIGGER r24_long_permanent BEFORE DELETE ON "+OPEN
                +" BEGIN SELECT RAISE(ABORT,'LONG_OPEN_PERMANENT'); END");
        return ddl;
    }

    /** null gives this turn to the original wheel. An empty result is one
     * visited page, with no more than 16 new traces examined in this turn. */
    static String pick(SQLiteDatabase db,String epoch,String source){
        check(db.inTransaction(),"PICK_TX");
        db.execSQL("INSERT OR IGNORE INTO "+TURN+" VALUES(1,0,0)");
        long after;boolean open;
        try(Cursor c=db.rawQuery("SELECT next_open,after_row FROM "+TURN+" WHERE singleton=1",null)){
            check(c.moveToFirst(),"TURN");open=c.getInt(0)==1;after=c.getLong(1);
        }
        if(!open){
            db.execSQL("UPDATE "+TURN+" SET next_open=1 WHERE singleton=1");
            return null;
        }
        String result="";long last=0;int n=0;
        // The inner LIMIT prevents a stale or empty catalogue from monopolizing
        // a turn. A VACUUM or an interruption can only cause a later revisit.
        try(Cursor c=db.rawQuery("SELECT q.r,q.protocol,w.work_id,a.state,a.issue,o.source_hash FROM"
                +" (SELECT rowid AS r,protocol,role FROM "+CreationLedgerR24.TRACE
                +" WHERE rowid>? ORDER BY rowid LIMIT 16) q"
                +" LEFT JOIN "+CreationLedgerR24.FORM+" f ON f.protocol=q.protocol AND q.role='DEVELOPMENT' AND f.role=q.role"
                +" LEFT JOIN "+RuleStreamR24.WORK+" w ON w.ast_hash=f.ast AND w.state='REGISTERED'"
                +" LEFT JOIN "+TRIED+" a ON a.epoch_hash=? AND a.protocol=q.protocol AND a.abi=?"
                +" LEFT JOIN "+OPEN+" o ON o.epoch_hash=? AND o.protocol=q.protocol AND o.abi=? ORDER BY q.r",
                new String[]{""+after,epoch,LongRecipeR24.ABI,epoch,LongRecipeR24.ABI})){
            while(c.moveToNext()){
                last=c.getLong(0);n++;
                if(c.isNull(2)||!c.isNull(5))continue;
                if(!c.isNull(3)&&(!"WAIT".equals(c.getString(3))||source.equals(c.getString(4))))continue;
                result=c.getString(1);break;
            }
        }
        db.execSQL("UPDATE "+TURN+" SET next_open=0,after_row=? WHERE singleton=1",
                new Object[]{result.isEmpty()&&n<16?0:last});
        return result;
    }
    private static void record(SQLiteDatabase db,String epoch,String protocol,String issue,String state,String reason){
        check(db.inTransaction(),"RESULT_TX");
        db.execSQL("INSERT OR IGNORE INTO "+TRIED+" VALUES(?,?,?,?,'WAIT','',?)",
                new Object[]{epoch,protocol,LongRecipeR24.ABI,issue,System.currentTimeMillis()});
        db.execSQL("UPDATE "+TRIED+" SET issue=?,state=?,reason=?,updated_at=?"
                +" WHERE epoch_hash=? AND protocol=? AND abi=? AND state='WAIT'",
                new Object[]{issue,state,reason,System.currentTimeMillis(),epoch,protocol,LongRecipeR24.ABI});
    }
    static String maintain(DbStore store,String epoch,String issue,String protocol,long deadlineNs){
        if(protocol.isEmpty())return "LONG_WAIT:OPEN_PAGE";
        try(MemoryBudgetCP4.Lease ignored=RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().acquire(4L<<20)){
            LongParentR24 p=new LongParentR24(store.readable(),epoch,protocol);
            if(interrupted(deadlineNs))return "LONG_YIELD";
            Coverage coverage=prepareCoverage(store,p.extension.parent,epoch,issue);
            if(interrupted(deadlineNs))return "LONG_YIELD";
            return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R81_LONG_PROPOSE",tx->{
                if(interrupted(deadlineNs))return "LONG_YIELD";
                proposeOpen(tx,p,coverage);
                record(tx,epoch,protocol,issue,"PROPOSED",p.source);
                return "LONG_OPEN_PROPOSAL_READY";
            });
        }catch(ResearchWorkBudgetR927.Yield|RuntimeResourceAuditR927.BudgetExceeded y){throw y;}
        catch(RuntimeException failure){
            String reason=failure.getMessage();
            boolean fixed=false;
            if("ALGORITHM_MEMORY_BUDGET".equals(reason))return "LONG_WAIT:WAIT_RESOURCE";
            if(failure instanceof DevelopmentProductionCP12.Wait)reason=((DevelopmentProductionCP12.Wait)failure).reason;
            else if(failure instanceof IllegalArgumentException||isSourceFailure(reason)){
                if(reason==null||!reason.matches("[A-Z0-9_]{1,128}"))reason="LONG_OPEN_INVALID_INPUT";
                fixed=reason.startsWith("LONG_FEATURE_")||reason.startsWith("LONG_NODE_")
                        ||reason.startsWith("LONG_FACTORY_")||"LONG_OPEN_NO_TARGET_DIGIT".equals(reason)
                        ||"LONG_OPEN_EXTERNAL_BINDING".equals(reason);
            }else throw failure;
            final String code=reason,state=fixed?"BLOCKED":"WAIT";
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_LONG_TURN",tx->{
                record(tx,epoch,protocol,issue,state,code);return true;
            });
            return "LONG_"+state+":"+code;
        }
    }
    private static boolean interrupted(long deadlineNs){
        return RealtimePressureGateR811.hasActiveCriticalWork()||SettlementExecutionGateR819.isActive()
                ||System.nanoTime()+75_000_000L>=deadlineNs;
    }
    static boolean isSourceFailure(String code){
        return code!=null&&(code.startsWith("LONG_OPEN_")||code.startsWith("LONG_PARENT_")
                ||code.startsWith("LONG_REGISTER_SPEC_")||code.startsWith("R24_RULE_SOURCE_")
                ||"STALE_RULE_SEED".equals(code));
    }

    static void insert(SQLiteDatabase db,LongParentR24 p,Coverage coverage,String intent,String action,String candidate,long now){
        LongRecipeR24 r=p.extension;
        db.execSQL("INSERT INTO "+OPEN+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,'PROPOSED','',0,?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{p.source,p.epoch,r.parent.family.name(),r.digit,p.id,r.parent.structuralHash,
                        r.child.ast.structuralHash,r.child.ast.canonical,coverage.source,intent,action,candidate,coverage.hash,now,now,
                        p.mechanism,r.recipe,r.definition,p.evidence,p.work,p.protocol,r.leaf,p.artifact,LongRecipeR24.ABI});
    }
    static LongParentR24 reopen(SQLiteDatabase db,Creation c){
        String protocol;
        try(Cursor row=db.rawQuery("SELECT protocol FROM "+OPEN+" WHERE source_hash=? AND action_id=? AND state='PROPOSED'",
                new String[]{c.source,c.action})){
            check(row.moveToFirst(),"PROPOSAL_ABSENT");protocol=row.getString(0);
        }
        LongParentR24 p;
        try{p=new LongParentR24(db,c.epoch,protocol);}
        catch(IllegalArgumentException|IllegalStateException failure){
            if("ALGORITHM_MEMORY_BUDGET".equals(failure.getMessage())||isSourceFailure(failure.getMessage()))throw failure;
            throw new IllegalArgumentException("LONG_OPEN_SOURCE_INVALID",failure);
        }
        check(c.source.equals(p.source)&&c.parent.equals(p.id)&&c.parentHash.equals(p.extension.parent.structuralHash)
                &&c.encoded.equals(p.extension.child.ast.canonical)&&c.astHash.equals(p.extension.child.ast.structuralHash)
                &&c.family.equals(p.extension.parent.family.name())&&c.ordinal==p.extension.digit,"DRIFT");
        verify(db,c.action,c.candidate,"PROPOSED",p.wire(c.coverage));
        return p;
    }
    static void guard(SQLiteDatabase db,LongParentR24 p,Creation c){
        p.guard(db);
        exactParent(db,c.parent,p.extension.parent);
        // The specs already exist. Do not repair a deleted source in this transaction.
        check(specs(db,p.extension.child.ast).size()==p.extension.child.specs.size(),"SPEC_COUNT");
        verify(db,c.action,c.candidate,"PROPOSED",p.wire(c.coverage));
    }
    /** Historical results can still be audited when a parent later retires.
     * Follow the immutable registration and lineage, not its current seat. */
    static void verify(SQLiteDatabase db,String action,String candidate,String state,String wire){
        try(Cursor c=db.rawQuery("SELECT o.source_hash,o.epoch_hash,o.parent_id,o.parent_hash,o.recipe,o.definition,"
                +"o.evidence,o.mechanism,o.protocol,o.work,o.artifact,o.leaf,o.digit,o.coverage_hash,o.ast_hash,"
                +"a.proposal_json,a.evidence_hash,a.protocol_hash,a.finding_id,a.parent_hashes_json"
                +" FROM "+OPEN+" o JOIN research_action_v2 a ON a.action_id=o.action_id"
                +" WHERE o.action_id=? AND o.candidate_id=? AND o.state=? AND o.abi=? AND a.state=?",
                new String[]{action,candidate,state,LongRecipeR24.ABI,"PROPOSED".equals(state)?"PROPOSED":"WAIT_FUTURE"})){
            check(c.moveToFirst(),"AUTHORITY");
            String source=sha256("R24_LONG_CHILD_1|"+c.getString(1)+'|'+c.getString(2)+'|'+c.getString(3)
                    +'|'+c.getString(4)+'|'+c.getString(5)+'|'+c.getString(6));
            String proof=sha256("R81_LONG_EVIDENCE|"+source+'|'+c.getString(14)+'|'+c.getString(13));
            String expected=StrictCanonicalJson.write(ModernSeedFactoryCP12.fields("source","LONG_SUMMARY_CHILD_R81",
                    "epochHash",c.getString(1),"coverageHash",c.getString(13),"abi",LongRecipeR24.ABI,
                    "parentId",c.getString(2),"parentHash",c.getString(3),"protocol",c.getString(8),
                    "work",c.getString(9),"artifact",c.getString(10),"mechanism",c.getString(7),
                    "recipe",c.getString(4),"definition",c.getString(5),"sourceEvidence",c.getString(6),
                    "targetSpec",c.getString(11),"digit",c.getInt(12),"sourceHash",source));
            check(source.equals(c.getString(0))&&candidate.equals(PREFIX+c.getString(14).substring(0,24))
                    &&action.equals(sha256("R81_LONG_ACTION|"+proof))&&proof.equals(c.getString(16))
                    &&sha256("R81_LONG_EXPERIMENT|"+proof).equals(c.getString(17))
                    &&sha256("R81_LONG_FINDING|"+proof).equals(c.getString(18))
                    &&StrictCanonicalJson.writeContext(Collections.singletonList(c.getString(3))).equals(c.getString(19))
                    &&expected.equals(wire)&&wire.equals(c.getString(15)),"ACTION_IDENTITY");
        }
    }
    static void report(SQLiteDatabase db,Map<String,Object> out){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{OPEN})){
            if(!c.moveToFirst())return;
        }
        out.put("longOpenDevelopment",TrainingEvidenceR24.rows(db,"SELECT epoch_hash,source_hash,parent_id,parent_hash,"
                +"family,mechanism,protocol,work,artifact,recipe,definition,evidence,leaf,digit,coverage_hash,action_id,"
                +"candidate_id,ast_hash,state,last_reason FROM "+OPEN+" ORDER BY updated_at DESC LIMIT 32"));
        out.put("longOpenAttempts",TrainingEvidenceR24.rows(db,"SELECT epoch_hash,protocol,abi,issue,state,reason"
                +" FROM "+TRIED+" ORDER BY updated_at DESC LIMIT 32"));
    }
}
