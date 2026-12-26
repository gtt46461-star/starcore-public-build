package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.Map;
import static com.ethk3.novaonepro.r952.ModernFamilyFactoryCP12.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.fields;
import static com.ethk3.novaonepro.r952.RuleStreamR24.require;
import static com.ethk3.novaonepro.r952.RuleStreamR24.number;
import static com.ethk3.novaonepro.r952.RuleDirectorR24.*;

/** Prespecified, paired research controls. Each side is proposed before
 * observing either fit. No optimized parameters, credit or rank are shared. */
public final class FactorStudyR24 {
    private FactorStudyR24(){}
    public static final String STEP="R24_FACTOR_STUDY_2";
    static final String TABLE="r24_factor_arm";
    public static void install(SQLiteDatabase db){
        FactorFrontierR24.install(db);
        for(String ddl:armSchema())db.execSQL(ddl);
    }
    public static String[] extensionDDL(){
        String[] result=armSchema();
        for(int i=0;i<result.length;i++)result[i]=result[i].replace("r24_factor_","r35_factor_")
                .replace("pair BETWEEN 0 AND 199","pair BETWEEN 200 AND 2147483646");
        return result;
    }
    private static String[] armSchema(){
        return new String[]{
        "CREATE TABLE IF NOT EXISTS "+TABLE+"(pair INTEGER NOT NULL,side INTEGER NOT NULL,arm TEXT NOT NULL,"
                +"position INTEGER NOT NULL,digit INTEGER NOT NULL,source TEXT NOT NULL,ast TEXT NOT NULL,ast_hash TEXT NOT NULL,"
                +"candidate TEXT NOT NULL UNIQUE,evidence TEXT NOT NULL,proof TEXT NOT NULL,action_id TEXT NOT NULL UNIQUE,"
                +"finding TEXT NOT NULL UNIQUE,generation INTEGER NOT NULL DEFAULT 0,state TEXT NOT NULL DEFAULT 'PENDING',"
                +"reason TEXT NOT NULL DEFAULT '',due INTEGER NOT NULL DEFAULT 0,task TEXT UNIQUE,protocol TEXT UNIQUE,"
                +"input TEXT,calendar TEXT,updated INTEGER NOT NULL,PRIMARY KEY(pair,side),"
                +"CHECK(pair BETWEEN 0 AND 199 AND side IN(0,1) AND position BETWEEN 1 AND 10 AND digit BETWEEN 0 AND 9),"
                +"CHECK(state IN('PENDING','REGISTERED','NO_OP','REJECTED')),"
                +"CHECK((state='REGISTERED')=(task IS NOT NULL AND protocol IS NOT NULL AND input IS NOT NULL AND calendar IS NOT NULL)))",
        "CREATE INDEX IF NOT EXISTS r24_factor_pending ON "+TABLE+"(state,due,pair,side)",
        "CREATE TRIGGER IF NOT EXISTS r24_factor_durable BEFORE DELETE ON "+TABLE+
                " BEGIN SELECT RAISE(ABORT,'R24_FACTOR_DURABLE'); END",
        "CREATE TRIGGER IF NOT EXISTS r24_factor_pair BEFORE INSERT ON "+TABLE+
                " WHEN EXISTS(SELECT 1 FROM "+TABLE+" WHERE candidate=NEW.candidate OR action_id=NEW.action_id OR finding=NEW.finding"
                +" OR (pair=NEW.pair AND (side=NEW.side OR source<>NEW.source OR position<>NEW.position OR digit<>NEW.digit"
                +" OR ast_hash=NEW.ast_hash OR arm=NEW.arm))) OR NEW.state<>'PENDING' OR NEW.generation<>0"
                +" OR NEW.task IS NOT NULL OR NEW.protocol IS NOT NULL OR NEW.input IS NOT NULL OR NEW.calendar IS NOT NULL"
                +" BEGIN SELECT RAISE(ABORT,'R24_FACTOR_COLLISION'); END",
        "CREATE TRIGGER IF NOT EXISTS r24_factor_seal BEFORE UPDATE OF pair,side,arm,position,digit,"
                +"source,ast,ast_hash,candidate,evidence,proof,action_id,finding ON "+TABLE+
                " BEGIN SELECT RAISE(ABORT,'R24_FACTOR_SEALED'); END",
        "CREATE TRIGGER IF NOT EXISTS r24_factor_progress BEFORE UPDATE ON "+TABLE+
                " WHEN OLD.state<>'PENDING' OR NEW.generation<>OLD.generation+1 OR (NEW.state='REGISTERED' AND"
                +" EXISTS(SELECT 1 FROM "+TABLE+" WHERE pair=NEW.pair AND calendar<>NEW.calendar))"
                +" BEGIN SELECT RAISE(ABORT,'R24_FACTOR_STALE_OR_DIFFERENT_CALENDAR'); END"};
    }
    static boolean installed(SQLiteDatabase db){return FeatureProofR24.exists(db,TABLE);}
    static String table(int pair){return pair<200?TABLE:FactorRoundLedgerR35.ARM;}
    static String source(SQLiteDatabase db){
        return FeatureProofR24.exists(db,FactorRoundLedgerR35.ARM)
                ?"(SELECT * FROM "+TABLE+" UNION ALL SELECT * FROM "+FactorRoundLedgerR35.ARM+")":TABLE;
    }
    static void report(SQLiteDatabase db,Map<String,Object> out){
        if(!installed(db))return;
        FactorFrontierR24.report(db,out);
        String all="(SELECT pair,side,position,digit,arm,source,proof,ast_hash,candidate,action_id,generation,"
                +"state,reason,due,task,protocol,input,calendar FROM "+source(db)+" ORDER BY pair DESC,side LIMIT 32)";
        out.put("pairedFactorResearch",TrainingEvidenceR24.rows(db,
                "SELECT a.pair,a.side,a.position,a.digit,a.arm,a.source,a.proof,a.ast_hash,a.candidate,a.action_id,"
                +"a.generation,a.state,a.reason,a.due,a.task,a.protocol,a.input,a.calendar,t.artifact,t.actions,t.scores,"
                +"t.result,f.optimizer_steps,f.gradient_steps,f.weights_changed,f.validation_n,f.hits,u.applied_issue,"
                +"u.record_hash,CASE WHEN r.artifact IS NOT NULL AND t.artifact IS NOT NULL AND t.calendar=r.calendar"
                +" AND t.role=r.role AND t.position=r.position AND t.calendar=a.calendar"
                +" THEN CASE WHEN t.actions=r.actions THEN 'SAME_ACTIONS' ELSE 'DIFFERENT_ACTIONS' END"
                +" ELSE 'NOT_COMPARABLE' END AS same_calendar_development_only"
                +" FROM "+all+" a JOIN "+all+" b ON a.pair=b.pair AND a.side<>b.side"
                +" LEFT JOIN "+CreationLedgerR24.TRACE+" t ON t.protocol=a.protocol"
                +" LEFT JOIN "+CreationLedgerR24.TRACE+" r ON r.protocol=b.protocol"
                +" LEFT JOIN "+TrainingEvidenceR24.FIT+" f ON f.artifact=t.artifact AND f.protocol=a.protocol"
                +" LEFT JOIN "+TrainingEvidenceR24.USE+" u ON u.artifact=t.artifact ORDER BY a.pair DESC,a.side LIMIT 32"));
    }
    private static boolean pause(long end){
        return System.nanoTime()+50000000L>=end||RealtimePressureGateR811.hasActiveCriticalWork()
                ||SettlementExecutionGateR819.isActive();
    }
    static final class Arm {
        final int pair,side,position,digit;
        final FactorArm arm;
        final String issue,json,proof,action,finding,candidate;
        final Proposal graph;
        Arm(SQLiteDatabase db,int pair,int side,String issue){
            this.pair=pair;this.side=side;this.issue=issue;
            position=(2+pair/20)%10+1;digit=pair/2%10;
            arm=FactorArm.values()[pair%2*2+side];
            graph=factorRound(db,position,digit,arm,pair/200);
            String structure=graph.ast.structuralHash;
            candidate="CP12-FACTOR-"+structure.substring(0,24);
            json=StrictCanonicalJson.write(fields("pair",pair,"side",side,"arm",arm.name(),"position",position,
                    "digit",digit,"cutoff",issue,"definition",graph.sourceHash,"ast",structure,"role","PAIRED_DEVELOPMENT_ONLY"));
            proof=hash(json);action=hash("R24_FACTOR_ACTION|"+proof);finding=hash("R24_FACTOR_QUESTION|"+proof);
        }
        void insert(SQLiteDatabase db,long at){
            String boundary=TargetIssueResolver.next(issue).targetIssue;
            if(pair>=200){
                FactorRoundLedgerR35.require(db);
                if(side==0)require(roundReady(db,pair,issue),"R35_FACTOR_REUSED_OR_INCOMPLETE_WINDOW");
            }
            db.execSQL("INSERT INTO "+table(pair)+"(pair,side,arm,position,digit,source,ast,ast_hash,candidate,evidence,"
                    +"proof,action_id,finding,updated) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{pair,side,arm.name(),position,digit,issue,graph.ast.canonical,graph.ast.structuralHash,
                            candidate,json,proof,action,finding,at});
            db.execSQL("INSERT INTO research_finding_v2(finding_id,game_code,candidate_version,source_issue,"
                    +"episode_start_issue,problem_type,severity,evidence_hash,evidence_json,hypothesis,falsification_test,state,created_at,updated_at)"
                    +" VALUES(?,'PK10',?,?,?,'PAIRED_FACTOR','P2',?,?,?,?,'PLANNED',?,?)",
                    new Object[]{finding,candidate,issue,issue,proof,json,pair%2==0?
                            "Does adding (freq20-freq120)*entropy20 improve prediction?":
                            "Does a cross-position lag improve on the own-position lag?",
                            "Compare the prespecified calendar and ablated control. Require separate future evidence.",at,at});
            db.execSQL("INSERT INTO research_action_v2(action_id,finding_id,action_type,operator,proposal_json,evidence_hash,"
                    +"seed,parent_hashes_json,protocol_hash,planned_endpoint,alpha_identity,state)"
                    +" VALUES(?,?,'NEW_FAMILY','CREATE',?,?,0,'[]',?,360,'','PROPOSED')",
                    new Object[]{action,finding,json,proof,hash("R24_FACTOR|"+proof)});
            db.execSQL("INSERT INTO research_action_input_boundary_cp12 VALUES(?,?,?,?,?,?)",
                    new Object[]{action,issue,boundary,proof,hash("CP12_ACTION_BOUNDARY|"+action+'|'+issue+'|'+boundary+'|'+proof),at});
        }
        WindowAdmissionR24.Plan preflight(SQLiteDatabase db){
            CandidateCompilerR952.Program p=CandidateCompilerR952.compile(graph.ast,graph.ast.graphSpec.manifest,graph.specs);
            require(!WindowAdmissionR24.bound(p),"R24_FACTOR_DRAW_ONLY");
            return WindowAdmissionR24.check(db,p,issue,false,false);
        }
    }
    static final class Pending {
        final int pair,side;
        final long generation;
        final String action,source,ast,proof;
        Pending(Cursor c){
            pair=c.getInt(0);side=c.getInt(1);generation=c.getLong(2);
            action=c.getString(3);source=c.getString(4);ast=c.getString(5);proof=c.getString(6);
        }
        boolean owns(SQLiteDatabase db){
            try(Cursor c=db.rawQuery("SELECT 1 FROM "+table(pair)+" WHERE action_id=? AND generation=? AND state='PENDING'",
                    new String[]{action,""+generation})){return c.moveToFirst();}
        }
        void update(SQLiteDatabase db,String state,String reason,long due,String task,DevelopmentProductionCP12.PreparedProtocol p){
            db.execSQL("UPDATE "+table(pair)+" SET generation=generation+1,state=?,reason=?,due=?,updated=?,task=?,protocol=?,"
                    +"input=?,calendar=? WHERE action_id=? AND generation=? AND state='PENDING'",
                    new Object[]{state,reason,due,now(),task,p==null?null:p.protocolHash,p==null?null:p.inputHash,
                            p==null?null:p.screen.calendar,action,generation});
            require(number(db,"SELECT changes()")==1,"R24_FACTOR_GENERATION");
        }
    }
    static Pending next(SQLiteDatabase db,long time){
        Pending row=next(db,time,TABLE);
        if(row!=null||!FeatureProofR24.exists(db,FactorRoundLedgerR35.ARM))return row;
        return next(db,time,FactorRoundLedgerR35.ARM);
    }
    private static Pending next(SQLiteDatabase db,long time,String arms){
        try(Cursor c=db.rawQuery("SELECT pair,side,generation,action_id,source,ast,proof FROM "+arms
                +" WHERE state='PENDING' AND due<=? ORDER BY due,pair,side LIMIT 1",new String[]{""+time})){
            return c.moveToFirst()?new Pending(c):null;
        }
    }
    static int nextPair(SQLiteDatabase db){
        if(FeatureProofR24.exists(db,FactorRoundLedgerR35.ARM)){
            int next=(int)number(db,"SELECT coalesce(max(pair),-1)+1 FROM "+FactorRoundLedgerR35.ARM);
            if(next>0)return next;
        }
        return (int)number(db,"SELECT ifnull(max(pair),-1)+1 FROM "+TABLE);
    }
    // Under the normal IMPORT owner an empty installation used to fill the
    // consecutive capture roster with unpaired proposals before the first
    // comparison was even defined. Use at most one opening turn to declare
    // both sides, then one per previously unattempted side. No effect on an
    // existing cohort, its ordering, the capture cap or direct family wakes.
    static boolean founding(SQLiteDatabase db,boolean catalogTurn,long pulse){
        return catalogTurn&&pulse==1&&nextPair(db)==0
                &&number(db,"SELECT EXISTS(SELECT 1 FROM r952_candidate LIMIT 1)")==0
                &&number(db,"SELECT EXISTS(SELECT 1 FROM "+TrainingEvidenceR24.FIT+" LIMIT 1)")==0;
    }
    static boolean openingSide(boolean catalogTurn,long pulse,Pending pending){
        return catalogTurn&&(pulse==2||pulse==3)&&pending!=null&&pending.pair==0&&pending.generation==0;
    }
    static boolean room(SQLiteDatabase db,int pair){
        if(pair<0||pair==Integer.MAX_VALUE)return false;
        if(pair<200)return number(db,"SELECT count(*) FROM "+TABLE+" WHERE state='PENDING'")<=2;
        if(!FeatureProofR24.exists(db,FactorRoundLedgerR35.ARM)||pair!=nextPair(db))return false;
        long pending=number(db,"SELECT count(*) FROM "+source(db)+" WHERE state='PENDING'");
        return pair%200==0?pending==0:pending<=2;
    }
    // Only a completed, contiguous preregistration range can open another
    // round. The next 120 validation dates must all follow that range.
    static boolean roundReady(SQLiteDatabase db,int pair,String issue){
        if(pair<200)return true;
        int start=(pair/200-1)*200;
        if(!room(db,pair)||!TargetIssueResolver.isValid(issue))return false;
        try(Cursor c=db.rawQuery("SELECT count(*),max(g.last_issue) FROM "+table(start)+" a JOIN "
                +FactorFrontierR24.GROUP+" g ON g.pair=a.pair AND g.last_issue=a.source AND g.position=a.position"
                +" AND (CASE a.side WHEN 0 THEN g.control ELSE g.variant END)=a.proof"
                +" WHERE a.pair BETWEEN ? AND ? AND a.state<>'PENDING'",new String[]{""+start,""+(start+199)})){
            return c.moveToFirst()&&c.getInt(0)==400&&TargetIssueResolver.isValid(c.getString(1))&&
                    TargetIssueResolver.sequenceOrdinalSU1(issue)-TargetIssueResolver.sequenceOrdinalSU1(c.getString(1))>=120;
        }
    }
    private static String propose(DbStore store,SQLiteDatabase db,long end,boolean first){
        int pair=nextPair(db);
        if(!room(db,pair))return null;
        String issue=latest(db);
        if(!roundReady(db,pair,issue))return "FACTOR_WAIT:PRIOR_ROUND_OR_VALIDATION_DATES";
        try(MemoryBudgetCP4.Lease l=RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().acquire(1L<<20)){
            Arm a=new Arm(db,pair,0,issue),b=new Arm(db,pair,1,issue);
            WindowAdmissionR24.Plan wa=a.preflight(db),wb=b.preflight(db);
            if(pause(end))return null;
            return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_FACTOR_PROPOSE",tx->{
                if(pair!=nextPair(tx)||!room(tx,pair)||!issue.equals(latest(tx))||first&&!founding(tx,true,
                        number(tx,"SELECT pulse FROM "+RuleStreamR24.WHEEL+" WHERE singleton=1")))return "FACTOR_SUPERSEDED";
                wa.requireCurrent(tx);wb.requireCurrent(tx);
                wa.record(tx,"FACTOR:A");wb.record(tx,"FACTOR:B");
                if(!wa.reason.isEmpty()||!wb.reason.isEmpty())return "FACTOR_WAIT:"+(!wa.reason.isEmpty()?wa:wb).proposalWait();
                long at=now();a.insert(tx,at);b.insert(tx,at);
                FactorFrontierR24.freeze(tx,a,b,at);
                return "FACTOR_PROPOSED:"+pair;
            });
        }
    }
    private static String consume(DbStore store,SQLiteDatabase db,Pending row,long end)throws java.io.IOException{
        Arm a;
        try(MemoryBudgetCP4.Lease l=RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().acquire(1L<<20)){
            a=new Arm(db,row.pair,row.side,row.source);
        }
        require(a.action.equals(row.action)&&a.graph.ast.canonical.equals(row.ast)&&a.proof.equals(row.proof),
                "R24_FACTOR_REOPEN_DRIFT");
        String target=TargetIssueResolver.next(latest(db)).targetIssue;
        try(DevelopmentProductionCP12.PreparedProtocol p=ResearchDirectorR952.prepareTrainingProtocolCP5(
                store,a.graph.ast,a.candidate,row.action,target)){
            require(p.selectionSourceIssue.equals(row.source)&&p.lastIssue.equals(row.source),"R24_FACTOR_CHANGED_CUTOFF");
            if(pause(end))return retry(store,row,"REALTIME_PRIORITY",500);
            return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_FACTOR_REGISTER",tx->{
                if(!row.owns(tx))return "FACTOR_SUPERSEDED";
                try(Cursor c=tx.rawQuery("SELECT peer.calendar,peer.input,p.seed,p.train_n,p.validation_n"
                        +" FROM "+table(row.pair)+" peer LEFT JOIN research_training_protocol_v2 p ON p.protocol_hash=peer.protocol"
                        +" AND p.candidate_id=peer.candidate WHERE peer.pair=? AND peer.side<>?",
                        new String[]{""+row.pair,""+row.side})){
                    require(c.moveToFirst(),"R24_FACTOR_PEER_ABSENT");
                    if(!c.isNull(0)){
                        if(!p.screen.calendar.equals(c.getString(0)))throw new IllegalArgumentException("FACTOR_CALENDAR_CHANGED");
                        if(!p.inputHash.equals(c.getString(1))||c.isNull(2)||p.seed!=c.getLong(2)
                                ||p.trainN!=c.getInt(3)||p.validationEnd-p.validationFirst!=c.getInt(4))
                            throw new IllegalArgumentException("FACTOR_NOT_MATCHED");
                    }
                }
                String intent=ResearchIntentLedgerR952.put(tx,"PAIRED_FACTOR",row.ast,"UNTRAINED_NO_FUTURE",
                        "DEVELOPMENT_AND_INDEPENDENT_FUTURE",a.arm.name(),1,row.source);
                String task=ResearchDirectorR952.commitPreparedCandidateCP5(tx,p,
                        new ResearchDirectorR952.PreparedEvolution(a.candidate,a.action,"",intent,"",a.proof));
                boolean dup=task.startsWith("NO_OP:");
                if(!dup)try(Cursor c=tx.rawQuery("SELECT 1 FROM research_action_v2 a JOIN r952_candidate c ON c.candidate_id=a.child_id"
                        +" JOIN research_training_protocol_v2 t ON t.candidate_id=c.candidate_id AND c.structural_hash=t.ast_hash"
                        +" JOIN "+ResearchTaskQueueR967.TABLE+" q ON q.candidate_id=c.candidate_id AND q.authority_ref=a.action_id"
                        +" AND q.input_hash=t.input_hash AND q.stream_seq=t.protocol_hash AND q.target_issue=t.registered_issue"
                        +" WHERE a.action_id=? AND c.candidate_id=? AND c.ast=? AND c.future_n=0 AND c.may_create_real=0"
                        +" AND c.state='NURSERY' AND q.kind='TRAIN_CANDIDATE' AND q.status='PENDING' AND q.task_id=?"
                        +" AND t.protocol_hash=? AND t.input_hash=?",
                        new String[]{a.action,a.candidate,row.ast,task,p.protocolHash,p.inputHash})){
                    require(c.moveToFirst()&&!c.moveToNext(),"R24_FACTOR_TRAIN_ABSENT_OR_INHERITED");
                }
                tx.execSQL("UPDATE research_finding_v2 SET state=?,updated_at=? WHERE finding_id=?",
                        new Object[]{dup?"HOLD":"EVALUATING",now(),a.finding});
                row.update(tx,dup?"NO_OP":"REGISTERED",dup?task:"TRAIN_OBLIGATION",0,dup?null:task,dup?null:p);
                return dup?"FACTOR_"+task:"FACTOR_REGISTERED:"+task;
            });
        }
    }
    // A proposed graph was already compiled. Once its pinned catalog has
    // completed, an absent required id cannot arrive from the next import page.
    // Do not infer a failure from wall time, transient pressure or a stale read.
    static boolean lostAtom(SQLiteDatabase db,Pending row,String reason){
        if(!"WAIT_ATOM_REGISTRATION".equals(reason)||!AtomCatalogImportCP12.completeCP12(db))return false;
        for(TypedAtomMoleculeGraphR930.NodeSpec n:CandidateAstR952.parse(row.ast).graphSpec.nodes)
            if(n.kind==TypedAtomMoleculeGraphR930.NodeKind.ATOM)
                try(Cursor c=db.rawQuery("SELECT 1 FROM research_atom_spec_v2 WHERE atom_id=?",new String[]{n.source})){
                    if(!c.moveToFirst())return true;
                }
        return false;
    }
    private static String retry(DbStore store,Pending row,String reason,long delay){
        if(row==null)return "FACTOR_WAIT:"+reason;
        return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_FACTOR_RETRY",tx->{
            if(!row.owns(tx))return "FACTOR_SUPERSEDED";
            boolean lost=lostAtom(tx,row,reason),reject=delay==0||lost;
            String code=lost?"R35_FACTOR_MISSING_CATALOG_MEMBER":reason;
            if(reject){
                tx.execSQL("UPDATE research_action_v2 SET state='REJECTED',last_error=? WHERE action_id=? AND state='PROPOSED'",
                        new Object[]{code,row.action});
                require(number(tx,"SELECT changes()")==1,"R24_FACTOR_ACTION_CHANGED");
                tx.execSQL("UPDATE research_finding_v2 SET state='REJECTED',updated_at=? WHERE finding_id="
                        +"(SELECT finding FROM "+table(row.pair)+" WHERE action_id=?)",new Object[]{now(),row.action});
            }
            row.update(tx,reject?"REJECTED":"PENDING",code,reject?0:now()+delay,null,null);
            return (reject?"FACTOR_REJECTED:":"FACTOR_WAIT:")+code;
        });
    }
    // Never take the empty-install opening on a restored roster. Keep the
    // ordinary one-in-eight cadence, admitting only the first matched pair
    // before unrelated births can fill all sixteen training seats.
    static boolean scheduled(SQLiteDatabase db,long pulse,boolean catalogTurn){
        if(pulse<10||pulse%8!=2)return false;
        if(pulse>=34)return true;
        if(!catalogTurn||number(db,"SELECT EXISTS(SELECT 1 FROM r952_candidate LIMIT 1)")==0)return false;
        return nextPair(db)==0||number(db,"SELECT EXISTS(SELECT 1 FROM "+TABLE
                +" WHERE pair=0 AND state='PENDING' LIMIT 1)")!=0;
    }
    static String turn(DbStore store,long end,boolean catalogTurn){
        if(pause(end))return null;
        SQLiteDatabase db=store.readable();
        long pulse=number(db,"SELECT pulse FROM "+RuleStreamR24.WHEEL+" WHERE singleton=1");
        boolean scheduled=scheduled(db,pulse,catalogTurn);
        if(!scheduled&&(!catalogTurn||pulse>3))return null;
        Pending row=next(db,now());
        boolean first=founding(db,catalogTurn,pulse);
        if(!scheduled&&!first&&!openingSide(catalogTurn,pulse,row))return null;
        try{
            if(row!=null)return consume(store,db,row,end);
            // An upgraded roster gets its first pair on the first ordinary
            // factor turn. It never takes a founding turn from another owner.
            return first||pulse%64==2||nextPair(db)==0?propose(store,db,end,first):null;
        }catch(java.io.IOException unavailable){
            return retry(store,row,"WAIT_INPUT_IO",5000);
        }catch(DevelopmentProductionCP12.Wait w){
            String terminal=terminalPreparationReasonCP12(w);
            return retry(store,row,terminal==null?w.reason:terminal,terminal==null?5000:0);
        }catch(ResearchWorkBudgetR927.Yield|RuntimeResourceAuditR927.BudgetExceeded pause){
            return retry(store,row,"REALTIME_PRIORITY",500);
        }catch(ResearchTaskQueueR967.Capacity full){
            return retry(store,row,"TASK_BACKPRESSURE",5000);
        }catch(DatabaseCoordinator.WriteRejectedR31 unresolved){
            throw unresolved;
        }catch(IllegalArgumentException invalid){
            if(row==null)throw invalid;
            return retry(store,row,"INVALID_FACTOR:"+invalid.getMessage(),0);
        }catch(IllegalStateException unavailable){
            if("ALGORITHM_MEMORY_BUDGET".equals(unavailable.getMessage()))return retry(store,row,"MEMORY_PRESSURE",1000);
            String reason=terminalPreparationReasonCP12(unavailable);
            if(reason!=null)return retry(store,row,reason,0);
            throw unavailable;
        }
    }
}
