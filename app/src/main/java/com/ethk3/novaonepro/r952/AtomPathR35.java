package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.TypedAtomMoleculeGraphR930.*;
import java.util.*;
import static com.ethk3.novaonepro.AtomPathLedgerR35.*;
import static com.ethk3.novaonepro.r952.TrainingEvidenceR24.rows;

/** Link only reachable CP4 nodes. A masked input has no score credit. A
 * present input is not proof that removing it improves future results. */
public final class AtomPathR35 {
    private AtomPathR35(){}

    static final class Plan {
        final List<Object[]> paths=new ArrayList<>();
        Plan(CandidateAstR952 ast,List<AtomSpecCP4> specs){
            CandidateAstR952.GraphSpec graph=ast.graphSpec;
            Map<String,AtomSpecCP4> registry=new HashMap<>();
            for(AtomSpecCP4 spec:specs)registry.put(spec.atomId,spec);
            Map<String,Long> roots=new HashMap<>();
            for(int i=0;i<graph.featureOutputIds.size();i++)
                roots.put("CP4:"+graph.featureOutputIds.get(i),1L<<i);
            if(!"@MODEL".equals(graph.outputId))roots.put("CP4:"+graph.outputId,1L);
            Set<String> matrix=new HashSet<>();
            for(MatrixBindingsCP12.Ref r:MatrixBindingsCP12.validate(ast,graph.manifest))matrix.add(r.nodeId);
            // CP4 validates topological order on decode. A reverse pass folds
            // shared subtrees while retaining exactly which outputs read them.
            for(int i=graph.nodes.size()-1;i>=0;i--){
                NodeSpec node=graph.nodes.get(i);
                Long mask=roots.get(node.qualifiedId());
                if(mask==null)continue;
                for(String parent:node.parents)roots.put(parent,roots.getOrDefault(parent,0L)|mask);
                if(node.kind!=NodeKind.ATOM)continue;
                AtomSpecCP4 a=registry.get(node.source);
                if(a==null||!graph.manifest.atomSpecHashes.contains(a.specHash))
                    throw new IllegalArgumentException("R35_UNREGISTERED_PROGRAM_INPUT");
                String origin=matrix.contains(node.id)?"MATRIX":a.requiresSummary?"SUMMARY":
                        a.requiresBinding?"BOUND":"DRAW";
                paths.add(new Object[]{node.qualifiedId(),a.atomId,a.specHash,origin,mask});
            }
        }
        void commit(SQLiteDatabase db,String protocol){
            if(paths.isEmpty()||!ready(db))return;
            for(int start=0;start<paths.size();start+=32){
                StringBuilder sql=new StringBuilder("INSERT INTO "+INPUT+" VALUES");
                ArrayList<Object> args=new ArrayList<>();
                for(int i=start;i<Math.min(start+32,paths.size());i++){
                    if(i>start)sql.append(',');
                    sql.append("(?,?,?,?,?,?)");args.add(protocol);Collections.addAll(args,paths.get(i));
                }
                db.execSQL(sql.toString(),args.toArray());
            }
        }
    }

    static void fit(SQLiteDatabase db,String artifact,String protocol,String rows,long train,long valid){
        if(!ready(db))return;
        db.execSQL("INSERT INTO "+FIT+" SELECT ?,?,?,?,? WHERE EXISTS(SELECT 1 FROM "+INPUT+" WHERE protocol=?)",
                new Object[]{artifact,protocol,rows,train,valid,protocol});
    }

    public static final class Scored {
        final String features,context,target,modelHash;
        final List<String> missing=new ArrayList<>();
        final long mask;
        public Scored(CandidateCompilerR952.Modern m,String encoded,FrozenGraphContextCP4 ctx){
            double[] x=CandidateCompilerR952.decodeInput(encoded,m.inputDimension,false);
            long seen=m.kind==CandidateCompilerR952.ModelKind.FIXED_GRAPH?1L:0L;
            for(int i=0;i<m.featureN;i++)if(x[m.featureN+i]==1)seen|=1L<<i;
            mask=seen;context=ctx.contextHash;target=ctx.target;modelHash=ctx.modelHash;
            for(Map.Entry<String,Value> e:ctx.replayFrozenAtoms.entrySet())
                if(e.getValue().presentCount()==0)missing.add(e.getKey());
            features=V51ChecksumEngine.sha256(encoded);
        }

