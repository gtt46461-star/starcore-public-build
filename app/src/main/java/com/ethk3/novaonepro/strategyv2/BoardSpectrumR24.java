package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardSpectrumSpaceR24.*;

/** Convert the whole residual permutation distribution back to physical
 * positions and numbers, keeping all row and column totals equal to one. */
final class BoardSpectrumR24 {
    static final String CYCLE="field_anchored_cycles",ORDER="field_inversion_law";
    static final String ABI="R24_DISCRETE_PERMUTATION_POSTERIOR_1";
    static final int CYCLE_CODE=81,ORDER_CODE=82;
    static final long COST=65536L;
    static boolean kind(String op){return CYCLE.equals(op)||ORDER.equals(op);}
    static String family(String op){return CYCLE.equals(op)?"I02":"I05";}
    static String title(String op){return CYCLE.equals(op)?"锚点循环与余环分解":"整盘逆序分布";}
    static String detail(String op){
        if(!kind(op))return "";
        return (CYCLE.equals(op)?"从迁移最长的环里选锚点，联合估计锚点所在环的长度和其余循环数。":
                "比较两条迁移路径的整体先后次序，按下一盘可能产生的逆序对数建模。")+
                "以全部 3628800 种合法排列为基准，在 10、100、1000、4096 期内同时学习总体和当前结构下的分布。用开奖前保存的概率给整盘计一次分，再重算十位与十个号码的联合分配。";
    }
    static boolean member(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));
        return kind(BoardPreferenceR24.base(n));
    }
    static long reserve(int peak){
        // Includes first use of both lazy multiplicity tables, the two
        // prefix/suffix matrices and independent pending forecast stamps.
        return (768L<<10)+(peak+3L)*(4L<<10);
    }
    final BoardSpectrumSpaceR24 space;
    final BoardSpectrumWindowsR24 models;
    final int[] permutation=new int[K];
    final double[] marginal=new double[CELL];
    final String law;
    static final class Counts {
        int received,active,changed;
        long contexts;
        void add(BoardSpectrumWindowsR24.Stamp q){
            ++received;
            if(q.mix>0.)++active;
            if(q.changed)++changed;
            contexts|=1L<<q.context;
        }
    }
    // Counts are only for readback across consecutive segments. Neither
    // the scorer nor the posterior ever reads them when choosing a row.
    final Counts counts;
    BoardSpectrumR24(String law){this(law,new Counts());}
    BoardSpectrumR24(String law,Counts counts){
        this.counts=counts;
        if(!kind(law))throw new IllegalArgumentException("SPECTRUM_OP");
        this.law=law;
        space=space(ORDER.equals(law));
        models=new BoardSpectrumWindowsR24(space);
    }
    // A and B are directed words learnt from TRAIN. For a complete Y the
    // residual is B o Y o inverse(A), with B expressed in number space.
    // The comparison state uses Y(t-1), before any access to Y(t).
    private void transform(Ticket q,int[] y){
        for(int i=0;i<K;i++)permutation[q.row[i]]=q.column[y[i]-1];
    }
    void forecast(Ticket q,int[] previous,double[] p){
        if(q.spectrum==null)q.spectrum=new BoardSpectrumWindowsR24.Stamp();
        var s=q.spectrum;
        transform(q,previous);
        int anchor=anchor(permutation,space.crossings);
        s.changed=false;
        s.pivot=anchor;
        models.predict(s,q.issued,space.classify(permutation,anchor));
        if(s.mix<=0.)return;
        java.util.Arrays.fill(marginal,0.);
        for(int b=0;b<BINS;b++){
            double rate=models.combined[b];
            double[] edge=space.probability[b];
            for(int k=0;k<CELL;k++)marginal[k]+=rate*edge[k];
        }
        boolean different=false;
        for(int i=0;i<K;i++){
            int at=i*K,prior=top(p,at),src=reindex(q.row[i],anchor)*K;
            for(int j=0;j<K;j++){
                double goal=marginal[src+reindex(q.column[j],anchor)];
                p[at+j]=(1.-s.mix)*p[at+j]+s.mix*goal;
            }
            if(top(p,at)!=prior)different=true;
        }
        s.changed=different;
    }
    static int anchor(int[] path,boolean crossings){
        if(crossings)return 0;
        int anchor=0,length=0;
        for(int i=0;i<K;i++){
            int n=orbit(path,i);
            if(n>length){anchor=i;length=n;}
        }
        return anchor;
    }
    void reveal(Ticket q,int[] y,int t){
        var s=q.spectrum;
        if(s==null||s.issued<0)return;
        if(s.issued!=q.issued)throw new IllegalStateException("SPECTRUM_ORIGIN");
        transform(q,y);
        int before=models.settled;
        models.reveal(s,space.classify(permutation,s.pivot),t);
        if(models.settled>before)counts.add(s);
    }
}
