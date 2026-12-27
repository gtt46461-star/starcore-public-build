package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.r952.*;
import java.util.*;
import org.json.*;

/** Adapts a frozen numeric learner to the existing algorithm evidence/consumer owners.
 * Training support never becomes calibration, paired support, or a certificate.
 */
public final class FrozenCandidateAdapterR958 {
    public static final String TABLE="r958_frozen_candidate", PREDRAW="r958_frozen_predraw";
    public static final String PREFIX="R958-F-";
    public static final int MIN_TRAINING=120;
    private FrozenCandidateAdapterR958() {}

    public static final class Frozen {
        public final String id,learner,structure,modelHash,trainedUntil,createdIssue,run,rule,epoch;
        public final long updateEndpoint, createdAt;
        public final String sourceArtifact;
        public final CandidateAstR952 ast;
        public final CandidateCompilerR952.Model model;
        Frozen(Cursor c) {
            id=c.getString(0);learner=c.getString(1);ast=CandidateAstR952.parse(c.getString(2));
            model=CandidateCompilerR952.Model.parse(c.getString(3));structure=c.getString(4);
            modelHash=c.getString(5);trainedUntil=c.getString(6);createdIssue=c.getString(7);run=c.getString(8);rule=c.getString(9);epoch=c.getString(10);
            updateEndpoint=c.getLong(11);createdAt=c.getLong(12);sourceArtifact=c.getString(13);
            if(!structure.equals(run.isEmpty()?structure(ast,model):ResearchEvaluationRunR967.evaluationHash(ast,model,rule,epoch))
                    ||!id.equals((run.isEmpty()?PREFIX:ResearchEvaluationRunR967.frozenPrefix(id))+structure.substring(0,24))
                    ||!modelHash.equals(model.hash())||model.updates<MIN_TRAINING
                    ||!TargetIssueResolver.isValid(trainedUntil)||!TargetIssueResolver.isValid(createdIssue)
                    ||trainedUntil.compareTo(createdIssue)>=0)
                throw new IllegalStateException("R958_FROZEN_IDENTITY_DRIFT");
        }
    }
    public static String structure(CandidateAstR952 ast,CandidateCompilerR952.Model model) {
        return V51ChecksumEngine.sha256("R958_FIXED_POSITION_FULL1200_V1|"+ast.canonical+'|'+model.hash());
    }
    public static Frozen load(SQLiteDatabase db,String id) {
        try(Cursor c=db.rawQuery("SELECT candidate_id,learner_id,ast,model_payload,structural_hash,model_hash,trained_until_issue,created_issue,run_hash,rule_hash,integrity_epoch,update_endpoint,created_at,source_artifact FROM "+ResearchEvaluationRunR967.ALL+" WHERE candidate_id=?",new String[]{id})) {
            return c.moveToFirst()?new Frozen(c):null;
        }
    }

