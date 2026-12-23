package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

/**
 * Relative input permutation M and subsequent assignment Y live in the same
 * learned coordinate system. The current M contains no member of Y. Replacing
 * every digit by a bijection leaves both coordinate maps unchanged.
 */
final class BoardSequenceR24 extends BoardAlignmentR24 {
    static final String LINK="field_transfer",PATH="field_fragment",SWITCH="field_switch";
    static boolean supports(String law){
        return LINK.equals(law)||PATH.equals(law)||SWITCH.equals(law)||BoardEpochR24.kind(law);
    }
    static String source(String law){
        if(LINK.equals(law))return "I03";
        if(PATH.equals(law))return "I07";
        if(SWITCH.equals(law)||BoardEpochR24.kind(law))return "I06";
        throw new IllegalArgumentException("SEQUENCE_LAW");
    }
    static String label(String law){
        if(BoardChoiceR24.OP.equals(law))return BoardChoiceR24.NAME;
        if(BoardEpochR24.OP.equals(law))return BoardEpochR24.NAME;
        return LINK.equals(law)?"跨期映射":PATH.equals(law)?"排列片段检索":"结构状态切换";
    }
    static String explanation(String law){
        if(BoardChoiceR24.OP.equals(law))return BoardChoiceR24.DETAIL;
        if(BoardEpochR24.OP.equals(law))return BoardEpochR24.DETAIL;
        if(LINK.equals(law))return "把先前十位的迁移边联立，学习它们与下一期全部 100 种分配的对应关系。";
        if(PATH.equals(law))return "按先前排列的两步路径检索已结算片段，证据少时回到一步路径和全局估计。";
        if(SWITCH.equals(law))return "记录三种分配模型在同期开奖前的概率，用完整排列的反馈更新模型之间的切换概率。";
        return "";
    }
    final Transfer transfer;
    final Fragment fragment;
    final Regime regime;
    final BoardEpochR24 epoch;
    final double[] next=new double[CELL];
    final int[] y=new int[K];
    BoardSequenceR24(String law){
        if(!supports(law))throw new IllegalArgumentException("SEQUENCE_LAW");
        transfer=PATH.equals(law)?null:new Transfer();
        fragment=LINK.equals(law)?null:new Fragment();
        regime=SWITCH.equals(law)?new Regime():null;
        epoch=BoardEpochR24.kind(law)?new BoardEpochR24(BoardChoiceR24.OP.equals(law)):null;
    }
    void context(Ticket q,int[] previous,double[] mixture){
        double decay=0.;
        for(int h=0;h<SPANS.length;h++)decay+=mixture[h]*RETENTION[h];
        q.retention=decay;
        for(int i=0;i<K;i++)q.context[q.row[i]]=q.column[previous[i]-1];
    }
    static final double[] RETENTION=new double[SPANS.length];
    static {for(int h=0;h<SPANS.length;h++)RETENTION[h]=StrictMath.pow(.5,1./SPANS[h]);}
    @Override void score(Ticket q,double[] p){
        if(epoch!=null)epoch.predict(this,q,p);
        else if(regime!=null){
            if(q.hidden==null)q.hidden=new double[Regime.PAYLOAD];
            System.arraycopy(p,0,q.hidden,0,CELL);
            transfer.predict(q,p,q.hidden,CELL);
            fragment.predict(q,p,q.hidden,2*CELL);
            regime.blend(q.hidden,p);
        }else{
            if(transfer!=null)transfer.predict(q,p,next,0);
            else fragment.predict(q,p,next,0);
            System.arraycopy(next,0,p,0,CELL);
        }
    }
    @Override void learn(Ticket q,int[] label){
        for(int i=0;i<K;i++)y[q.row[i]]=q.column[label[i]-1];
        if(epoch!=null)epoch.reveal(q,label);
        if(regime!=null&&q.hidden!=null&&q.masks[0]!=0)regime.reveal(q,label);
        if(transfer!=null)transfer.add(q,y);
        if(fragment!=null)fragment.add(q,y);
    }
    static void decay(double[] x,double d){
        for(int i=0;i<x.length;i++)x[i]*=d;
    }
    /** Directed joint matrix, unlike a contemporaneous co-assignment
     * frequency. Each input edge has an entire response permutation.
     * Estimate the innovation of each edge over its unconditional output. */
    static final class Transfer {
        final double[] joint=new double[CELL*CELL],evidence=new double[CELL],base=new double[CELL];
        double scale=1.,seen;
        void add(Ticket q,int[] outcome){
            scale*=q.retention;
            if(scale<1.e-5){
                decay(joint,scale);decay(evidence,scale);decay(base,scale);seen*=scale;scale=1.;
            }
            double w=1./scale;seen+=w;
            for(int i=0;i<K;i++){
                int edge=i*K+q.context[i];
                evidence[edge]+=w;base[i*K+outcome[i]]+=w;
                for(int r=0;r<K;r++)joint[edge*CELL+r*K+outcome[r]]+=w;
            }
        }
        void predict(Ticket q,double[] prior,double[] result,int off){
            // Sum rank-one conditional residuals in the common plane.
            // A previously unseen edge has zero conditional contribution.
            Arrays.fill(result,off,off+CELL,0.);
            if(seen>0.)for(int j=0;j<K;j++){
                int edge=j*K+q.context[j];double n=evidence[edge];
                if(n<=0.)continue;
                double w=scale/(K*(n*scale+24.)),ratio=n/seen;
                for(int i=0;i<K;i++)for(int v=0;v<K;v++){
                    int k=q.row[i]*K+q.column[v];
                    result[off+i*K+v]+=w*(joint[edge*CELL+k]-ratio*base[k]);
                }
            }
            for(int k=0;k<CELL;k++){
                double tilt=result[off+k]*K;
                result[off+k]=prior[k]*StrictMath.exp(Math.max(-2.,Math.min(2.,tilt)));
            }
            balance(result,off);
        }
    }
    /** Hierarchical conditional retrieval in the permutation graph.
     * A path r -> M(r) -> M(M(r)) encodes a specific two-edge fragment.
     * All matching occurrences contribute, even in nonadjacent regimes. */
    static final class Fragment {
        final double[] one=new double[CELL*K],two=new double[CELL*CELL];
        final double[] n1=new double[CELL],n2=new double[CELL*K];
        double scale=1.;
        void add(Ticket q,int[] outcome){
            scale*=q.retention;
            if(scale<1.e-5){
                decay(one,scale);decay(two,scale);decay(n1,scale);decay(n2,scale);scale=1.;
            }
            double w=1./scale;
            for(int r=0;r<K;r++){
                int u=q.context[r],a=r*K+u,b=a*K+q.context[u];
                n1[a]+=w;n2[b]+=w;
                one[a*K+outcome[r]]+=w;two[b*K+outcome[r]]+=w;
            }
        }
        void predict(Ticket q,double[] prior,double[] result,int off){
            for(int i=0;i<K;i++){
                int r=q.row[i],u=q.context[r],a=r*K+u,b=a*K+q.context[u];
                double first=24.+n1[a]*scale,second=24.+n2[b]*scale;
                for(int v=0;v<K;v++){
                    int col=q.column[v];
                    double p=(24.*prior[i*K+v]+one[a*K+col]*scale)/first;
                    result[off+i*K+v]=(24.*p+two[b*K+col]*scale)/second;
                }
            }
            balance(result,off);
        }
    }
    /** Markov switching over causal transport, transfer and retrieval.
     * Snapshot all nine transition masses before the reveal. The sufficient
     * statistics receive the posterior responsibilities of that forecast,
     * not the weights at the later time of settlement. */
    static final class Regime {
        static final int STATES=3,EDGE=STATES*CELL,PAYLOAD=EDGE+STATES*STATES;
        final double[] state={1./3.,1./3.,1./3.},transition=new double[9];
        final double[] response=new double[STATES],next=new double[STATES];
        int last=-1,trained;
        void blend(double[] tape,double[] p){
            Arrays.fill(p,0.);
            for(int a=0;a<STATES;a++){
                double sum=STATES+1.;
                for(int b=0;b<STATES;b++)sum+=transition[STATES*a+b];
                for(int b=0;b<STATES;b++){
                    int k=a*STATES+b;
                    double x=state[a]*(1.+(a==b?1.:0.)+transition[k])/sum;
                    tape[EDGE+k]=x;
                    for(int e=0;e<CELL;e++)p[e]+=x*tape[b*CELL+e];
                }
            }
        }
        void reveal(Ticket q,int[] label){
            double[] tape=q.hidden;
            double max=Double.NEGATIVE_INFINITY;
            for(int b=0;b<STATES;b++){
                double score=0.;
                for(int i=0;i<K;i++)
                    score+=StrictMath.log(Math.max(1e-12,tape[b*CELL+i*K+label[i]-1]))/K;
                max=Math.max(max,response[b]=score);
            }
            double sum=0.;
            for(int b=0;b<STATES;b++){
                response[b]=StrictMath.exp(response[b]-max);next[b]=0.;
                for(int a=0;a<STATES;a++)sum+=tape[EDGE+a*STATES+b]*response[b];
            }
            if(!Double.isFinite(sum)||sum<=0.)throw new IllegalStateException("REGIME_MASS");
            for(int k=0;k<transition.length;k++){
                double correction=tape[EDGE+k]*response[k%STATES]/sum;
                transition[k]=transition[k]*q.retention+correction;
                next[k%STATES]+=correction;
            }
            // Delayed feedback informs the transition law but must never
            // move the current posterior back to an older observed state.
            if(q.issued>last){System.arraycopy(next,0,state,0,STATES);last=q.issued;}
            trained++;
        }
    }
}
