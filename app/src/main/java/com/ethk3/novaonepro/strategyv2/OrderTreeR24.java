package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.OrderFieldR24.*;

/**
 * An online, prunable tree for the four orderings. Every internal
 * node compares one fitted law on its whole context to two independent
 * child laws. Each split pays its own description length, including the
 * second fitted law. At issue time ONE expert supplies the entire order.
 * A label belongs to ONE leaf. It contributes once to the root code.
 */
final class OrderTreeR24 {
    static final int ANCHOR=0,TRANSFER=1,FIELD=2,LOCAL=3,EXPERTS=4,DEPTH=6;
    static final double MEMBERSHIP=StrictMath.log(7./3.);
    static final double LAW=StrictMath.log(EXPERTS),SPLIT=StrictMath.log(2.);
    static final class Cell {
        final double[] loss=new double[EXPERTS];
        int seen,best;
        boolean split;
        double code;
        void clear(){
            Arrays.fill(loss,0.);seen=best=0;split=false;code=LAW;
        }
        void fit(double[] delta,int prior,Cell low,Cell high){
            seen++;
            for(int k=0;k<EXPERTS;k++)loss[k]+=delta[k];
            best=prior;
            for(int k=0;k<EXPERTS;k++)if(loss[k]<loss[best])best=k;
            code=loss[best]+LAW;
            if(low==null)return;
            double parts=low.code+high.code;
            split=low.seen>0&&high.seen>0&&parts<code;
            if(split)code=parts;
            code+=SPLIT;
        }
    }
    final Cell[] nodes=new Cell[2<<DEPTH];
    final double[] delta=new double[EXPERTS],regret=new double[EXPERTS];
    int epoch,opened,closed,changes,splits,deepest;
    int last=-1;
    OrderTreeR24(){Arrays.setAll(nodes,j->new Cell());clear();}
    void clear(){
        for(var node:nodes)node.clear();
        Arrays.fill(regret,0.);
        epoch++;last=-1;
    }
    static int region(OrderFieldR24 chart,boolean directed,boolean late){
        var left=chart.a.slot;var right=chart.b.slot;
        int[] a=chart.a.order,b=chart.b.order;
        double overlap=0.,area=0.;
        // A tied ordering has zero determinant. It must not supply a
        // parity bit through an arbitrary numeric tie breaker.
        boolean strict=true;
        int crossings=0;
        for(int k=0;k<K;k++){
            strict&=left[a[k]*K+k]==1.&&right[b[k]*K+k]==1.;
            for(int j=0;j<K;j++)if(a[k]==b[j]){
                for(int t=0;t<k;t++)for(int v=j+1;v<K;v++)if(a[t]==b[v])crossings++;
            }
            for(int i=0;i<K;i++)if(left[K*k+i]!=0.)for(int j=0;j<K;j++){
                double weight=left[K*k+i]*right[K*k+j];
                area+=weight*Math.abs(i-j);
                if(i<3&&j<3)overlap+=weight;
            }
        }
        if(!strict)crossings=0;
        // The first split differs by hypothesis. There is no access to
        // the subsequent draw, outcome or availability of this row.
        int path=1;
        path=2*path+((directed?(crossings&1)!=0:chart.a.gap>chart.b.gap)?1:0);
        path=2*path+(overlap>=2?1:0);
        path=2*path+(chart.a.head>chart.b.head?1:0);
        path=2*path+(late?1:0);
        path=2*path+(area>=(K*K-1)/3.?1:0);
        path=2*path+((directed?chart.a.gap>chart.b.gap:(crossings&1)!=0)?1:0);
        return path;
    }
    int elect(int leaf,boolean pooled,int prior){
        need(leaf>=1<<DEPTH&&leaf<nodes.length);
        int i=1,depth=0;
        while(!pooled&&nodes[i].split){
            depth++;
            i=leaf>>>(DEPTH-depth);
        }
        int mode=nodes[i].seen==0?prior:nodes[i].best;
        opened++;
        if(last!=-1&&last!=mode)changes++;
        last=mode;deepest=Math.max(depth,deepest);
        if(depth>0)splits++;
        return mode;
    }
    boolean observe(int leaf,double[][] p,int y,int used,int prior,boolean lifetime){
        need(leaf>=1<<DEPTH&&leaf<nodes.length&&y>=0&&y<K);
        closed++;
        // Subtracting the common reference code from every law makes
        // contributions on identical forecasts exactly zero. It cancels
        // in every split test and every pairwise likelihood ratio.
        for(int i=0;i<EXPERTS;i++)delta[i]=StrictMath.log(p[ANCHOR][y])-StrictMath.log(p[i][y]);
        return record(leaf,used,prior,lifetime);
    }
    /**
     * Code the actual 3-of-10 question with one membership bit followed
     * by the exact index inside the chosen part. Every code describes the
     * entire outcome and sums to one. A recovered hit saves log(7/3)
     * nats; rearranging two unchosen digits has exactly zero effect.
     * This code is used only for routing, never as a forecast or as a
     * replacement for log score, calibration, utility or qualification.
     */
    boolean observeSet(int leaf,int[] masks,int y,int used,int prior,boolean lifetime){
        need(leaf>=1<<DEPTH&&leaf<nodes.length&&y>=0&&y<K);
        closed++;
        int baseline=(masks[ANCHOR]>>>y)&1;
        for(int j=0;j<EXPERTS;j++){
            need((masks[j]>>>K)==0&&Integer.bitCount(masks[j])==3);
            delta[j]=(baseline-((masks[j]>>>y)&1))*MEMBERSHIP;
        }
        return record(leaf,used,prior,lifetime);
    }
    private boolean record(int leaf,int used,int prior,boolean lifetime){
        for(int i=leaf;i>0;i>>>=1)
            nodes[i].fit(delta,prior,i>=1<<DEPTH?null:nodes[i*2],i>=1<<DEPTH?null:nodes[i*2+1]);
        boolean retire=false;
        for(int i=0;i<EXPERTS;i++){
            regret[i]=Math.max(0.,regret[i]+delta[used]-delta[i]);
            retire|=regret[i]>StrictMath.log((double)EXPERTS*K*(epoch+1));
        }
        // Only a structural reset. This signal is not a performance
        // certificate. Its costs are included on all subsequent rows.
        return !lifetime&&retire;
    }
}