    /** A complete prepared receipt. Numeric parsing and hashing never run under the writer. */
    public static final class PreparedFreezeCP8 implements AutoCloseable {
        public final String candidateId,artifactHash,inputHash,protocolHash,target,modelHash,manifestHash;
        public final String receiptHash,validationHash,validationLast,ruleHash,astHash,modelPayload;
        public final CandidateAstR952 ast;
        public final CandidateCompilerR952.Model model;
        public final long trainN;
        public final List<String> summaryEpochs;
        private final LongSummaryBindingsR80.PreparedSourcesR81 sourceGuard;
        private final CheckedFitR24 proof;
        private final MemoryBudgetCP4.Lease memory;
        private boolean closed;
        private PreparedFreezeCP8(ResearchTaskQueueR967.Lease task,String target,CheckedFitR24 proof,
                MemoryBudgetCP4.Lease memory,LongSummaryBindingsR80.PreparedSourcesR81 sourceGuard){
            this.proof=proof;
            String[] row=proof.row;
            candidateId=task.candidate;artifactHash=task.authorityRef;inputHash=task.inputHash;
            protocolHash=task.sequence;this.target=target;modelHash=row[1];manifestHash=row[9];
            receiptHash=row[2];validationHash=row[3];validationLast=row[10];ruleHash=TrainingCodeIdentityR964.SHA256;
            this.ast=proof.ast;this.model=proof.model;astHash=ast.structuralHash;modelPayload=row[0];this.trainN=proof.trainN;this.memory=memory;this.sourceGuard=sourceGuard;this.summaryEpochs=sourceGuard.epochs;
        }
        void requireOpen(){if(closed)throw new IllegalStateException("FREEZE_PREPARED_CLOSED");}
        @Override public void close(){if(!closed){closed=true;memory.close();}}
    }
    /** Catch only this code as a scheduling yield, never as successful publication. */
    public static final class FreezeTargetChangedCP8 extends RuntimeException {
        public FreezeTargetChangedCP8(){super("TARGET_SUPERSEDED");}
    }
    public static PreparedFreezeCP8 prepareDevelopmentFreezeCP8(DbStore store,
            ResearchTaskQueueR967.Lease task,String target){
        if(store==null||task==null||!"FREEZE_CANDIDATE".equals(task.kind)
                ||!TargetIssueResolver.isValid(target))throw new IllegalArgumentException("FREEZE_INPUT");
        SQLiteDatabase db=store.readable();
        if(db.inTransaction())throw new IllegalStateException("FREEZE_PREPARE_WRITER");
        TrainingPagesR24.requireFreezeReady(db,task);
        LongSummaryBindingsR80.validateTaskSources(db,task);
        MemoryBudgetCP4.Lease memory=RuntimeMemoryGuardR811.algorithmModelBudget().acquire(2L<<20);
        boolean returned=false;
        try{
            CheckedFitR24 checked=verifyArtifactR24(db,task.authorityRef,task.candidate,task.sequence,task.inputHash,target);
            LongSummaryBindingsR80.PreparedSourcesR81 sourceGuard=LongSummaryBindingsR80.prepareCurrentSourcesR81(db,checked.ast,target);
            PreparedFreezeCP8 prepared=new PreparedFreezeCP8(task,target,checked,memory,sourceGuard);
            returned=true;return prepared;
        }finally{if(!returned)memory.close();}
    }
    /** One SQLite statement sees one consistent CP4 closure, including
     * the redundant family, position and version used by the frozen path.
     * Never borrow a training-only parse or a previous frozen snapshot. */
    static ArrayList<AtomSpecCP4> readFrozenRegistryR24(SQLiteDatabase db,TreeSet<String> ids){
        return readFrozenRegistryR24(db,ids,null);
    }
    static ArrayList<AtomSpecCP4> readFrozenRegistryR24(SQLiteDatabase db,TreeSet<String> ids,List<AtomSpecCP4> prior){
        if(ids.size()>256)throw new IllegalStateException("ACTIVE_CLOSURE_LIMIT");
        ArrayList<AtomSpecCP4> result=new ArrayList<>(ids.size());
        if(ids.isEmpty())return result;
        String[] keys=ids.toArray(new String[0]);
        String slots=String.join(",",Collections.nCopies(keys.length,"?"));
        try(Cursor c=db.rawQuery("SELECT atom_id,spec_hash,params_json,output_type,min_history,missing_policy,state,"
                +"family,spec_version,position FROM research_atom_spec_v2 WHERE atom_id IN ("+slots+")"
                +" ORDER BY atom_id COLLATE BINARY",keys)){
            for(String id:keys){
                if(!c.moveToNext()||!id.equals(c.getString(0)))throw new IllegalStateException("UNKNOWN_ATOM");
                AtomSpecCP4 prev=prior==null||prior.size()!=ids.size()?null:prior.get(result.size());
                boolean identical=prev!=null&&id.equals(prev.atomId)&&prev.specHash.equals(c.getString(1))
                        &&prev.canonicalSpec.equals(c.getString(2))&&prev.outputType.equals(c.getString(3))
                        &&prev.missingPolicy.equals(c.getString(5))&&prev.state.equals(c.getString(6));
                AtomSpecCP4 spec=identical?prev:AtomSpecCP4.fromRegistry(id,c.getString(1),c.getString(2),c.getString(3),
                        c.getInt(4),c.getString(5),c.getString(6));
                if(c.isNull(4)||spec.minimumHistory!=c.getLong(4)||!spec.family.equals(c.getString(7))
                        ||!spec.version.equals(c.getString(8))||c.isNull(9)||spec.position!=c.getLong(9))
                    throw new IllegalStateException("ATOM_REGISTRY_IDENTITY");
                // A legacy writer may have used an equivalent JSON layout.
                // Reparse those bytes and compare the full validated identity.
                if(!identical&&prev!=null&&spec.atomId.equals(prev.atomId)&&spec.specHash.equals(prev.specHash)
                        &&spec.canonicalSpec.equals(prev.canonicalSpec)&&spec.outputType.equals(prev.outputType)
                        &&spec.minimumHistory==prev.minimumHistory&&spec.missingPolicy.equals(prev.missingPolicy)
                        &&spec.state.equals(prev.state))spec=prev;
                result.add(spec);
            }
            if(c.moveToNext())throw new IllegalStateException("DUPLICATE_ATOM_SPEC");
        }
        return result;
    }
    // Only immutable parsed data crosses a retry. Never cache a lease, a
    // prepared freeze, a summary source guard, an admission or REAL authority.
    private static final MemoryBudgetCP4.ParseSlotR24<CheckedFitR24> parsedFreezeR24=
            new MemoryBudgetCP4.ParseSlotR24<>(CheckedFitR24.class);
    private static final class CheckedFitR24 {
        final CandidateAstR952 ast;final CandidateCompilerR952.Model model;
        final String[] row;final long trainN,steps,epochs;
        final String target;
        final List<AtomSpecCP4> specs;
        CheckedFitR24(CandidateAstR952 ast,CandidateCompilerR952.Model model,String[] row,long n,long steps,long epochs,
                String target,List<AtomSpecCP4> specs){
            this.ast=ast;this.model=model;this.row=row;trainN=n;this.steps=steps;this.epochs=epochs;
            this.target=target;this.specs=Collections.unmodifiableList(new ArrayList<>(specs));
        }
        boolean current(SQLiteDatabase db,String next,String[] observed){
            return next!=null&&next.equals(target)&&Arrays.equals(observed,row)&&registryCurrent(db);
        }
        boolean registryCurrent(SQLiteDatabase db){
            TreeSet<String> ids=new TreeSet<>();
            for(AtomSpecCP4 spec:specs)ids.add(spec.atomId);
            ArrayList<AtomSpecCP4> live=readFrozenRegistryR24(db,ids,specs);
            if(live.size()!=specs.size())return false;
            for(int i=0;i<specs.size();i++)if(live.get(i)!=specs.get(i))return false;
            return true;
        }
    }
    static void requireStepCountR24(CandidateCompilerR952.ModelKind kind,long n,long epochs,long steps){
        if(n<300||n>1200||epochs<1||epochs>20)throw new IllegalStateException("CP8_TRAIN_RANGE");
        long expected;
        switch(kind){
            case FIXED_GRAPH:case HISTOGRAM_TREE:expected=0;break;
            case EXPERT_HEDGE:expected=n;break;
            case SOFTMAX_LINEAR:case MLP_D32_16_10:case OVR_LOGISTIC:expected=((n+31)/32)*epochs;break;
            default:throw new IllegalStateException("CP8_UNKNOWN_MODEL");
        }
        if(expected!=steps)throw new IllegalStateException("CP8_OPTIMIZER_STEPS");
    }
    /** Same reader for the actual freezer and read-only legacy reconstruction.
     * A report never acquires a queue lease or supplies a publication target. */
    private static CheckedFitR24 verifyArtifactR24(SQLiteDatabase db,String artifact,String candidate,
            String sequence,String input,String target){
            // Cap the SQLite projection before CursorWindow receives model/AST text.
            String guard="SELECT length(CAST(a.model_payload AS BLOB)),length(CAST(c.ast AS BLOB)),"
                +"length(CAST(d.receipt_json AS BLOB)),length(CAST(d.validation_json AS BLOB)) "
                +"FROM r952_artifact a JOIN r952_candidate c ON c.candidate_id=a.candidate_id "
                +"JOIN research_development_receipt_v2 d ON d.artifact_hash=a.artifact_hash WHERE a.artifact_hash=?";
            try(Cursor c=db.rawQuery(guard,new String[]{artifact})){
                if(!c.moveToFirst()||c.isNull(0)||c.isNull(1)||c.isNull(2)||c.isNull(3)
                    ||c.getLong(0)<1||c.getLong(0)>262144||c.getLong(1)<1||c.getLong(1)>32768
                    ||c.getLong(2)<2||c.getLong(2)>8192||c.getLong(3)<2||c.getLong(3)>16384)
                    throw new IllegalStateException("FREEZE_PAYLOAD_SIZE_OR_MISSING");
            }
            String sql="SELECT a.model_payload,a.payload_hash,a.development_receipt_hash,a.validation_hash,"
                +"d.receipt_json,d.validation_json,c.ast,c.structural_hash,p.input_hash,p.feature_manifest_hash,"
                +"p.validation_last,p.train_n,p.validation_n,a.development_sample_n,a.validation_sample_n,"
                +"a.validation_pass,a.training_kind,l.trained_until_issue,l.artifact_hash,p.ast_hash,"
                +"p.model_kind,p.protocol_hash,c.state,p.validation_first,p.seed,"
                +"CASE WHEN length(CAST(p.protocol_json AS BLOB)) BETWEEN 2 AND 65536 THEN p.protocol_json END "
                +"FROM r952_artifact a "
                +"JOIN research_development_receipt_v2 d ON d.artifact_hash=a.artifact_hash "
                +"AND d.receipt_hash=a.development_receipt_hash AND d.validation_hash=a.validation_hash "
                +"JOIN research_training_protocol_v2 p ON p.protocol_hash=d.protocol_hash AND p.candidate_id=a.candidate_id "
                +"JOIN r952_candidate c ON c.candidate_id=a.candidate_id "
                +"JOIN r952_learning_cursor l ON l.consumer_id=('R952:'||c.candidate_id) "
                +"WHERE a.artifact_hash=? AND a.candidate_id=? AND p.protocol_hash=? AND p.input_hash=?";
            String[] row=new String[26];long trainN;
            try(Cursor c=db.rawQuery(sql,new String[]{artifact,candidate,sequence,input})){
                if(!c.moveToFirst())throw new IllegalStateException("FREEZE_DEVELOPMENT_RECEIPT_MISSING");
                for(int i=0;i<row.length;i++){if(c.isNull(i))throw new IllegalStateException("FREEZE_NULL");row[i]=c.getString(i);}
                trainN=c.getLong(11);
                if(trainN<300||trainN>1200||c.getInt(12)!=120||c.getLong(13)!=trainN||c.getInt(14)!=120
                    ||c.getInt(15)!=1||!"DEVELOPMENT_AST3".equals(row[16])
                    ||!row[10].equals(row[17])||!artifact.equals(row[18])
                    ||!row[7].equals(row[19])||!sequence.equals(row[21])||retiredCP8(row[22])||c.moveToNext())
                    throw new IllegalStateException("FREEZE_DEVELOPMENT_CONTRACT");
            }
            if(!artifact.equals(V51ChecksumEngine.sha256("CP8_DEV_ARTIFACT|"+candidate+'|'+sequence+'|'+row[1]+'|'+row[2])))
                throw new IllegalStateException("FREEZE_ARTIFACT_IDENTITY");
            if(target!=null){
                CheckedFitR24 prior=parsedFreezeR24.get(RuntimeMemoryGuardR811.algorithmModelBudget());
                if(prior!=null&&prior.current(db,target,row))return prior;
            }
            CandidateAstR952 ast=CandidateAstR952.parse(row[6]);
            CandidateCompilerR952.Model model=CandidateCompilerR952.Model.parse(row[0]);
            FeatureManifestR952 manifest=FeatureManifestR952.forAst(ast);
            if(ast.formatVersion!=3||model.isLegacy()||!ast.structuralHash.equals(row[7])
                ||!model.hash().equals(row[1])||!manifest.hash.equals(row[9])
                ||!model.modern().trainedUntil.equals(row[10])||!TargetIssueResolver.isValid(row[10])
                ||(target!=null&&row[10].compareTo(target)>=0)||model.updates!=trainN
                ||!model.modern().developmentReceiptHash.equals(row[2])
                ||!model.modern().kind.name().equals(row[20])||model.modern().family!=ast.family)
                throw new IllegalStateException("FREEZE_MODEL_IDENTITY");
            model.modern().requireManifest(manifest);
            if(!V51ChecksumEngine.sha256(row[25]).equals(sequence)
                    ||!Long.toString(model.modern().seed).equals(row[24]))
                throw new IllegalStateException("FREEZE_SEED_IDENTITY");
            Map<String,Object> protocol=StrictCanonicalJson.readContextObject(row[25]);
            if(!input.equals(protocol.get("inputHash"))||!row[10].equals(protocol.get("validationLast"))
                    ||!row[23].equals(protocol.get("validationFirst")))
                throw new IllegalStateException("FREEZE_SEED_INPUT");
            DevelopmentProductionCP12.verifySeedPlan(protocol,ast,(int)trainN,model.modern().seed,false);
            verifySmallCanonicalCP8(row[4],row[2],8192);verifySmallCanonicalCP8(row[5],row[3],16384);
            Map<String,Object> receipt=StrictCanonicalJson.readObject(row[4]);
            String[][] identity={{"revision","CP8_DEV_RECEIPT_1"},{"protocolHash",sequence},
                {"inputHash",input},{"astHash",ast.structuralHash},{"manifestHash",manifest.hash},
                {"kind",row[20]},{"normalizerHash",model.modern().normalizerHash},
                {"validationLast",row[10]},{"validationHash",row[3]}};
            for(String[] entry:identity)if(!entry[1].equals(receipt.get(entry[0])))throw new IllegalStateException("FREEZE_RECEIPT_IDENTITY");
            if(!Long.valueOf(trainN).equals(receipt.get("trainN"))||!Long.valueOf(120).equals(receipt.get("validationN")))
                throw new IllegalStateException("FREEZE_RECEIPT_COUNTS");
            String weightsHash=developmentWeightsHashCP8(model);
            if(!weightsHash.equals(receipt.get("weightsHash"))||!receipt.keySet().equals(new HashSet<String>(Arrays.asList(
                "revision","protocolHash","inputHash","astHash","manifestHash","kind","normalizerHash","trainN",
                "validationN","validationLast","epochsExecuted","optimizerSteps","weightsHash","validationHash"))))
                throw new IllegalStateException("FREEZE_RECEIPT_WEIGHTS_OR_KEYS");
            Map<String,Object> validation=StrictCanonicalJson.readObject(row[5]);
            if(!validation.keySet().equals(new HashSet<String>(Arrays.asList("revision","rowCount","firstIssue","lastIssue",
                "orderedPredictionHash","ceMean","brierMean","hitCount","allFinite","normalizerHash","epochSelected","weightsHash")))
                ||!"CP8_DEV_VALIDATION_1".equals(validation.get("revision"))||!Long.valueOf(120).equals(validation.get("rowCount"))
                ||!row[23].equals(validation.get("firstIssue"))||!row[10].equals(validation.get("lastIssue"))
                ||!Boolean.TRUE.equals(validation.get("allFinite"))||!weightsHash.equals(validation.get("weightsHash"))
                ||!model.modern().normalizerHash.equals(validation.get("normalizerHash"))
                ||!(validation.get("orderedPredictionHash") instanceof String)
                ||!((String)validation.get("orderedPredictionHash")).matches("[0-9a-f]{64}"))
                throw new IllegalStateException("FREEZE_VALIDATION_IDENTITY");
            double ce=receiptDoubleCP8(validation.get("ceMean")),brier=receiptDoubleCP8(validation.get("brierMean"));
            Object hit=validation.get("hitCount"),epoch=validation.get("epochSelected"),epochs=receipt.get("epochsExecuted"),steps=receipt.get("optimizerSteps");
            if(ce<0||ce>35||brier<0||brier>.2+1e-12||!(hit instanceof Long)||(Long)hit<0||(Long)hit>120
                ||!(epoch instanceof Long)||(Long)epoch<1||(Long)epoch>20||!(epochs instanceof Long)
                ||(Long)epochs<(Long)epoch||(Long)epochs>20||!(steps instanceof Long)||(Long)steps<0)
                throw new IllegalStateException("FREEZE_VALIDATION_METRICS");
            requireStepCountR24(model.modern().kind,trainN,(Long)epochs,(Long)steps);
            TreeSet<String> ids=new TreeSet<>();
            for(TypedAtomMoleculeGraphR930.NodeSpec node:ast.graphSpec.nodes)
                if(node.kind==TypedAtomMoleculeGraphR930.NodeKind.ATOM)ids.add(node.source);
            ArrayList<AtomSpecCP4> specs=readFrozenRegistryR24(db,ids);
            CandidateCompilerR952.compile(ast,manifest,specs);
            CheckedFitR24 checked=new CheckedFitR24(ast,model,row,trainN,(Long)steps,(Long)epochs,target,specs);
            if(target!=null)parsedFreezeR24.offer(RuntimeMemoryGuardR811.algorithmModelBudget(),checked,2L<<20);
            return checked;
    }
    public static Map<String,Object> readLegacyFitR24(SQLiteDatabase db,String artifact,String candidate,
            String protocol,String input){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("role","LEGACY_CP8_DEVELOPMENT");out.put("artifact",artifact);
        out.put("selected_steps",null);out.put("initial_weights",null);out.put("weights_changed",null);
        try(MemoryBudgetCP4.Lease memory=RuntimeMemoryGuardR811.algorithmModelBudget().acquire(2L<<20)){
            CheckedFitR24 fit=verifyArtifactR24(db,artifact,candidate,protocol,input,null);
            out.put("verified",true);out.put("kind",fit.row[20]);out.put("train_n",fit.trainN);
            out.put("receipt",fit.row[2]);out.put("model",fit.row[1]);out.put("protocol",protocol);
            out.put("validation_n",120);out.put("optimizer_steps",fit.steps);out.put("epochs",fit.epochs);
            out.put("trained_until",fit.row[10]);
        }catch(IllegalArgumentException|IllegalStateException failure){
            out.put("verified",false);out.put("optimizer_steps",null);
            String reason=failure.getMessage();
            out.put("reason",reason!=null&&reason.matches("[A-Z0-9_]{1,90}")?reason:"CP8_READBACK_UNAVAILABLE");
        }
        return out;
    }
    /** Receipt body identity excludes receipt/model hashes and therefore has no hash cycle. */
    public static String developmentWeightsHashCP8(CandidateCompilerR952.Model model){
        CandidateCompilerR952.Modern m=model.modern();Map<String,Object> out=new TreeMap<>();
        out.put("revision","CP8_DEV_WEIGHTS_1");out.put("kind",m.kind.name());
        out.put("weights",hexArrayCP8(m.weights()));out.put("treeCut",hexArrayCP8(m.treeCuts()));
        out.put("treeLeafProbability",hexArrayCP8(m.treeLeafProbabilities()));
        out.put("treeFeature",intArrayCP8(m.treeFeatures()));out.put("treeLeft",intArrayCP8(m.treeLeft()));out.put("treeRight",intArrayCP8(m.treeRight()));
        List<Object> experts=new ArrayList<>();for(CandidateCompilerR952.ExpertRef e:m.experts){
            Map<String,Object> ref=new TreeMap<>();ref.put("freezeHash",e.freezeHash);ref.put("modelHash",e.modelHash);
            ref.put("featureManifestHash",e.featureManifestHash);ref.put("position",e.position);experts.add(ref);
        }
        out.put("experts",experts);return V51ChecksumEngine.sha256(StrictCanonicalJson.writeContext(out));
    }
    private static List<String> hexArrayCP8(double[] a){List<String> out=new ArrayList<>();for(double v:a)out.add(Double.toHexString(v));return out;}
    private static List<Integer> intArrayCP8(int[] a){List<Integer> out=new ArrayList<>();for(int v:a)out.add(v);return out;}
    private static double receiptDoubleCP8(Object value){
        if(!(value instanceof String))throw new IllegalStateException("FREEZE_METRIC_TYPE");
        double v=Double.parseDouble((String)value);
        if(!Double.isFinite(v)||!Double.toHexString(v).equals(value))throw new IllegalStateException("FREEZE_METRIC_VALUE");return v;
    }
    private static boolean retiredCP8(String state){
        return "QUARANTINED".equals(state)||"QUALITY_PRUNED".equals(state)||"RESOURCE_RETIRED".equals(state);
    }
    private static void verifySmallCanonicalCP8(String json,String hash,int limit){
        if(json==null||json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>limit
            ||!V51ChecksumEngine.sha256(json).equals(hash)||!StrictCanonicalJson.write(StrictCanonicalJson.readObject(json)).equals(json))
            throw new IllegalStateException("FREEZE_RECEIPT_HASH_OR_CANONICAL");
    }
    public static String commitDevelopmentFreezeCP8(SQLiteDatabase db,ResearchTaskQueueR967.Lease task,
            PreparedFreezeCP8 p){
        p.requireOpen();
        if(!db.inTransaction()||!ResearchTaskQueueR967.owns(db,task))throw new IllegalStateException("FREEZE_STALE_LEASE");
        TrainingPagesR24.requireFreezeReady(db,task);
        LongSummaryBindingsR80.validateTaskSources(db,task);
        p.sourceGuard.validateAtCommit(db);
        if(!"FREEZE_CANDIDATE".equals(task.kind)||!task.candidate.equals(p.candidateId)
            ||!task.authorityRef.equals(p.artifactHash)||!task.inputHash.equals(p.inputHash)||!task.sequence.equals(p.protocolHash))
            throw new IllegalStateException("FREEZE_PREPARED_IDENTITY");
        String latest="";
        try(Cursor c=db.rawQuery("SELECT issue FROM "+DbHelper.TABLE_DRAWS+" WHERE dirty=0 ORDER BY issue DESC LIMIT 1",null)){
            if(c.moveToFirst())latest=c.getString(0);
        }
        if(!TargetIssueResolver.isValid(latest)||!p.target.equals(TargetIssueResolver.next(latest).targetIssue)||drawn(db,p.target))
            throw new FreezeTargetChangedCP8();
        try(Cursor c=db.rawQuery("SELECT a.payload_hash,a.development_receipt_hash,a.validation_hash,p.input_hash,"
            +"p.ast_hash,c.state,l.artifact_hash,d.receipt_hash FROM r952_artifact a "
            +"JOIN research_training_protocol_v2 p ON p.candidate_id=a.candidate_id "
            +"JOIN r952_candidate c ON c.candidate_id=a.candidate_id "
            +"JOIN r952_learning_cursor l ON l.consumer_id=('R952:'||c.candidate_id) "
            +"JOIN research_development_receipt_v2 d ON d.artifact_hash=a.artifact_hash AND d.protocol_hash=p.protocol_hash "
            +"WHERE a.artifact_hash=? AND a.candidate_id=? AND p.protocol_hash=?"
            +" AND a.model_payload=? AND c.ast=? AND d.receipt_json=? AND d.validation_json=? AND p.protocol_json=?"
            +" AND d.validation_hash=a.validation_hash AND c.structural_hash=p.ast_hash AND p.validation_last=?"
            +" AND l.trained_until_issue=p.validation_last AND p.train_n=a.development_sample_n AND p.train_n=?"
            +" AND p.validation_n=120 AND a.validation_sample_n=120 AND a.validation_pass=1"
            +" AND a.training_kind='DEVELOPMENT_AST3' AND p.feature_manifest_hash=? AND p.model_kind=?"
            +" AND p.validation_first=? AND p.seed=?",
            new String[]{p.artifactHash,p.candidateId,p.protocolHash,p.modelPayload,p.proof.row[6],p.proof.row[4],
                    p.proof.row[5],p.proof.row[25],p.validationLast,p.proof.row[11],p.manifestHash,
                    p.proof.row[20],p.proof.row[23],p.proof.row[24]})){
            if(!c.moveToFirst()||!p.modelHash.equals(c.getString(0))||!p.receiptHash.equals(c.getString(1))
                ||!p.validationHash.equals(c.getString(2))||!p.inputHash.equals(c.getString(3))||!p.astHash.equals(c.getString(4))
                ||retiredCP8(c.getString(5))||!p.artifactHash.equals(c.getString(6))||!p.receiptHash.equals(c.getString(7))
                ||c.moveToNext()||!p.proof.registryCurrent(db))
                throw new IllegalStateException("FREEZE_COMMIT_SOURCE_CHANGED");
        }
        String frozenId=ResearchEvaluationRunR967.registerDevelopmentCP8(db,p);
        OnlineStreamR24.activate(db,p,frozenId);
        TrainingEvidenceR24.publish(db,p.artifactHash,frozenId,p.modelHash,p.target);
        String freezeHash;try(Cursor frozen=db.rawQuery("SELECT structural_hash FROM "+ResearchEvaluationRunR967.EVAL+" WHERE candidate_id=?",new String[]{frozenId})){
            if(!frozen.moveToFirst())throw new IllegalStateException("MATRIX_FREEZE_ROW_MISSING");freezeHash=frozen.getString(0);}
        LongSummaryBindingsR80.registerFrozenSourcesR81(db,freezeHash,p.summaryEpochs);
        MatrixSourceRouterCP12.registerFrozenPolicyMatricesCP12(db,freezeHash);
        MatrixSourceRouterCP12.registerFrozenAtomStudiesCP12(db,freezeHash,p.ast,p.model);
        Map<String,String> components=new TreeMap<>();components.put("ast",p.astHash);components.put("model",p.modelHash);components.put("features",p.manifestHash);components.put("development",p.receiptHash);components.put("protocol",p.protocolHash);
        MatrixSourceRouterCP12.enqueueFreezeCP12(db,freezeHash,p.target,p.receiptHash,components,System.currentTimeMillis());
        ResearchTaskQueueR967.complete(db,task,frozenId);
        return frozenId;
    }

