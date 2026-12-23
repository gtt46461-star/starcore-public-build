package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * A study may be motivated by a champion's failure without inheriting that
 * champion. Keep the source program of a cold start or an unchanged import
 * in the original prescription. Only actual parents belong in the family graph.
 */
final class ExpertOriginR24 {
    private ExpertOriginR24(){}
    static final String KEY="originR24", PARENTS="parentsR24", DRAFT="draftProgramR24",
            IMPORT="importProgramR24", VERSION="EXPERT_ORIGIN_1";
    private static boolean ordinary(PolicySpecR27 s,String expert){
        return s!=null&&s.meta!=null&&"EXPERT_PROPOSAL".equals(s.meta.operator)
                &&("EXPERT:"+expert).equals(s.meta.idea);
    }
    static boolean imported(PolicySpecR27 s){
        return ordinary(s,"E02")&&s.meta.parents.isEmpty();
    }
    static boolean parameterDraft(PolicySpecR27 s){
        return !BoardProgramR24.root(s)&&(ordinary(s,"E11")||ordinary(s,"E12"))&&s.meta.parents.isEmpty();
    }
    static List<ExpertProposalsR27.Proposal> source(List<ExpertProposalsR27.Proposal> list,
                                                     PolicySpecR27 base,String field){
        for(ExpertProposalsR27.Proposal row:list)if(row.spec!=null&&row.spec.meta.parents.isEmpty()){
            row.sourceInputs=Collections.<String,Object>singletonMap(field,base.fullJson());
        }
        return list;
    }
    private static String role(PolicySpecR27 p){
        if(p==null)return "AUDIT_ONLY";
        if(imported(p))return "LEGACY_IMPORT";
        if(p.meta.parents.isEmpty())return "DRAFT_ROOT";
        return p.meta.parents.size()==1?"PARENTED":"MULTIPLE_PARENTS";
    }
    static Map<String,Object> inputs(ExpertProposalsR27.Proposal proposal,PolicySpecR27 p,IdeaFamilyR27.Context ctx){
        List<String> parents=p==null?Collections.emptyList():p.meta.parents;
        String parent=parents.size()==1?parents.get(0):null;
        String champion=ctx.champion==null?null:ctx.champion.policyHash();
        Map<String,Object> m=new LinkedHashMap<>(proposal.sourceInputs);
        m.put("originVersion",VERSION);m.put(KEY,role(p));m.put(PARENTS,parents);
        m.put("role","SELECT");m.put("datasetHash",ctx.evaluation==null?null:ctx.evaluation.data.datasetHash);
        m.put("contextChampionR24",champion);m.put("parentHash",parent);
        boolean related=champion!=null&&parents.contains(champion);
        boolean board=related&&BoardProgramR24.root(ctx.champion);
        // Never synthesize ten fixed-position selectors from a joint parent.
        // The new branch carries its own original whole-board training study.
        m.put("failureProfile",related&&!board?FailureProfileR30.forParent(ctx.champion,ctx).json():null);
        m.put("status",board?"JOINT_TRAINING_HYPOTHESIS_NOT_QUALITY_PROOF":
                related?"DEVELOPMENT_FAILURE_HYPOTHESIS_NOT_QUALITY_PROOF":
                "EXPLORATORY_HYPOTHESIS_WITHOUT_PARENT_FAILURE_PROOF");
        return Collections.unmodifiableMap(m);
    }
    // The original gate ticket covers the whole document. The executable
    // hash excludes metadata, so also compare lineage, seed and generation
    // to the original and verify the independent program in the library.
    static PolicySpecR27 read(String document){
        try{return PolicySpecR27.parse(document);}
        catch(NullPointerException malformed){
            throw new IllegalArgumentException("R24_MISSING_EXPERT_FIELD",malformed);
        }
    }
    static boolean matches(Map<?,?> src,PolicySpecR27 p,String expert,int generation){
        if(!VERSION.equals(src.get("originVersion"))||p==null||p.meta==null||p.meta.generation!=generation
                ||!p.fullJson().equals(src.get("program"))||!role(p).equals(src.get(KEY)))return false;
        List<String> parents=p.meta.parents;
        if(!parents.equals(src.get(PARENTS))||parents.size()>5||parents.contains(p.policyHash())
                ||new HashSet<>(parents).size()!=parents.size()
                ||!Objects.equals(src.get("parentHash"),parents.size()==1?parents.get(0):null))return false;
        if(src.get("failureProfile")!=null&&!parents.contains(src.get("contextChampionR24")))return false;
        if(src.containsKey(ExpertSeedR24.KEY))
            return ordinary(p,expert)&&ExpertSeedR24.receipt(src,p,expert);
        if(parents.isEmpty()){
            if(BoardProgramR24.root(p)&&!imported(p))return false;
            boolean legacy=imported(p);
            if(!ordinary(p,expert)||legacy!="E02".equals(expert)||src.containsKey(legacy?DRAFT:IMPORT))return false;
            Object raw=src.get(legacy?IMPORT:DRAFT);
            if(!(raw instanceof String))return false;
            PolicySpecR27 basis=read((String)raw);
            if(!basis.fullJson().equals(raw)||basis.position!=p.position)return false;
            if(legacy)return basis.policyHash().equals(p.policyHash());
            if("E11".equals(expert))return basis.withUpdater(Math.min(.2,basis.lr*2+.005),
                    basis.forget,p.meta).fullJson().equals(p.fullJson());
            if("E12".equals(expert))return basis.withSelector(basis.position,PolicySpecR27.Rule.MARGIN,
                    Math.min(.3,basis.threshold+.03),0,p.meta).fullJson().equals(p.fullJson());
            return basis.withAst(p.ast,p.meta).fullJson().equals(p.fullJson());
        }
        if(src.containsKey(DRAFT)||src.containsKey(IMPORT)||"E02".equals(expert))return false;
        if("EXPERT_PROPOSAL".equals(p.meta.operator)&&!ordinary(p,expert))return false;
        if(BoardProgramR24.root(p)||src.containsKey(ExpertBoardR24.KEY))
            return ordinary(p,expert)&&ExpertBoardR24.receipt(src,p,expert);
        return parents.size()==1||ordinary(p,"E10");
    }
}
