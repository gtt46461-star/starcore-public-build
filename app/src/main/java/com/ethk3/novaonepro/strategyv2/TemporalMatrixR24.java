package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

import static com.ethk3.novaonepro.strategyv2.PermutationLearnerR24.Cut;

/**
 * All coordinates are slots, never the numeric value or parity of a digit.
 * q[d] is the source slot in the preceding permutation of the digit now at d.
 * A forecast is frozen before its training label becomes visible.
 *
 * MATCH learns separate conditional transport rows and finds the KL projection
 * onto the set of matrices with unit row and column sums. These are marginal
 * probabilities of a matching, not a joint likelihood or ten payable actions.
 * PATH asks a different question: which next edges are better explained by a
 * composition of two preceding permutations than by the first-order edge?
 * Its output is normalized predictive lift over that nested null.
 */
final class TemporalMatrixR24 {
    static final String MATCH="slot_match", PATH="path_lift";
    static final int LONG=512;
    private static final int[] SPANS={32,128,LONG};
    private final boolean match;
    private final int target,anchor,rows;
    private final Cut cut;
    private final byte[] history;
    private final Window[] windows=new Window[3];
    private final int[] q=new int[10], previous=new int[10], observed=new int[10], tag=new int[10];
    private final double[] weights=new double[30], matrix=new double[100], scale=new double[10];
    private int seen,events;
    private double balanceError,rawError;
    static boolean supports(String kind){return MATCH.equals(kind)||PATH.equals(kind);}

    TemporalMatrixR24(String kind,int target,int source,Cut cut){
        if(!supports(kind))throw new IllegalArgumentException("R24_MATRIX_KIND");
        match=MATCH.equals(kind);rows=match?10:1;
        this.target=target;this.anchor=source;this.cut=cut;
        history=new byte[LONG*rows*2];
        for(int i=0;i<3;i++)windows[i]=new Window(SPANS[i]);
        clear();
    }
    void clear(){
        seen=events=0;balanceError=rawError=0;
        Arrays.fill(q,0);Arrays.fill(previous,0);Arrays.fill(tag,0);Arrays.fill(weights,1./3);
        Arrays.fill(matrix,.1);
        for(Window w:windows)w.clear();
    }
    private final class Window {
        final int span;
        // joint[context][source], mass[context], null[reducedContext][source]
        final short[] joint=new short[1000],mass=new short[100],base=new short[100],support=new short[10];
        final double[] scores=new double[rows*10];
        Window(int span){this.span=span;}
        void clear(){
            Arrays.fill(joint,(short)0);Arrays.fill(mass,(short)0);
            Arrays.fill(base,(short)0);Arrays.fill(support,(short)0);Arrays.fill(scores,.1);
        }
        void add(int context,int slot,int amount){
            int row=context/10;
            joint[10*context+slot]+=amount;mass[context]+=amount;
            base[10*row+slot]+=amount;support[row]+=amount;
        }
        void advance(){
            if(events>=span){
                int k=((events-span)&(LONG-1))*rows*2;
                for(int d=0;d<rows;d++,k+=2)add(history[k],history[k+1],-1);
            }
            for(int d=0;d<rows;d++)add(tag[d],observed[d],1);
        }
        void forecast(int d){
            int context=tag[d],row=context/10;
            int n=mass[context];
            double prior=StrictMath.sqrt(n+1),sum=0;
            for(int s=0;s<10;s++){
                double p=(base[10*row+s]+.5)/(support[row]+5.);
                double v=cut==Cut.NO_CONTEXT?p:(joint[10*context+s]+prior*p)/(n+prior);
                // Suppress a high ratio based on a single rare coincidence.
                double raw=match?v:1+(v/p-1)*n/(n+5.);
                sum+=scores[10*d+s]=raw;
            }
            for(int s=0;s<10;s++)scores[10*d+s]/=sum;
        }
    }