    // The cursor references an atomically committed immutable artifact. Unconsumed labels
    // and not-yet-drawn predictions are not dependencies of that artifact. Waiting for all
    // of them to disappear starves freeze under continuous capture. prepare() revalidates
    // the exact model/run hashes inside its transaction; no future evidence is inherited.
    private static Cursor eligible(SQLiteDatabase db,String target) {
        return db.rawQuery("SELECT c.candidate_id,c.ast,c.structural_hash,l.trained_until_issue,a.model_payload,a.payload_hash,a.artifact_hash,r.run_hash,r.rule_hash,r.integrity_epoch,r.initial_updates FROM r952_candidate c JOIN r952_learning_cursor l ON l.consumer_id=('R952:'||c.candidate_id) JOIN r952_artifact a ON a.artifact_hash=l.artifact_hash AND a.candidate_id=c.candidate_id JOIN "+ResearchEvaluationRunR967.RUN+" r ON r.learner_id=c.candidate_id WHERE r.first_issue<=? AND "+TrainingContinuationR973.predicate("r.rule_hash")+" AND r.first_issue=(SELECT MAX(r2.first_issue) FROM "+ResearchEvaluationRunR967.RUN+" r2 WHERE r2.learner_id=c.candidate_id AND r2.first_issue<=?) AND a.numeric_updates-r.initial_updates>=CAST(? AS INTEGER) AND a.numeric_updates-r.initial_updates-COALESCE((SELECT MAX(f.update_endpoint) FROM "+ResearchEvaluationRunR967.EVAL+" f WHERE f.run_hash=r.run_hash),0)>=CAST(? AS INTEGER) AND l.trained_until_issue<? AND c.ast NOT LIKE 'AST3:%' AND c.state NOT IN ('QUARANTINED','QUALITY_PRUNED','RESOURCE_RETIRED') AND NOT EXISTS(SELECT 1 FROM "+ResearchEvaluationRunR967.EVAL+" f WHERE f.run_hash=r.run_hash AND f.update_endpoint=a.numeric_updates-r.initial_updates) AND (SELECT COUNT(*) FROM "+ResearchEvaluationRunR967.EVAL+" f LEFT JOIN "+ResearchLifecycleR932.TABLE+" life ON life.candidate_key=('algorithm:'||f.candidate_id) WHERE f.learner_id=c.candidate_id AND "+ResearchEvaluationRunR967.frozenEligibilitySqlR343(db,"f",target)+" AND (life.state IS NULL OR life.state NOT IN ('QUALITY_PRUNED','QUARANTINED','RESOURCE_RETIRED')))<2 AND (SELECT COUNT(*) FROM "+ResearchEvaluationRunR967.EVAL+" f LEFT JOIN "+ResearchLifecycleR932.TABLE+" life ON life.candidate_key=('algorithm:'||f.candidate_id) WHERE "+ResearchEvaluationRunR967.frozenEligibilitySqlR343(db,"f",target)+" AND (life.state IS NULL OR life.state NOT IN ('QUALITY_PRUNED','QUARANTINED','RESOURCE_RETIRED')))<32 ORDER BY l.trained_until_issue,c.candidate_id LIMIT 1",new String[]{target,target,String.valueOf(MIN_TRAINING),String.valueOf(ResearchEvaluationRunR967.FREEZE_EVERY),target});
    }

