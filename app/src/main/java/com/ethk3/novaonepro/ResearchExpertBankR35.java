package com.ethk3.novaonepro;

import com.ethk3.novaonepro.research.slowstage.WindowMatrixR35.Cut;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.*;
import java.util.*;

/**
 * Prequential, read-only expert forecasts. All branches may share Input.
 * Trust, previous losses and FTRL state belong to their own parent. The
 * zero-trust offline artifact is measured but cannot enter the weighted sum.
 */
final class ResearchExpertBankR35 {
    static final String ABI="R35.public.v51.matrix.ew97.online18.v1";
    static final int RELATION=5,ONLINE=8,N=25;
    private static final int[] WIDTH={12,20,24,50,64,100,120,200,300,500,1000,2000,3400,5000};
    private static final V51NumberExpert[] READ_ONLY={
        new V51HierarchicalPriorNumberExpert(),new V51MultiScaleTrendNumberExpert(),
        new V51ContextTreeNumberExpert(),new V51StateDurationNumberExpert(),
        new V51MotifNumberExpert(),new V51RelationGraphNumberExpert(),
        new V51TeacherPosteriorNumberExpert(),new V51OfflineResidualNumberExpert()
    };

    private static void need(boolean ok,String c){
        if(!ok)throw new IllegalArgumentException("R35_EXPERT_"+c);
    }

    private static V51Models.PermutationFeatureSnapshot features(
            V51Models.DrawFrame[] history,String target,long readAt){
        String base=history[history.length-1].issue;
        var context=new V51Models.PredictionContext(base,target,base,
            V51PermutationFeatureEngine.historyHash(history),"R35_SHADOW",ABI,readAt,history.length);
        return new V51PermutationFeatureEngine().build(context,history);
    }

    private static double[] normalized(double[] logits){
        double[] p=new double[100];
        for(int s=0;s<100;s+=10){
            double max=-Double.MAX_VALUE,sum=0;
            for(int k=s;k<s+10;k++)max=Math.max(max,logits[k]);
            for(int k=s;k<s+10;k++)sum+=p[k]=Math.exp(logits[k]-max);
            need(sum>0&&Double.isFinite(sum),"LOGIT");
            for(int k=s;k<s+10;k++)p[k]/=sum;
        }
        return p;
    }
    private static double[] normalized(V51Models.ExpertEvidence e){
        double[] logits=new double[100];
        for(int p=0;p<10;p++)System.arraycopy(e.rawScore[p],0,logits,p*10,10);
        return normalized(logits);
    }

    static final class Input {
        final VisibleMatrixSnapshot matrix;
        final SlowFilter.Inputs components;
        final String fingerprint;
        private final V51Models.PermutationFeatureSnapshot features;
        private final V51Models.DrawFrame[] history;
        private final V51Models.StateTrajectorySnapshot[] states;
        private final double[][] prob=new double[N][],trust=new double[N][10];
        Input(VisibleHistoryR35 source){
            this(source,VisibleMatrixSnapshot.build(source));
        }
        Input(VisibleHistoryR35 source,VisibleMatrixSnapshot m){
            need(source.id.equals(m.source)&&source.target.equals(m.issue),"WRONG_FRAME");
            matrix=m;components=new SlowFilter.Inputs(m);
            int n=Math.min(240,m.depth);
            history=new V51Models.DrawFrame[n];
            List<Models.Draw> rows=source.history();
            for(int i=0;i<n;i++){
                Models.Draw d=rows.get(rows.size()-n+i);
                history[i]=new V51Models.DrawFrame(d.issue,d.numbers,d.openTime);
            }
            features=features(history,m.issue,source.readAt);
            var previous=features(Arrays.copyOf(history,n-1),history[n-1].issue,source.readAt);
            states=new V51StateTrajectoryEngine().build(features,previous);
            need(states.length==10&&states[9]!=null,"STATE");
            StringBuilder bind=new StringBuilder(ABI).append('|').append(m.digest).append('|').append(features.checksum);
            for(int j=0;j<READ_ONLY.length;j++){
                var e=READ_ONLY[j].evaluate(features,states,history);
                need(e.expertId.equals(READ_ONLY[j].id()),"IDENTITY");
                bind.append('|').append(e.expertId).append('|').append(e.checksum);
                prob[j]=normalized(e);trust[j]=e.trust;
            }
            // Include the full observed suffix once even when it exactly
            // coincides with an advertised window. No repeated short windows.
            for(int a=0;a<4;a++){
                double[] p=new double[100];int windows=0;
                for(int width:WIDTH){
                    Cut c=m.full(width);if(c==null||width==m.depth)continue;
                    for(int i=0;i<100;i++)p[i]+=c.probability(a,i);
                    windows++;
                }
                for(int i=0;i<100;i++)p[i]=(p[i]+m.entire.probability(a,i))/(1+windows);
                prob[9+a]=p;Arrays.fill(trust[9+a],.24);
            }
            // Shrink every disjoint band by its true support, including
            // per-token support of the conditional turn.
            for(int arm=0;arm<7;arm++){
                double[] logit=new double[100];
                for(int i=0;i<100;i++){
                    double weighted=0,total=0;
                    for(int b=0;b<6;b++){
                        int j=7*b+arm,support=arm==3?m.fields.turns(b,i%10):m.fields.support(j);
                        if(support==0)continue;
                        double w=support/(support+12d);
                        weighted+=w*m.fields.at(j,i);total+=w;
                    }
                    logit[i]=8*weighted/(1+total);
                }
                prob[13+arm]=normalized(logit);Arrays.fill(trust[13+arm],.18);
            }
            for(int j=0;j<5;j++){
                double[] logit=new double[100];
                for(int i=0;i<100;i++)logit[i]=(j==4?5:1)*m.fields.at(42+j,i);
                prob[20+j]=normalized(logit);Arrays.fill(trust[20+j],.12);
            }
            fingerprint=V51ChecksumEngine.sha256(bind.toString());
        }
    }

