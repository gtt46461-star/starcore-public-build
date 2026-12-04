package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import com.ethk3.novaonepro.TargetIssueResolver;
public final class B08Typed {
    static PolicySpecR27 policy(PolicyAstR27.Node node) {
        return new PolicySpecR27(node,1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                IdeaFamilyR27.meta("I09","ENGINEERING_VARIANT",0,344037,"known-input research comparison"));
    }
    public static void main(String[] args) throws Exception {
        ReplayDatasetR27 random=ReplayDatasetR27.synthetic(1600,344037,new int[0]);
        long first=TargetIssueResolver.sequenceOrdinalSU1("202610240001");
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int t=0;t<random.size();t++){
            int[] draw=random.draws[t].clone();
            if(t%5!=0)for(int j=0;j<10;j++)if(draw[j]==1){draw[j]=draw[0];draw[0]=1;break;}
            rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(first+t),first+t,draw));
        }
        ReplayDatasetR27 data=ReplayDatasetR27.of(rows);PolicyAstR27.Node f=PolicyAstR27.leaf("freq",1,32);
        try(EvalContextR27 eval=new EvalContextR27(new FeatureCacheR27(data),SplitR27.of(data,null),null)){
            for(PolicyAstR27.Node node: new PolicyAstR27.Node[]{f,PolicyAstR27.op("neg",f)}){
                ResearchGainR30R1.Estimate est=FusionStudyR30R1.gain(policy(PolicyAstR27.op("sub",f,f)),policy(node),eval).estimate();
                System.out.println(JsonR27.write(Map.of("case",node.toString(),"dataset",data.datasetHash,"evaluated",est.evaluatedIssues,
                    "completeBlocks",est.completeBlocks,"mean",est.meanBlockGain,"lower95",est.lower95,"upper95",est.upper95)));
                if(node==f ? !(est.lower95>0) : !(est.upper95<0))throw new AssertionError();
            }
        }
        ReplayDatasetR27 sample=ReplayDatasetR27.synthetic(3800,344038,new int[0]);int[][] supply=new int[sample.size()][];
        for(int i=0;i<sample.size();i++){
            supply[i]=sample.draws[i].clone();
            if(i%5!=0){
                for(int j=0;j<10;j++)if(supply[i][j]==1){supply[i][j]=supply[i][0];supply[i][0]=1;break;}
            }
        }
        int[][] history=Arrays.copyOfRange(supply,0,3400);
        FoundryCampaignR26.Snapshot snap=new FoundryCampaignR26.Snapshot();snap.draws=history;snap.through=first+3399;
        snap.issues=new long[3400];snap.opened=new long[3400];snap.available=new long[3400];snap.ordinal=new long[3400];
        for(int i=0;i<3400;i++){snap.issues[i]=Long.parseLong(TargetIssueResolver.fromSequenceOrdinalSU1(first+i));snap.ordinal[i]=first+i;snap.opened[i]=1700000000000L+60000L*i;snap.available[i]=snap.opened[i]+1;}
        String source=LiveStateR26.hash(snap.encode());
        ModelReplaySU2.Library lib=new ModelReplaySU2.Library(history,12L<<20,source,snap.through,null);
        ModelEvolutionSU2.State state=new ModelEvolutionSU2.State();
        ModelGenomeSU2 start=new ModelGenomeSU2(Collections.singletonList(ModelEvolutionSU2.defaultAtomNet()),"STATIC",false,"MASS",.15,.2,true);
        state.population.add(new ModelEvolutionSU2.Ranked(start,"bounded engineering starting population","",""));
        ModelEvolutionSU2 evolution=new ModelEvolutionSU2(lib,344038,1500,2500,250,true);
        evolution.campaign(state,new ModelEvolutionSU2.Eras(1500,2800,2800,3400),1,8,1);
        LegacyGenerationR26.bind(state,lib,new HashMap<>());
        CommitteeSU2 committee=state.committees.get("F15"); if(committee==null)throw new AssertionError();
        if(MatrixSnapshotSU2.completedF15(false,state,lib,first+3399)!=null)throw new AssertionError();
        MatrixSnapshotSU2.Data matrix=MatrixSnapshotSU2.completedF15(true,state,lib,first+3399);
        TypedProjection.run(state,committee,matrix,source,snap.through,args[0]);
        ModelLiveSU2.Hub hub=new ModelLiveSU2.Hub();CommitteeLiveSU2 live=new CommitteeLiveSU2(committee,hub,1500,2500,250);
        for(int[] draw:history){live.decide();live.settle(draw);hub.update(draw);}
        for(int t=3400;t<sample.size();t++){
            ModelLiveSU2.Decision act=live.decide();
            if(t%50==0)System.out.println("ACTUAL_GATE "+t+" "+act.gscore+" threshold "+live.thr+" valid "+live.thrValid+" warmup "+live.startMeta+" shared.t "+hub.t+" t "+live.t+" subs "+committee.subs.size());
            if(act.act){System.out.println(JsonR27.write(Map.of("case","bounded F15 action","genome",committee.key(),"sequence",t,
                "position",act.position,"mask",act.mask,"matrixSha256",StatsR27.sha256(matrix.json))));return;}
            live.settle(supply[t]);hub.update(supply[t]);
        }throw new AssertionError("no forward action");
    }
}
