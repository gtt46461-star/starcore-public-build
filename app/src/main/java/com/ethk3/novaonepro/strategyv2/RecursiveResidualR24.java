package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.ResidualGrowthR24.*;

/**
 * Stagewise program growth on the interior of TRAIN only. At a new stage
 * recompute conditional score residuals against the preceding fitted graph.
 * This is a single proposal, with one real parent. Its intermediate graphs
 * never get births, lineage, votes or independent performance records.
 */
final class RecursiveResidualR24 {
    static final String KEY="conditionalGrowth",VERSION="R24_STAGEWISE_RESIDUAL_1";
    private static final int LIMIT=3;
    private static final String[] OPS={"add","max","min","mul"};
    private static final double CHARGE=StrictMath.log(2.0*PAIRS*SHAPES*OPS.length*LIMIT);
    static long charge(int rows){
        // Two passes (birth and reconstruction). Per pass, every row can
        // participate in at most three residual scans, 16 graph fits per
        // level, plus the frozen graph, its ablations and polarity checks.
        return 2L*rows*(LIMIT*(PAIRS*(SHAPES+1L)+2L*SHAPES*OPS.length*24L)+640);
    }
    static final class Step {
        final int index,sign,operation;
        final Statistic cell;
        final Node model;
        final double loss,scale;
        final double[] values;
        Step(int index,int sign,int op,Statistic cell,Node node,
                SymbolicInductionR24.ScaleFit fit,double[] predictions){
            this.index=index;this.sign=sign;operation=op;this.cell=cell;model=node;
            loss=fit.loss;scale=fit.temperature;values=predictions;
        }
    }
    private final ReplayDatasetR27 data;
    private final int depth,avoid,split;
    private final int[] rows,labels;
    private final double[] seed;
    private final List<Step> path=new ArrayList<>();
    private final List<Map<String,Object>> stages=new ArrayList<>();
    private final Map<String,Object> trace=new LinkedHashMap<>();
    private final Node root;
    private int count,fit,tests;
    RecursiveResidualR24(ReplayDatasetR27 data,PolicySpecR27 parent,int from,int cut,int depth,int avoid){
        this.data=data;this.depth=depth;this.avoid=avoid;
        split=cut-(cut-from)/3;
        root=op("zscore",parent.ast);
        rows=new int[cut-from];labels=new int[cut-from];seed=new double[rows.length*10];
        trace.put("abi",VERSION);trace.put("fitFrom",from);trace.put("checkFrom",split);
        trace.put("checkTo",cut);trace.put("formal",false);
    }
    void add(int t,int target,double[] z){
        if(count>=rows.length||t<(int)trace.get("fitFrom")||t>=(int)trace.get("checkTo")
                ||(count>0&&t<=rows[count-1])||target<0||target>=10)
            throw new IllegalArgumentException("R24_RESIDUAL_ROW_SCOPE");
        // A later report cannot change the fit that preceded this check.
        if(t<split&&!RankRepairR24.known(data,t,split))return;
        rows[count]=t;labels[count]=target;
        System.arraycopy(z,0,seed,count*10,10);
        if(t<split)fit++;
        count++;
    }
    private Step stop(String why){trace.put("result",why);return null;}
    private static void normalize(double[] x,int row,double[] z){
        if(!ReplayEvaluatorR27.standardize(x,row,z))
            throw new IllegalStateException("R24_RESIDUAL_NONFINITE");
    }
    private static double[] scores(double[] x,int n,double tau,int[] y,int from){
        double[] z=new double[10],p=new double[10],loss=new double[2];
        int mid=from+(n-from)/2;
        for(int i=from;i<n;i++){
            if((i&15)==0)CooperativeContinuationR26.poll();
            normalize(x,i,z);
            ReplayEvaluatorR27.softmax(z,tau,null,p);
            loss[i<mid?0:1]-=StrictMath.log(Math.max(1e-12,p[y[i]]));
        }
        return loss;
    }
    private Statistic[] residuals(double[] current,double scale){
        Statistic[] cells=new Statistic[PAIRS*SHAPES];
        for(int k=0;k<cells.length;k++)cells[k]=new Statistic();
        double[] z=new double[10],p=new double[10];
        for(int row=0;row<fit;row++){
            if((row&7)==0)CooperativeContinuationR26.poll();
            normalize(current,row,z);
            ReplayEvaluatorR27.softmax(z,scale,null,p);
            scan(cells,data.draws,rows[row],labels[row],p);
        }
        return cells;
    }

