package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;

/**
 * Predict which row has a relative edge BEFORE revealing any row of this draw.
 * All ten forecasts compete for the same permutation. The response is the row
 * hit minus the board mean, equivalent to all 45 paired differences. Every
 * issue has unit weight. No economic action or selection credit for nine losers.
 */
final class BoardPreferenceR24 {
    static final String OP="field_preference";
    static final int INPUTS=10,WIDTH=6,LEVELS=4;
    static final String[] FACTORS={"集合质量","边界余量","配额竞争","同组重叠","快慢差",
            "路径分歧","列支持差","路线传导","时段共识","二阶竞争"};
    static final String[] COMPOSE={"交互","距离","有向抑制","相邻传导"};
    // A structural feature program, never a temperature or fitted threshold.
    // Bits 0..2 select a registered assignment law, 3..6 and 7..10 two
    // different factor axes, 11..12 the type of interaction on those axes.
    // Bits above 12 extend the immutable law table. Legacy codes retain
    // their exact values, even in blend parents and replay documents.
    static boolean registered(int law){
        return law>=0&&(law<OPS.length||law==BoardNeuralR24.CODE||law==BoardContrastR24.CODE||law==BoardMotifR24.CODE||law==BoardCohortR24.CODE||law==BoardInnovationR24.CODE||law==BoardMotionTreeR24.CODE||law==BoardInteractionR24.CODE
                ||law==BoardSpectrumR24.CYCLE_CODE||law==BoardSpectrumR24.ORDER_CODE);
    }
    static String provider(int law){
        if(law==BoardMotionTreeR24.CODE)return BoardMotionTreeR24.OP;
        if(law==BoardSpectrumR24.CYCLE_CODE)return BoardSpectrumR24.CYCLE;
        if(law==BoardSpectrumR24.ORDER_CODE)return BoardSpectrumR24.ORDER;
        if(law==BoardInteractionR24.CODE)return BoardInteractionR24.OP;
        if(law==BoardInnovationR24.CODE)return BoardInnovationR24.OP;
        if(law==BoardCohortR24.CODE)return BoardCohortR24.OP;
        if(law==BoardMotifR24.CODE)return BoardMotifR24.OP;
        if(law==BoardContrastR24.CODE)return BoardContrastR24.OP;
        return law==BoardNeuralR24.CODE?BoardNeuralR24.OP:OPS[law];
    }
    static int code(int law,int left,int right,int interaction){
        if(interaction<2&&left>right){int z=left;left=right;right=z;}
        if(!registered(law)||left<0||left>=INPUTS||right<0||right>=INPUTS||
                left==right||interaction<0||interaction>=COMPOSE.length)throw new IllegalArgumentException("PAIR_GENE");
        return (law&7)|((law>>>3)<<13)|(left<<3)|(right<<7)|(interaction<<11);
    }
    static int left(int gene){return (gene>>>3)&15;}
    static int right(int gene){return (gene>>>7)&15;}
    static int mode(int gene){return (gene>>>11)&3;}
    static int law(int gene){
        if(BoardMatchedR24.marked(gene))return BoardMatchedR24.plain(gene)?gene&255:law(BoardMatchedR24.parentGene(gene));
        return (gene&7)|((BoardRoutingR24.original(gene)>>>13)<<3);}
    static boolean validGene(int gene){
        if(BoardMatchedR24.marked(gene))return BoardMatchedR24.valid(gene);
        int a=left(gene),b=right(gene),f=mode(gene);
        return gene>=0&&registered(law(gene))&&f<COMPOSE.length&&a<INPUTS&&b<INPUTS&&a!=b&&(f>=2||a<b);
    }
    static int index(String op){
        if(BoardMotionTreeR24.OP.equals(op))return BoardMotionTreeR24.CODE;
        if(BoardSpectrumR24.CYCLE.equals(op))return BoardSpectrumR24.CYCLE_CODE;
        if(BoardSpectrumR24.ORDER.equals(op))return BoardSpectrumR24.ORDER_CODE;
        if(BoardInteractionR24.OP.equals(op))return BoardInteractionR24.CODE;
        if(BoardInnovationR24.OP.equals(op))return BoardInnovationR24.CODE;
        if(BoardCohortR24.OP.equals(op))return BoardCohortR24.CODE;
        if(BoardMotifR24.OP.equals(op))return BoardMotifR24.CODE;
        if(BoardContrastR24.OP.equals(op))return BoardContrastR24.CODE;
        if(BoardNeuralR24.OP.equals(op))return BoardNeuralR24.CODE;
        for(int i=0;i<OPS.length;i++)if(OPS[i].equals(op))return i;
        throw new IllegalArgumentException("ASSIGNMENT_LAW");
    }
    static String base(PolicyAstR27.Node node){
        if(!OP.equals(node.op))return node.op;
        if(node.ints.length!=3||!validGene(node.ints[2]))throw new IllegalArgumentException("PAIR_PROGRAM");
        return provider(law(node.ints[2]));
    }
    static String formula(int gene){
        if(BoardMatchedR24.marked(gene))return BoardMatchedR24.formula(gene);
        return (BoardSignalR24.tagged(gene)?"同日条件选位 · ":BoardRoutingR24.enabled(gene)?"动态次序竞选 · ":"")+COMPOSE[mode(gene)]+"("+FACTORS[left(gene)]+"，"+FACTORS[right(gene)]+")";
    }
    static final class Receipt {
        // These are predictions, never retrospective ranks. Tickets are
        // reusable only after the corresponding label has become visible.
        final double[] x=new double[WIDTH*K],forecasts=new double[LEVELS*K];
        final int[] picks=new int[LEVELS];
        int nativePick;
        double baseMean;
    }
    static final class Basis {
        final double[] v=new double[INPUTS*K],graph=new double[CELL];
        final double[] longRun=new double[K],fast=new double[K],pressure=new double[K];
        final double[] expected=new double[K];
        static void normalize(double[] v,int start){
            double mean=0.,energy=0.;
            for(int i=start;i<start+K;i++)mean+=v[i];
            mean/=K;
            for(int i=start;i<start+K;i++){v[i]-=mean;energy+=v[i]*v[i];}
            // Center within a draw. The denominator keeps a nearly uniform
            // permutation from amplifying machine precision into a feature.
            double scale=StrictMath.sqrt(energy+.0001);
            for(int i=start;i<start+K;i++)v[i]/=scale;
        }
        void extract(Ticket q,double[] p,double[] mixture){
            Arrays.fill(expected,0.);
            for(int i=0;i<K;i++){
                int mask=q.masks[i],off=i*K;
                double inside=1.,outside=0.;
                for(int j=0;j<K;j++){
                    double x=p[off+j];
                    if((mask&(1<<j))!=0){inside=Math.min(inside,x);expected[j]+=x;}
                    else outside=Math.max(outside,x);
                }
                v[i]=q.mass[i];v[K+i]=inside-outside;
                fast[i]=mass(q.predictions,off,mask);
                longRun[i]=mass(q.predictions,(LEVELS-1)*CELL+off,mask);
                v[4*K+i]=fast[i]-longRun[i];
                double sum=0.,sq=0.;
                for(int h=0;h<LEVELS;h++){
                    double z=mass(q.predictions,h*CELL+off,mask);
                    sum+=mixture[h]*z;sq+=mixture[h]*z*z;
                }
                v[5*K+i]=q.mass[i]-sum;
                v[8*K+i]=-StrictMath.sqrt(Math.max(0.,sq-sum*sum));
            }
            for(int i=0;i<K;i++){
                int mask=q.masks[i];
                double competition=0.,support=0.,overlap=0.;
                for(int j=0;j<K;j++){
                    double x=p[i*K+j];
                    if((mask&(1<<j))!=0){
                        competition+=x*(expected[j]-x);
                        support+=x/(expected[j]+1e-12);
                    }
                    double edge=graph[i*K+j]=i==j?0.:(Integer.bitCount(mask&q.masks[j])-.9)/2.1;
                    overlap+=edge;
                }
                v[2*K+i]=pressure[i]=-competition;
                v[3*K+i]=-overlap;
                v[6*K+i]=support;
                v[7*K+i]=q.mass[q.row[i]]-q.mass[i];
            }
            for(int i=0;i<K;i++)v[9*K+i]=spread(pressure,0,i);
            for(int i=0;i<INPUTS;i++)normalize(v,i*K);
        }
        double spread(double[] x,int off,int i){
            double z=0.;for(int j=0;j<K;j++)z+=graph[i*K+j]*x[off+j];return z;
        }
        double term(int a,int b,int f,int i){
            double l=v[a*K+i],r=v[b*K+i];
            switch(f){
                case 0:return l*r;
                case 1:return Math.abs(l-r);
                case 2:return l*Math.max(0.,r);
                case 3:return l*spread(v,b*K,i);
                default:throw new IllegalArgumentException("PAIR_COMPOSITION");
            }
        }
        void features(int gene,double[] x){
            int a=left(gene),b=right(gene),f=mode(gene);
            for(int i=0;i<K;i++){
                x[i]=v[i];
                x[K+i]=v[2*K+i];
                x[2*K+i]=v[8*K+i];
                x[3*K+i]=v[a*K+i];
                x[4*K+i]=v[b*K+i];
                x[5*K+i]=term(a,b,f,i);
            }
            normalize(x,5*K);
        }
    }
    /** Exponentially discounted ridge on the full, centered design, solved
     * by Cholesky. One past observation may arrive many issues late. */
    static final class Fit {
        final double[] gram=new double[WIDTH*WIDTH],rhs=new double[WIDTH];
        final double[] lower=new double[WIDTH*WIDTH],w=new double[WIDTH];
        final double rate;
        double credit,loss,mass;
        int now=-1;
        Fit(int span){rate=StrictMath.pow(.5,1./span);}
        void age(int t){
            if(now==t)return;
            if(now>t)throw new IllegalStateException("PAIR_TIME");
            double d=now<0?1.:now+1==t?rate:StrictMath.pow(rate,t-now);
            for(int k=0;k<gram.length;k++)gram[k]*=d;
            for(int j=0;j<WIDTH;j++)rhs[j]*=d;
            mass*=d;credit*=d;loss*=d;now=t;
        }
        void add(Receipt q,int h,double[] response,int hits,int delay){
            double weight=delay==0?1.:StrictMath.pow(rate,delay);
            for(int a=0;a<WIDTH;a++){
                double sum=0.;
                for(int i=0;i<K;i++)sum+=q.x[a*K+i]*response[i];
                rhs[a]+=weight*sum;
                for(int b=0;b<=a;b++){
                    double v=0.;
                    for(int i=0;i<K;i++)v+=q.x[a*K+i]*q.x[b*K+i];
                    gram[a*WIDTH+b]+=weight*v;
                }
            }
            double gain=0.;
            for(int i=0;i<K;i++){
                double residual=response[i],estimate=q.forecasts[h*K+i];
                gain+=estimate*(2.*residual-estimate);
            }
            // A single realized, same-draw comparison for selection and
            // one averaged paired response for forecast reliability.
            loss+=weight*gain/K;
            if(q.picks[h]>=0&&q.nativePick>=0){
                credit+=weight*(((hits>>>q.picks[h])&1)-((hits>>>q.nativePick)&1));
                mass+=weight;
            }
        }
        void solve(){
            for(int a=0;a<WIDTH;a++){
                for(int b=0;b<=a;b++){
                    double v=gram[a*WIDTH+b];
                    for(int k=0;k<b;k++)v-=lower[a*WIDTH+k]*lower[b*WIDTH+k];
                    lower[a*WIDTH+b]=a==b?StrictMath.sqrt(v+WIDTH):v/lower[b*WIDTH+b];
                }
                double r=rhs[a];
                for(int k=0;k<a;k++)r-=lower[a*WIDTH+k]*w[k];
                w[a]=r/lower[a*WIDTH+a];
            }
            for(int a=WIDTH-1;a>=0;a--){
                double r=w[a];
                for(int k=a+1;k<WIDTH;k++)r-=lower[k*WIDTH+a]*w[k];
                w[a]=r/lower[a*WIDTH+a];
                if(!Double.isFinite(w[a]))throw new IllegalStateException("PAIR_SOLUTION");
            }
        }
        double predict(Receipt q,int i){
            double v=0.;
            for(int j=0;j<WIDTH;j++)v+=w[j]*q.x[j*K+i];
            return Math.max(-1.,Math.min(1.,v));
        }
    }
    final Basis basis=new Basis();
    final Fit[] models=new Fit[LEVELS];
    final int gene;
    final BoardRoutingR24.Learner route;
    final BoardSignalR24 signal;
    final double[] candidate=new double[K],response=new double[K],gain=new double[K],mix=new double[LEVELS];
    int receipts;
    BoardPreferenceR24(int gene){
        if(!validGene(gene))throw new IllegalArgumentException("PAIR_PROGRAM");
        this.gene=gene;
        signal=BoardSignalR24.tagged(gene)?new BoardSignalR24():null;
        route=signal==null&&BoardRoutingR24.enabled(gene)?new BoardRoutingR24.Learner():null;
        for(int i=0;i<models.length;i++)models[i]=new Fit(SPANS[i]);
    }
    void predict(Ticket q,double[] p,double[] alpha,double[] rank){
        predict(q,p,alpha,rank,q.issued);
    }
    void predict(Ticket q,double[] p,double[] alpha,double[] rank,long ordinal){
        if(q.duel==null)q.duel=new Receipt();
        var r=q.duel;
        basis.extract(q,p,alpha);basis.features(gene,r.x);
        r.baseMean=0.;for(double x:q.mass)r.baseMean+=x/K;
        r.nativePick=best(rank);
        double largest=0.;
        for(int h=0;h<LEVELS;h++){
            Fit a=models[h];a.age(q.issued);a.solve();
            for(int i=0;i<K;i++){
                double v=r.forecasts[h*K+i]=a.predict(r,i);
                candidate[i]=rank[i]+v;
            }
            r.picks[h]=best(candidate);
            // Shrink toward the original picker during cold starts.
            // Selection regret and relative probability error are scored
            // on earlier, immutable predictions only. A whole board votes once.
            double scale=StrictMath.sqrt(a.mass+1.);
            mix[h]=Math.max(-32.,Math.min(32.,a.credit/scale+K*a.loss/scale));
            largest=Math.max(largest,mix[h]);
        }
        double total=LEVELS*StrictMath.exp(-largest);
        for(int h=0;h<LEVELS;h++)total+=(mix[h]=StrictMath.exp(mix[h]-largest));
        Arrays.fill(gain,0.);
        for(int h=0;h<LEVELS;h++){
            mix[h]/=total;
            for(int i=0;i<K;i++)gain[i]+=mix[h]*r.forecasts[h*K+i];
        }
        // Scores are ordering statistics. Never report a larger hit
        // probability, change a number, or submit more than one action.
        double max=0.;
        for(double v:gain)max=Math.max(max,v);
        for(int i=0;i<K;i++)rank[i]+=(gain[i]-max)*.5;
        if(route!=null)route.predict(q,basis.v,r.x,rank);
        if(signal!=null)signal.predict(q,ordinal,p,r.x,rank);
    }
    void settle(Ticket q,int[] label,int t){
        if(q.masks[0]==0||q.duel==null)return;
        if(t<=q.issued)throw new IllegalStateException("PAIR_PREMATURE_RESULT");
        if(route!=null)route.settle(q,label,t);
        int hits=0;
        for(int i=0;i<K;i++)if((q.masks[i]&(1<<(label[i]-1)))!=0)hits|=1<<i;
        if(signal!=null)signal.settle(q,hits,t);
        double mean=Integer.bitCount(hits)/(double)K;
        for(int i=0;i<K;i++)response[i]=((hits>>>i)&1)-mean-(q.mass[i]-q.duel.baseMean);
        for(int h=0;h<LEVELS;h++){
            models[h].age(t);
            models[h].add(q.duel,h,response,hits,t-q.issued-1);
        }
        receipts++;
    }
}
