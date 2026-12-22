package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

/**
 * Two online estimators for the distribution of a complete permutation.
 * Work in the input's two coordinate frames. The names of the ten symbols
 * never enter a split, a route, a posterior or an ordering comparison.
 */
final class BoardProcessR24 extends BoardAlignmentR24 {
    static final String PRODUCT="field_composition",BRANCH="field_partition";
    static boolean supports(String op){return PRODUCT.equals(op)||BRANCH.equals(op);}
    static boolean member(PolicyAstR27.Node n){
        return BoardBlendR24.blend(n)?member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1)):
                supports(BoardPreferenceR24.base(n));
    }
    static String source(String op){
        if(PRODUCT.equals(op))return "I09";
        if(BRANCH.equals(op))return "I06";
        throw new IllegalArgumentException("BOARD_PROCESS");
    }
    static String label(String op){return PRODUCT.equals(op)?"路径合成学习":"分支条件学习";}
    static String detail(String op){
        if(PRODUCT.equals(op))return "按十位错位反馈合成、逆转和淘汰跨期路径，用之后的开奖检验新路径。";
        if(BRANCH.equals(op))return "把位置按连续两步的回路、先后次序和交汇关系分组，按各层后续预测误差决定是否细分。";
        return "";
    }
    static final int LEVELS=4,ROWS=LEVELS*CELL,ORIGINAL=ROWS,MEMO=ORIGINAL+CELL;
    final BoardWordsR24 words;
    final BoardBranchesR24 branches;
    final double[] posterior=new double[LEVELS+1],weights=new double[LEVELS];
    final double[] windowShare=new double[LEVELS];
    final double[] retention=new double[LEVELS];
    final int[] destination=new int[K],old=new int[K],earlier=new int[K];
    int previous=-2,through=-1,updates;
    BoardProcessR24(String op){
        if(!supports(op))throw new IllegalArgumentException("BOARD_PROCESS");
        words=PRODUCT.equals(op)?new BoardWordsR24():null;
        branches=BRANCH.equals(op)?new BoardBranchesR24():null;
        Arrays.fill(posterior,.5/LEVELS);posterior[LEVELS]=.5;
        for(int h=0;h<LEVELS;h++)retention[h]=StrictMath.pow(.5,1./SPANS[h]);
    }

    // A late arrival updates its own old prediction. It cannot overwrite
    // the previous visible input or be treated as a new observation today.
    void age(int t){
        if(t<through)throw new IllegalStateException("PROCESS_CLOCK");
        if(t==through)return;
        int lag=through<0?0:t-through;
        for(int h=0;h<LEVELS;h++){
            double factor=lag==1?retention[h]:StrictMath.pow(retention[h],lag);
            if(words!=null)words.age(h,factor);
            else branches.age(h,factor);
        }
        through=t;
    }
    void context(Ticket q,int[] visible){
        age(q.issued);
        for(int i=0;i<K;i++){
            int row=q.row[i],col=q.column[visible[i]-1];
            q.context[row]=col;
        }
        if(q.hidden==null)q.hidden=new double[MEMO+(words!=null?BoardWordsR24.SIZE:BoardBranchesR24.SIZE)];
        // Never join two input states across a hole. There is still a
        // single-frame forecast, with the previous generator the identity.
        for(int i=0;i<K;i++)earlier[i]=previous==q.issued-1?old[i]:i;
        if(words!=null)words.prepare(q,earlier);
        else branches.prepare(q,earlier);
        System.arraycopy(q.context,0,old,0,K);previous=q.issued;
    }
    @Override void score(Ticket q,double[] p){
        System.arraycopy(p,0,q.hidden,ORIGINAL,CELL);
        // A switching filter uses only outcomes received before this
        // forecast. A successful old regime cannot accumulate permanent
        // seniority over a newly better one.
        for(int h=0;h<LEVELS;h++){
            if(words!=null)words.predict(q,h,p);
            else branches.predict(q,h,p);
        }
        double anchor=posterior[LEVELS];
        for(int j=0;j<CELL;j++)p[j]*=anchor;
        for(int h=0;h<LEVELS;h++){
            weights[h]=posterior[h];
            for(int j=0;j<CELL;j++)p[j]+=weights[h]*q.hidden[h*CELL+j];
        }
    }
    double[] shares(double[] original){
        for(int h=0;h<LEVELS;h++)windowShare[h]=posterior[LEVELS]*original[h]+weights[h];
        return windowShare;
    }
    @Override void learn(Ticket q,int[] y){reveal(q,y,q.issued+1);}
    void reveal(Ticket q,int[] y,int t){
        if(t<=q.issued)throw new IllegalStateException("PROCESS_PREMATURE");
        if(q.masks[0]==0)return;
        age(t);
        for(int i=0;i<K;i++)destination[q.row[i]]=q.column[y[i]-1];
        int delay=t-q.issued-1;
        double total=posterior[LEVELS];
        for(int h=0;h<LEVELS;h++){
            double unit=delay==0?1.:StrictMath.pow(retention[h],delay);
            // Score one whole opening. Ten coupled rows do not give ten
            // independent votes and the nine unselected rows are not trades.
            double gain=0.;
            for(int i=0;i<K;i++){
                int j=i*K+y[i]-1;
                gain+=StrictMath.log(q.hidden[h*CELL+j]/q.hidden[ORIGINAL+j]);
            }
            // Delayed feedback changes the likelihood without pretending
            // it was available to earlier decisions. Compare every horizon
            // on the same calendar with the same likelihood exponent.
            posterior[h]*=StrictMath.exp(gain/(K*(1.+delay)));
            total+=posterior[h];
            if(words!=null)words.update(q,destination,h,unit);
            else branches.update(q,destination,h,unit);
        }
        // Polynomial switching prior. The anchor owns half the initial
        // prior and each learned horizon always has positive support.
        double share=1./(2.+updates);
        for(int h=0;h<=LEVELS;h++)posterior[h]=(1.-share)*posterior[h]/total+
                share*(h==LEVELS?.5:.5/LEVELS);
        if(words!=null)words.evolve(q,destination,delay);
        updates++;
    }
}