    static final class Forecast {
        final Input input;
        final String digest;
        private final double[][] prob;
        private final double[] weights=new double[N*10];
        private Forecast(Input in,ResearchExpertBankR35 parent){
            input=in;prob=in.prob.clone();
            var online=parent.ftrl.evaluate(in.features,in.states,in.history);
            prob[ONLINE]=normalized(online);
            try{
                ByteArrayOutputStream b=new ByteArrayOutputStream(23000);
                try(DataOutputStream out=new DataOutputStream(b)){
                    out.writeUTF(in.fingerprint);out.writeLong(parent.count);
                    for(int j=0;j<N;j++)for(int s=0;s<10;s++){
                        int k=10*j+s;
                        double trust=(j==ONLINE?online.trust:in.trust[j])[s];
                        need(trust>=0&&trust<=1,"TRUST");
                        double w=trust*Math.exp(Math.max(-6,Math.min(6,parent.skill[k])));
                        weights[k]=w;out.writeDouble(w);
                        double sum=0;
                        for(int i=10*s;i<10*s+10;i++){
                            double p=prob[j][i];need(p>0&&p<=1,"EXPERT_PROB");
                            sum+=p;out.writeDouble(p);
                        }
                        need(Math.abs(sum-1)<1e-10,"NORMALIZATION");
                    }
                }
                digest=StatsR27.sha256(b.toByteArray());
            }catch(IOException impossible){throw new IllegalStateException(impossible);}
        }
        double probability(int expert,int cell){return prob[expert][cell];}
        double weight(int expert,int site){return weights[10*expert+site];}
        double[] combine(int expert,double multiplier){
            need(expert>=0&&expert<N&&multiplier>=0&&multiplier<=4,"PROBE");
            double[] p=new double[100];
            for(int s=0;s<10;s++){
                double total=0;
                for(int j=0;j<N;j++){
                    double w=weights[10*j+s]*(j==expert?multiplier:1);
                    total+=w;
                    for(int i=10*s;i<10*s+10;i++)p[i]+=w*prob[j][i];
                }
                need(total>0,"NO_SUPPORT");
                for(int i=10*s;i<10*s+10;i++)p[i]/=total;
            }
            return p;
        }
    }

    final long count;
    private final double[] skill;
    private final V51OnlineResidualNumberExpert ftrl;
    ResearchExpertBankR35(){
        count=0;skill=new double[N*10];ftrl=new V51OnlineResidualNumberExpert();
    }
    private ResearchExpertBankR35(long count,double[] skill,V51OnlineResidualNumberExpert ftrl){
        need(count>=0&&count<=Integer.MAX_VALUE/100&&ftrl.stepsR35()==100*count,"COUNTER");
        for(double a:skill)need(Double.isFinite(a),"SKILL");
        this.count=count;this.skill=skill;this.ftrl=ftrl;
    }
    void write(DataOutput out)throws IOException{
        out.writeLong(count);for(double x:skill)out.writeDouble(x);ftrl.writeR35(out);
    }
    static ResearchExpertBankR35 read(DataInput in)throws IOException{
        long count=in.readLong();double[] skill=new double[N*10];
        for(int i=0;i<skill.length;i++)skill[i]=in.readDouble();
        return new ResearchExpertBankR35(count,skill,V51OnlineResidualNumberExpert.readR35(in));
    }
    Forecast predict(Input in){return new Forecast(in,this);}
    double skill(int expert,int site){return skill[expert*10+site];}
    ResearchExpertBankR35 applyReceipt(Forecast original,int[] y){
        SlowFilter.permutation(y);
        double[] score=skill.clone();
        V51OnlineResidualNumberExpert optimizer=ftrl.copyR35();
        for(int s=0;s<10;s++){
            int target=s*10+y[s];
            for(int j=0;j<N;j++){
                double brier=0;
                for(int i=s*10;i<s*10+10;i++){
                    double delta=original.prob[j][i]-(i==target?1:0);
                    brier+=delta*delta;
                }
                int k=j*10+s;
                // Excess over uniform. Loss uses the probability actually
                // frozen for this event, even when feedback is delayed.
                double gain=Math.log(10*original.prob[j][target])+.5*(.9-brier);
                score[k]=.97*skill[k]+.12*gain;
            }
            for(int k=0;k<10;k++)optimizer.update(original.input.features.numberFeatures[s][k],
                    k==y[s]?1:0,original.prob[ONLINE][10*s+k]);
        }
        return new ResearchExpertBankR35(count+1,score,optimizer);
    }
}
