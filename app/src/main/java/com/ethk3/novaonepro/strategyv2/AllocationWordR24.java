package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.AllocationLossR24.D;

/**
 * Induce the expression one operation at a time from settled residuals.
 * A product extends the learned expression with an earlier operand.
 * A contraction follows ordered row / column / row paths. The newest
 * operand may enter on any of the three legs. These laws cannot be
 * interchanged by varying a coefficient, window or target position.
 */
final class AllocationWordR24 {
    static final int QUESTIONS=6;
    static final class Ticket {
        final AllocationExchangeR24.Choice choice=new AllocationExchangeR24.Choice();
        final double[][] basis=new double[D][CELLS],offer=new double[QUESTIONS][CELLS];
        final double[] beta=new double[D],energy=new double[CELLS],law=new double[CELLS];
        final double[] expected=new double[QUESTIONS],prediction=new double[QUESTIONS];
        int registered=-1;
        boolean consumed;
        int time=-1,epoch,depth,valid;
        double logZ;
        boolean emitted;
    }
    private final boolean cyclic;
    private final int[] op=new int[D],opened=new int[D];
    private final double[] total=new double[QUESTIONS],squares=new double[QUESTIONS];
    private final double[] reward=new double[QUESTIONS];
    private final int[] support=new int[QUESTIONS];
    int active=2,epoch,depth,created,dropped,questions,attempts,eligible;
    int failedOver,saturated,unavailable;
    private double tail;
    AllocationWordR24(boolean cyclic){this.cyclic=cyclic;}
    void reset(){
        dropped+=active-2;active=2;epoch++;clear();
    }
    void clear(){
        tail=0;
        Arrays.fill(total,0.);Arrays.fill(squares,0.);
        Arrays.fill(support,0);Arrays.fill(reward,0.);
    }
    private int options(){return cyclic?QUESTIONS:active==2?3:active;}
    // At depth two there are three commutative products. Further
    // expansions each include the most recently learned operand.
    private void assemble(double[][] fields,int slot,int code,double[] out){
        if(slot<2||slot>=D||code<0||code>=(cyclic?QUESTIONS:slot==2?3:slot))
            throw new IllegalArgumentException("R24_ASSIGNMENT_WORD");
        if(!cyclic){
            if(slot==2)product(fields[code/2],fields[(code+1)/2],out);
            else product(fields[slot-1],fields[code],out);
            return;
        }
        // First level spans AXᵀB paths for two source matrices,
        // excluding the two pure auto-products. Later levels hold
        // the newest expression on one leg and exchange the others.
        int a=code%2,b=1-a;
        int c=slot==2?b:slot-1;
        switch(code/2){
            case 0:contract(fields[a],fields[b],fields[c],out);break;
            case 1:contract(fields[a],fields[c],fields[slot==2?a:b],out);break;
            default:contract(fields[c],fields[slot==2?b:a],fields[slot==2?a:b],out);
        }
    }
    void prepare(Ticket f,double[] rawA,double[] rawB,boolean noA,boolean noB,boolean learning){
        f.epoch=epoch;f.depth=active;f.valid=0;
        var x=f.basis;
        System.arraycopy(rawA,0,x[0],0,CELLS);
        System.arraycopy(rawB,0,x[1],0,CELLS);
        if(noA)Arrays.fill(x[0],0.);if(noB)Arrays.fill(x[1],0.);
        project(x[0]);normalize(x[0]);project(x[1]);residual(x[1],x,1);
        for(int slot=2;slot<active;slot++){
            assemble(x,slot,op[slot],x[slot]);residual(x[slot],x,slot);
        }
        if(learning&&active<D){
            for(int k=0;k<options();k++){
                assemble(x,active,k,f.offer[k]);
                if(residual(f.offer[k],x,active))f.valid|=1<<k;
            }
        }
    }
    void register(Ticket f){
        if(f.epoch!=epoch||f.depth!=active||f.time<0||f.registered>=f.time)
            throw new IllegalStateException("R24_UNISSUED_EXPRESSION");
        f.registered=f.time;f.consumed=false;
        for(int index=f.valid;index!=0;index&=index-1){
            int k=Integer.numberOfTrailingZeros(index);
            f.expected[k]=inner(f.law,f.offer[k]);
            // Score the direction known at ISSUE. Updating a posterior
            // before a delayed receipt must not rewrite this forecast.
            f.prediction[k]=total[k]/(1.+support[k]);
        }
    }
    static double assigned(double[] field,int[] labels){
        double value=0.;
        for(int r=0;r<N;r++)value+=field[r*N+labels[r]-1];
        return value;
    }
    // A centered field with squared norm 100 has variance 100/9
    // under a whole uniform assignment. Cross-fit the signed residual
    // direction against the next observation using squared error.
    // This controls exploration, not a claim of significance.
    double earned(int k){return reward[k];}
    boolean learn(Ticket f,int[] labels,int now,double improvement){
        if(f.epoch!=epoch||f.depth!=active||!Double.isFinite(improvement)||f.time>=now
                ||f.consumed||f.registered<0||f.registered!=f.time)
            throw new IllegalStateException("R24_ASSIGNMENT_GENERATION");
        f.consumed=true;
        if(active>2){
            tail=Math.max(0.,tail-improvement);
            if(tail>StrictMath.log(2.*opened[active-1])){
                active--;dropped++;failedOver++;epoch++;clear();return true;
            }
        }
        if(active==D){saturated++;return false;}
        if(f.valid==0){unavailable++;return false;}
        eligible++;
        int choice=-1;double best=0.;
        for(int index=f.valid;index!=0;index&=index-1){
            int k=Integer.numberOfTrailingZeros(index);
            double residual=(assigned(f.offer[k],labels)-f.expected[k])*StrictMath.sqrt(N-1)/N;
            if(!Double.isFinite(residual))throw new IllegalStateException("R24_ASSIGNMENT_RESIDUAL");
            if(support[k]==0)attempts++;
            double prediction=f.prediction[k];
            reward[k]+=prediction*(2.*residual-prediction);
            squares[k]+=residual*residual;
            total[k]+=residual;
            support[k]++;questions++;
            // A single winning combination cannot open a branch.
            double evidence=reward[k]/(1.+squares[k]);
            if(support[k]>=2*options()&&evidence>best){choice=k;best=evidence;}
        }
        if(choice<0)return false;
        opened[active]=options();op[active++]=choice;
        created++;depth=Math.max(depth,active-2);epoch++;clear();return true;
    }
    static String explain(String law,String code){
        var word=new AllocationWordR24(AllocationPolicyR24.CYCLE.equals(law));
        for(int j=0;j<code.length();j++)word.op[word.active++]=code.charAt(j)-'0';
        return word.expression();
    }
    String expression(){
        String[] words=new String[D];words[0]="A";words[1]="B";
        for(int k=2;k<active;k++){
            int code=op[k];
            if(!cyclic){
                String x=k==2?words[code/2]:words[k-1];
                String y=k==2?words[(code+1)/2]:words[code];
                words[k]="("+x+"·"+y+")";
            }else{
                String a=words[code%2],b=words[1-code%2],c=k==2?b:words[k-1];
                String i,j,l;
                switch(code/2){
                    case 0:i=a;j=b;l=c;break;
                    case 1:i=a;j=c;l=k==2?a:b;break;
                    default:i=c;j=k==2?b:a;l=k==2?a:b;break;
                }
                words[k]="["+i+" "+j+"ᵀ "+l+"]";
            }
        }
        return String.join(" / ",Arrays.copyOf(words,active));
    }
    String code(){
        StringBuilder b=new StringBuilder();
        for(int i=2;i<active;i++)b.append(op[i]);
        return b.toString();
    }
}