    /** Materialize only shortlisted columns. Shape and addresses are the
     * exact same as expression(index). Invalid history never enters rows. */
    private double[] term(int index,int length){
        int pair=index/SHAPES,shape=index%SHAPES;
        int u=pair/100==2?2:1,v=pair/100==0?2:3;
        double[] values=new double[10*length],z=new double[10];
        for(int i=0;i<length;i++){
            if((i&31)==0)CooperativeContinuationR26.poll();
            int a=data.draws[rows[i]-u][pair/10%10]-1;
            int b=data.draws[rows[i]-v][pair%10]-1;
            int k=10*i;
            if(shape==0){values[k+a]++;values[k+b]--;}
            else if(shape==1){values[k+a]=values[k+b]=1;}
            else if(shape==2){if(a==b)values[k+a]=1;}
            else if(a!=b){values[k+a]=values[k+b]=1;}
            normalize(values,i,z);
            System.arraycopy(z,0,values,k,10);
        }
        return values;
    }
    private static double[] combine(double[] a,double[] b,int sign,int kind){
        double[] out=new double[b.length];
        for(int k=0;k<b.length;k++){
            double y=b[k]*sign;
            if(a==null)out[k]=y;
            else switch(kind){
                case 0:out[k]=a[k]+y;break;
                case 1:out[k]=Math.max(a[k],y);break;
                case 2:out[k]=Math.min(a[k],y);break;
                case 3:out[k]=a[k]*y;break;
                default:throw new AssertionError();
            }
        }
        return out;
    }
    private static Node program(Node base,int index,int sign,int kind){
        Node b=op("zscore",expression(index));
        if(sign<0&&kind==0)return op("sub",base,b);
        return op(OPS[kind],base,sign>0?b:op("neg",b));
    }
    private boolean repeated(int index){
        // A second transform on the very same two coordinates would
        // share a nuisance term with the one it is supposed to correct.
        for(Step step:path)if(step.index/SHAPES==index/SHAPES)return true;
        return false;
    }
    private Step extend(Node base,double[] current,double scale){
        Statistic[] cells=residuals(current,scale);
        Step best=null;
        for(int shape=0;shape<SHAPES;shape++){
            if((avoid&(1<<shape))!=0)continue;
            double strength=0;
            int winner=-1;
            for(int i=shape;i<cells.length;i+=SHAPES){
                double score=cells[i].strength();
                if(score>strength&&!repeated(i)){winner=i;strength=score;}
            }
            if(winner<0)continue;
            double[] feature=term(winner,fit);
            for(int kind=0;kind<OPS.length;kind++)for(int sign=1;sign>=-1;sign-=2){
                CooperativeContinuationR26.poll();
                Node n=program(base,winner,sign,kind);
                if(!BirthGateR27.fitsR24(n,depth))continue;
                double[] next=combine(current,feature,sign,kind);
                SymbolicInductionR24.ScaleFit fitted=SymbolicInductionR24.fitGrid(next,labels,fit);
                tests++;
                if(best==null||fitted.loss<best.loss)
                    best=new Step(winner,sign,kind,cells[winner],n,fitted,next);
            }
        }
        return best;
    }
    private double[] replay(int omit){
        double[] out=omit==-1?null:seed;
        for(int i=0;i<path.size();i++)if(i!=omit){
            Step step=path.get(i);
            out=combine(out,term(step.index,count),step.sign,step.operation);
        }
        return out;
    }
    private double[] control(double[] v){
        // Allow each simpler model to refit its own direction and scale
        // before inspecting a single label from the inner check period.
        var direct=SymbolicInductionR24.fitGrid(v,labels,fit);
        double[] inverse=new double[v.length];
        for(int i=0;i<v.length;i++)inverse[i]=-v[i];
        var flipped=SymbolicInductionR24.fitGrid(inverse,labels,fit);
        return flipped.loss<direct.loss?scores(inverse,count,flipped.temperature,labels,fit):
                scores(v,count,direct.temperature,labels,fit);
    }

