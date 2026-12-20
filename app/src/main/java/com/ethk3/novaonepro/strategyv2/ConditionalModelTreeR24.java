package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import com.ethk3.novaonepro.strategyv2.SymbolicInductionR24.Column;

/** Learn a piecewise score function by partitioning (period,digit) rows.
 * For each partition choose a separate signed one-dimensional Newton
 * step. The search can stop without a split. Conditions, numeric cuts,
 * leaf identities, directions, slopes and topology all depend on TRAIN.
 * This code exports ordinary typed AST, never hidden mutable state. */
final class ConditionalModelTreeR24 {
    static final String VERSION="R24_CONDITIONAL_NEWTON_1";
    static final int BINS=8, STOPS=2, MAX_CONTROLS=STOPS*3+1;
    static final double PRIOR=2;
    private final List<Column> inputs;
    private final int[] targets;
    private final int fit,depth;
    private final long forbidden;
    private final double[][] cuts;
    private final List<Map<String,Object>> audit=new ArrayList<>();
    private int calls;
    static final class Control {
        final String reason;
        final Node reduced;
        Control(String reason,Node reduced){this.reason=reason;this.reduced=reduced;}
    }
    static final class Fit {
        final Column function;
        final List<Control> controls;
        final double cost;
        Fit(Column f,List<Control> controls,double cost){
            function=f;this.controls=controls;this.cost=cost;
        }
    }
    static final class Leaf {
        final int index;
        final double weight,gain;
        Leaf(int j,double g,double h){
            index=j;weight=Math.max(-4,Math.min(4,g/(h+PRIOR)));
            gain=g*weight-.5*(h+PRIOR)*weight*weight;
        }
    }
    static final class Partition {
        int gate=-1;
        double cut,improvement;
        Leaf low,high;
    }
    private final class Model {
        final Leaf signal;
        final String path;
        Partition split;
        Model high,low;
        Model(Leaf signal,String path){this.signal=signal;this.path=path;}
        double score(int k){
            if(split==null)return signal.weight*inputs.get(signal.index).values[k];
            return (inputs.get(split.gate).values[k]>split.cut?high:low).score(k);
        }
        long mask(){
            if(split==null)return inputs.get(signal.index).used;
            return inputs.get(split.gate).used|high.mask()|low.mask();
        }
        int splits(){return split==null?0:1+high.splits()+low.splits();}
        Node program(Model suppress,boolean takeHigh){
            if(this==suppress){
                if(split==null)return constant(0);
                return (takeHigh?high:low).program(null,false);
            }
            if(split==null)return op("mul",constant(signal.weight),inputs.get(signal.index).expression);
            return op("if",inputs.get(split.gate).expression,constant(split.cut),
                    high.program(suppress,takeHigh),low.program(suppress,takeHigh));
        }
        void controls(Model root,List<Control> out){
            if(split==null){
                out.add(new Control("DISABLE_LEAF_"+path,root.program(this,false)));
                return;
            }
            out.add(new Control("REMOVE_SPLIT_KEEP_LOW_"+path,root.program(this,false)));
            out.add(new Control("REMOVE_SPLIT_KEEP_HIGH_"+path,root.program(this,true)));
            high.controls(root,out);low.controls(root,out);
        }
    }
    /** Quantile points are determined without fitting a response or
     * reading a veto outcome. All tied members remain on the same side. */
    private static double[] quantiles(double[] values,int n){
        double[] copy=Arrays.copyOf(values,n);
        Arrays.sort(copy);
        double[] result=new double[BINS-1];int k=0;
        for(int b=1;b<BINS;b++){
            double v=copy[Math.max(0,n*b/BINS-1)];
            if(v<copy[n-1]&&(k==0||v>result[k-1]))result[k++]=v;
        }
        return Arrays.copyOf(result,k);
    }
    ConditionalModelTreeR24(List<Column> cols,int[] y,int fit,int depth,long forbidden){
        inputs=cols;targets=y;this.fit=fit;this.depth=depth;this.forbidden=forbidden;
        cuts=new double[cols.size()][];
        for(int i=0;i<cols.size();i++){
            CooperativeContinuationR26.poll();
            cuts[i]=quantiles(cols.get(i).values,fit*10);
        }
    }