    /** Freeze prospectively after at least120 further numeric updates; backlog cannot skip all checkpoints; each version starts with no evaluation N. */
    public static int prepare(final DbStore store,final String target) {
        if(store==null||!TargetIssueResolver.isValid(target))throw new IllegalArgumentException("R958_FREEZE_MODEL_TARGET");
        if(drawn(store.readable(),target))throw new IllegalStateException("R958_FREEZE_MODEL_POSTDRAW");
        try(Cursor c=eligible(store.readable(),target)) { if(!c.moveToFirst())return 0; }
        Integer result=store.coordinatorR36().runAtomicWrite("R969_FREEZE_VERSIONED_CANDIDATE",new DatabaseCoordinator.WriteCallable<Integer>() {
            public Integer call(SQLiteDatabase db) {
                if(drawn(db,target))throw new IllegalStateException("R958_FREEZE_MODEL_POSTDRAW");
                try(Cursor c=eligible(db,target)) {
                    if(!c.moveToFirst())return 0;
                    CandidateAstR952 ast=CandidateAstR952.parse(c.getString(1));
                    CandidateCompilerR952.Model model=CandidateCompilerR952.Model.parse(c.getString(4));
                    if(model.updates<MIN_TRAINING||!ast.structuralHash.equals(c.getString(2))||!model.hash().equals(c.getString(5)))throw new IllegalStateException("R958_TRAINED_SOURCE_DRIFT");
                    ResearchEvaluationRunR967.Run run=ResearchEvaluationRunR967.current(db,c.getString(0),target);
                    if(run==null||!run.hash.equals(c.getString(7))||!run.epoch.equals(c.getString(9))||!run.ast.equals(ast.structuralHash))throw new IllegalStateException("R969_FREEZE_INTEGRITY_CHANGED");
                    String structure=ResearchEvaluationRunR967.evaluationHash(ast,model,c.getString(8),c.getString(9));
                    String id=ResearchEvaluationRunR967.PREFIX+structure.substring(0,24);
                    db.execSQL("INSERT INTO "+ResearchEvaluationRunR967.EVAL+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{id,c.getString(0),ast.canonical,model.payload(),structure,model.hash(),c.getString(3),target,c.getString(6),System.currentTimeMillis(),c.getString(7),c.getString(8),c.getString(9),model.updates-c.getLong(10)});
                    return 1;
                }
            }
        },null);
        if(result==null)throw new IllegalStateException("R958_MODEL_FREEZE_COMMIT_FAILED");
        return result;
    }

    public static int capture(DbStore store,DeferredEvidenceSnapshotR36.Snapshot snapshot) {
        final String target=snapshot.targetIssue;
        String streamFilter=ResearchEvaluationRunR967.trainingIssue(target)?" AND f.candidate_id NOT LIKE '"+ResearchEvaluationRunR967.LEGACY_PREFIX+"%'":"";
        ArrayList<String> ids=new ArrayList<String>();
        try(Cursor c=store.readable().rawQuery("SELECT f.candidate_id FROM "+ResearchEvaluationRunR967.ALL+" f WHERE f.created_issue<=?"+" AND (f.run_hash='' OR "+ResearchEvaluationRunR967.frozenEligibilitySqlR343(store.readable(),"f",target)+")"+streamFilter+" AND (f.run_hash<>'' OR NOT EXISTS(SELECT 1 FROM "+ResearchEvaluationRunR967.RUN+" r WHERE r.learner_id=f.learner_id AND r.first_issue<='"+target+"')) AND NOT EXISTS(SELECT 1 FROM "+ResearchLifecycleR932.TABLE+" life WHERE life.candidate_key=('algorithm:'||f.candidate_id) AND life.state IN ('QUALITY_PRUNED','QUARANTINED','RESOURCE_RETIRED')) AND (f.run_hash='' OR EXISTS(SELECT 1 FROM research_capture_reservation_v2 r WHERE r.candidate_key=('algorithm:'||f.candidate_id) AND r.state='COMPLETE')) AND NOT EXISTS(SELECT 1 FROM "+PREDRAW+" p WHERE p.candidate_id=f.candidate_id AND p.target_issue=?)"+GlobalResearchScheduleR932.predicate(target,"'algorithm:'||f.candidate_id")+" ORDER BY f.candidate_id LIMIT 2",new String[]{target,target})) {
            while(c.moveToNext())ids.add(c.getString(0));
        }
        int n=0;
        for(String id:ids){ResearchWorkBudgetR927.checkpoint();n+=captureOneCP12(store,snapshot,id,null);}
        return n;
    }

    /** Called only inside the authoritative terminal-verified R952 settlement transaction. */
    public static int settle(SQLiteDatabase db,Models.Draw draw,String settlement) {
        return settleOneR24(db,draw,settlement,null)+BoundAtomLifecycleR80.settleR80(db,draw,settlement);
    }

