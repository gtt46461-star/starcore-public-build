package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** One intervention on one original program per R05 slot. Parameter
 * hypotheses and measured changes of structure have distinct contracts.
 * The comparison is development evidence only. */
final class FailureEditR24 {
    static final String TYPE="RETRAIN_ONE_VALUE_ARM_R24", PARAM="PARAMETER_WINDOW_ONLY";
    private static final String PANEL="r24-failure-arm-scan";
    final EvalContextR27 ctx;
    final PolicySpecR27 parent;
    final int from,to;
    final ReplayEvaluatorR27.Trace original;
    final String cluster;
    final int failures,actions;
    final List<int[]> options=new ArrayList<>();
    final List<Node> nodes;
    int slot;

    FailureEditR24(EvalContextR27 ctx,PolicySpecR27 parent) {
        if(ctx.labels!=ctx.data.draws||!ResearchStudyTaskR30R1.supported(parent))
            throw new IllegalArgumentException("FAILURE_ORIGINAL_ONLY");
        this.ctx=ctx;this.parent=parent;from=ctx.split.selectFrom;to=ctx.split.selectTo;
        original=FusionStudyR30R1.trace(parent,ctx);
        StringBuilder key=new StringBuilder("R05|SELECT|").append(ctx.data.datasetHash).append('|')
                .append(parent.policyHash()).append('|').append(parent.position).append('|')
                .append(ctx.data.ordinals[from]).append('|').append(ctx.data.ordinals[to-1]);
        int count=0,bad=0;
        for(int t=from;t<to;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(!ctx.data.causal.label(t)||original.skipped[t]||!original.act[t])continue;
            count++;
            if(original.hit[t]==0){bad++;key.append('|').append(ctx.data.issues[t]);}
        }
        cluster=StatsR27.sha256(key.toString());failures=bad;actions=count;
        nodes=nodes(parent.ast);
        if(parent.ast.modelPositions==0&&!BranchUpdateR24.present(parent.ast)){
            for(int i=0;i<nodes.size();i++){
                int first=PruneStudyR24.firstValue(nodes.get(i));
                if(first<0)continue;
                for(int arm=first;arm<first+2;arm++)options.add(new int[]{i,arm});
            }
        }
    }
    void restore(SQLiteDatabase db) {
        if(options.size()<2)return;
        try(Cursor c=db.rawQuery("SELECT payload_json FROM r27_chart_cache WHERE panel_id=? AND key=? AND length(payload_json)<256",new String[]{PANEL,cluster})){
            if(!c.moveToFirst())return;
            try{
                Object raw=JsonR27.parse(c.getString(0));
                if(raw instanceof Map&&cluster.equals(((Map<?,?>)raw).get("cluster"))){
                    Object offset=((Map<?,?>)raw).get("next");
                    if(offset instanceof Number){
                        int ordinal=((Number)offset).intValue();
                        if(ordinal>=0&&ordinal<options.size())slot=ordinal;
                    }
                }
            }catch(IllegalArgumentException malformed){slot=0;}
        }
    }
    void advance(ResearchWriteQueueR27.Batch batch,long now){
        if(options.size()<2)return;
        Map<String,Object> m=new LinkedHashMap<>();m.put("cluster",cluster);m.put("next",(slot+1)%options.size());
        batch.add("INSERT OR REPLACE INTO r27_chart_cache VALUES(?,?,?,?)",PANEL,cluster,JsonR27.write(m),now);
    }
    String address(){return cluster+"|"+slot;}
    static String path(Node n,int index) {
        if(index==0)return "$";
        int base=1;
        for(int i=0;i<n.kids.length;i++){
            int end=base+n.kids[i].size();
            if(index>=base&&index<end)return "$/"+i+path(n.kids[i],index-base).substring(1);
            base=end;
        }
        throw new IllegalArgumentException("R05_NODE_PATH");
    }
    static void bind(Map<String,Object> m,PolicySpecR27 p,int i,Node after,PolicySpecR27 child,String type){
        m.put("kindR24",type);m.put("parentHash",p.policyHash());m.put("parentAst",p.ast.toString());
        m.put("position",p.position);m.put("nodeIndex",i);m.put("path",path(p.ast,i));
        m.put("beforeNode",nodes(p.ast).get(i).toString());m.put("afterNode",after.toString());
        m.put("actualAst",child.ast.toString());m.put("childHash",child.policyHash());
        m.put("replacementSpec",child.fullJson());m.put("semanticHash",FrozenConfirmationR30.currentSemantics());
        m.put("qualification","DEVELOPMENT_ONLY_RESTART_ALL_GATES");
    }
    static boolean changed(ReplayEvaluatorR27.Trace a,ReplayEvaluatorR27.Trace b,int t){
        if(a.act[t]!=b.act[t])return true;if(!a.act[t])return false;
        int x=0,y=0;for(int j=0;j<3;j++){x|=1<<a.k3[t*3+j];y|=1<<b.k3[t*3+j];}
        return x!=y;
    }
    private static Map<String,Object> reject(Map<String,Object> row,String reason){
        row.put("decision","REJECTED");row.put("reason",reason);return row;
    }
    Map<String,Object> measure(){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("cluster",cluster);m.put("failures",failures);m.put("originalActs",actions);
        m.put("datasetHash",ctx.data.datasetHash);m.put("role","SELECT");m.put("slot",slot);m.put("total",options.size());
        m.put("parentHash",parent.policyHash());m.put("position",parent.position);
        if(options.isEmpty())return reject(m,"NO_INDEPENDENTLY_TRAINABLE_VALUE_ARM");
        if(slot<0||slot>=options.size())return reject(m,"OUT_OF_RANGE_SLOT");
        int[] pair=options.get(slot);int index=pair[0],keep=pair[1];
        Node edited=nodes.get(index).kids[keep];
        PolicySpecR27 child=parent.withAst(replace(parent.ast,index,edited),IdeaFamilyR27.meta("I10","RESEARCH_FAILURE_ARM",
                parent.meta==null?0:parent.meta.generation,0,"Test redundant value branch on original target",parent.policyHash()));
        m.put("retainedIndex",keep);
        bind(m,parent,index,edited,child,TYPE);
        if(!PruneStudyR24.legal(parent,child))return reject(m,"ILLEGAL_OR_INERT_REDUCTION");
        if(failures<8)return reject(m,"TOO_FEW_ORIGINAL_MISSES");
        ReplayEvaluatorR27.Trace alt=FusionStudyR30R1.trace(child,ctx);
        ResearchGainR30R1 score=new ResearchGainR30R1(ctx.data.ordinals[from],ctx.data.ordinals[to-1],64,4,200);
        int changes=0,recovered=0,lost=0,aTrials=0,bTrials=0;
        StringBuilder pairs=new StringBuilder(cluster).append('|').append(child.policyHash());
        double relief=0;
        for(int t=from;t<to;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            if(!ctx.data.causal.label(t))continue;
            if(original.skipped[t]!=alt.skipped[t])return reject(m,"UNEQUAL_PREDICTION_SUPPORT");
            if(alt.skipped[t])continue;
            int y=ctx.data.draws[t][parent.position-1];
            double a=FusionStudyR30R1.loss(original.probabilityRows[t],y);
            double b=FusionStudyR30R1.loss(alt.probabilityRows[t],y);
            if(!Double.isFinite(a)||!Double.isFinite(b))return reject(m,"MISSING_PROBABILITY");
            long ordinal=ctx.data.ordinals[t];score.add(ordinal,a,b);
            int before=original.act[t]?original.hit[t]:-1,after=alt.act[t]?alt.hit[t]:-1;
            if(changed(original,alt,t))changes++;
            if(before>=0)aTrials++;if(after>=0)bTrials++;
            if(before==0)relief+=a-b;
            if(before!=1&&after==1)recovered++;if(before==1&&after!=1)lost++;
            pairs.append('|').append(ordinal).append(':').append(Double.toHexString(a)).append(':')
                    .append(Double.toHexString(b)).append(':').append(before).append(':').append(after);
        }
        ResearchGainR30R1.Estimate e=score.estimate();
        m.put("pairKeysAndLossHash",StatsR27.sha256(pairs.toString()));
        m.put("loss","MULTICLASS_BRIER_HALF_PARENT_MINUS_REDUCED");
        m.put("blocks",e.completeBlocks);m.put("incomplete",e.incompleteBlocks);m.put("n",e.evaluatedIssues);
        m.put("value",e.meanBlockGain);m.put("lower",e.lower95);m.put("upper",e.upper95);m.put("contract",e.analysisContractHash);
        m.put("parentTemperature",ctx.temperature(parent));m.put("childTemperature",ctx.temperature(child));
        m.put("trainThrough",ctx.data.ordinals[ctx.split.trainTo-1]);m.put("through",ctx.data.ordinals[to-1]);
        m.put("changes",changes);m.put("hitsAdded",recovered);m.put("hitsLost",lost);m.put("childActs",bTrials);
        m.put("lossReliefOnOriginalMisses",relief/failures);
        if(!e.supported()||e.lower95<=0||changes==0||relief<=0||recovered<=lost||
                (recovered-lost)*10L<3L*(bTrials-aTrials))
            return reject(m,"NO_POSITIVE_PAIRED_BOUND_OR_ACTION_REPAIR");
        m.put("label",parent.policyHash()+":"+index+":"+keep);
        m.put("details","原位置、同机会重训消融。仅开发证据，子代独立过门");
        m.put("decision","PROPOSE");return m;
    }