    // Update every expert on its own pre-projection, pre-label forecast.
    // Switching mass keeps a short window recoverable after a regime change.
    private void feedback(){
        if(cut!=Cut.NO_SPAN_ADAPT){
            for(int d=0;d<rows;d++){
                double total=0;
                for(int k=0;k<3;k++)
                    total+=weights[3*d+k]*=windows[k].scores[10*d+observed[d]];
                for(int k=0;k<3;k++)weights[3*d+k]=.97*weights[3*d+k]/total+.01;
            }
        }
        for(Window w:windows)w.advance(); // evict before overwriting the oldest row
        int index=(events&(LONG-1))*rows*2;
        for(int d=0;d<rows;d++,index+=2){
            history[index]=(byte)tag[d];history[index+1]=(byte)observed[d];
        }
        events++;
    }

    void reveal(int[] draw,int[] inverse,int label){
        if(seen++==0)return;
        System.arraycopy(q,0,previous,0,10);
        for(int d=0;d<10;d++)q[d]=inverse[draw[d]-1];
        if(seen>=(match?3:4)){
            if(match){
                // Under a shuffled-label null transpose the two assignments.
                // It remains a permutation. The next context still comes from
                // revealed covariates, never a fabricated future draw.
                for(int d=0;d<10;d++)observed[d]=d==target?inverse[label]:
                        draw[d]-1==label?q[target]:q[d];
            }else observed[0]=inverse[label];
            feedback();
        }
        if(match){
            for(int d=0;d<10;d++)tag[d]=10*d+(q[d]+q[anchor])%10;
        }else if(seen>=3){
            tag[0]=10*q[target]+q[previous[anchor]];
        }else return;
        for(int d=0;d<rows;d++){
            if(d==5)CooperativeContinuationR26.poll();
            for(Window w:windows)w.forecast(d);
            for(int s=0;s<10;s++){
                double v=0;
                for(int k=0;k<3;k++)v+=weights[3*d+k]*windows[k].scores[10*d+s];
                matrix[10*d+s]=match?.98*v+.002:v;
            }
        }
        if(match)project();
    }

    private double error(){
        Arrays.fill(scale,0);
        for(int i=0;i<100;i++)scale[i%10]+=matrix[i];
        double max=0;
        for(double v:scale)max=Math.max(max,Math.abs(v-1));
        return max;
    }
    private void project(){
        balanceError=rawError=error();
        if(cut==Cut.NO_ASSIGNMENT)return;
        for(int pass=0;pass<128&&balanceError>1e-7;pass++){
            if((pass&3)==3)CooperativeContinuationR26.poll();
            for(int s=0;s<10;s++)scale[s]=1/scale[s];
            for(int j=0;j<100;j+=10){
                double total=0;
                for(int s=0;s<10;s++)total+=matrix[j+s]*=scale[s];
                for(int s=0;s<10;s++)matrix[j+s]/=total;
            }
            balanceError=error();
        }
        // A bounded, feasible correction when iteration is too slow. Each
        // surplus column donates proportionally to its own positive masses,
        // redistributed over deficit columns without changing any row sum.
        if(balanceError>1e-7){
            double deficit=0;
            for(double v:scale)if(v<1)deficit+=1-v;
            for(int j=0;j<100;j+=10){
                double donate=0;
                for(int s=0;s<10;s++)if(scale[s]>1){
                    double original=matrix[j+s];
                    matrix[j+s]/=scale[s];
                    donate+=original-matrix[j+s];
                }
                for(int s=0;s<10;s++)if(scale[s]<1)matrix[j+s]+=donate*(1-scale[s])/deficit;
            }
            balanceError=error();
        }
        if(!Double.isFinite(balanceError)||balanceError>1e-7)
            throw new IllegalStateException("R24_ASSIGNMENT_NOT_FEASIBLE");
    }
    void copy(int[] last,double[] result){
        int index=match?10*target:0;
        for(int s=0;s<10;s++)result[last[s]]=matrix[index+s];
    }
    int samples(int horizon){
        int n=0;for(short s:windows[horizon].support)n+=s;return n;
    }
    double weight(int span){return weights[(match?target:0)*3+span];}
    double balanceError(){return balanceError;}
    double rawError(){return rawError;}
}