    public static int settleOneR24(SQLiteDatabase db,Models.Draw draw,String settlement,String candidate) {
        if(!db.inTransaction())throw new IllegalStateException("R958_EVAL_SETTLE_TRANSACTION");
        try(Cursor terminal=db.rawQuery("SELECT status,settlement_hash FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" WHERE target_issue=?",new String[]{draw.issue})) {
            if(!terminal.moveToFirst()||!"COMPLETED".equals(terminal.getString(0))||!settlement.equals(terminal.getString(1)))throw new IllegalStateException("R958_EVAL_AUTHORITATIVE_TERMINAL_REQUIRED");
        }
        int n=0;
        try(Cursor c=db.rawQuery("SELECT candidate_id,position,n1,n2,n3,captured_at,record_hash FROM "+PREDRAW+" WHERE target_issue=? AND settled=0 AND proof_error=''"
                +(candidate==null?"":" AND candidate_id=?"),candidate==null?new String[]{draw.issue}:new String[]{draw.issue,candidate})) {
            while(c.moveToNext()) {
                String id=c.getString(0);
                if(c.getLong(5)<=0||draw.openTime<=c.getLong(5)) {
                    db.execSQL("UPDATE "+PREDRAW+" SET proof_error='R958_EVAL_STRICT_TIME_REJECTED' WHERE target_issue=? AND candidate_id=?",new Object[]{draw.issue,id});continue;
                }
                int actual=draw.getNumberAtPosition(c.getInt(1));int hit=actual==c.getInt(2)||actual==c.getInt(3)||actual==c.getInt(4)?1:0;
                String label=V51ChecksumEngine.sha256("R958_EVAL_LABEL|"+c.getString(6)+'|'+settlement+'|'+actual);
                db.execSQL("UPDATE "+PREDRAW+" SET settled=1,hit=?,label_hash=?,settlement_hash=? WHERE target_issue=? AND candidate_id=? AND settled=0",new Object[]{hit,label,settlement,draw.issue,id});n++;
                ProfileBridgeR24.enqueue(db,id,draw.issue,c.getString(6),settlement,label);
            }
        }
        return n;
    }

    static final class Scored {
        final double[] scores;final int ordinal;final CandidateExecutionAuditR932.Proof proof;
        final String features;
        Scored(double[] scores,int ordinal,CandidateExecutionAuditR932.Proof proof){this(scores,ordinal,proof,null);}
        Scored(double[] scores,int ordinal,CandidateExecutionAuditR932.Proof proof,String encoded){
            this.scores=scores;this.ordinal=ordinal;this.proof=proof;features=encoded;
        }
    }
    /** Fixed-position research score over the complete action contract, not a new NumberQ model.
     * Out-of-position scores are zero by the frozen AST; selected scores require independent CAL.
     */
    static Scored score(CandidateAstR952 ast,CandidateCompilerR952.Model model,List<Models.Draw> history,boolean audit) {
        ArrayList<Models.Draw> newest=new ArrayList<Models.Draw>(history);
        Collections.sort(newest,(a,b)->b.issue.compareTo(a.issue));
        if(newest.size()<ast.lookback)throw new IllegalStateException("R958_EVAL_HISTORY_SUPPORT");
        CandidateExecutionAuditR932.Builder proof=audit?new CandidateExecutionAuditR932.Builder():null;
        double[] frozenFeaturesR82=CandidateCompilerR952.compile(ast).features(newest);
        double[] probabilities=model.probabilities(frozenFeaturesR82);
        if(proof!=null)try{proof.stabilityR82(FrozenInputStabilityR82.evaluate(model,frozenFeaturesR82));}catch(JSONException bad){throw new IllegalStateException("R82_STABILITY_JSON",bad);}
        double[] replay=CandidateCompilerR952.Model.parse(model.payload()).probabilities(CandidateCompilerR952.compile(CandidateAstR952.parse(ast.canonical)).features(newest));
        K3ActionSpaceEngine.ActionIdentity[] actions=K3ActionSpaceEngine.enumerateIdentityUniverse();
        double[] scores=new double[actions.length];int best=0;
        for(K3ActionSpaceEngine.ActionIdentity action:actions) {
            int i=action.globalOrdinal;
            scores[i]=action.position==ast.position?probabilities[action.n1-1]+probabilities[action.n2-1]+probabilities[action.n3-1]:0;
            double other=action.position==ast.position?replay[action.n1-1]+replay[action.n2-1]+replay[action.n3-1]:0;
            if(proof!=null)proof.add(i,scores[i],other,i);
            if(scores[i]>scores[best])best=i;
        }
        return new Scored(scores,best,proof==null?null:proof.finish(best,ast.canonical,ast.canonical,model.payload(),model.payload(),model.payload()));
    }

    static FrozenConsumerRecipeR932.Recipe recipe(DbStore store,Frozen f,UnifiedResearchChoiceR932.Evidence evidence,double weight,String base,String target)throws JSONException {
        return recipeLaneCP12(store,f,evidence,weight,base,target,"INVENTED_ALGORITHM_CERTIFIED");
    }
    static FrozenConsumerRecipeR932.Mixed mix(FrozenConsumerRecipeR932.Recipe recipe,V51Models.PositionAction[] actions) {
        CandidateAstR952 ast=CandidateAstR952.parse(recipe.spec);CandidateCompilerR952.Model model=CandidateCompilerR952.Model.parse(recipe.state);
        String structure=ResearchEvaluationRunR967.versioned(recipe.id)?ResearchEvaluationRunR967.evaluationHash(ast,model,recipe.evaluationRule,recipe.evaluationEpoch):structure(ast,model);
        if(!structure.equals(recipe.structure)||!recipe.id.equals((ResearchEvaluationRunR967.versioned(recipe.id)?ResearchEvaluationRunR967.frozenPrefix(recipe.id):PREFIX)+structure.substring(0,24)))throw new IllegalStateException("R958_RECIPE_MODEL_IDENTITY");
        final double[] research=scoreRecipeCP8(recipe,ast,model).scores;
        Integer[] rank=new Integer[1200];for(int i=0;i<1200;i++)rank[i]=i;
        Arrays.sort(rank,(a,b)->{int d=Double.compare(research[b],research[a]);return d!=0?d:Integer.compare(a,b);});
        double[] percentile=new double[1200];for(int i=0;i<1200;i++)percentile[rank[i]]=1.0-i/1199.0;
        final double[] mixed=new double[1200];
        for(int i=0;i<1200;i++) {
            V51Models.PositionAction a=actions[i];int ordinal=K3ActionSpaceEngine.globalOrdinal(a.position,a.n1,a.n2,a.n3);
            mixed[i]=(1-recipe.weight)*(1-(a.rank-1)/1199.0)+recipe.weight*percentile[ordinal];rank[i]=i;
        }
        Arrays.sort(rank,(a,b)->{int d=Double.compare(mixed[b],mixed[a]);if(d==0)d=Integer.compare(actions[a].rank,actions[b].rank);return d!=0?d:Integer.compare(a,b);});
        V51Models.PositionAction[] out=new V51Models.PositionAction[1200];
        String recipeHash=V51ChecksumEngine.sha256(recipe.encoded);
        for(int r=0;r<1200;r++) {
            int i=rank[r];V51Models.PositionAction a=actions[i];double margin=r<1199?Math.max(0,mixed[i]-mixed[rank[r+1]]):0;
            out[i]=new V51Models.PositionAction(a.position,a.n1,a.n2,a.n3,a.n4,a.rawActionP,mixed[i],margin,a.thirdMargin,a.entropy,a.stability,a.metaFeatures,a.fingerprint,r+1,V51ChecksumEngine.sha256(a.checksum+'|'+recipeHash+'|'+mixed[i]+'|'+r));
        }
        K3ActionSpaceEngine.validateOrThrow(out);return new FrozenConsumerRecipeR932.Mixed(out,out[rank[0]]);
    }
    private static boolean drawn(SQLiteDatabase db,String target) {
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+DbHelper.TABLE_DRAWS+" WHERE issue>=? LIMIT 1",new String[]{target})){return c.moveToFirst();}
    }
    /** Read immutable rows only. The caller must be off the UI/writer thread and close the result. */
    public static FrozenGraphContextCP4 prepareContextCP8(SQLiteDatabase db,Frozen frozen,PITSnapshotContractR952 pit,long frozenAt) {
        if(db==null||db.inTransaction()||frozen==null||pit==null||frozen.ast.formatVersion!=3)
            throw new IllegalArgumentException("CONTEXT_PREPARE_CONTRACT");
        if(frozenAt<=0||frozen.createdIssue.compareTo(pit.targetIssue)>0||frozen.trainedUntil.compareTo(pit.targetIssue)>=0)
            throw new IllegalStateException("FROZEN_IDENTITY_MISMATCH");
        // A durable prospective capture owns this candidate/target input. Reuse its exact bytes.
        try(Cursor c=db.rawQuery("SELECT frozen_context,context_hash FROM "+PREDRAW+" WHERE candidate_id=? AND target_issue=?",new String[]{frozen.id,pit.targetIssue})){
            if(c.moveToFirst()){
                FrozenGraphContextCP4 restored=FrozenGraphContextCP4.fromRecipe(c.getString(0),c.getString(1),frozen.ast,pit,frozen.model,RuntimeMemoryGuardR811.algorithmAtomMatrixBudget());
                if(!restored.freezeHash.equals(frozen.structure)){restored.close();throw new IllegalStateException("RECIPE_FREEZE_MISMATCH");}
                return restored;
            }
        }
        return prepareContextCP8(db,frozen,pit,frozenAt,new HashSet<String>(),new HashSet<String>(),0);
    }
    /** Pure R958 readout shared by the owner and controlled training/predraw parity checks.
     * It never publishes a candidate, a freeze, or an authorization. */
    public static TypedAtomMoleculeGraphR930.Value evaluateOriginalAtomR24(AtomSpecCP4 spec,
            AtomWindowCP4 window,AtomEvaluatorCP4.Binding bound,PITSnapshotContractR952 pit,long at){
        long started=System.nanoTime();
        AtomEvaluatorCP4.Result result=AtomEvaluatorCP4.evaluate(spec.mathSpec,window,bound,pit.history.size());
        long elapsed=Math.max(1L,System.nanoTime()-started);
        String source=V51ChecksumEngine.sha256("CP8_ATOM|"+pit.snapshotHash+'|'+spec.specHash+'|'+(bound==null?"":bound.payloadHash));
        return new TypedAtomMoleculeGraphR930.Value(new double[]{result.value},
                new boolean[]{result.present},pit.lastIssue,at,elapsed,source);
    }
    private static FrozenGraphContextCP4 prepareContextCP8(SQLiteDatabase db,Frozen frozen,PITSnapshotContractR952 pit,long at,
            Set<String> ancestors,Set<String> visited,int depth) {
        if(depth>3||ancestors.contains(frozen.structure))throw new IllegalStateException("EXPERT_CYCLE_OR_DEPTH");
        visited.add(frozen.structure);if(visited.size()>16)throw new IllegalStateException("EXPERT_CLOSURE_BUDGET");
        ancestors.add(frozen.structure);
        try {
            FeatureManifestR952 manifest=FeatureManifestR952.forAst(frozen.ast);
            frozen.model.modern().requireManifest(manifest);pit.requireConsecutive();
            TreeSet<String> ids=new TreeSet<String>();
            for(TypedAtomMoleculeGraphR930.NodeSpec node:frozen.ast.graphSpec.nodes)
                if(node.kind==TypedAtomMoleculeGraphR930.NodeKind.ATOM)ids.add(node.source);
            ArrayList<AtomSpecCP4> specs=readFrozenRegistryR24(db,ids);
            CandidateCompilerR952.Program program=CandidateCompilerR952.compile(frozen.ast,manifest,specs);
            BoundAtomLifecycleR80.Cohort cohortR80=BoundAtomLifecycleR80.cohortForProgramR80(db,program);
            if(cohortR80!=null&&!BoundAtomLifecycleR80.currentReasonR80(db,cohortR80,pit.targetIssue).isEmpty())throw new IllegalStateException("BOUND_LIVE_DEPENDENCY_DRIFT");
            BoundAtomLifecycleR80.Inputs inputsR80=cohortR80==null?null:BoundAtomLifecycleR80.prepareInputsR80(db,cohortR80,program,pit.targetIssue,at);
            TreeMap<String,ArrayList<BindingRowCP8>> groups=new TreeMap<String,ArrayList<BindingRowCP8>>();
            for(String hash:inputsR80==null?manifest.bindingHashes:Collections.<String>emptyList())try(Cursor c=db.rawQuery("SELECT atom_id,candidate_version,model_hash,cohort_hash,created_issue FROM research_atom_binding_v2 WHERE binding_hash=?",new String[]{hash})){
                if(!c.moveToFirst()||!ids.contains(c.getString(0))||!TargetIssueResolver.isValid(c.getString(4))||c.getString(4).compareTo(pit.targetIssue)>=0)
                    throw new IllegalStateException("WAIT_BINDING");
                BindingRowCP8 row=new BindingRowCP8(hash,c.getString(0),c.getString(1),c.getString(2),c.getString(3));
                if(!groups.containsKey(row.atom))groups.put(row.atom,new ArrayList<BindingRowCP8>());groups.get(row.atom).add(row);
            }
            Set<String> matrixAtomSources=MatrixBindingsCP12.atomSources(frozen.ast,manifest);
            Set<String> matrixNodeIds=MatrixBindingsCP12.nodeIds(frozen.ast,manifest);
            Map<String,AtomEvaluatorCP4.Binding> bindings=new HashMap<String,AtomEvaluatorCP4.Binding>();
            Map<String,String> payloadHashes=new TreeMap<String,String>();if(inputsR80!=null)payloadHashes.putAll(inputsR80.bindings);
            for(AtomSpecCP4 spec:specs){
                ArrayList<BindingRowCP8> rows=groups.get(spec.atomId);
                if(matrixAtomSources.contains(spec.atomId)){if(rows!=null)throw new IllegalStateException("MATRIX_ATOM_HAS_SECOND_BINDING_OWNER");continue;}
                if(!spec.requiresBinding){if(rows!=null)throw new IllegalStateException("UNUSED_BINDING");continue;}
                if(inputsR80!=null)continue;
                boolean disagreement=spec.family.equals("STRATEGY_DISAGREEMENT_TEMPLATE");
                if(rows==null||(!disagreement&&rows.size()!=1)||(disagreement&&(rows.size()<2||rows.size()>32)))throw new IllegalStateException("WAIT_BINDING");
                int[] masks=new int[disagreement?rows.size():0];StringBuilder groupHash=new StringBuilder("CP8_BOUND|"+spec.specHash);
                AtomEvaluatorCP4.Binding single=null;String cohort=rows.get(0).cohort;
                Set<String> parents=new HashSet<String>();
                for(int i=0;i<rows.size();i++){
                    BindingRowCP8 row=rows.get(i);
                    if(!parents.add(row.candidate)||!cohort.equals(row.cohort))throw new IllegalStateException("BINDING_COHORT");
                    Frozen parent=load(db,row.candidate);
                    if(parent==null||!parent.modelHash.equals(row.model))throw new IllegalStateException("BINDING_MODEL");
                    ArrayList<FutureRowCP8> future=readBindingRowsCP8(db,parent,pit,spec,disagreement?1:spec.mathSpec.w,at);
                    int size=future.size(),required=disagreement||spec.family.equals("LOSS_STREAK_TEMPLATE")?1:spec.mathSpec.w;
                    if(size<required)throw new IllegalStateException("INSUFFICIENT_FUTURE_HISTORY");
                    int[] hits=new int[size];double[] scores=new double[size];StringBuilder b=new StringBuilder("CP8_BINDING|"+row.hash);
                    for(int j=0;j<size;j++){FutureRowCP8 f=future.get(j);hits[j]=f.hit;scores[j]=f.score;b.append('|').append(f.canonical);}
                    String payload=V51ChecksumEngine.sha256(b.toString());payloadHashes.put(row.hash,payload);groupHash.append('|').append(payload);
                    if(disagreement){
                        if(!future.get(0).issue.equals(pit.lastIssue))throw new IllegalStateException("BINDING_COHORT_TARGET");
                        masks[i]=future.get(0).mask;
                    }else single=new AtomEvaluatorCP4.Binding(hits,scores,new int[0],sourceOrdinalCP8(pit,future.get(size-1).issue),parent.structure,payload);
                }
                bindings.put(spec.atomId,disagreement?new AtomEvaluatorCP4.Binding(new int[0],new double[0],masks,pit.history.size()-1,
                    V51ChecksumEngine.sha256(cohort),V51ChecksumEngine.sha256(groupHash.toString())):single);
            }
            at=System.currentTimeMillis();
            TreeMap<String,TypedAtomMoleculeGraphR930.Value> atomValues=new TreeMap<String,TypedAtomMoleculeGraphR930.Value>();
            try(AtomWindowCP4 window=new AtomWindowCP4(RuntimeMemoryGuardR811.algorithmAtomMatrixBudget())){
                long ordinal=0;for(int i=pit.history.size()-1;i>=0;i--)window.append(ordinal++,pit.history.get(i).getNumberAtPosition(frozen.ast.position)-1);
                for(TypedAtomMoleculeGraphR930.NodeSpec node:frozen.ast.graphSpec.nodes){
                    if(node.kind!=TypedAtomMoleculeGraphR930.NodeKind.ATOM||matrixNodeIds.contains(node.qualifiedId()))continue;
                    AtomSpecCP4 spec=program.specById(node.source);if(spec.requiresSummary)continue;AtomEvaluatorCP4.Binding bound=bindings.get(spec.atomId);
                    if(spec.requiresBinding&&inputsR80!=null){TypedAtomMoleculeGraphR930.Value value=inputsR80.atoms.get(node.qualifiedId());if(value==null)throw new IllegalStateException("BOUND_LIVE_NODE_MISSING");atomValues.put(node.qualifiedId(),value);continue;}
                    atomValues.put(node.qualifiedId(),evaluateOriginalAtomR24(spec,window,bound,pit,at));
                }
            }
            ArrayList<FrozenGraphContextCP4.ExpertPrediction> experts=new ArrayList<FrozenGraphContextCP4.ExpertPrediction>();
            for(CandidateCompilerR952.ExpertRef ref:frozen.ast.graphSpec.experts){
                String id=null;
                try(Cursor c=db.rawQuery("SELECT candidate_id FROM "+ResearchEvaluationRunR967.EVAL+" WHERE structural_hash=?",new String[]{ref.freezeHash})){if(c.moveToFirst())id=c.getString(0);}
                if(id==null)throw new IllegalStateException("EXPERT_FREEZE_MISSING");
                try(MemoryBudgetCP4.Lease modelBytes=RuntimeMemoryGuardR811.algorithmModelBudget().acquire(262144)){
                    Frozen parent=load(db,id);
                    if(parent==null||!parent.structure.equals(ref.freezeHash)||!parent.modelHash.equals(ref.modelHash)
                        ||parent.ast.position!=ref.position||!FeatureManifestR952.forAst(parent.ast).hash.equals(ref.featureManifestHash)
                        ||parent.createdIssue.compareTo(pit.targetIssue)>0||parent.trainedUntil.compareTo(pit.targetIssue)>=0)
                        throw new IllegalStateException("EXPERT_IDENTITY");
                    double[] probabilities;String source;long expertAt;
                    if(parent.ast.formatVersion==3){
                        try(FrozenGraphContextCP4 child=prepareContextCP8(db,parent,pit,at,ancestors,visited,depth+1)){
                            CandidateCompilerR952.Program ep=CandidateCompilerR952.compile(parent.ast,child.manifest,child.registeredSpecs);
                            WorldFeatureComputationR974.Result input=ep.compute(pit,child);probabilities=parent.model.probabilities(input.values());source=input.outputHash;expertAt=child.frozenAt;
                        }
                    }else {WorldFeatureComputationR974.Result input=WorldFeatureComputationR974.compute(parent.ast,pit.history);probabilities=parent.model.probabilities(input.values());source=input.outputHash;expertAt=System.currentTimeMillis();}
                    experts.add(new FrozenGraphContextCP4.ExpertPrediction(ref,pit.targetIssue,pit.lastIssue,expertAt,source,probabilities));
                }
            }
            Map<String,MatrixBindingsCP12.Frozen> matrices=MatrixBindingsCP12.capture(db,program,pit);
            long capturedAt=System.currentTimeMillis();for(Map.Entry<String,MatrixBindingsCP12.Frozen> e:matrices.entrySet())atomValues.put(e.getKey(),e.getValue().atomValue(capturedAt));
            Map<String,LongSummaryBindingsR80.Frozen> summaries=LongSummaryBindingsR80.capture(db,program,pit,capturedAt);for(Map.Entry<String,LongSummaryBindingsR80.Frozen> e:summaries.entrySet())atomValues.put(e.getKey(),e.getValue().value(frozen.ast.position));
            return FrozenGraphContextCP4.fromCapturedAllR80(program,frozen.model,pit,frozen.structure,capturedAt,atomValues,experts,payloadHashes,matrices,summaries,RuntimeMemoryGuardR811.algorithmAtomMatrixBudget());
        }finally{ancestors.remove(frozen.structure);}
    }
    private static final class BindingRowCP8 {
        final String hash,atom,candidate,model,cohort;
        BindingRowCP8(String h,String a,String c,String m,String s){hash=h;atom=a;candidate=c;model=m;cohort=s;}
    }
    private static final class FutureRowCP8 {
        final String issue,canonical;final int hit,mask;final double score;
        FutureRowCP8(String i,String c,int h,int m,double s){issue=i;canonical=c;hit=h;mask=m;score=s;}
    }
    private static int sourceOrdinalCP8(PITSnapshotContractR952 pit,String issue){
        for(int i=0;i<pit.history.size();i++)if(issue.equals(pit.history.get(i).issue))return pit.history.size()-1-i;
        throw new IllegalStateException("BINDING_SOURCE_OUTSIDE_PIT");
    }
    private static ArrayList<FutureRowCP8> readBindingRowsCP8(SQLiteDatabase db,Frozen parent,PITSnapshotContractR952 pit,AtomSpecCP4 spec,int limit,long at){
        if(limit<1||limit>5000)throw new IllegalArgumentException("BINDING_WINDOW");
        ArrayList<FutureRowCP8> rows=new ArrayList<FutureRowCP8>();
        try(Cursor c=db.rawQuery("SELECT target_issue,position,n1,n2,n3,score,hit,captured_at,record_hash,label_hash,settlement_hash,settled,proof_error FROM "+PREDRAW+" WHERE candidate_id=? AND target_issue<? ORDER BY target_issue DESC LIMIT ?",new String[]{parent.id,pit.targetIssue,String.valueOf(limit)})){
            while(c.moveToNext()){
                String issue=c.getString(0);int n1=c.getInt(2),n2=c.getInt(3),n3=c.getInt(4),hit=c.getInt(6);double score=c.getDouble(5);
                if(!TargetIssueResolver.isValid(issue)||c.getInt(1)!=spec.position||!DecisionGateEngine.b12K3(n1,n2,n3)||c.isNull(6)
                    ||hit<0||hit>1||!Double.isFinite(score)||score<0||score>1||c.getLong(7)<=0||c.getLong(7)>at
                    ||c.getInt(11)!=1||!c.getString(12).isEmpty()||!c.getString(8).matches("[0-9a-f]{64}")
                    ||!c.getString(9).matches("[0-9a-f]{64}")||!c.getString(10).matches("[0-9a-f]{64}")
                    ||parent.createdIssue.compareTo(issue)>0||parent.trainedUntil.compareTo(issue)>=0)
                    throw new IllegalStateException("BINDING_FUTURE_INTEGRITY");
                if(!rows.isEmpty()&&!ResearchEvaluationRunR967.nextEvaluation(parent.id,issue).equals(rows.get(rows.size()-1).issue))
                    throw new IllegalStateException("BINDING_FUTURE_GAP");
                int mask=(1<<(n1-1))|(1<<(n2-1))|(1<<(n3-1));
                rows.add(new FutureRowCP8(issue,issue+"|"+mask+'|'+Double.toHexString(score)+'|'+hit+'|'+c.getString(8)+'|'+c.getString(9)+'|'+c.getString(10),hit,mask,score));
            }
        }
        if(!rows.isEmpty()&&ResearchEvaluationRunR967.nextEvaluation(parent.id,rows.get(0).issue).compareTo(pit.targetIssue)<0)
            throw new IllegalStateException("BINDING_FUTURE_STALE");
        Collections.reverse(rows);return rows;
    }


    static Scored score(CandidateAstR952 ast,CandidateCompilerR952.Model model,PITSnapshotContractR952 pit,FrozenGraphContextCP4 ctx,boolean audit){
        if(ast.formatVersion!=3)return score(ast,model,pit.history,audit);
        if(ctx==null||!ctx.modelHash.equals(model.hash()))throw new IllegalArgumentException("MODEL_FEATURE_HASH_MISMATCH");
        CandidateCompilerR952.Program program=CandidateCompilerR952.compile(ast,ctx.manifest,ctx.registeredSpecs);
        CandidateSandboxR952.Prediction prediction=CandidateSandboxR952.execute(program,pit,model,ctx);
        double[] p=prediction.probabilities();
        double[] replay=CandidateCompilerR952.Model.parse(model.payload()).probabilities(CandidateCompilerR952.decodeInput(prediction.features,model.inputDimension(),false));
        K3ActionSpaceEngine.ActionIdentity[] actions=K3ActionSpaceEngine.enumerateIdentityUniverse();
        CandidateExecutionAuditR932.Builder builder=audit?new CandidateExecutionAuditR932.Builder():null;
        if(builder!=null)try{builder.stabilityR82(FrozenInputStabilityR82.evaluate(model,CandidateCompilerR952.decodeInput(prediction.features,model.inputDimension(),false)));}catch(JSONException bad){throw new IllegalStateException("R82_STABILITY_JSON",bad);}
        if(builder!=null)try{builder.atomCostsR82(atomCostsR82(program,ctx));}catch(JSONException bad){throw new IllegalStateException("R82_ATOM_COST_JSON",bad);}
        double[] scores=new double[actions.length];int best=0;
        for(K3ActionSpaceEngine.ActionIdentity x:actions){int i=x.globalOrdinal;
            scores[i]=x.position==ast.position?p[x.n1-1]+p[x.n2-1]+p[x.n3-1]:0;
            double other=x.position==ast.position?replay[x.n1-1]+replay[x.n2-1]+replay[x.n3-1]:0;
            if(builder!=null)builder.add(i,scores[i],other,i);if(scores[i]>scores[best])best=i;
        }
        return new Scored(scores,best,builder==null?null:builder.finish(best,ast.canonical,ast.canonical,model.payload(),model.payload(),model.payload()),prediction.features);
    }
    /** Costs are evidence, deliberately outside the deterministic inference/context hash. */
    static JSONObject atomCostsR82(CandidateCompilerR952.Program program,FrozenGraphContextCP4 ctx)throws JSONException{
        JSONArray records=new JSONArray();int measured=0;long total=0;
        for(TypedAtomMoleculeGraphR930.NodeSpec node:program.ast.graphSpec.nodes){
            if(node.kind!=TypedAtomMoleculeGraphR930.NodeKind.ATOM)continue;
            AtomSpecCP4 spec=program.specById(node.source);TypedAtomMoleculeGraphR930.Value value=ctx.replayFrozenAtoms.get(node.qualifiedId());
            if(value==null)throw new IllegalStateException("R82_ATOM_COST_CLOSURE");JSONObject row=new JSONObject();row.put("atom_id",spec.atomId);row.put("spec_hash",spec.specHash);row.put("node_id",node.qualifiedId());row.put("input_hash",value.sourceHash);row.put("output_hash",value.valueHash);row.put("target_issue",ctx.target);row.put("max_source_issue",value.maxSourceIssue);
            row.put("scope","ORIGINAL_SINGLE_ATOM_EVALUATE_NO_PREPARATION_OR_OTHER_NODE_COST");row.put("cost_ns",value.latencyNs>0?value.latencyNs:JSONObject.NULL);row.put("status",value.latencyNs>0?"MEASURED":"MISSING_ORIGINAL_MEASUREMENT");if(value.latencyNs>0){measured++;total+=value.latencyNs;}records.put(row);
        }
        JSONObject out=new JSONObject();out.put("revision","R82_ORIGINAL_ATOM_COST_V1");out.put("target_issue",ctx.target);out.put("model_hash",ctx.modelHash);out.put("pit_hash",ctx.pitHash);out.put("atom_n",records.length());out.put("measured_n",measured);out.put("missing_n",records.length()-measured);out.put("measured_total_ns",measured>0?total:JSONObject.NULL);out.put("records",records);out.put("may_authorize_real",false);return out;
    }
    static Scored scoreRecipeCP8(FrozenConsumerRecipeR932.Recipe recipe,CandidateAstR952 ast,CandidateCompilerR952.Model model){
        if(ast.formatVersion!=3)return score(ast,model,recipe.frozenHistory,false);
        PITSnapshotContractR952 pit=PITSnapshotContractR952.fromFrozenHistory(recipe.target,recipe.frozenHistory,recipe.historyHash);
        try(FrozenGraphContextCP4 ctx=FrozenGraphContextCP4.fromRecipe(recipe.contextJson,recipe.contextHash,ast,pit,model,RuntimeMemoryGuardR811.algorithmAtomMatrixBudget())){
            if(!ctx.freezeHash.equals(recipe.structure))throw new IllegalStateException("RECIPE_FREEZE_MISMATCH");
            return score(ast,model,pit,ctx,false);
        }
    }


    /** Selection preflight and execution both consume the original durable
     * input. A late history repair cannot make a longer recipe executable. */
    static PITSnapshotContractR952 liveHistoryR35(DbStore store,String target,int required){
        SQLiteDatabase db=store.readable();
        if(drawn(db,target))throw new IllegalStateException("R952_POST_DRAW_FREEZE_REJECTED");
        return RecipeBudgetScopeCP12.liveHistoryR35(db,target,required);
    }

