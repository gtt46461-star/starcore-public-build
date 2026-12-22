package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** R07. Measure synergy and both pairwise advantages on one intersection
 * of calendar rows. Compare the unmodified parent models as well when
 * the four-arm controls inherit different readout or updater settings. */
final class MoleculeProofR24 {
    static final String VIEW="R07", KEY="moleculeR24", OP="R07_FOUR_ARM";
    static final String VERSION="R24_HALF_BRIER_ADD_64_4_200_V1";
    final PolicySpecR27 combined,a,b;
    final List<PolicySpecR27> sources;
    final List<String> hashes=new ArrayList<>();
    MoleculeProofR24(PolicySpecR27 program,List<PolicySpecR27> originals){
        combined=program;
        boolean board=BoardProgramR24.root(program);
        if(board){
            BoardMoleculeR24.require(program,originals);
            a=originals.get(0);b=originals.get(1);
        }else{
            check("add".equals(program.ast.op)&&program.ast.kids.length==2,"NOT_TWO_COMPONENTS");
            a=program.withAst(program.ast.kids[0],program.meta);b=program.withAst(program.ast.kids[1],program.meta);
        }
        sources=new ArrayList<>(originals);
        for(PolicySpecR27 p:sources){
            check(p.position==program.position&&(board?BoardMoleculeR24.source(p):ResearchStudyTaskR30R1.supported(p)),"PARENT_TARGET");
            hashes.add(p.policyHash());
        }
        check(hashes.size()==2?(!hashes.get(0).equals(hashes.get(1))&&originals.get(0).ast.equals(a.ast)&&
                originals.get(1).ast.equals(b.ast)):hashes.size()==1&&hashes.get(0).equals(program.policyHash()),"PARENT_ARMS");
    }
    static boolean exceeds(ResearchGainR30R1.Estimate a,ResearchGainR30R1.Estimate b){
        if(a.fromOrdinal!=b.fromOrdinal||a.throughOrdinal!=b.throughOrdinal||a.evaluatedIssues!=b.evaluatedIssues)return false;
        for(ResearchGainR30R1.Estimate e:Arrays.asList(a,b)){
            if(!e.supported()||!(e.lower95>0)||e.completeBlocks<4||e.evaluatedIssues<200||e.blockSize!=64||
                    e.incompleteFullBlocks!=0||e.missingIssues!=0)return false;
        }
        return true;
    }
    static ResearchGainR30R1 window(EvalContextR27 ctx){
        return new ResearchGainR30R1(ctx.data.ordinals[ctx.split.selectFrom],ctx.data.ordinals[ctx.split.selectTo-1],64,4,200);
    }
    Map<String,Object> measure(EvalContextR27 ctx){
        check(ctx.labels==ctx.data.draws,"MOLECULE_LABELS");
        if(BoardProgramR24.root(combined))return BoardMoleculeR24.measure(this,ctx);
        Map<String,ReplayEvaluatorR27.Trace> traces=new HashMap<>();
        List<PolicySpecR27> arms=new ArrayList<>(Arrays.asList(combined,a,b));
        if(sources.size()==2)arms.addAll(sources);
        ReplayEvaluatorR27.Trace[] scores=new ReplayEvaluatorR27.Trace[arms.size()];
        List<Object> temperatures=new ArrayList<>();
        ResearchGainR30R1[] gain=new ResearchGainR30R1[arms.size()];
        for(int k=0;k<arms.size();k++){
            PolicySpecR27 p=arms.get(k);String key=p.policyHash();
            if(!traces.containsKey(key))traces.put(key,FusionStudyR30R1.trace(p,ctx));
            scores[k]=traces.get(key);temperatures.add(scores[k].temperature);
            gain[k]=window(ctx);
        }
        double[] sums=new double[4],uniform=new double[10],loss=new double[arms.size()];
        Arrays.fill(uniform,.1);int n=0;
        calendar:for(int t=ctx.split.selectFrom;t<ctx.split.selectTo;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            int target=ctx.data.draws[t][combined.position-1];
            for(int j=0;j<loss.length;j++){
                if(scores[j].skipped[t])continue calendar;
                loss[j]=FusionStudyR30R1.loss(scores[j].probabilityRows[t],target);
                if(!Double.isFinite(loss[j]))continue calendar;
            }
            double control=FusionStudyR30R1.loss(uniform,target);
            long ord=ctx.data.ordinals[t];
            gain[0].add(ord,.5+(loss[1]+loss[2]-loss[0]-control)/4,.5);
            for(int j=1;j<loss.length;j++)gain[j].add(ord,loss[j],loss[0]);
            sums[0]+=control;sums[1]+=loss[1];sums[2]+=loss[2];sums[3]+=loss[0];n++;
        }
        return finish(ctx,gain,sums,n,temperatures);
    }
    Map<String,Object> finish(EvalContextR27 ctx,ResearchGainR30R1[] gain,double[] sums,int n,List<?> temperatures){
        boolean board=BoardProgramR24.root(combined);
        List<Object> frozen=new ArrayList<>();
        for(PolicySpecR27 owner:sources)frozen.add(owner.fullJson());
        Map<String,Object> row=ResearchObservatoryR30R1.point(combined.policyHash(),null,n,"");
        ResearchObservatoryR30R1.estimate(row,gain[0],4);
        row.put("parent",combined.fullJson());row.put("aHash",a.policyHash());row.put("bHash",b.policyHash());
        row.put("abHash",combined.policyHash());row.put("nodeCost",BoardMoleculeR24.cost(combined));
        row.put("fourArmLossSums",sums);row.put("formalRowsRead",0);row.put("sharedObserved",n);
        row.put("frozenParents",frozen);row.put("trainedTemperatures",temperatures);
        row.put("targetPosition",combined.position);row.put("trainThrough",ctx.data.ordinals[ctx.split.trainTo-1]);
        row.put("version",board?BoardMoleculeR24.ABI:VERSION);
        boolean cost=combined.ast.depth()<=3&&BoardMoleculeR24.cost(combined)<=16&&BoardMatrixR24.legal(combined)
                &&!a.ast.equals(b.ast);
        row.put("withinCost",cost);
        String[] names={"synergy","overA","overB","overOriginalA","overOriginalB","overEqual"};
        boolean qualifies=cost;
        for(int k=0;k<gain.length;k++){
            ResearchGainR30R1.Estimate e=gain[k].estimate();
            if(k>0){
                Map<String,Object> m=new LinkedHashMap<>();ResearchObservatoryR30R1.estimate(m,gain[k],1);row.put(names[k],m);
            }
            qualifies&=e.supported()&&e.lower95>0&&e.evaluatedIssues>=200&&e.completeBlocks>=4&&
                    e.incompleteFullBlocks==0&&e.missingIssues==0;
        }
        row.put("measuredAdvantage",qualifies);
        row.put("details","交互收益为 A 和 B 的损失之和减去组合与均匀分布的损失。"+
                " 相对 A 下界 "+bound(row,"overA")+" · 相对 B 下界 "+bound(row,"overB")+
                " · 完整块 "+row.get("completeBlocks")+" · 节点 "+row.get("nodeCost")+
                " · "+(qualifies?"允许提出新假设":"未达到双亲优势及成本条件"));
        return row;
    }
    static String bound(Map<?,?> row,String name){
        Object value=map(row.get(name)).get("lower");
        return value instanceof Number?String.format(Locale.ROOT,"%.6f",JsonR27.num(value)):"未确定";
    }
    static MoleculeProofR24 reopen(Map<?,?> p){
        List<PolicySpecR27> originals=new ArrayList<>();
        for(Object raw:list(p.get("frozenParents")))originals.add(PolicySpecR27.parse((String)raw));
        PolicySpecR27 ab=ActChangeR24.lockedPolicy(hash(p.get("abHash")),(String)p.get("parent"));
        boolean board=BoardProgramR24.root(ab);
        equal(board?BoardMoleculeR24.ABI:VERSION,p.get("version"),"MOLECULE_VERSION");
        if(board)equal(BoardMoleculeR24.BASIS,p.get("basis"),"MOLECULE_BASIS");
        MoleculeProofR24 proof=new MoleculeProofR24(ab,originals);
        equal(p.get("aHash"),proof.a.policyHash(),"MOLECULE_A");
        equal(p.get("bHash"),proof.b.policyHash(),"MOLECULE_B");
        check(number(p.get("targetPosition"))==ab.position&&number(p.get("nodeCost"))==BoardMoleculeR24.cost(ab),"MOLECULE_COST");
        return proof;
    }
    void original(SQLiteDatabase db,String dataset){
        for(PolicySpecR27 source:sources){
            try(Cursor q=db.rawQuery("SELECT spec_json FROM r27_policy WHERE policy_hash=? AND dataset_hash=? "+
                    "AND length(spec_json)<=262144",new String[]{source.policyHash(),dataset})){
                check(q.moveToFirst(),"MOLECULE_MISSING_PARENT");
                equal(source.canonical(),ActChangeR24.lockedPolicy(source.policyHash(),q.getString(0)).canonical(),"MOLECULE_PARENT");
            }
        }
    }
    static Map<?,?> point(Map<?,?> frame){
        List<?> points=list(frame.get("points"));
        check(points.size()==1,"MOLECULE_COUNT");return map(points.get(0));
    }
    static boolean supported(Map<?,?> row){
        if(!Boolean.TRUE.equals(row.get("withinCost"))||!Boolean.TRUE.equals(row.get("measuredAdvantage")))return false;
        boolean board=BoardMoleculeR24.ABI.equals(row.get("version"));
        for(String arm:Arrays.asList("synergy","overA","overB","overOriginalA","overOriginalB","overEqual")){
            if(!board&&arm.equals("overEqual"))continue;
            if(arm.startsWith("overOriginal")&&list(row.get("frozenParents")).size()<2)continue;
            Map<?,?> result="synergy".equals(arm)?row:map(row.get(arm));
            if(number(result.get("n"))<200||number(result.get("n"))!=number(row.get("n"))||
                    number(result.get("completeBlocks"))<4||number(result.get("missingIssues"))!=0||
                    !(result.get("lower") instanceof Number)||!(JsonR27.num(result.get("lower"))>0))return false;
        }
        return true;
    }
    static void validate(SQLiteDatabase db,EvalContextR27 ctx,Map<?,?> frame){
        Map<?,?> p=point(frame);MoleculeProofR24 proof=reopen(p);
        String a=proof.hashes.get(0),b=proof.hashes.size()==2?proof.hashes.get(1):"";
        List<?> domain=list(frame.get(ActionScopeR24.KEY));
        check(domain.size()==3&&number(domain.get(2))==proof.combined.position&&
                ((a.equals(domain.get(0))&&b.equals(domain.get(1)))||(a.equals(domain.get(1))&&b.equals(domain.get(0)))),
                "MOLECULE_ORIGIN");
        proof.original(db,ctx.data.datasetHash);
        if(supported(p)||BoardProgramR24.root(proof.combined)){
            Map<?,?> replay=proof.measure(ctx);
            for(Object key:replay.keySet())
                equal(JsonR27.write(replay.get(key)),JsonR27.write(p.get(key)),"MOLECULE_"+key);
        }
    }
    PolicySpecR27 propose(IdeaFamilyR27.Context ctx,StatsR27.SplitMix rng){
        PolicyAstR27.Node expression=combined.ast;
        if(sources.size()==1){
            // An installed molecule needs a genuine descendant. Sample
            // an independent branch using the existing symbolic grammar.
            PolicyAstR27.Node branch=IdeaFamilyR27.Grow.tree(IdeaI09SymbolicFormulaR27.KINDS,
                    combined.position,2,false,ctx,rng);
            expression=PolicyAstR27.op(rng.chance(.5)?"sub":"add",combined.ast,branch);
        }
        PolicySpecR27.Meta m=new PolicySpecR27.Meta("I09",OP,hashes,ctx.generation,rng.state,
                "四臂同目标重放产生的分子，后继策略重新训练及验收");
        PolicySpecR27 child=combined.withAst(expression,m);
        return expression.depth()<=ctx.maxDepth&&!hashes.contains(child.policyHash())&&BoardMatrixR24.legal(child)?child:null;
    }
    static Map<String,Object> bind(PolicySpecR27 child,Map<?,?> frame){
        Map<?,?> row=point(frame);check(supported(row),"MOLECULE_SUPPORT");
        MoleculeProofR24 proof=reopen(row);
        check(proof.combined.ast.depth()<=3&&BoardMoleculeR24.cost(proof.combined)<=16&&!proof.a.ast.equals(proof.b.ast)&&
                child.position==proof.combined.position&&child.meta!=null&&OP.equals(child.meta.operator)&&
                child.meta.parents.equals(proof.hashes)&&!proof.hashes.contains(child.policyHash()),"MOLECULE_DESCENT");
        boolean pair=proof.hashes.size()==2;
        check(pair?child.canonical().equals(proof.combined.canonical()):
                (("sub".equals(child.ast.op)||"add".equals(child.ast.op))&&child.ast.kids.length==2
                &&proof.combined.ast.equals(child.ast.kids[0])&&proof.combined.withAst(child.ast,child.meta).canonical().equals(child.canonical())),
                "MOLECULE_NOT_USED");
        Map<String,Object> link=new LinkedHashMap<>();link.put("storedParents",proof.hashes);
        link.put("armStudy",StatsR27.sha256(JsonR27.write(row)));link.put("successor",child.policyHash());
        link.put("subtree",proof.combined.ast.toString());link.put("path",pair?"$":"$/0");
        link.put("sourcePosition",proof.combined.position);
        return link;
    }
    static Map<String,Object> use(SQLiteDatabase db,PolicySpecR27 child,Map<?,?> plan,String original){
        Map<?,?> frame=map(map(JsonR27.parse(original)).get("frame"));
        Map<String,Object> link=bind(child,frame);PruneLinkR24.exact(link,plan.get(KEY),"MOLECULE_LINK");
        reopen(point(frame)).original(db,hash(plan.get("datasetHash")));
        return link;
    }
    static void audit(SQLiteDatabase db,Map<String,Object> row){
        PolicySpecR27 child=ActChangeR24.lockedPolicy(hash(row.get("child")),(String)row.get("policy_spec"));
        Map<?,?> typed=map(ReportResearchConsumptionR343.json(row,"payload").get("resultContractR31"));
        Map<?,?> plan=map(ReportResearchConsumptionR343.json(row,"proposal_payload").get("actionContractR31"));
        PruneLinkR24.exact(use(db,child,plan,(String)row.get("original")),typed.get(KEY),"MOLECULE_CONSUMPTION");
    }
}