    private Leaf choice(double[] g,double[] h,long used,int available){
        Leaf best=null;
        for(int j=0;j<g.length;j++)if((inputs.get(j).used&used)==0&&h[j]>1e-7
                &&inputs.get(j).expression.depth()<=available){
            Leaf signal=new Leaf(j,g[j],h[j]);
            if(best==null||signal.gain>best.gain)best=signal;
        }
        return best;
    }
    /** Histogram reuse makes the work linear in the number of examples
     * for each (possible gate, possible expert) pair. */
    private Partition partition(Model parent,int[] rows,long used){
        // Charge only the selected path. Each nested condition consumes
        // one level and a weighted leaf consumes one multiplication. A lag
        // difference is already included in the measured input depth.
        int below=depth-(parent.signal==null?1:2);
        int n=inputs.size();Partition best=null;
        double[] allG=new double[n],allH=new double[n];
        for(int j=0;j<n;j++){
            double[] x=inputs.get(j).values;
            for(int k:rows){
                double v=x[k];
                allG[j]+=v*((k%10==targets[k/10]?1:0)-.1);
                allH[j]+=.09*v*v;
            }
        }
        Leaf old=parent.signal!=null?parent.signal:choice(allG,allH,used,depth-1);
        if(old==null)return null;
        double[] lowG=new double[n],lowH=new double[n],highG=new double[n],highH=new double[n];
        double penalty=2*StrictMath.log(n)+StrictMath.log(BINS)+.5*StrictMath.log(fit);
        for(int a=0;a<n;a++){
            CooperativeContinuationR26.poll();
            long unavailable=used|inputs.get(a).used;
            if((inputs.get(a).used&used)!=0||cuts[a].length==0||inputs.get(a).expression.depth()>below)continue;
            int bins=cuts[a].length+1;
            int[] count=new int[bins],events=new int[bins];
            double[][] g=new double[bins][n],h=new double[bins][n];
            int tick=0;
            for(int k:rows){
                if((tick++&255)==0)CooperativeContinuationR26.poll();
                int b=0;
                while(b<cuts[a].length&&inputs.get(a).values[k]>cuts[a][b])b++;
                boolean actual=k%10==targets[k/10];
                count[b]++;if(actual)events[b]++;
                double[] grad=g[b],curve=h[b];
                for(int j=0;j<n;j++){
                    double v=inputs.get(j).values[k];
                    grad[j]+=v*(actual?.9:-.1);curve[j]+=.09*v*v;
                }
            }
            int total=0;for(int hits:events)total+=hits;
            int usedRows=0,observed=0;
            Arrays.fill(lowG,0);Arrays.fill(lowH,0);
            for(int i=0;i<bins-1;i++){
                usedRows+=count[i];observed+=events[i];
                for(int j=0;j<n;j++){
                    lowG[j]+=g[i][j];lowH[j]+=h[i][j];
                    highG[j]=allG[j]-lowG[j];highH[j]=allH[j]-lowH[j];
                }
                if(usedRows<40||rows.length-usedRows<40||observed<12||total-observed<12)continue;
                Leaf lo=choice(lowG,lowH,unavailable,below-1),hi=choice(highG,highH,unavailable,below-1);
                calls++;
                if(lo==null||hi==null||lo.index==hi.index||lo.gain<=0||hi.gain<=0)continue;
                double gain=lo.gain+hi.gain-old.gain-penalty;
                if(gain<=0||best!=null&&gain<=best.improvement)continue;
                best=new Partition();best.gate=a;best.cut=cuts[a][i];best.improvement=gain;
                best.low=lo;best.high=hi;
            }
        }
        return best;
    }

    private void attach(Model root,Partition p){
        root.split=p;
        root.high=new Model(p.high,root.path+"H");root.low=new Model(p.low,root.path+"L");
        Map<String,Object> record=new LinkedHashMap<>();
        record.put("path",root.path);record.put("gate",inputs.get(p.gate).expression.toString());
        record.put("threshold",p.cut);record.put("penalizedScoreGain",p.improvement);
        record.put("high",inputs.get(p.high.index).expression.toString());record.put("low",inputs.get(p.low.index).expression.toString());
        record.put("slope",Arrays.asList(p.high.weight,p.low.weight));audit.add(record);
    }
    private int[] side(Partition p,boolean high){
        int[] rows=new int[fit*10];int n=0;
        double[] x=inputs.get(p.gate).values;
        for(int k=0;k<rows.length;k++)if((x[k]>p.cut)==high)rows[n++]=k;
        return Arrays.copyOf(rows,n);
    }
    int evaluations(){return calls;}
    Fit grow(Map<String,Object> summary){
        summary.put("type",VERSION);summary.put("splits",audit);
        if(depth<4||inputs.size()<3)return null;
        int[] rows=new int[fit*10];for(int i=0;i<rows.length;i++)rows[i]=i;
        Model root=new Model(null,"ROOT");
        Partition split=partition(root,rows,forbidden);
        if(split==null)return null;
        attach(root,split);
        if(depth>=5){
            long used=forbidden|inputs.get(split.gate).used;
            Partition high=partition(root.high,side(split,true),used);
            Partition low=partition(root.low,side(split,false),used);
            if(high!=null&&(low==null||high.improvement>low.improvement))attach(root.high,high);
            else if(low!=null)attach(root.low,low);
        }
        Node executable=root.program(null,false);
        if(executable.size()>BirthGateR27.MAX_NODES||executable.depth()>depth
                ||executable.constants()>BirthGateR27.MAX_CONSTANTS)
            throw new IllegalStateException("R24_TREE_BUDGET");
        double[] values=new double[targets.length*10];
        for(int i=0;i<fit*10;i++)values[i]=root.score(i);
        Column c=new Column(executable,values,root.mask(),false,split.improvement);
        int n=root.splits();
        double cost=(2*n+1)*StrictMath.log(inputs.size())+n*StrictMath.log(BINS)
                +.5*(n+1)*StrictMath.log(fit);
        List<Control> controls=new ArrayList<>();
        root.controls(root,controls);
        summary.put("program",executable.toString());summary.put("cost",cost);
        return new Fit(c,controls,cost);
    }
}