static FrozenConsumerRecipeR932.Recipe recipeLaneCP12(DbStore store,Frozen f,UnifiedResearchChoiceR932.Evidence evidence,double weight,String base,String target,String lane)throws JSONException {
        RecipeBudgetScopeCP12.requireActive();
        if(!lane.equals("INVENTED_ALGORITHM_CERTIFIED")&&!lane.equals(CertifiedPredictionR974.LANE))throw new IllegalArgumentException("RECIPE_LANE");
        PITSnapshotContractR952 pit=liveHistoryR35(store,target,f.ast.lookback);
        if(!base.equals(pit.lastIssue))throw new IllegalStateException("R958_CONSUMER_BASE_MISMATCH");
        JSONObject root=new JSONObject();root.put("revision",FrozenConsumerRecipeR932.REVISION);root.put("source_sha256",SourceManifestR815.SOURCE_TREE_SHA256);
        root.put("lane",lane);root.put("id",f.id);root.put("spec",f.ast.canonical);root.put("state",f.model.payload());root.put("structure",f.structure);root.put("evidence",evidence.evidence);root.put("certificate",evidence.certificate);root.put("weight",weight);root.put("base",base);root.put("target",target);
        root.put("evaluation_rule",f.rule);root.put("evaluation_epoch",f.epoch);
        root.put("history_hash",pit.snapshotHash);root.put("surface_hash","");root.put("history_rows",pit.history.size());root.put("elapsed_ms",0);
        StringBuilder historyWire=new StringBuilder(Math.min(FrozenHistoryWireCP11.MAX_CHARS,pit.history.size()*80));
        for(int i=pit.history.size()-1;i>=0;i--)FrozenHistoryWireCP11.append(historyWire,pit.history.get(i));
        root.put("history",new JSONArray());root.put("history_wire",historyWire.toString());
        if(f.ast.formatVersion==3)try(FrozenGraphContextCP4 ctx=prepareContextCP8(store.readable(),f,pit,System.currentTimeMillis())){
            root.put("frozen_context",ctx.canonicalJson());root.put("context_hash",ctx.contextHash);
        }
        try{return new FrozenConsumerRecipeR932.Recipe(root);}catch(JSONException e){throw e;}catch(Exception e){throw new IllegalArgumentException("R958_CONSUMER_RECIPE",e);}
    }

