package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** An open child cites a trained, still available rule, never a row number.
 * The full parse, seed replay and compiler run before the writer is acquired. */
final class LongParentR24 {
    final String protocol,id,work,epoch,mechanism,source,evidence,artifact;
    final LongRecipeR24 extension;
    final SeedRow left,right;
    private final String[] receipt;

    static void check(boolean ok,String reason){
        if(!ok)throw new IllegalArgumentException("LONG_OPEN_"+reason);
    }
    private static String[] read(SQLiteDatabase db,String protocol){
        // Each relation is keyed by protocol, artifact or the exact compiled work.
        // Program presence alone is not evidence of a trained short model.
        String sql="SELECT c.candidate_id,c.ast,c.structural_hash,w.work_id,w.rule,w.position,w.left_entry,w.right_entry,"
                +"w.source_issue,w.action_id,x.program,e.first_seed,e.second_seed,f.idea,f.mechanism,f.structure,"
                +"f.parameters,f.active_nodes,f.declared_nodes,f.revision,p.input_hash,p.protocol_json,"
                +"p.feature_manifest_hash,p.model_kind,p.registered_issue,p.train_first,p.train_last,p.embargo_issue,"
                +"p.validation_first,p.validation_last,p.train_n,t.artifact,t.calendar,u.receipt,u.model,"
                +"a.evidence_hash,a.proposal_json,a.finding_id,a.protocol_hash,c.intent_id,s.tape_hash,t.actions,t.scores,b.selection_boundary,b.boundary_hash,p.seed"
                +" FROM research_training_protocol_v2 p JOIN r952_candidate c ON c.candidate_id=p.candidate_id"
                +" AND c.structural_hash=p.ast_hash AND c.created_issue=p.registered_issue AND c.parent_id=''"
                +" JOIN "+CreationLedgerR24.FORM+" f ON f.protocol=p.protocol_hash AND f.candidate=c.candidate_id"
                +" AND f.ast=p.ast_hash AND f.input_hash=p.input_hash AND f.role='DEVELOPMENT'"
                +" JOIN "+CreationLedgerR24.TRACE+" t ON t.protocol=f.protocol AND t.role=f.role"
                +" JOIN "+DevelopmentScreenR24.SCORE+" s ON s.artifact=t.artifact AND s.position=t.position"
                +" AND s.protocol=t.protocol AND s.role=t.role AND s.candidate=f.candidate AND s.mechanism=f.mechanism"
                +" AND s.calendar=t.calendar AND s.mask_hash=t.actions AND s.structure=f.ast"
                +" AND s.first_issue=p.validation_first AND s.last_issue=p.validation_last"
                +" JOIN "+TrainingEvidenceR24.FIT+" u ON u.artifact=t.artifact AND u.protocol=p.protocol_hash"
                +" AND u.role=f.role AND u.candidate=f.candidate AND u.model=s.model AND u.kind=p.model_kind"
                +" AND u.train_n=p.train_n AND u.validation_n=p.validation_n AND p.validation_n=120"
                +" JOIN research_development_receipt_v2 d ON d.receipt_hash=u.receipt"
                +" AND d.artifact_hash=t.artifact AND d.protocol_hash=p.protocol_hash"
                +" JOIN r952_artifact art ON art.artifact_hash=t.artifact AND art.payload_hash=u.model"
                +" AND art.candidate_id=c.candidate_id AND art.training_kind='DEVELOPMENT_AST3'"
                +" AND art.development_receipt_hash=u.receipt AND art.development_sample_n=p.train_n"
                +" AND art.validation_sample_n=120 AND art.validation_pass=1 AND art.target_issue=p.validation_last"
                +" AND art.validation_hash=d.validation_hash"
                +" JOIN "+RuleStreamR24.WORK+" w ON w.ast_hash=f.ast AND w.ast=c.ast AND w.position=t.position"
                +" AND w.state='REGISTERED' AND w.task_id IS NOT NULL"
                +" JOIN "+RuleStreamR24.STREAM+" x ON x.rule=w.rule AND x.position=w.position"
                +" JOIN "+RuleSearchR24.EDGE+" e ON e.work=w.work_id AND e.original=w.work_id AND e.rule=w.rule"
                +" AND e.structure=f.structure AND e.parameters=f.parameters AND e.outcome='COMPILED'"
                +" JOIN research_action_v2 a ON a.action_id=w.action_id AND a.child_id=c.candidate_id"
                +" AND a.state IN ('WAIT_FUTURE','EVALUATED') AND a.action_type='NEW_FAMILY' AND a.operator='CREATE'"
                +" AND a.parent_hashes_json='[]' AND a.seed=0 AND a.planned_endpoint=360"
                +" JOIN research_action_input_boundary_cp12 b ON b.action_id=w.action_id"
                +" AND b.source_issue=w.source_issue AND b.evidence_hash=a.evidence_hash"
                +" JOIN research_finding_v2 g ON g.finding_id=a.finding_id AND g.problem_type='SCALAR_COMPOSITION'"
                +" AND g.source_issue=w.source_issue AND g.candidate_version=c.candidate_id"
                +" AND g.evidence_hash=a.evidence_hash AND g.evidence_json=a.proposal_json"
                +" WHERE p.protocol_hash=? AND c.state NOT IN('QUARANTINED','QUALITY_PRUNED','RESOURCE_RETIRED')"
                +" AND NOT EXISTS(SELECT 1 FROM "+DevelopmentScreenR24.RETIRE+" r"
                +" WHERE r.candidate=f.candidate AND r.role=f.role AND r.mechanism=f.mechanism AND r.policy=?)";
        try(Cursor c=db.rawQuery(sql,new String[]{protocol,DevelopmentScreenR24.POLICY})){
            check(c.moveToFirst(),"PARENT_RECEIPT");
            String[] row=new String[c.getColumnCount()];
            for(int i=0;i<row.length;i++){
                row[i]=c.getString(i);
                check(row[i]!=null&&!row[i].isEmpty(),"FIELD_"+i);
            }
            check(!c.moveToNext(),"DUPLICATE_RECEIPT");
            return row;
        }
    }