    static PolicySpecR27 verify(PolicySpecR27 parent,Map<?,?> row,EvalContextR27 ctx) {
        if(ctx==null||!parent.policyHash().equals(row.get("parentHash"))||!(row.get("nodeIndex") instanceof Number)||
                !parent.ast.toString().equals(row.get("parentAst"))||!FrozenConfirmationR30.currentSemantics().equals(row.get("semanticHash"))||
                !(row.get("replacementSpec") instanceof String))return null;
        List<Node> nodes=nodes(parent.ast);int i=((Number)row.get("nodeIndex")).intValue();
        if(i<0||i>=nodes.size()||!nodes.get(i).toString().equals(row.get("beforeNode"))||
                !path(parent.ast,i).equals(row.get("path"))||!(row.get("afterNode") instanceof String))return null;
        Node after=PolicyAstR27.parse((String)row.get("afterNode"));
        PolicySpecR27 child=PolicySpecR27.parse((String)row.get("replacementSpec"));
        if(!FailureProfileR30.legal(child)||!child.policyHash().equals(row.get("childHash"))||
                child.policyHash().equals(parent.policyHash())||!child.ast.toString().equals(row.get("actualAst"))||
                !child.policyHash().equals(parent.withAst(replace(parent.ast,i,after),child.meta).policyHash()))return null;
        if(TYPE.equals(row.get("kindR24"))){
            if(!"PROPOSE".equals(row.get("decision"))||!(row.get("slot") instanceof Number))return null;
            FailureEditR24 checked=new FailureEditR24(ctx,parent);checked.slot=((Number)row.get("slot")).intValue();
            Map<String,Object> exact=checked.measure();
            if(!JsonR27.write(exact).equals(JsonR27.write(row)))return null;
        }else if(PARAM.equals(row.get("kindR24"))){
            Node before=nodes.get(i);int slot=MutationOpsR27.windowed(before);
            if(!before.leaf()||!after.leaf()||slot<0||slot>=after.ints.length||before.ints.length!=after.ints.length||
                    !before.op.equals(after.op)||!JsonR27.write(ctx.failureProfile(parent).json()).equals(JsonR27.write(row.get("failureProfile"))))return null;
            int[] args=before.ints.clone();args[slot]=after.ints[slot];
            if(!Arrays.equals(args,after.ints))return null;
        }else return null;
        return child;
    }
}