/** Feature-source obligations use this same bounded callback, with their own immutable
 * role/receipt. They never create a formal predraw, calibration row or pair. */
public static int captureBoundSourcesR80(DbStore store,DeferredEvidenceSnapshotR36.Snapshot snapshot){
    // Each callback retains the original two-parent bound. Completion receipts move
    // the same issue to the next cohort; no additional worker/model budget is added.
    BoundAtomLifecycleR80.Cohort cohort=BoundAtomLifecycleR80.claimPendingCaptureR81(store,snapshot.targetIssue);
    if(cohort==null||snapshot.targetIssue.compareTo(cohort.first)<0)return 0;
    String reason=BoundAtomLifecycleR80.currentReasonR80(store.readable(),cohort,snapshot.targetIssue);
    if(!reason.isEmpty()){BoundAtomLifecycleR80.retireR80(store,cohort,reason);return 0;}
    int n=0;long deadline=0;
    try(MemoryBudgetCP4.Lease batch=RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().acquire(4L<<20)){
        PITSnapshotContractR952 pit=null;
        for(String id:BoundAtomLifecycleR80.parentsR80(store.readable(),cohort)){
            ResearchWorkBudgetR927.checkpoint();
            try(Cursor old=store.readable().rawQuery("SELECT 1 FROM "+BoundAtomLifecycleR80.SOURCE+" WHERE cohort_hash=? AND candidate_id=? AND target_issue=?",new String[]{cohort.hash,id,snapshot.targetIssue})){if(old.moveToFirst())continue;}
            try(MemoryBudgetCP4.Lease model=RuntimeMemoryGuardR811.algorithmModelBudget().acquire(4L<<20)){
                Frozen frozen=load(store.readable(),id);if(!BoundAtomLifecycleR80.eligibleParentR80(store.readable(),frozen,snapshot.targetIssue))throw new IllegalStateException("BOUND_SOURCE_PARENT_CHANGED");
                if(pit==null)pit=PITSnapshotContractR952.capture(store,snapshot.targetIssue,5000).newestContiguous();
                if(!pit.lastIssue.equals(snapshot.baseIssue))throw new IllegalStateException("BOUND_SOURCE_BASE_CHANGED");
                Models.Draw base=null;for(Models.Draw draw:pit.history)if(draw.issue.equals(snapshot.baseIssue)){base=draw;break;}
                deadline=ResearchPredrawCaptureR923.captureDeadlineR77(base,snapshot.targetIssue);requireCaptureTimeR77(deadline);
                final String context,contextHash;final Scored scored;
                try(FrozenGraphContextCP4 original=prepareContextCP8(store.readable(),frozen,pit,System.currentTimeMillis())){scored=score(frozen.ast,frozen.model,pit,original,false);context=original.canonicalJson();contextHash=original.contextHash;}
                final K3ActionSpaceEngine.ActionIdentity selected=K3ActionSpaceEngine.enumerateIdentityUniverse()[scored.ordinal];
                final String input=V51ChecksumEngine.sha256(BoundAtomLifecycleR80.ROLE+'|'+snapshot.recordHash+'|'+pit.snapshotHash+'|'+contextHash);
                final long captured=System.currentTimeMillis(),until=deadline;requireCaptureTimeR77(until);
                store.coordinatorR36().runAtomicWriteOrThrowF01("R80_BOUND_SOURCE_CAPTURE",db->{BoundAtomLifecycleR80.commitSourceR80(db,cohort,frozen,snapshot.targetIssue,input,context,contextHash,selected.n1,selected.n2,selected.n3,scored.scores[scored.ordinal],captured,until);requireCaptureTimeR77(until);return true;});n++;
            }
        }
        if(deadline==0)deadline=ResearchPredrawCaptureR923.captureDeadlineR77(store.getDrawByIssue(snapshot.baseIssue),snapshot.targetIssue);
    }
    requireCaptureTimeR77(deadline);BoundAtomLifecycleR80.captureInputsR80(store,cohort,snapshot.targetIssue,deadline);
    return n;
}

public static int captureReservedCP12(DbStore store,DeferredEvidenceSnapshotR36.Snapshot snapshot){
        int n=0;
        java.util.List<GlobalResearchScheduleR932.CaptureReservationCP11> reservations=
                GlobalResearchScheduleR932.dueReservationsCP11(store.readable(),snapshot.targetIssue);
        if(reservations.isEmpty())return n;
        // One callback, one immutable PIT per exact history scope. Do not keep a
        // process cache across draws/corrections, and do not mix different lookbacks.
        PITSnapshotContractR952 cachedPit=null;
        int cachedLookback=-1;
        try(com.ethk3.novaonepro.r952.MemoryBudgetCP4.Lease batchMemory=
                RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().acquire(4L<<20)){
        for(GlobalResearchScheduleR932.CaptureReservationCP11 r:reservations){
            ResearchWorkBudgetR927.checkpoint();
            if(drawn(store.readable(),snapshot.targetIssue))throw new IllegalStateException("R958_EVAL_POSTDRAW");
            // The reservation cost is an admission estimate, not a 50 ms transaction
            // deadline. On-device PIT reads plus scoring can exhaust it on every retry.
            // Keep the enclosing 1200 ms callback bound and critical-owner preemption.
            // Use the available pre-draw callback for its first admitted obligation.
            // A repeated 400 ms abort discarded PIT/scoring on every retry and reset
            // consecutive studies even when the enclosing callback had time left.
            ResearchWorkBudgetR927.Scope slice=ResearchWorkBudgetR927.enter(
                    Math.max(1L,Math.min(1200L,ResearchWorkBudgetR927.remainingMs())-75L));
            try{
                String id=r.key.substring("algorithm:".length());
                if(!BoundAtomLifecycleR80.frozenDependencyReasonR80(store.readable(),r.freeze,snapshot.targetIssue).isEmpty()||!LongSummaryBindingsR80.frozenDependencyReasonR81(store.readable(),r.freeze,snapshot.targetIssue).isEmpty()){
                    boolean retired=store.coordinatorR36().runAtomicWriteOrThrowF01("R80_BOUND_CAPTURE_DEPENDENCY",db->GlobalResearchScheduleR932.retireInvalidBoundReservationR80(db,r,snapshot.targetIssue));
                    if(retired)continue;
                }
                Frozen frozen=load(store.readable(),id);
                if(frozen==null||!ResearchEvaluationRunR967.mayCapture(store.readable(),frozen,snapshot.targetIssue))continue;
                int lookback=frozen.ast.formatVersion==3?5000:frozen.ast.lookback;
                if(cachedLookback!=lookback){
                    cachedPit=null; // retain at most one history scope under this lease
                    cachedPit=PITSnapshotContractR952.capture(store,snapshot.targetIssue,lookback);
                    cachedLookback=lookback;
                }
                n+=captureOneCP12(store,snapshot,id,r,frozen,cachedPit);
            }
            catch(IllegalArgumentException invalidScore){
                // An admitted graph may produce a negative value on a later PIT
                // input even after an earlier validation passed. Preserve this
                // concrete failure and release only its reservation so healthy
                // frozen candidates still receive their promised observations.
                // Identity, storage and transient budget failures are not hidden.
                if(!"NEGATIVE_GRAPH_SCORE".equals(invalidScore.getMessage()))throw invalidScore;
                boolean recorded=recordInvalidScoreR75(store,r,snapshot.targetIssue);
                if(!recorded)throw new IllegalStateException("CAPTURE_INVALID_SCORE_NOT_RECORDED",invalidScore);
            }
            catch(CandidateSandboxR952.OverBudget timeout){
                // Preserve this failed attempt only. The next iteration rechecks
                // the outer deadline, live preemption and the draw boundary.
                boolean recorded=ResearchWorkBudgetR927.finishLeaseReceiptR66(() ->
                        store.coordinatorR36().runAtomicWrite("R35_CAPTURE_TIMEOUT",db ->
                                GlobalResearchScheduleR932.recordTimeoutR35(db,r,snapshot.targetIssue,timeout.measuredNs)));
                if(!recorded)throw new IllegalStateException("CAPTURE_TIMEOUT_NOT_RECORDED",timeout);
            }
            catch(IllegalStateException resource){
                if(!"ALGORITHM_MEMORY_BUDGET".equals(resource.getMessage()))throw resource;
                final GlobalResearchScheduleR932.CaptureReservationCP11 held=r;
                boolean persisted=store.coordinatorR36().runAtomicWrite("CP12_CAPTURE_MEMORY_HOLD",new DatabaseCoordinator.WriteRunnable(){
                    public void run(SQLiteDatabase db){
                        GlobalResearchScheduleR932.holdReservationCP12(db,held,snapshot.targetIssue,"MEMORY_PRESSURE");
                        ResearchCaptureLedgerR932.record(db,snapshot.targetIssue,held.key,"HOLD","MEMORY_PRESSURE","",0,false);
                    }
                });
                if(!persisted)throw new IllegalStateException("CAPTURE_HOLD_COMMIT_FAILED",resource);
                return n;
            }
            finally{ResearchWorkBudgetR927.leave(slice);}
        }
        return n;
        }
    }