    LongParentR24(SQLiteDatabase db,String epoch,String protocol){
        this.protocol=protocol;this.epoch=epoch;
        String[] r=receipt=read(db,protocol);
        id=r[0];work=r[3];mechanism=r[14];artifact=r[31];
        check(artifact.equals(sha256("CP8_DEV_ARTIFACT|"+id+'|'+protocol+'|'+r[34]+'|'+r[33])),"ARTIFACT");
        CandidateAstR952 parent=CandidateAstR952.parse(r[1]);
        RuleProgramR24 program=new RuleProgramR24(r[10]);
        int position=Integer.parseInt(r[5]);long a=Long.parseLong(r[6]),b=Long.parseLong(r[7]);
        check(a!=b&&r[4].equals(program.id)&&work.equals(sha256("R24_PAIR_V1|"+r[4]+'|'+position+'|'+a+'|'+b))
                &&r[9].equals(sha256("R24_RULE_ACTION_V1|"+work))&&r[37].equals(sha256("R24_RULE_FINDING|"+work))
                &&r[38].equals(sha256("R24_SCALAR_COMPOSITION|"+r[35]))&&position==parent.position
                &&r[2].equals(parent.structuralHash)&&id.equals("CP12-RULE-"+r[2].substring(0,24)),"WORK");
        left=RuleDirectorR24.source(db,a,position);right=RuleDirectorR24.source(db,b,position);
        check(left.hash.equals(r[11])&&right.hash.equals(r[12])
                &&parent.canonical.equals(RuleDirectorR24.lower(db,program,left,right).canonical),"SEED_GRAPH");
        String expected=StrictCanonicalJson.write(fields("rule",program.program,"work",work,"first",left.hash,
                "second",right.hash,"ast",parent.structuralHash,"cutoff",r[8],"position",position,
                "role","UNTRAINED_RESEARCH_ONLY"));
        check(expected.equals(r[36])&&r[35].equals(sha256(expected))&&TargetIssueResolver.isValid(r[8])
                &&TargetIssueResolver.next(r[8]).targetIssue.equals(r[43])
                &&r[44].equals(sha256("CP12_ACTION_BOUNDARY|"+r[9]+'|'+r[8]+'|'+r[43]+'|'+r[35])),"ACTION");
        List<AtomSpecCP4> registry=LongCandidateLifecycleR81.specs(db,parent);
        GraphMeaningR24 m=new GraphMeaningR24(parent,registry);
        check(m.idea.equals(r[13])&&m.mechanism.equals(mechanism)&&m.structure.equals(r[15])&&m.parameters.equals(r[16])
                &&r[17].equals(""+m.activeNodes)&&r[18].equals(""+m.declaredNodes)
                &&GraphMeaningR24.REVISION.equals(r[19]),"MECHANISM");
        check(sha256(r[21]).equals(protocol)&&r[22].equals(parent.graphSpec.manifest.hash)
                &&r[23].equals(parent.graphSpec.modelKind.name()),"PROTOCOL");
        Map<String,Object> p=StrictCanonicalJson.readContextObject(r[21]);
        check(DevelopmentProductionCP12.DEV_V2.equals(p.get("revision")),"PROTOCOL_REVISION");
        DevelopmentProductionCP12.verifySeedPlan(p,parent,Integer.parseInt(r[30]),Long.parseLong(r[45]),false);
        check(TargetIssueResolver.distance(r[25],r[26])==Integer.parseInt(r[30])-1
                &&TargetIssueResolver.exact(r[26],r[27]).valid&&TargetIssueResolver.exact(r[27],r[28]).valid
                &&TargetIssueResolver.distance(r[28],r[29])==119&&r[43].compareTo(r[24])<=0,"PROTOCOL_RANGE");
        check(r[20].equals(p.get("inputHash"))&&r[2].equals(p.get("astHash"))&&r[22].equals(p.get("manifestHash"))
                &&r[23].equals(p.get("modelKind"))&&"DATA_UP_TO1200".equals(p.get("inputSelectionPolicy"))
                &&r[8].equals(p.get("sourceIssue"))&&r[43].equals(p.get("selectionBoundary"))
                &&r[25].equals(p.get("trainFirst"))&&r[26].equals(p.get("trainLast"))
                &&r[27].equals(p.get("embargoIssue"))&&r[28].equals(p.get("validationFirst"))
                &&r[29].equals(p.get("validationLast"))&&r[30].equals(String.valueOf(p.get("trainN")))
                &&r[32].equals(p.get("screenCalendar"))&&mechanism.equals(p.get("screenMechanism"))
                &&TrainingEvidenceR24.DEV.equals(p.get("screenRole"))&&DevelopmentScreenR24.POLICY.equals(p.get("screenPolicy"))
                &&r[29].compareTo(r[24])<0&&r[29].compareTo(r[8])<=0,"PROTOCOL_SELECTION");
        extension=new LongRecipeR24(parent,registry,epoch,program.program);
        StringBuilder h=new StringBuilder("R24_LONG_PARENT_1|").append(protocol);
        for(String value:r)h.append('|').append(value.length()).append(':').append(value);
        evidence=sha256(h.toString());
        source=sha256("R24_LONG_CHILD_1|"+epoch+'|'+id+'|'+parent.structuralHash+'|'+extension.recipe+'|'
                +extension.definition+'|'+evidence);
    }
    void guard(SQLiteDatabase db){
        check(db.inTransaction()&&Arrays.equals(receipt,read(db,protocol)),"PARENT_CAS");
        RuleDirectorR24.checkSource(db,left);RuleDirectorR24.checkSource(db,right);
    }
    String wire(String coverage){
        return StrictCanonicalJson.write(fields("source","LONG_SUMMARY_CHILD_R81","epochHash",epoch,
                "coverageHash",coverage,"abi",LongRecipeR24.ABI,"parentId",id,"parentHash",extension.parent.structuralHash,
                "protocol",protocol,"work",work,"artifact",artifact,"mechanism",mechanism,"recipe",extension.recipe,
                "definition",extension.definition,"sourceEvidence",evidence,"targetSpec",extension.leaf,
                "digit",extension.digit,"sourceHash",source));
    }
}
