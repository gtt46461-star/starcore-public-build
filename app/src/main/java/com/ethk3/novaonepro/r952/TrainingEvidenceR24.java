package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.util.*;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;

/** Keep the original CP8 artifact and receipt bytes intact. Numeric work,
 * selecting a checkpoint, publishing a version and applying it are separate facts. */
public final class TrainingEvidenceR24 {
    private TrainingEvidenceR24(){}
    public static final String FIT="r24_fit_evidence",PAGE="r24_numerical_slice",USE="r24_fit_use";
    static final String DEV="DEVELOPMENT",ROLL="ROLLING_REFIT";
    public static final String HISTORY="r24_replay_manifest";
    public static void install(SQLiteDatabase db){
        DevelopmentScreenR24.install(db);
        WindowClockR24.install(db);
        WindowAdmissionR24.install(db);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+HISTORY+"(protocol TEXT PRIMARY KEY,candidate TEXT NOT NULL,"
                +"input_hash TEXT NOT NULL,source_manifest TEXT NOT NULL,header TEXT NOT NULL,source_epoch INTEGER NOT NULL,"
                +"role TEXT NOT NULL CHECK(role='SCDEV1_ORDERED_REPLAY'),cutoff_kind TEXT NOT NULL CHECK(cutoff_kind='INFERRED_OPEN_MINUS_ONE'),"
                +"first_issue TEXT NOT NULL,last_issue TEXT NOT NULL,first_target TEXT NOT NULL,last_target TEXT NOT NULL,"
                +"position INTEGER NOT NULL,rows INTEGER NOT NULL,abi TEXT NOT NULL,digest TEXT NOT NULL UNIQUE,"
                +"CHECK(rows BETWEEN 441 AND 5000 AND position BETWEEN 1 AND 10 AND first_issue<first_target AND last_issue>=last_target))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+PAGE+"(task TEXT NOT NULL,generation INTEGER NOT NULL,"
                +"input_hash TEXT NOT NULL,prior TEXT NOT NULL,output TEXT NOT NULL,before_cursor TEXT NOT NULL,"
                +"after_cursor TEXT NOT NULL,work_units INTEGER NOT NULL,steps_before INTEGER NOT NULL,steps_after INTEGER NOT NULL,"
                +"elapsed_ns INTEGER NOT NULL,complete INTEGER NOT NULL,committed INTEGER NOT NULL,PRIMARY KEY(task,generation),"
                +"CHECK(work_units>=0 AND (work_units>0 OR complete=1) AND (complete=1 OR prior<>output) AND steps_before<=steps_after))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+FIT+"(artifact TEXT PRIMARY KEY,candidate TEXT NOT NULL,"
                +"role TEXT NOT NULL,protocol TEXT NOT NULL,receipt TEXT NOT NULL,model TEXT NOT NULL,kind TEXT NOT NULL,"
                +"train_n INTEGER NOT NULL,validation_n INTEGER NOT NULL,hits INTEGER NOT NULL,epochs INTEGER NOT NULL,"
                +"best_epoch INTEGER NOT NULL,optimizer_steps INTEGER NOT NULL,selected_steps INTEGER,gradient_steps INTEGER NOT NULL,"
                +"teacher_steps INTEGER NOT NULL,tree_nodes INTEGER NOT NULL,tree_splits INTEGER NOT NULL,"
                +"initial_weights TEXT NOT NULL,selected_weights TEXT NOT NULL,weights_changed INTEGER NOT NULL,"
                +"trained_until TEXT NOT NULL,committed INTEGER NOT NULL,UNIQUE(role,receipt),"
                +"CHECK(train_n BETWEEN 300 AND 1200 AND validation_n=120 AND hits BETWEEN 0 AND validation_n"
                +" AND best_epoch BETWEEN 1 AND epochs AND gradient_steps+teacher_steps=optimizer_steps"
                +" AND (selected_steps IS NULL OR selected_steps BETWEEN 0 AND optimizer_steps)))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_fit_candidate ON "+FIT+"(candidate,role,trained_until)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+USE+"(artifact TEXT NOT NULL,frozen TEXT PRIMARY KEY,model TEXT NOT NULL,"
                +"first_issue TEXT NOT NULL,published INTEGER NOT NULL,applied_issue TEXT,record_hash TEXT,applied INTEGER,"
                +"UNIQUE(artifact,model),CHECK(applied IS NULL OR (applied>=published AND applied_issue>=first_issue)))");
        for(String table:new String[]{PAGE,FIT,HISTORY})db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+
                "_immutable BEFORE UPDATE ON "+table+" BEGIN SELECT RAISE(ABORT,'R24_TRAIN_EVIDENCE_IMMUTABLE'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_fit_use_guard BEFORE UPDATE ON "+USE+
                " WHEN OLD.applied IS NOT NULL OR OLD.frozen<>NEW.frozen OR OLD.artifact<>NEW.artifact"
                +" OR OLD.model<>NEW.model OR OLD.first_issue<>NEW.first_issue OR OLD.published<>NEW.published"
                +" BEGIN SELECT RAISE(ABORT,'R24_TRAIN_APPLICATION_IMMUTABLE'); END");
    }
    // SCDEV1 carries draw times but no observed_at. Never promote this
    // registration to an as-of reconstruction or prospective forecast.
    static void ordered(SQLiteDatabase db,DevelopmentProductionCP12.PreparedProtocol p,Map<String,Object> protocol){
        p.requireOpen();need(db.inTransaction());
        p.screen.insert(db,p.candidateId,p.protocolHash,p.inputHash);
        String first=(String)protocol.get("trainFirst"),last=(String)protocol.get("validationLast");
        String header=V51ChecksumEngine.sha256(p.headerJson),abi=TrainingCodeIdentityR964.SHA256;
        String digest=V51ChecksumEngine.sha256(ReplayAtomR24.ROLE+'|'+p.protocolHash+'|'+p.inputHash+'|'+header+'|'
                +p.historyGeneration+'|'+p.firstIssue+'|'+p.lastIssue+'|'+p.rows+'|'+p.ast.position+'|'+abi);
        db.execSQL("INSERT INTO "+HISTORY+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                p.protocolHash,p.candidateId,p.inputHash,p.sourceManifestHash,header,p.historyGeneration,
                ReplayAtomR24.ROLE,"INFERRED_OPEN_MINUS_ONE",p.firstIssue,p.lastIssue,first,last,p.ast.position,p.rows,abi,digest});
    }
    private static void need(boolean ok){if(!ok)throw new IllegalStateException("R24_TRAIN_EVIDENCE");}
    static final class Slice {
        final String before,after;
        final int work;
        final long start,end,elapsed;
        final boolean complete;
        Slice(String before,String after,long start,long end,int work,long elapsed,boolean complete){
            need(work>=0&&(work>0||complete)&&start>=0&&end>=start&&elapsed>=0);
            this.before=before;this.after=after;this.start=start;this.end=end;this.work=work;
            this.complete=complete;this.elapsed=elapsed;
        }
        void insert(SQLiteDatabase db,Lease task,String old,String fresh,long now){
            need(db.inTransaction()&&ResearchTaskQueueR967.owns(db,task)&&fresh!=null&&(complete||!fresh.equals(old)));
            db.execSQL("INSERT INTO "+PAGE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{task.id,task.generation,
                    task.inputHash,old==null?"":old,fresh,before,after,work,start,end,elapsed,complete?1:0,now});
        }
    }
    static final class Fit {
        final ModelKind kind;
        final DevelopmentScreenR24.Score score;
        final int train,hits,epochs,best,nodes,splits;
        final long steps,teacher,gradients,trainingMask,validMask;
        final Long selected;
        final String initial,weights,issue,rowsHash;
        Fit(DevelopmentTrainerCP9.Dataset data,DevelopmentTrainerCP9.State state,Model trained){
            Modern m=trained.modern();
            need(state.complete()&&m.kind==data.shape.kind&&m.uniqueTrainN==data.trainN);
            score=new DevelopmentScreenR24.Score(state.validationTapeR24(),state.orderedPredictionHash());
            need(score.ce==state.validationCE()&&score.brier==state.validationBrier()&&score.hits==state.validationHits());
            kind=m.kind;train=data.trainN;issue=m.trainedUntil;hits=state.validationHits();
            rowsHash=data.rowsHash;trainingMask=data.seenR35(0,train);validMask=data.seenR35(train,train+120);
            epochs=state.executedEpochs();best=state.selectedEpoch()+1;
            steps=state.optimizerSteps();selected=state.selectedStepsR24();
            gradients=OptimizerR24.supported(kind)?steps:0;teacher=kind==ModelKind.EXPERT_HEDGE?steps:0;
            int internal=0;int[] structure=m.treeFeatures();
            for(int f:structure)if(f>=0)internal++;
            nodes=structure.length;splits=internal;
            initial=DevelopmentTrainerCP9.initialWeightsHash(kind,m.inputDimension,m.featureN,m.expertN,m.seed);
            weights=DevelopmentTrainerCP9.weightHashR24(m.weights());
            need(gradients+teacher==steps&&(selected==null||selected<=steps));
        }
        void commit(SQLiteDatabase db,String artifact,String candidate,String role,String protocol,
                String receipt,String model,long now){
            need(db.inTransaction()&&(DEV.equals(role)||ROLL.equals(role)));
            db.execSQL("INSERT INTO "+FIT+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{artifact,candidate,role,protocol,receipt,model,kind.name(),train,120,hits,epochs,best,
                            steps,selected,gradients,teacher,nodes,splits,initial,weights,initial.equals(weights)?0:1,issue,now});
            score.insert(db,artifact,candidate,role,protocol,model,now);
            AtomPathR35.fit(db,artifact,protocol,rowsHash,trainingMask,validMask);
        }
    }
    public static void publish(SQLiteDatabase db,String artifact,String frozen,String model,String issue){
        publish(db,artifact,frozen,model,issue,artifact);
    }
    static void publish(SQLiteDatabase db,String artifact,String frozen,String model,String issue,String source){
        need(db.inTransaction());
        // Pre-upgrade rows may lack the selected state. Do not invent one.
        db.execSQL("INSERT OR IGNORE INTO "+USE+"(artifact,frozen,model,first_issue,published) SELECT t.artifact,"
                +"e.candidate_id,e.model_hash,e.created_issue,e.created_at FROM "+FIT+" t JOIN "+ResearchEvaluationRunR967.EVAL+
                " e ON e.learner_id=t.candidate AND e.model_hash=t.model AND e.trained_until_issue=t.trained_until"
                +" WHERE t.artifact=? AND e.candidate_id=? AND e.model_hash=? AND e.created_issue=?"
                +" AND e.source_artifact=? AND e.created_issue>t.trained_until",new Object[]{artifact,frozen,model,issue,source});
    }
    public static void applied(SQLiteDatabase db,String frozen,String model,String issue,String record){
        need(db.inTransaction());
        // Only a witnessed, committed predraw with the exact frozen digest qualifies.
        db.execSQL("UPDATE "+USE+" SET applied_issue=?,record_hash=?,applied=(SELECT captured_at FROM "
                +FrozenCandidateAdapterR958.PREDRAW+" WHERE target_issue=? AND candidate_id=? AND record_hash=?)"
                +" WHERE frozen=? AND model=? AND applied IS NULL AND first_issue<=? AND EXISTS(SELECT 1 FROM "
                +FrozenCandidateAdapterR958.PREDRAW+" WHERE target_issue=? AND candidate_id=? AND record_hash=?"
                +" AND settled=0 AND proof_error='' AND captured_at>="+USE+".published)",
                new Object[]{issue,record,issue,frozen,record,frozen,model,issue,issue,frozen,record});
    }
    public static boolean installed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{FIT})){
            return c.moveToFirst();
        }
    }
    public static final String LATEST="SELECT t.candidate_id,t.target_issue,t.artifact_hash,t.payload_hash,"
            +"t.training_kind,t.numeric_updates AS legacy_raw_value,f.kind,f.train_n,f.validation_n,f.hits,"
            +"f.optimizer_steps,f.selected_steps,f.gradient_steps,f.teacher_steps,f.tree_splits,f.weights_changed,"
            +"u.first_issue AS frozen_issue,u.applied_issue,u.record_hash FROM r952_artifact t LEFT JOIN "+FIT+
            " f ON f.artifact=t.artifact_hash AND f.model=t.payload_hash AND f.receipt=t.development_receipt_hash"
            +" LEFT JOIN "+USE+" u ON u.artifact=f.artifact AND u.model=f.model ORDER BY t.target_issue DESC,t.candidate_id LIMIT 1";

    /** Small, same-connection reads. No model bytes or features leave the sandbox. */
    public static Map<String,Object> report(SQLiteDatabase db){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("scope","DEVELOPMENT_ONLY");out.put("abi","R24_FIT_1");
        DevelopmentScreenR24.report(db,out);
        CreationLedgerR24.report(db,out);
        AtomPathR35.report(db,out);
        OnlineRestartR35.report(db,out);
        try(Cursor r=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{ResultOriginR24.TABLE})){
            if(r.moveToFirst())out.put("resultSourceIncidents",rows(db,"SELECT action_id,original,reason,first_at,retry_at,attempts "
                    +"FROM "+ResultOriginR24.TABLE+" ORDER BY retry_at DESC,action_id LIMIT 20"));
        }
        familyControl(db,out);
        WindowAdmissionR24.report(db,out);
        out.put("fit",rows(db,"SELECT t.role,t.kind,count(*) AS versions,sum(t.train_n) AS fitted_rows,"
                +"sum(t.gradient_steps) AS gradients,sum(t.teacher_steps) AS teacher_steps,sum(t.tree_splits) AS tree_splits,"
                +"sum(t.weights_changed) AS changed,count(t.selected_steps) AS known_selected,"
                +"sum(t.selected_steps) AS selected_steps,count(u.frozen) AS published,count(u.applied) AS applied"
                +" FROM "+FIT+" t LEFT JOIN "+USE+" u ON u.artifact=t.artifact AND u.model=t.model GROUP BY t.role,t.kind ORDER BY t.role,t.kind"));
        out.put("latest",rows(db,LATEST));
        out.put("historyRoles",rows(db,"SELECT candidate,protocol,input_hash,source_manifest,source_epoch,role,cutoff_kind,"
                +"first_issue,last_issue,first_target,last_target,position,rows,abi,digest FROM "+HISTORY+" ORDER BY rowid DESC LIMIT 16"));
        out.put("cacheFields",Arrays.asList("resident_bytes","entries","hits","misses","evictions"));
        out.put("processDecodedSCDEV1",reuse(RuntimeMemoryGuardR811.algorithmModelBudget()));
        out.put("processRawAtoms",reuse(RuntimeMemoryGuardR811.algorithmAtomMatrixBudget()));
        if(table(db,CandidateCalibrationR932.MODEL)&&table(db,CandidateCalibrationR932.QUALITY_CP12))
            out.put("outerCandidateK3",ScoreSeparationR24.report(db));
        out.put("featureReview",FeatureProofR24.statistics());
        out.put("inputBlocks",ScdevBlocksR24.statistics());
        out.put("preparedRowConservation",DevelopmentProductionCP12.inventoryR24());
        if(table(db,PreparedTurnsR24.SERVICE)&&table(db,ResearchTaskQueueR967.TABLE)
                &&TrainingRecoveryR343.installed(db))
        {
            out.put("readyTrainingAge",PreparedTurnsR24.waits(db,System.currentTimeMillis()));
            if(table(db,"research_training_feature_cursor_cp12")&&table(db,"research_training_feature_row_cp11")
                    &&table(db,"research_training_protocol_v2")&&table(db,PAGE)&&table(db,"app_state"))
                out.put("originalTaskRecovery",TrainingRecoveryR343.recoveryReport(db));
        }
        out.put("unprojected",rows(db,"SELECT count(*) AS selected_state_unknown FROM r952_artifact a WHERE "
                +"a.training_kind='DEVELOPMENT_AST3' AND NOT EXISTS(SELECT 1 FROM "+FIT+" f WHERE f.artifact=a.artifact_hash)"));
        List<Map<String,Object>> older=new ArrayList<>();
        // Strict read-only sample. Never synthesize optimizer state for old
        // rows, count a missing receipt, or treat cumulative samples as steps.
        try(Cursor c=db.rawQuery("SELECT a.artifact_hash,a.candidate_id,d.protocol_hash,p.input_hash"
                +" FROM r952_artifact a LEFT JOIN research_development_receipt_v2 d ON d.artifact_hash=a.artifact_hash"
                +" LEFT JOIN research_training_protocol_v2 p ON p.protocol_hash=d.protocol_hash AND p.candidate_id=a.candidate_id"
                +" WHERE a.training_kind='DEVELOPMENT_AST3' AND NOT EXISTS(SELECT 1 FROM "+FIT+
                " f WHERE f.artifact=a.artifact_hash) ORDER BY a.created_at DESC,a.artifact_hash LIMIT 3",null)){
            while(c.moveToNext()){
                if(c.isNull(2)||c.isNull(3)){
                    Map<String,Object> missing=new LinkedHashMap<>();
                    missing.put("artifact",c.getString(0));missing.put("verified",false);missing.put("reason","CP8_MISSING_RECEIPT");
                    older.add(missing);
                }else older.add(FrozenCandidateAdapterR958.readLegacyFitR24(db,c.getString(0),c.getString(1),c.getString(2),c.getString(3)));
            }
        }
        out.put("legacySample",older);
        out.put("legacyOnlineAdjacent",rows(db,"SELECT a.candidate_id,a.target_issue,a.artifact_hash,a.parent_hash,"
                +"a.numeric_updates AS cumulative,CASE WHEN a.parent_hash='' AND a.numeric_updates=1 THEN 1"
                +" WHEN a.numeric_updates=p.numeric_updates+1 AND p.target_issue<a.target_issue THEN 1 END AS delta"
                +" FROM r952_artifact a LEFT JOIN r952_artifact p ON p.artifact_hash=a.parent_hash"
                +" AND p.candidate_id=a.candidate_id AND p.training_kind='LEGACY_ONLINE'"
                +" WHERE a.training_kind='LEGACY_ONLINE' ORDER BY a.created_at DESC,a.artifact_hash LIMIT 16"));
        out.put("work",rows(db,"SELECT task,generation,prior,output,before_cursor,after_cursor,work_units,steps_before,"
                +"steps_after,elapsed_ns,complete,committed FROM "+PAGE+" ORDER BY rowid DESC LIMIT 12"));
        out.put("stream",rows(db,"SELECT b.mode,h.state,h.next_issue,h.generation,h.train_n,h.stream,h.version,"
                +"(SELECT count(*) FROM "+OnlineStreamR24.FROZEN+" f WHERE f.stream=h.stream) AS frozen_readbacks FROM "
                +OnlineStreamR24.HEAD+" h JOIN "+OnlineStreamR24.BASE+" b ON b.stream=h.stream ORDER BY h.next_issue,h.stream LIMIT 32"));
        out.put("profile",rows(db,"SELECT candidate,through_issue,version,profile_hash,receipt FROM r24_profile_state"
                +" ORDER BY through_issue DESC,candidate LIMIT 12"));
        return out;
    }
    static List<Long> reuse(MemoryBudgetCP4 budget){
        List<Long> values=new ArrayList<>();
        for(long value:budget.reuseR24())values.add(value);
        return values;
    }
    static void familyControl(SQLiteDatabase db,Map<String,Object> out){
        String t=com.ethk3.novaonepro.strategyv2.FamilyReviewR24.TABLE;
        String r=com.ethk3.novaonepro.strategyv2.FamilyReviewR24.RESULT;
        if(!table(db,t)||!table(db,r))return;
        out.put("familyControlScope","RETAINED_EXPOSED_SELECT_STRIDE16_SINGLE_MEMBER_NO_LIVE_CREDIT");
        out.put("familyControlCounts",rows(db,"SELECT a.family,a.arm,a.status,a.why,count(*) AS offered,"
                +"count(r.id) AS measured,sum(r.full_hash<>r.control_hash) AS changed_p,"
                +"sum(r.full_k<>r.control_k) AS changed_k,avg(r.full_ce-r.control_ce) AS mean_log_loss_difference,"
                +"sum(r.full_hit-r.control_hit) AS same_target_hit_difference,sum(r.full_ns) AS prediction_ns,"
                +"sum(r.control_ns) AS control_ns FROM "+t+" a LEFT JOIN "+r+
                " r ON r.id=a.id GROUP BY a.family,a.arm,a.status,a.why ORDER BY a.family,a.arm,a.status LIMIT 256"));
        out.put("familyControlReceipts",rows(db,"SELECT a.id,a.campaign,a.snapshot,a.policy,a.abi,a.member,a.family,"
                +"a.arm,a.at_index,a.selection_from,a.target,a.base_ordinal,a.target_ordinal,a.checkpoint,a.prior,"
                +"a.member_hash,a.input_hash,a.status,a.why,r.proof,r.payload,r.full_ns,r.control_ns FROM "+t+
                " a LEFT JOIN "+r+" r ON r.id=a.id ORDER BY a.seq DESC LIMIT 12"));
    }
    private static boolean table(SQLiteDatabase db,String name){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{name})){
            return c.moveToFirst();
        }
    }
    static List<Map<String,Object>> rows(SQLiteDatabase db,String sql){
        List<Map<String,Object>> out=new ArrayList<>();
        try(Cursor c=db.rawQuery(sql,null)){
            while(c.moveToNext()){
                Map<String,Object> row=new LinkedHashMap<>();
                for(int i=0;i<c.getColumnCount();i++){
                    if(c.isNull(i))row.put(c.getColumnName(i),null);
                    else if(c.getType(i)==Cursor.FIELD_TYPE_INTEGER)row.put(c.getColumnName(i),c.getLong(i));
                    else if(c.getType(i)==Cursor.FIELD_TYPE_FLOAT)row.put(c.getColumnName(i),c.getDouble(i));
                    else row.put(c.getColumnName(i),c.getString(i));
                }
                out.add(row);
            }
        }
        return out;
    }
}
