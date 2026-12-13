package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.database.Cursor;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Verify the precise edit, not the existence of an E09 child or a
 * matching display name. A proposal in a chart is not a birth receipt. */
public final class FailureReceiptR24 {
    static final String KEY="failureEditUseR24",VIEW="R05";
    static Map<String,Object> bind(PolicySpecR27 child,Map<?,?> f){
        check(child.meta!=null&&child.meta.parents.size()==1&&"I10".equals(child.meta.idea)&&
                "SELECT".equals(f.get("role")),"REPAIR_META");
        String parent=hash(child.meta.parents.get(0));
        Map<String,Object> receipt=null;
        for(Object o:list(f.get("points"))){
            Map<?,?> p=map(o);
            if(!child.policyHash().equals(p.get("childHash")))continue;
            check(receipt==null,"AMBIGUOUS_REPAIR");
            boolean structural=FailureEditR24.TYPE.equals(p.get("kindR24"));
            check(structural||FailureEditR24.PARAM.equals(p.get("kindR24")),"REPAIR_KIND");
            equal(structural?"RESEARCH_FAILURE_ARM":"RESEARCH_FAILURE_LEAF",child.meta.operator,"REPAIR_OPERATOR");
            equal(structural?"PROPOSE":"PARAMETER_EXPLORATION_ONLY",p.get("decision"),"REPAIR_STATE");
            equal(FrozenConfirmationR30.currentSemantics(),p.get("semanticHash"),"REPAIR_ABI");
            equal("DEVELOPMENT_ONLY_RESTART_ALL_GATES",p.get("qualification"),"REPAIR_QUALIFICATION");
            equal(parent,p.get("parentHash"),"REPAIR_PARENT");
            equal(child.canonical(),PolicySpecR27.parse((String)p.get("replacementSpec")).canonical(),"REPAIR_CHILD");
            check(child.position==number(p.get("position"))&&!parent.equals(child.policyHash()),"REPAIR_POSITION");
            Node source=PolicyAstR27.parse((String)p.get("parentAst"));
            int index=Math.toIntExact(number(p.get("nodeIndex")));
            List<Node> nodes=nodes(source);check(index>=0&&index<nodes.size(),"REPAIR_INDEX");
            Node old=nodes.get(index),replacement=PolicyAstR27.parse((String)p.get("afterNode"));
            equal(old.toString(),p.get("beforeNode"),"REPAIR_BEFORE");
            equal(FailureEditR24.path(source,index),p.get("path"),"REPAIR_PATH");
            equal(child.ast.toString(),p.get("actualAst"),"REPAIR_AFTER");
            equal(child.ast.toString(),replace(source,index,replacement).toString(),"REPAIR_EDIT");
            equal(parent,child.withAst(source,child.meta).policyHash(),"REPAIR_ORIGINAL");
            if(structural){
                int retained=Math.toIntExact(number(p.get("retainedIndex")));
                check(retained>=0&&retained<old.kids.length&&old.kids[retained].equals(replacement)&&
                        number(p.get("blocks"))>=4&&number(p.get("n"))>=200&&
                        p.get("lower") instanceof Number&&JsonR27.num(p.get("lower"))>0,"REPAIR_ARM");
                equal(f.get("failureClusterR24"),p.get("cluster"),"REPAIR_CLUSTER");
            }else{
                int slot=MutationOpsR27.windowed(old);
                check(old.leaf()&&replacement.leaf()&&slot>=0&&old.op.equals(replacement.op)&&
                        old.ints.length==replacement.ints.length,"REPAIR_WINDOW");
                int[] parameters=old.ints.clone();parameters[slot]=replacement.ints[slot];
                check(Arrays.equals(parameters,replacement.ints),"REPAIR_WINDOW_ONLY");
            }
            receipt=new LinkedHashMap<>();
            for(String field:Arrays.asList("parentHash","childHash","nodeIndex","path","beforeNode","afterNode",
                    "kindR24","decision","qualification","semanticHash","position"))receipt.put(field,p.get(field));
            receipt.put("evidenceHash",StatsR27.sha256(JsonR27.write(p)));
        }
        check(receipt!=null,"EDIT_NOT_RECORDED");
        return receipt;
    }
    static Map<String,Object> use(SQLiteDatabase db,PolicySpecR27 child,Map<?,?> plan,String original){
        Map<?,?> frame=map(map(JsonR27.parse(original)).get("frame"));
        Map<String,Object> receipt=bind(child,frame);
        PruneLinkR24.exact(receipt,plan.get(KEY),"FAILURE_PROPOSAL");
        MechanismStudyR24.original(db,hash(plan.get("datasetHash")),hash(receipt.get("parentHash")));
        return receipt;
    }
    static void audit(SQLiteDatabase db,Map<String,Object> row){
        PolicySpecR27 child=ActChangeR24.lockedPolicy(hash(row.get("child")),(String)row.get("policy_spec"));
        Map<?,?> typed=map(ReportResearchConsumptionR343.json(row,"payload").get("resultContractR31"));
        Map<?,?> plan=map(ReportResearchConsumptionR343.json(row,"proposal_payload").get("actionContractR31"));
        PruneLinkR24.exact(use(db,child,plan,(String)row.get("original")),typed.get(KEY),"FAILURE_CONSUMPTION");
    }
    static void edge(List<Object> edges,String a,String b,String label){
        Map<String,Object> connection=new LinkedHashMap<>();
        connection.put("from",a);connection.put("to",b);connection.put("label",label);edges.add(connection);
    }
    public static void graph(SQLiteDatabase db,String run,String checksum,Map<String,Object> display){
        Map<?,?> original;
        try(Cursor c=db.rawQuery("SELECT summary_json FROM r30r1_analysis_run WHERE run_id=? AND contract_hash=? "+
                "AND status='COMMITTED' AND length(CAST(summary_json AS BLOB))<=262144",new String[]{run,checksum})){
            check(c.moveToFirst(),"REPAIR_ORIGINAL");
            original=map(map(JsonR27.parse(c.getString(0))).get("frame"));
            equal(checksum,StatsR27.sha256(JsonR27.write(original)),"REPAIR_FRAME_HASH");
            equal(VIEW,original.get("viewId"),"REPAIR_VIEW");
        }
        List<?> source=list(original.get("points"));
        if(source.isEmpty())return;
        check(source.size()<=2,"FAILURE_STUDY_LIMIT");
        List<Object> nodes=new ArrayList<>(),edges=new ArrayList<>();
        int i=0,admitted=0,trained=0;
        for(Object o:source){
            Map<?,?> p=map(o);
            String parent=hash(p.get("parentHash")),child=hash(p.get("childHash"));
            boolean structural=FailureEditR24.TYPE.equals(p.get("kindR24"));
            String a=(++i)+" 原策略 "+parent.substring(0,8);
            String b=i+(structural?" 移除分支":" 调整窗口");
            String path=String.valueOf(p.get("path")),component=p.get("beforeNode")+" → "+p.get("afterNode");
            long acts=number(original.get("originalActsR24")),n=number(p.get("n"));
            nodes.add(ResearchObservatoryR30R1.point(a,structural?null:p.get("value"),acts,
                    "位置 "+p.get("position")+" · 父策略 "+parent+" · 开发出手 "+acts+
                    (structural?" · 失手 "+p.get("failures"):" · 父策略命中率 "+p.get("value"))));
            String details=path+" · "+component+"\n"+(structural?
                    "同区间重训 · 完整块 "+p.get("blocks")+" · 命中新增 "+p.get("hitsAdded")+" · 减少 "+p.get("hitsLost")+
                    " · 十分类损失改善 "+p.get("value")+" · 下界 "+p.get("lower"):
                    "仅为参数探索，未产生独立结构或改进证明。");
            Map<String,Object> proposal=ResearchObservatoryR30R1.point(b,structural?p.get("value"):null,n,
                    details+"\n候选 "+child);
            if(structural){proposal.put("lower",p.get("lower"));proposal.put("upper",p.get("upper"));}
            nodes.add(proposal);edge(edges,a,b,path);
            try{
                Map<String,Object> actual=ReportResearchConsumptionR343.originalUse(db,run,VIEW,child);
                if(actual==null)continue;
                String c=i+" 出生 "+child.substring(0,8);
                Map<?,?> study=StudyOutcomeR24.read(db,hash(actual.get("proposal")),child,hash(actual.get("dataset")),
                        Math.toIntExact(number(actual.get("generation"))));
                nodes.add(ResearchObservatoryR30R1.point(c,null,0,"出生凭据 "+actual.get("receipt")+" · 子代 "+child));
                edge(edges,b,c,"通过出生门");admitted++;
                if(study!=null){
                    String d=i+" 开发重放";
                    nodes.add(ResearchObservatoryR30R1.point(d,study.get("nextBrier"),number(study.get("observed")),
                            StudyOutcomeR24.describe(db,run,VIEW,child)));
                    edge(edges,c,d,"重训");trained++;
                }
            }catch(IllegalArgumentException stale){proposal.put("details",details+"\n回执无法核验");}
        }
        display.put("points",nodes);display.put("edges",edges);
        display.put("trainingNoteR24","失误诊断 · 建议 "+i+" · 核实出生 "+admitted+" · 核实训练 "+trained+
                "。点击节点查看公式变动及开发分母。出生和训练均不授予正式资格。");
    }
}