        // Owner has already stored and reread all 1,200 scores, the frozen
        // context, exact prediction and successful application. Later calls
        // may cover a previously masked feature, never replace a first use.
        public void commit(SQLiteDatabase db,String frozen,String model,String issue,String prediction){
            if(!modelHash.equals(model)||!target.equals(issue))
                throw new IllegalArgumentException("R35_ATOM_USE_CHANGED");
            if(mask==0||!ready(db))return;
            List<Object> args=new ArrayList<>(Arrays.asList(features,mask,frozen,model,issue,prediction,context,mask));
            String absent="";
            if(!missing.isEmpty()){
                absent=" AND i.node NOT IN ("+String.join(",",Collections.nCopies(missing.size(),"?"))+")";
                args.addAll(missing);
            }
            db.execSQL("INSERT INTO "+SCORE+" SELECT u.frozen,i.node,i.protocol,x.artifact,u.model,p.target_issue,"
                    +"p.record_hash,?,(i.outputs & ?) FROM "+TrainingEvidenceR24.USE+" u"
                    +" JOIN "+TrainingEvidenceR24.FIT+" t ON u.artifact=t.artifact AND u.model=t.model"
                    +" JOIN "+FIT+" x ON x.artifact=t.artifact AND x.protocol=t.protocol"
                    +" JOIN "+INPUT+" i ON i.protocol=x.protocol JOIN "+FrozenCandidateAdapterR958.PREDRAW
                    +" p ON p.candidate_id=u.frozen WHERE u.frozen=? AND u.model=? AND p.target_issue=?"
                    +" AND p.record_hash=? AND p.context_hash=? AND p.proof_error='' AND p.settled=0 AND u.applied IS NOT NULL"
                    +" AND p.target_issue>=u.applied_issue AND p.captured_at>=u.published AND (i.outputs & ?)<>0"
                    +absent+" AND NOT EXISTS(SELECT 1 FROM "+SCORE+" old WHERE old.frozen=u.frozen AND old.node=i.node)",
                    args.toArray());
        }
    }

    static void report(SQLiteDatabase db,Map<String,Object> out){
        if(!FeatureProofR24.exists(db,INPUT))return;
        if(!ready(db))return;
        if(FeatureProofR24.exists(db,"research_atom_spec_v2"))
            out.put("catalogByStateR35",rows(db,"SELECT state,count(*) atoms FROM research_atom_spec_v2 GROUP BY state ORDER BY state"));
        out.put("atomPathsR35",rows(db,"SELECT i.origin,count(DISTINCT i.atom) candidateInputs,"
                +"count(DISTINCT CASE WHEN (x.train_seen&i.outputs)<>0 THEN i.atom END) trained,"
                +"count(DISTINCT CASE WHEN (x.validation_seen&i.outputs)<>0 THEN i.atom END) developmentScored,"
                +"count(DISTINCT CASE WHEN z.frozen IS NOT NULL THEN i.atom END) frozenScored"
                +" FROM "+INPUT+" i LEFT JOIN "+FIT+" x ON x.protocol=i.protocol LEFT JOIN "+SCORE
                +" z ON z.artifact=x.artifact AND z.node=i.node AND z.protocol=i.protocol GROUP BY i.origin ORDER BY i.origin"));
        if(FeatureProofR24.exists(db,SeedLedgerR35.USE)&&FeatureProofR24.exists(db,"research_action_v2")
                &&FeatureProofR24.exists(db,"r24_screen_plan")){
            out.put("seedConversionR35",rows(db,"SELECT (SELECT count(*) FROM "+SeedLedgerR35.LINK+") bound,"
                    +"count(DISTINCT u.seq) proposed,count(DISTINCT u.action_id) actions,"
                    +"count(DISTINCT p.candidate) firstInput,count(DISTINCT x.artifact) fitted,"
                    +"count(DISTINCT s.frozen) frozenScored FROM "+SeedLedgerR35.USE+" u"
                    +" JOIN research_action_v2 a ON u.action_id=a.action_id"
                    +" LEFT JOIN r24_screen_plan p ON p.candidate=a.child_id AND p.structure=u.output_ast"
                    +" LEFT JOIN "+FIT+" x ON p.protocol=x.protocol LEFT JOIN "+SCORE+" s ON s.artifact=x.artifact"));
        }
    }
}
