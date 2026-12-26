package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.IOException;
import java.util.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.*;
import static com.ethk3.novaonepro.r952.ModernFamilyFactoryCP12.*;

/** Consume append-only recipe/seed pointers under the existing IMPORT wheel.
 * Publishing child + input + protocol + TRAIN always goes through the Director. */
final class RuleDirectorR24 {
    private RuleDirectorR24(){}
    static String hash(String text){return V51ChecksumEngine.sha256(text);}
    static long now(){return System.currentTimeMillis();}
    static long mono(){return TimeSourceR811.monoNowMs();}
    private static final class Turn {
        final Ticket task;final int added;
        Turn(Ticket task,int added){this.task=task;this.added=added;}
    }
    private static boolean interrupted(long end){
        return System.nanoTime()+50000000L>=end||RealtimePressureGateR811.hasActiveCriticalWork()
                ||SettlementExecutionGateR819.isActive();
    }
    static String turn(DbStore store,long end){
        if(interrupted(end))return "RULE_YIELD:PRIORITY_OR_TIME";
        SQLiteDatabase catalog=store.readable();
        RuleSearchR24.Proposal proposal;
        long generation=ImportDutyR35.generation(catalog,ImportDutyR35.RULE);
        // Verify membership on a reader. The writer checks the immutable
        // ordered tail, CP12 generation and selected source once more.
        long pulse=number(catalog,"SELECT pulse FROM "+RuleStreamR24.WHEEL+" WHERE singleton=1");
        boolean recovery=ImportDutyR35.paying(catalog,ImportDutyR35.RULE);
        Checkpoint cp=(pulse+1)%4==0||recovery?verifiedVersionR24(catalog,""):null;
        if(cp!=null&&RuleSearchR24.scheduled(catalog)&&!interrupted(end)){
            try(MemoryBudgetCP4.Lease l=RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().acquire(1L<<20)){
                proposal=RuleSearchR24.prepare(catalog,now());
            }catch(IllegalStateException pressure){
                if("ALGORITHM_MEMORY_BUDGET".equals(pressure.getMessage()))return "RULE_WAIT:MEMORY_PRESSURE";
                throw pressure;
            }
        }else proposal=null;
        if(interrupted(end))return "RULE_YIELD:PRIORITY_OR_TIME";
        Turn turn=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_RULE_TURN",db->{
            if(ImportDutyR35.generation(db,ImportDutyR35.RULE)!=generation)return null;
            db.execSQL("UPDATE "+RuleStreamR24.WHEEL+" SET pulse=pulse+1 WHERE singleton=1 AND pulse=?",new Object[]{pulse});
            if(number(db,"SELECT changes()")!=1)return null;
            long at=now();
            String state="pulse="+(pulse+1);
            if(!recovery&&(pulse+1)%4!=0||interrupted(end)){
                boolean owed=recovery||(pulse+1)%4==0;
                ImportDutyR35.reached(db,ImportDutyR35.RULE,generation,owed?"REALTIME_YIELD":"PULSE",state,at,at,owed);
                return null;
            }
            if(cp==null||!same(cp,readCheckpoint(db))||!SeedBindingR35.current(db,cp)){
                ImportDutyR35.reached(db,ImportDutyR35.RULE,generation,cp==null?"WAIT_ORDERED_PREFIX":"PREFIX_CHANGED",
                        state,at,at+250,cp!=null);
                return null;
            }
            int verified=cp.material.row;
            state+="|material="+verified+"|prefix="+cp.material.prefix;
            int added=appendPage(db,verified,end-50000000L);
            int registered=(int)number(db,"SELECT revision FROM "+RuleStreamR24.WHEEL);
            if(registered<RECIPES.length){
                appendRule(db,new RuleProgramR24(RECIPES[registered]),now());
                db.execSQL("UPDATE "+RuleStreamR24.WHEEL+" SET revision=revision+1");
            }
            if(proposal!=null&&!interrupted(end)){
                String result=RuleSearchR24.commit(db,proposal,now());
                if("OPERATOR_READY".equals(result))added++;
                ImportDutyR35.note(db,"RULE","RECIPE",result,state,at,at);
            }
            state+="|indexed="+number(db,"SELECT coalesce(max(entry),0) FROM "+INDEX)
                    +"|recipes="+number(db,"SELECT revision FROM "+RuleStreamR24.WHEEL);
            if(interrupted(end)){
                ImportDutyR35.reached(db,ImportDutyR35.RULE,generation,"INDEX_YIELD",state,at,at,true);
                return new Turn(null,added);
            }
            // Only bound the pending horizon. Old pairs and new rules remain reachable.
            if(number(db,"SELECT count(*) FROM "+WORK+" WHERE state IN('QUEUED','WAIT','BUILDING')")<2*SEATS)
                enqueue(db,now());
            boolean available=ResearchDirectorR952.trainingQueueHasCapacityR65(db);
            Ticket ticket=available&&!interrupted(end)?claim(db,now(),mono()):null;
            long seats=SEATS-number(db,"SELECT count(*) FROM "+WORK+" WHERE state='BUILDING'");
            String cause=!available?"WAIT_TRAIN_QUEUE":ticket!=null?"CLAIMED":
                    seats<=0?"NO_SEATS":added>0?"INDEXED":"WAIT_RUNNABLE_WORK";
            ImportDutyR35.reached(db,ImportDutyR35.RULE,generation,cause,state+"|seats="+seats,at,
                    at+(available?0:1000),false);
            return new Turn(ticket,added);
        });
        if(turn==null)return null;
        Ticket t=turn.task;
        if(t==null)return turn.added==0?null:"RULE_INDEX_ADVANCED:"+turn.added;
        try{
            if(interrupted(end))return finish(store,t,"WAIT","REALTIME_PRIORITY",250);
            if(t.action==null){
                try(MemoryBudgetCP4.Lease memory=RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().acquire(1L<<20)){
                    return prepare(store,t,end);
                }
            }
            return consume(store,t,end);
        }catch(DevelopmentProductionCP12.Wait wait){
            return finish(store,t,"WAIT",wait.reason,5000);
        }catch(IOException unavailable){
            return finish(store,t,"WAIT","WAIT_INPUT_IO",5000);
        }catch(ResearchWorkBudgetR927.Yield|RuntimeResourceAuditR927.BudgetExceeded pause){
            return finish(store,t,"WAIT","REALTIME_PRIORITY",500);
        }catch(ResearchTaskQueueR967.Capacity full){
            return finish(store,t,"WAIT","TASK_BACKPRESSURE",5000);
        }catch(DatabaseCoordinator.WriteRejectedR31 unknown){
            // Commit state may be unresolved. The next turn reopens the exact
            // durable generation and input. Never synthesize a terminal verdict.
            throw unknown;
        }catch(IllegalArgumentException invalid){
            return finish(store,t,"REJECTED","INVALID_GRAPH:"+invalid.getMessage(),0);
        }catch(IllegalStateException invalid){
            if("ALGORITHM_MEMORY_BUDGET".equals(invalid.getMessage()))return finish(store,t,"WAIT","MEMORY_PRESSURE",1000);
            String terminal=terminalPreparationReasonCP12(invalid);
            if(terminal!=null)return finish(store,t,"REJECTED",terminal,0);
            throw invalid;
        }
    }
    static String latest(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT d.issue FROM draws d JOIN "+DbHelper.TABLE_R811_DRAW_CANONICAL+
                " c ON c.target_issue=d.issue AND c.status='CONFIRMED_CANONICAL_DRAW' AND c.canonical_draw_hash=d.draw_hash_v2"
                +" WHERE d.dirty=0 ORDER BY d.issue DESC LIMIT 1",null)){
            if(c.moveToFirst()&&TargetIssueResolver.isValid(c.getString(0)))return c.getString(0);
            throw new DevelopmentProductionCP12.Wait("WAIT_AUTHORITATIVE_DRAW");
        }
    }
    static SeedRow source(SQLiteDatabase db,long entry,int position){
        try(Cursor c=db.rawQuery("SELECT s.seed_hash,s.source_seed_id,s.source_hash,s.graph_json FROM "+INDEX+
                " i JOIN "+SOURCE+" s ON s.seed_hash=i.seed_hash AND s.position=i.position AND s.source_hash=i.source_hash"
                +" AND s.compiler_revision=i.revision WHERE i.entry=? AND i.position=? AND s.compiler_revision=?"
                +" AND s.state='VALIDATED'",new String[]{""+entry,""+position,REVISION})){
            if(!c.moveToFirst())throw new IllegalArgumentException("STALE_RULE_SEED");
            String line=StrictCanonicalJson.write(fields("graphHash",c.getString(0),"seedId",c.getString(1),
                    "sourceSha256",c.getString(2),"graph",StrictCanonicalJson.readObject(c.getString(3))));
            SeedRow row=new SeedRow(line,0,db);
            if(SeedBindingR35.catalog(db)){
                Checkpoint cp=readCheckpoint(db);
                if(cp==null||cp.baseRow!=cp.material.row||!cp.scan.fullyVerified()||!SeedBindingR35.current(db,cp))
                    throw new DevelopmentProductionCP12.Wait("WAIT_MOLECULE_CATALOG_VERIFICATION");
                SeedBindingR35.verifyRow(db,row);
            }
            if(row.position!=position)throw new IllegalArgumentException("RULE_SEED_POSITION");
            return row;
        }
    }
    static CandidateAstR952 lower(SQLiteDatabase db,Ticket t,SeedRow a,SeedRow b){
        return lower(db,new RuleProgramR24(t.program),a,b);
    }
    static CandidateAstR952 lower(SQLiteDatabase db,RuleProgramR24 program,SeedRow a,SeedRow b){
        Map<String,AtomSpecCP4> specs=new TreeMap<>();
        for(CandidateAstR952 graph:new CandidateAstR952[]{a.ast,b.ast}){
            for(AtomSpecCP4 spec:registered(db,graph)){
                if(spec.requiresBinding||spec.requiresSummary||"RETIRED".equals(spec.state))
                    throw new IllegalArgumentException("RULE_INPUT_UNAVAILABLE");
                specs.put(spec.atomId,spec);
            }
        }
        return lowerR24(program,a.ast,b.ast,new ArrayList<>(specs.values()));
    }
    private static String action(String work){return hash("R24_RULE_ACTION_V1|"+work);}
    private static String candidate(CandidateAstR952 ast){return "CP12-RULE-"+ast.structuralHash.substring(0,24);}
    private static String finding(String work){return hash("R24_RULE_FINDING|"+work);}
    private static String evidence(Ticket t,CandidateAstR952 ast,String first,String second,String source){
        return StrictCanonicalJson.write(fields("rule",t.program,"work",t.work,"first",first,"second",second,
                "ast",ast.structuralHash,"cutoff",source,"position",t.position,"role","UNTRAINED_RESEARCH_ONLY"));
    }
    static void checkSource(SQLiteDatabase db,SeedRow row){
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+SOURCE+" WHERE seed_hash=? AND source_hash=? AND source_seed_id=?"
                +" AND position=? AND graph_json=? AND compiler_revision=? AND state='VALIDATED'",
                new String[]{row.hash,row.sourceHash,row.sourceId,""+row.position,row.graphJson,REVISION})){
            require(c.moveToFirst(),"R24_RULE_SOURCE_CAS");
        }
    }
    static boolean propose(SQLiteDatabase db,Ticket t,CandidateAstR952 ast,GraphMeaningR24 meaning,SeedRow a,SeedRow b,String issue){
        require(owns(db,t,mono()),"R24_RULE_PROPOSAL_LEASE");
        checkSource(db,a);checkSource(db,b);
        if(!issue.equals(latest(db)))throw new DevelopmentProductionCP12.Wait("TARGET_SUPERSEDED");
        String json=evidence(t,ast,a.hash,b.hash,issue),proof=hash(json),act=action(t.work),find=finding(t.work);
        String boundary=TargetIssueResolver.next(issue).targetIssue;
        long at=now();
        String duplicate=RuleSearchR24.link(db,t,ast.structuralHash,meaning,a.hash,b.hash,at);
        if(!duplicate.isEmpty()){
            release(db,t,"DUPLICATE",duplicate,null,at,0);return false;
        }
        db.execSQL("INSERT INTO research_finding_v2(finding_id,game_code,candidate_version,source_issue,"
                +"episode_start_issue,problem_type,severity,evidence_hash,evidence_json,hypothesis,falsification_test,state,created_at,updated_at)"
                +" VALUES(?,'PK10',?,?,?,'SCALAR_COMPOSITION','P2',?,?,?,?,'PLANNED',?,?)",
                new Object[]{find,candidate(ast),issue,issue,proof,json,
                    t.program+" may improve validation loss over the individual factors",
                    "Reject duplicates or failure of paired ablation and separate future gates",at,at});
        db.execSQL("INSERT INTO research_action_v2(action_id,finding_id,action_type,operator,proposal_json,evidence_hash,"
                +"seed,parent_hashes_json,protocol_hash,planned_endpoint,alpha_identity,state)"
                +" VALUES(?,?,'NEW_FAMILY','CREATE',?,?,0,'[]',?,360,'','PROPOSED')",
                new Object[]{act,find,json,proof,hash("R24_SCALAR_COMPOSITION|"+proof)});
        db.execSQL("INSERT INTO research_action_input_boundary_cp12 VALUES(?,?,?,?,?,?)",
                new Object[]{act,issue,boundary,proof,hash("CP12_ACTION_BOUNDARY|"+act+'|'+issue+'|'+boundary+'|'+proof),at});
        if(SeedBindingR35.catalog(db)){
            SeedBindingR35.use(db,act,0,a,t.program,ast.structuralHash,issue,at);
            SeedBindingR35.use(db,act,1,b,t.program,ast.structuralHash,issue,at);
        }
        db.execSQL("UPDATE "+WORK+" SET action_id=?,source_issue=?,ast=?,ast_hash=? WHERE work_id=? AND action_id IS NULL",
                new Object[]{act,issue,ast.canonical,ast.structuralHash,t.work});
        require(number(db,"SELECT changes()")==1,"R24_RULE_PROPOSAL_COLLISION");
        release(db,t,"QUEUED","GRAPH_COMPILED",null,at,0);return true;
    }
    private static String prepare(DbStore store,Ticket t,long end){
        SQLiteDatabase db=store.readable();
        String issue=latest(db);
        SeedRow a=source(db,t.left,t.position),b=source(db,t.right,t.position);
        CandidateAstR952 ast=lower(db,t,a,b);
        if(interrupted(end))return finish(store,t,"WAIT","REALTIME_PRIORITY",500);
        int required=ast.graphSpec.manifest.requiredHistory;
        if(!DevelopmentInputCP9.fitsR24(required))
            return finish(store,t,"REJECTED",developmentHistoryWaitR342(store,issue,required),5000);
        CandidateCompilerR952.Program program=CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,DevelopmentProductionCP12.readSpecs(db,ast));
        if(WindowAdmissionR24.bound(program))return finish(store,t,"REJECTED","R24_RULE_NOT_DRAW_ONLY",5000);
        WindowAdmissionR24.Plan window=WindowAdmissionR24.check(db,program,issue,false,false);
        if(!window.reason.isEmpty()){
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_RULE_HISTORY",tx->{
                window.record(tx,"RULE");return true;
            });
            return finish(store,t,"WAIT",window.proposalWait(),5000);
        }
        GraphMeaningR24 meaning=new GraphMeaningR24(ast,program.specs);
        return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_RULE_PROPOSE",tx->{
            window.record(tx,"RULE");return propose(tx,t,ast,meaning,a,b,issue);
        })?"RULE_PROPOSED":"RULE_DUPLICATE";
    }
    static void requireBirth(SQLiteDatabase db,Ticket t,String task,String candidate,String protocol,String input,boolean initial){
        try(Cursor c=db.rawQuery("SELECT c.future_n,c.may_create_real,c.state,q.status FROM "+WORK+" w"
                +" JOIN research_action_v2 a ON a.action_id=w.action_id JOIN r952_candidate c ON c.candidate_id=a.child_id"
                +" AND c.structural_hash=w.ast_hash AND c.ast=w.ast JOIN research_training_protocol_v2 p ON p.candidate_id=c.candidate_id"
                +" AND p.ast_hash=c.structural_hash JOIN "+ResearchTaskQueueR967.TABLE+" q ON q.authority_ref=a.action_id"
                +" AND q.candidate_id=c.candidate_id AND q.input_hash=p.input_hash AND q.stream_seq=p.protocol_hash"
                +" AND q.target_issue=p.registered_issue WHERE w.work_id=? AND a.action_id=? AND c.candidate_id=?"
                +" AND q.kind='TRAIN_CANDIDATE' AND q.task_id=? AND p.protocol_hash=? AND p.input_hash=?",
                new String[]{t.work,t.action,candidate,task,protocol,input})){
            require(c.moveToFirst(),"R24_RULE_TRAIN_ABSENT");
            if(initial)require(c.getInt(0)==0&&c.getInt(1)==0&&"NURSERY".equals(c.getString(2))&&"PENDING".equals(c.getString(3)),
                    "R24_RULE_INHERITED_AUTHORITY");
            require(!c.moveToNext(),"R24_RULE_DUPLICATE_BIRTH");
        }
    }
    private static String consume(DbStore store,Ticket t,long end)throws IOException{
        SQLiteDatabase db=store.readable();String cutoff=latest(db);
        SeedRow a,b;CandidateAstR952 ast;
        try(MemoryBudgetCP4.Lease memory=RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().acquire(1L<<20)){
            a=source(db,t.left,t.position);b=source(db,t.right,t.position);ast=lower(db,t,a,b);
        }
        require(t.ast.equals(ast.canonical)&&t.astHash.equals(ast.structuralHash)&&action(t.work).equals(t.action),
                "R24_RULE_REOPEN_DRIFT");
        if(interrupted(end))return finish(store,t,"WAIT","REALTIME_PRIORITY",250);
        String candidate=candidate(ast),proof=hash(evidence(t,ast,a.hash,b.hash,t.selection));
        String target=TargetIssueResolver.next(cutoff).targetIssue;
        try(DevelopmentProductionCP12.PreparedProtocol p=ResearchDirectorR952.prepareTrainingProtocolCP5(store,ast,candidate,t.action,target)){
            if(interrupted(end))return finish(store,t,"WAIT","REALTIME_PRIORITY",250);
            String result=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_RULE_COMMIT",tx->{
                require(owns(tx,t,mono()),"R24_RULE_COMMIT_LEASE");
                checkSource(tx,a);checkSource(tx,b);
                SeedBindingR35.use(tx,t.action,0,a,t.program,ast.structuralHash,t.selection,now());
                SeedBindingR35.use(tx,t.action,1,b,t.program,ast.structuralHash,t.selection,now());
                String intent=ResearchIntentLedgerR952.put(tx,"SCALAR_COMPOSITION",t.ast,"UNTRAINED_NO_FUTURE",
                        "DEVELOPMENT_AND_INDEPENDENT_FUTURE",t.program,1,t.selection);
                ResearchDirectorR952.PreparedEvolution ev=new ResearchDirectorR952.PreparedEvolution(
                        candidate,t.action,"",intent,"",proof);
                String task=ResearchDirectorR952.commitPreparedCandidateCP5(tx,p,ev);
                boolean duplicate=task.startsWith("NO_OP:");
                if(!duplicate)requireBirth(tx,t,task,candidate,p.protocolHash,p.inputHash,true);
                tx.execSQL("UPDATE research_finding_v2 SET state=?,updated_at=? WHERE finding_id=?",
                        new Object[]{duplicate?"HOLD":"EVALUATING",now(),finding(t.work)});
                release(tx,t,duplicate?"DUPLICATE":"REGISTERED",duplicate?task:"TRAIN_OBLIGATION",duplicate?null:task,now(),0);
                return task;
            });
            if(!result.startsWith("NO_OP:"))requireBirth(db,t,result,candidate,p.protocolHash,p.inputHash,false);
            return result;
        }
    }
    private static String finish(DbStore store,Ticket t,String state,String reason,long delay){
        String text=reason.substring(0,Math.min(300,reason.length()));
        return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_RULE_RETRY",db->{
            if(!owns(db,t,mono()))return "RULE_SUPERSEDED";
            if("REJECTED".equals(state)&&t.action!=null){
                db.execSQL("UPDATE research_action_v2 SET state='REJECTED',last_error=? WHERE action_id=? AND state='PROPOSED'",
                        new Object[]{text,t.action});
                require(number(db,"SELECT changes()")==1,"R24_RULE_REJECTION_CAS");
                db.execSQL("UPDATE research_finding_v2 SET state='REJECTED',updated_at=? WHERE finding_id=?",
                        new Object[]{now(),finding(t.work)});
            }
            release(db,t,state,text,null,now(),delay);return "RULE_"+state+":"+text;
        });
    }
}