    Step grow(Map<String,Object> receipt){
        receipt.put(KEY,trace);
        trace.put("fitRows",fit);trace.put("checkRows",count-fit);trace.put("rounds",stages);
        if(fit<120||count-fit<60||depth<5)return stop("INSUFFICIENT_INTERIOR");
        double[] current=seed;
        Node base=root;
        var initial=SymbolicInductionR24.fitGrid(current,labels,fit);
        double scale=initial.temperature;
        for(int level=0;level<LIMIT;level++){
            if(base.depth()>=depth)break;
            Step best=extend(base,current,scale);
            if(best==null)break;
            double[] before=scores(current,fit,scale,labels,0);
            double[] after=scores(best.values,fit,best.scale,labels,0);
            double a=before[0]-after[0],b=before[1]-after[1];
            Map<String,Object> stage=new LinkedHashMap<>();
            stage.put("level",level+1);stage.put("index",best.index);stage.put("sign",best.sign);
            stage.put("operator",OPS[best.operation]);stage.put("strength",best.cell.strength());
            stage.put("logGain",Arrays.asList(a,b));stage.put("fitScale",best.scale);
            stage.put("penalty",CHARGE);stage.put("graph",best.model.toString());stages.add(stage);
            boolean improves=a>0&&b>0&&a+b>CHARGE;
            stage.put("expanded",improves);
            if(!improves)break;
            path.add(best);
            base=best.model;current=best.values;scale=best.scale;
        }
        trace.put("tested",tests);trace.put("levels",path.size());
        if(path.size()<2)return stop("NO_RECURSIVE_GAIN");

        // Freeze once before the check. A failed branch cannot nominate
        // a runner-up, including a prefix of this fitted graph.
        double[] check=scores(replay(-2),count,scale,labels,fit);
        double[] parent=control(seed);
        double first=parent[0]-check[0],second=parent[1]-check[1];
        double nullGain=(count-fit)*StrictMath.log(10)-check[0]-check[1];
        trace.put("checkParentGain",Arrays.asList(first,second));
        trace.put("checkUniformGain",nullGain);
        List<Double> deletions=new ArrayList<>();
        double worst=Double.POSITIVE_INFINITY;
        for(int omit=-1;omit<path.size();omit++){
            double[] simpler=control(replay(omit));
            double gain=(simpler[0]-check[0])+(simpler[1]-check[1]);
            deletions.add(gain);worst=Math.min(gain,worst);
        }
        trace.put("dropParentThenEachStage",deletions);
        trace.put("weakest",worst);
        if(first<=0||second<=0||nullGain<=CHARGE||first+second<=CHARGE)
            return stop("INNER_CHECK_REVERSAL");
        if(!(worst>0))return stop("REDUNDANT_COMPONENT");
        trace.put("result","FROZEN_FOR_OUTER_PROBE");
        return path.get(path.size()-1);
    }

    /** Verify our optimized columns against the actual interpreter before
     * issuing the proposal. Reuse the scores already owned by the caller. */
    void verify(ScopedScoresR31 compiled){
        double[] v=replay(-2);
        for(int i=0;i<count;i++){
            if((i&15)==0)CooperativeContinuationR26.poll();
            for(int k=0;k<10;k++){
                double actual=compiled.at(10*rows[i]+k),expected=v[10*i+k];
                if(!Double.isFinite(actual)||Math.abs(actual-expected)>1e-10*(1+Math.abs(expected)))
                    throw new IllegalStateException("R24_STAGEWISE_COMPILE_DRIFT");
            }
        }
        trace.put("checkedScores",10*count);
    }
}