/** Only failure/lease bookkeeping, bounded to 250 ms even after scoring used its slice.
 * No predictions, model payload, sample count or successful evidence is published here. */
static boolean recordInvalidScoreR75(final DbStore store,
        final GlobalResearchScheduleR932.CaptureReservationCP11 failed,final String target){
    return ResearchWorkBudgetR927.finishLeaseReceiptR66(() ->
        store.coordinatorR36().runAtomicWrite("R75_CAPTURE_INVALID_SCORE",new DatabaseCoordinator.WriteRunnable(){
            public void run(SQLiteDatabase db){
                GlobalResearchScheduleR932.rejectInvalidScoreR75(db,failed,target,"NEGATIVE_GRAPH_SCORE");
            }
        }));
}

static void requireCaptureTimeR77(long deadline){
        if(deadline<=0L||System.currentTimeMillis()>=deadline)
            throw new IllegalStateException("R77_CAPTURE_DEADLINE_PASSED_NO_RETROACTIVE_CAPTURE");
    }

private static int captureOneCP12(DbStore store,DeferredEvidenceSnapshotR36.Snapshot snapshot,String id,
            final GlobalResearchScheduleR932.CaptureReservationCP11 reservation){
        return captureOneCP12(store,snapshot,id,reservation,null,null);
    }

private static int captureOneCP12(DbStore store,DeferredEvidenceSnapshotR36.Snapshot snapshot,String id,
            final GlobalResearchScheduleR932.CaptureReservationCP11 reservation,Frozen prepared,
            PITSnapshotContractR952 preparedPit){
        final String target=snapshot.targetIssue;
        // Producer capture owns PIT/context allocations; consumer Recipe lanes have separate scopes.
        try(com.ethk3.novaonepro.r952.MemoryBudgetCP4.Lease captureMemory=
                preparedPit==null?RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().acquire(4L<<20):null){
            ResearchWorkBudgetR927.checkpoint();
            final Frozen f=prepared==null?load(store.readable(),id):prepared;
            if(f==null||!ResearchEvaluationRunR967.mayCapture(store.readable(),f,target)||BoundAtomLifecycleR80.sourceOnlyR80(store.readable(),id,target))return 0;
            final PITSnapshotContractR952 rawPit=preparedPit==null?
                    PITSnapshotContractR952.capture(store,target,f.ast.formatVersion==3?5000:f.ast.lookback):preparedPit;
            final PITSnapshotContractR952 pit=f.ast.formatVersion==3?rawPit.graphHistoryR35(f.ast.lookback):rawPit;
            if(!target.equals(pit.targetIssue))throw new IllegalStateException("R958_EVAL_PIT_TARGET_MISMATCH");
            if(!pit.lastIssue.equals(snapshot.baseIssue))throw new IllegalStateException("R958_EVAL_BASE_MISMATCH");
            Models.Draw deadlineBase=null;
            for(Models.Draw draw:pit.history)if(snapshot.baseIssue.equals(draw.issue)){deadlineBase=draw;break;}
            final long captureDeadline=ResearchPredrawCaptureR923.captureDeadlineR77(deadlineBase,target);
            requireCaptureTimeR77(captureDeadline);
            final com.ethk3.novaonepro.r952.AtomRegimePolicyCP12.Receipt matrixRegime=
                    com.ethk3.novaonepro.r952.AtomRegimePolicyCP12.prepareIfAvailableCP12(store,pit,f.ast.position,System.currentTimeMillis());
            final String key="algorithm:"+f.id;
            ResearchCaptureLedgerR932.record(store,target,key,"EXECUTION_STARTED","FROZEN_NUMERIC_FULL1200",0);
            final String contextJson,contextHash;
            final Scored scored;
            final AtomPathR35.Scored atomUse;
            if(f.ast.formatVersion==3){
                try(FrozenGraphContextCP4 ctx=prepareContextCP8(store.readable(),f,pit,System.currentTimeMillis())){
                    scored=score(f.ast,f.model,pit,ctx,true);
                    atomUse=new AtomPathR35.Scored(f.model.modern(),scored.features,ctx);
                    contextJson=ctx.canonicalJson();contextHash=ctx.contextHash;
                }
            }else{atomUse=null;scored=score(f.ast,f.model,pit.history,true);contextJson=contextHash="";}
            final K3ActionSpaceEngine.ActionIdentity selected=K3ActionSpaceEngine.enumerateIdentityUniverse()[scored.ordinal];
            final String input=V51ChecksumEngine.sha256(snapshot.recordHash+'|'+pit.snapshotHash+(contextHash.isEmpty()?"":"|"+contextHash));
            final String prediction=V51ChecksumEngine.sha256("R958_FROZEN_PREDRAW|"+id+'|'+target+'|'+input+'|'+scored.proof.scoreHash+'|'+scored.ordinal);
            final OnlineStreamR24.Forecast development=OnlineStreamR24.forecast(store.readable(),f,
                    target,scored.features,input,prediction,captureDeadline);
            try {
                store.coordinatorR36().runAtomicWriteOrThrowF01("R958_FROZEN_FULL1200_PREDRAW",db -> {
                    requireCaptureTimeR77(captureDeadline);
                    if(drawn(db,target))throw new IllegalStateException("R958_EVAL_POSTDRAW");
                    if(matrixRegime!=null)com.ethk3.novaonepro.r952.AtomRegimePolicyCP12.commit(db,matrixRegime);
                    if(reservation!=null){
                        GlobalResearchScheduleR932.CaptureReservationCP11 currentReservation=GlobalResearchScheduleR932.reservationForStudyCP11(db,reservation.study);
                        if(currentReservation==null||!reservation.id.equals(currentReservation.id)||reservation.generation!=currentReservation.generation
                                ||!target.equals(currentReservation.next)||!("ACTIVE".equals(currentReservation.state)||"RESERVED".equals(currentReservation.state)))
                            throw new IllegalStateException("CAPTURE_RESERVATION_STALE");
                    }
                    Frozen current=load(db,f.id);
                    if(current==null||!current.structure.equals(f.structure)||!current.run.equals(f.run)
                            ||current.updateEndpoint!=f.updateEndpoint||current.createdAt!=f.createdAt
                            ||!current.sourceArtifact.equals(f.sourceArtifact)||!current.trainedUntil.equals(f.trainedUntil)
                            ||!ResearchEvaluationRunR967.mayCapture(db,current,target)||BoundAtomLifecycleR80.sourceOnlyR80(db,id,target))throw new IllegalStateException("R958_EVAL_MODEL_CHANGED");
                    db.execSQL("INSERT OR IGNORE INTO "+PREDRAW+"(target_issue,candidate_id,record_hash,input_hash,position,n1,n2,n3,score,captured_at,frozen_context,context_hash) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{target,f.id,prediction,input,selected.position,selected.n1,selected.n2,selected.n3,scored.scores[scored.ordinal],System.currentTimeMillis(),contextJson,contextHash});
                    CalibrationInputR24.requirePrediction(db,f,target,prediction,input,selected,
                            scored.scores[scored.ordinal],contextJson,contextHash,captureDeadline);
                    scored.proof.freeze(db,key,f.structure,input,snapshot.baseIssue,target,prediction);
                    OnlineStreamR24.capture(db,development);
                    if(f.ast.formatVersion==3){
                        TrainingEvidenceR24.applied(db,f.id,f.modelHash,target,prediction);
                        atomUse.commit(db,f.id,f.modelHash,target,prediction);
                    }
                    boolean checkFormalWindow=reservation==null;
                    if(reservation!=null){
                        // Raw prospective calibration is upstream of formal window guards.
                        String bundle,selector;
                        try(Cursor champion=db.rawQuery("SELECT bundle_hash,selection_hash FROM "+FixedResearchWindowR932.CHAMPION+" WHERE target_issue=? LIMIT 2",new String[]{target})){
                            if(!champion.moveToFirst())throw new IllegalStateException("CAPTURE_CHAMPION_MISSING");
                            bundle=champion.getString(0);selector=champion.getString(1);
                            if(champion.moveToNext())throw new IllegalStateException("CAPTURE_CHAMPION_AMBIGUOUS");
                        }
                        if(!reservation.study.equals(CandidateCalibrationR932.study(db,key,f.structure,bundle,selector)))
                            throw new IllegalStateException("CAPTURE_STUDY_DEPENDENCY_CHANGED");
                        checkFormalWindow=CandidateCalibrationR932.captureOrPredict(db,key,f.structure,bundle,selector,
                                target,prediction,scored.scores[scored.ordinal],selected.position,selected.n1,selected.n2,selected.n3)!=null;
                    }
                    if(checkFormalWindow){
                        FixedResearchWindowR932.freezePair(db,key,f.structure,target,prediction,
                                selected.position,selected.n1,selected.n2,selected.n3,scored.scores[scored.ordinal]);
                    }
                    ResearchCaptureLedgerR932.record(db,target,key,"FROZEN","EVALUATION_ONLY_NO_TRAINING",prediction,Math.max(1,scored.proof.elapsedNs/1000000),true);
                    // Roll back the whole candidate observation if publication crossed
                    // the boundary; a partial CAL row must never survive this failure.
                    requireCaptureTimeR77(captureDeadline);
                    return null;
                });
            } catch(DatabaseCoordinator.WriteRejectedR31 rejected) {
                throw new IllegalStateException("R958_EVAL_FREEZE_COMMIT_FAILED",rejected);
            }
        return 1;
        }
    }
}
