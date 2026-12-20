package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.RankFieldR24.*;

/**
 * Information filter over observed contrasts. For one revelation y and a
 * zero-mean feature X on ten possible marks, the uniform score is X[y]
 * and its Fisher matrix is X X' / 10. This is one observation, never ten.
 * The state is additive across disjoint time intervals. No predicted
 * labels are inserted. The Gaussian score approximation below is used
 * only to fit coefficients and to compare descriptions of past regimes.
 * It is neither a probability of profit nor a qualification test.
 */
final class RankHistoryR24 {
    static final int MAX=32;
    static final class Moment {
        int seen;
        double alignment,variance;
        // Predictive calibration uses the immutable raw tilt at issue,
        // not a fit rebuilt after knowing the winning label.
        void forecast(double[] tilt,int y){
            if(tilt!=null){alignment+=tilt[y];variance+=dot(tilt,tilt)/K;}
        }
        final double[] score=new double[MAIN];
        final double[] gram=new double[MAIN*MAIN];
        void clear(){seen=0;alignment=variance=0.;Arrays.fill(score,0.);Arrays.fill(gram,0.);}
        void add(double[][] x,int offset,int label){
            seen++;
            for(int k=0;k<MAIN;k++){
                double[] col=x[offset+k];
                score[k]+=col[label];
                for(int j=0;j<=k;j++)gram[k*MAIN+j]+=dot(col,x[offset+j])/K;
            }
        }
        void plus(Moment m){
            seen+=m.seen;alignment+=m.alignment;variance+=m.variance;
            for(int k=0;k<MAIN;k++)score[k]+=m.score[k];
            for(int k=0;k<gram.length;k++)gram[k]+=m.gram[k];
        }
        void minus(Moment total,Moment tail){
            seen=total.seen-tail.seen;alignment=total.alignment-tail.alignment;variance=total.variance-tail.variance;
            for(int k=0;k<MAIN;k++)score[k]=total.score[k]-tail.score[k];
            for(int k=0;k<gram.length;k++)gram[k]=total.gram[k]-tail.gram[k];
        }
    }
    static final class Estimate {
        final double[] coefficient=new double[MAIN],factor=new double[MAIN*MAIN];
        double description,scale;
        int start,n;
        void copy(Estimate src){
            System.arraycopy(src.coefficient,0,coefficient,0,MAIN);
            System.arraycopy(src.factor,0,factor,0,factor.length);
            start=src.start;n=src.n;description=src.description;scale=src.scale;
        }
        // Unit Gaussian regularization on centred log-odds contrasts.
        // The determinant is charged separately for each occupied regime.
        void fit(Moment m,int first){
            start=first;n=m.seen;
            // Constrained least-squares projection of the density ratio
            // onto the past prospective tilts, including a unit prior at 1.
            scale=Math.max(0.,Math.min(1.,(1.+m.alignment)/(1.+m.variance)));
            double fit=0.,penalty=0.;
            for(int k=0;k<MAIN;k++){
                int at=k*MAIN;
                double b=m.score[k];
                for(int j=0;j<=k;j++){
                    double u=m.gram[at+j];
                    for(int p=0;p<j;p++)u-=factor[at+p]*factor[j*MAIN+p];
                    if(j==k){
                        if(!(u+1.>0.))throw new IllegalStateException("R24_RANK_INFORMATION");
                        double d=StrictMath.sqrt(1.+u);
                        factor[at+k]=d;penalty+=StrictMath.log(d);
                        coefficient[k]=b/d;fit+=coefficient[k]*coefficient[k];
                    }else{
                        factor[at+j]=u/factor[j*MAIN+j];
                        b-=factor[at+j]*coefficient[j];
                    }
                }
            }
            for(int k=MAIN-1;k>=0;k--){
                double v=coefficient[k];
                for(int j=k+1;j<MAIN;j++)v-=factor[j*MAIN+k]*coefficient[j];
                coefficient[k]=v/factor[k*MAIN+k];
            }
            description=.5*fit-penalty;
        }
        double effect(double[][] x,int at,int digit){
            double value=0.;
            for(int k=0;k<MAIN;k++)value+=coefficient[k]*x[k+at][digit];
            return value;
        }
    }
    // Exponential histogram: at most two blocks of each length; merge
    // the oldest adjacent pair. Empty issues also advance this clock.
    static final class Block {
        int first,last;
        final Moment main=new Moment(),joint=new Moment();
        final RankLinkR24 link=new RankLinkR24();
        int width(){return last-first+1;}
        void begin(int t){first=last=t;main.clear();joint.clear();link.clear();}
        void merge(Block next){
            if(last+1!=next.first||width()!=next.width())throw new IllegalStateException("R24_ILLEGAL_MERGE");
            last=next.last;main.plus(next.main);joint.plus(next.joint);link.add(next.link);
        }
    }
    private final Block[] slots=new Block[MAX];
    final Moment totalMain=new Moment(),totalJoint=new Moment();
    private final Moment left=new Moment(),right=new Moment();
    private final Estimate base=new Estimate(),prefix=new Estimate(),tail=new Estimate();
    final Estimate main=new Estimate(),joint=new Estimate();
    private int count;
    int blocks(){return count;}
    Block at(int i){if(i<0||i>=count)throw new IllegalArgumentException();return slots[i];}
    RankHistoryR24(){for(int j=0;j<MAX;j++)slots[j]=new Block();}
    void reset(){count=0;totalMain.clear();totalJoint.clear();}
    void open(int t){
        if(t<0||t>=10000||count>=MAX||count>0&&t!=slots[count-1].last+1)
            throw new IllegalStateException("R24_HISTORY_SEQUENCE");
        slots[count++].begin(t);
        for(int k=count-1;k>=2&&slots[k-2].width()==slots[k].width();k-=2){
            Block old=slots[k-2],next=slots[k-1];
            old.merge(next);
            System.arraycopy(slots,k,slots,k-1,count-k);
            slots[--count]=next;
        }
    }
    void accept(int t,int label,double[][] fields){accept(t,label,fields,null,null,null);}
    void accept(int t,int label,double[][] fields,double[] marginal,double[] combined,double[] previous){
        if(count==0||t<slots[0].first||t>=slots[count-1].last||label<0||label>=K)
            throw new IllegalArgumentException("R24_RECEIPT_SCOPE");
        int k=count-1;while(t<slots[k].first)k--;
        Block b=slots[k];
        if(previous!=null)b.link.update(previous,fields,label);
        b.main.add(fields,0,label);b.joint.add(fields,MAIN,label);
        totalMain.add(fields,0,label);totalJoint.add(fields,MAIN,label);
        b.main.forecast(marginal,label);b.joint.forecast(combined,label);
        totalMain.forecast(marginal,label);totalJoint.forecast(combined,label);
    }
    private void select(Estimate selected,Moment total,boolean pair,boolean fixed){
        base.fit(total,slots[0].first);
        selected.copy(base);
        if(fixed||count<2||total.seen<2*MAIN)return;
        double best=base.description+StrictMath.log1p(count-1.);
        right.clear();
        // A separate split consumes both a second coefficient code and
        // the address of a cut. Never maximize empirical hit percentage.
        for(int j=count-1;j>0;j--){
            Block r=slots[j];right.plus(pair?r.joint:r.main);
            if(right.seen<MAIN||total.seen-right.seen<MAIN)continue;
            left.minus(total,right);
            prefix.fit(left,slots[0].first);tail.fit(right,r.first);
            double next=prefix.description+tail.description;
            if(next>best){selected.copy(tail);best=next;}
        }
    }
    private final RankLinkR24.Regression regression=new RankLinkR24.Regression();
    boolean condition(double[] past){
        regression.reset();
        for(int j=count-1;j>=0&&slots[j].first>=main.start;j--)regression.observe(slots[j].link);
        return regression.project(past,main);
    }
    void fit(boolean fixed){
        if(count==0)throw new IllegalStateException("R24_EMPTY_RANK_HISTORY");
        select(main,totalMain,false,fixed);select(joint,totalJoint,true,fixed);
    }
}
