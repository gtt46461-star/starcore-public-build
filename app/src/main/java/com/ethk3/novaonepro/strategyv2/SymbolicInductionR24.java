package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Point-in-time symbolic induction. A column is ten simultaneous answers
 * to the same question. Centering within each row removes scale and any
 * advantage from betting on more numbers. Only the first part of TRAIN
 * may choose coordinates, operators, polarity, depth and temperature.
 * A disjoint tail of TRAIN can veto the single frozen proposal. SELECT,
 * confirmation, future results and chart caches are never inputs here.
 */
final class SymbolicInductionR24 {
    static final String VERSION="R24_SYMBOLIC_INDUCTION_11", OP="R24_INDUCED";
    static final String ISLAND="I09";
    static final int MIN_ROWS=192, MAX_ROWS=384, WIDTH=4, MAX_BASE=25, MAX_TERMS=4;
    static final int WORD_DICTIONARY = MAX_BASE + 2;
    static final int CONTROL_WIDTH=2;
    static boolean hasDescriptor(Object version){
        return VERSION.equals(version)||"R24_SYMBOLIC_INDUCTION_10".equals(version);
    }
    static boolean hasWordSearch(Object version){
        return hasDescriptor(version)||"R24_SYMBOLIC_INDUCTION_9".equals(version);
    }
    static int baseLimit(Object version){return VERSION.equals(version)?MAX_BASE:24;}
    static int wordLimit(Object version){return baseLimit(version)+(hasWordSearch(version)?2:0);}
    static boolean hasOriginalReplay(Object version){
        return hasWordSearch(version)||"R24_SYMBOLIC_INDUCTION_8".equals(version);
    }
    static final long SCRATCH=(2L<<20)+(384L<<10);
    static final String[] JOIN={"add","sub","mul","min","max"};
    static final class Result {
        final Map<String,Object> paper=new LinkedHashMap<>();
        PolicySpecR27 proposal;
        Result(){
            paper.put("version",VERSION);paper.put("scope","TRAIN_ONLY");
            paper.put("design","ROW_CONTRAST_SCORE_MDL_THEN_CHRONOLOGICAL_LOGLOSS_VETO");
            paper.put("formal",false);
        }
        Result stop(String reason){paper.put("result",reason);return this;}
    }
    static long units(EvalContextR27 c,int terms){
        // A conservative ceiling in AST-node rows. One page includes
        // the full causal prefix for the input columns, all pair probes,
        // forward extensions, and a final executable readback.
        long joins=(WORD_DICTIONARY*(WORD_DICTIONARY-1)/2L+(WIDTH+CONTROL_WIDTH)*WORD_DICTIONARY*(terms-2))*JOIN.length;
        long compositions=terms==MAX_TERMS?SubtreeFrontierR24.cost(MAX_ROWS):0;
        return WordInductionR24.cost(MAX_ROWS)+compositions+c.split.trainTo*(WORD_DICTIONARY*2L+BirthGateR27.MAX_NODES*(ConditionalModelTreeR24.MAX_CONTROLS+2L))
                +MAX_ROWS*(joins+WORD_DICTIONARY+256+3L*WORD_DICTIONARY*WORD_DICTIONARY
                        +20L*(3+2*ConditionalModelTreeR24.MAX_CONTROLS)+8L*(WORD_DICTIONARY+CONTROL_WIDTH*(terms-1)+1));
    }
    static long laneUnits(EvalContextR27 c,int terms,int offset){
        return units(c,terms)+(offset==0?0:3L*c.split.trainTo*WORD_DICTIONARY+2L*c.split.trainTo*RegimeSwitchR24.WORK_PER_ROW)
                +(offset==7?FitRegimesR24.charge(MAX_ROWS,WIDTH,terms):0L);
    }
    static int[] sample(EvalContextR27 c){
        int[] row=new int[MAX_ROWS];int n=0;
        for(int i=c.split.trainTo-1;i>=c.split.trainFrom&&n<MAX_ROWS;i--){
            if((i&63)==0)CooperativeContinuationR26.poll();
            if(c.data.causal.label(i)&&!c.data.causal.placeholder(i)&&c.data.causal.consecutive(i,32))
                row[MAX_ROWS-1-n++]=i;
        }
        return Arrays.copyOfRange(row,MAX_ROWS-n,MAX_ROWS);
    }
    static final class Column {
        final Node expression;
        final double[] values;
        final long used;
        final int count;
        final boolean inverted;
        final double score;
        Column(Node expression,double[] values,long used,boolean inverted,double score){
            this.expression=expression;this.values=values;this.used=used;this.inverted=inverted;
            this.score=score;count=Long.bitCount(used);
        }
        Node oriented(){return inverted?op("neg",expression):expression;}
    }
    /**
     * Learn a small positional transition matrix **from the fit rows**.
     * The input for a target is chosen by deviation from the permutation
     * null, with both depleted and enriched coordinates represented.
     */
    static final class Channels {
        final int[][] counts=new int[3][10];
        int informative(int lag,boolean depleted){
            int best=0;
            for(int j=1;j<10;j++)
                if(depleted?counts[lag-1][j]<counts[lag-1][best]:counts[lag-1][j]>counts[lag-1][best])
                    best=j;
            return best+1;
        }
        Channels(EvalContextR27 c,int[] times,int fit,int position){
            for(int i=0;i<fit;i++){
                int t=times[i];int y=c.labels[t][position-1];
                for(int l=1;l<=3;l++)for(int p=0;p<10;p++)
                    if(c.data.draws[t-l][p]==y)counts[l-1][p]++;
            }
        }
    }

    static PolicySpecR27 executable(Node n,int target,int generation,long serial,String reason){
        return new PolicySpecR27(n,target,PolicySpecR27.Rule.MARGIN,.04,0,1,true,0,0,
                IdeaFamilyR27.meta(ISLAND,OP,generation,serial,reason));
    }
    private final EvalContextR27 ctx;
    private final int[] row,y;
    private final int fit,target,generation,limit,terms;
    private final long serial;
    private final Result result;
    private final Map<String,Object> paper;
    private final List<Column> bases=new ArrayList<>();
    private final double[] work;
    private final List<Column> layer=new ArrayList<>(),descriptors=new ArrayList<>();
    private final DescriptorChallengeR24 comparison=new DescriptorChallengeR24();
    private int relationMask;
    private boolean related(long used){return (used&relationMask)!=0;}
    private void compare(Column c){
        // The grid reads the first FIT rows only. Neither the chosen program
        // nor the descriptor may be replaced after the embargo is lifted.
        double[] values=oriented(c);
        ScaleFit calibrated=fitGrid(values,y,fit);
        comparison.consider(c.oriented(),calibrated.loss,calibrated.temperature);
    }
    private final SubtreeFrontierR24 branches;
    private ConditionalModelTreeR24.Fit tree;
    private int tested;
    private final Set<String> discouraged;
    private final List<Map<String,Object>> path=new ArrayList<>();
    private SymbolicInductionR24(EvalContextR27 c,int[] rows,int t,int gen,long cursor,
                                 int termLimit,int depth,Set<String> blocked,Result r){
        ctx=c;row=rows;target=t;generation=gen;serial=cursor;discouraged=blocked;
        terms=termLimit;limit=Math.min(BirthGateR27.MAX_DEPTH,depth);
        branches=terms==MAX_TERMS&&limit>=4?new SubtreeFrontierR24():null;
        result=r;paper=r.paper;
        fit=rows.length*2/3;y=new int[rows.length];work=new double[rows.length*10];
        for(int i=0;i<rows.length;i++)y[i]=c.labels[row[i]][target-1]-1;
        paper.put("target",target);paper.put("cursor",serial);paper.put("generation",generation);
        paper.put("trainRows",row.length);paper.put("fitRows",fit);
        paper.put("fitStart",c.data.ordinals[row[0]]);paper.put("fitEnd",c.data.ordinals[row[fit-1]]);
        paper.put("vetoStart",c.data.ordinals[row[fit]]);paper.put("vetoEnd",c.data.ordinals[row[row.length-1]]);
        paper.put("rowsDigest",StatsR27.sha256(JsonR27.write(row)));
        paper.put("maxInputs",terms);paper.put("maxDepth",limit);
    }
    static Result infer(EvalContextR27 c,int target,int generation,long serial,int terms,
                        int depth,Set<String> discouraged,CreationBudgetR31 budget){
        return infer(c,target,generation,serial,terms,depth,discouraged,budget,0,0);
    }
    static Result infer(EvalContextR27 c,int target,int generation,long serial,int terms,
                        int depth,Set<String> discouraged,CreationBudgetR31 budget,int excludedLag,int preferredLag){
        return infer(c,target,generation,serial,terms,depth,discouraged,budget,excludedLag,preferredLag,0);
    }
    static Result infer(EvalContextR27 c,int target,int generation,long serial,int terms,
                        int depth,Set<String> discouraged,CreationBudgetR31 budget,int excludedLag,int preferredLag,int offset){
        if(offset!=0&&offset!=3&&offset!=7)throw new IllegalArgumentException("R24_UNKNOWN_INDUCTION_CHANNEL");
        if(preferredLag<0||preferredLag>3||preferredLag>0&&preferredLag==excludedLag)
            throw new IllegalArgumentException("R24_REPAIR_LAG");
        if(excludedLag<0||excludedLag>3)throw new IllegalArgumentException("R24_INDUCTION_LAG");
        if(!pos(target)||terms<2||terms>MAX_TERMS||serial<0||depth<1)
            throw new IllegalArgumentException("R24_INDUCTION_INPUT");
        Result r=new Result();
        // Keep the original levels-only search intact. A new input must
        // compete in the innovation lanes, not displace this control beam.
        if(offset==0)r.paper.put("version","R24_SYMBOLIC_INDUCTION_10");
        if(c.labels!=c.data.draws||c.split.trainTo>c.split.selectFrom)
            return r.stop("NOT_OBSERVED_TRAINING");
        if(c.split.trainSize()<MIN_ROWS||c.split.selectSize()<200)return r.stop("SHORT_SPLIT");
        long units=laneUnits(c,terms,offset);
        r.paper.put("fitProfile",offset==0?"LEVELS":offset==3?"LEVEL_OR_INNOVATION":"ROBUST_INNOVATION");
        if(offset==7)r.paper.put("fitControl",FitRegimesR24.VERSION);
        r.paper.put("requestedCost",units);
        if(units>budget.sliceCostUnits||units>budget.generationCostUnits-budget.spentThisGeneration())
            return r.stop("INSUFFICIENT_BUDGET");
        MemoryBudgetR31.Admission admission=c.cache.memoryBudgetR31().tryAcquire(
                "R24_SYMBOLIC_TRAIN",MemoryBudgetR31.Kind.RESEARCH,SCRATCH,()->Thread.currentThread().isInterrupted());
        if(!admission.acquired())throw new MemoryBudgetR31.CapacityWait(admission.reason);
        try(MemoryBudgetR31.Lease ignored=admission.lease){
            int[] sample=sample(c);
            if(sample.length<MIN_ROWS)return r.stop("INSUFFICIENT_CAUSAL_HISTORY");
            if(!budget.reserveComparisonR24(ISLAND,units))return r.stop("INSUFFICIENT_BUDGET");
            r.paper.put("reservedCost",units);
            SymbolicInductionR24 solver=new SymbolicInductionR24(c,sample,target,generation,serial,terms,depth,discouraged,r);
            solver.excludedLag=excludedLag;solver.preferredLag=preferredLag;solver.offset=offset;
            return solver.search();
        }
    }
    private int excludedLag,preferredLag,offset;
    private final List<Object> channelAudit=new ArrayList<>();
    // Compare on the fitting observations only. An impulse concentrated in one
    // half cannot win the robust criterion. Every change operator is emitted
    // into the executable AST and is present again during replay and live use.
    private double support(Column col){
        if(col==null)return Double.NEGATIVE_INFINITY;
        if(offset==3)return col.score;
        double first=0,second=0;
        for(int i=0;i<fit;i++){
            double value=col.values[10*i+y[i]];
            if(i<fit/2)first+=value;else second+=value;
        }
        if(first*second<=0)return 0;
        double floor=Math.min(Math.abs(first),Math.abs(second));
        return floor*floor/(fit+16.);
    }
    private void atoms(){
        Channels a=new Channels(ctx,row,fit,target);
        paper.put("lagPositionCounts",Arrays.asList(a.counts));
        double best=-1;int base=1;
        List<Double> divergence=new ArrayList<>();
        for(int lag=1;lag<=3;lag++){
            double gain=0;
            for(int count:a.counts[lag-1])if(count>0)gain+=count*StrictMath.log(count*10.0/fit);
            divergence.add(gain);
            if(gain>best&&lag!=excludedLag){best=gain;base=lag;}
        }
        paper.put("unassistedLag",base);
        if(preferredLag!=0)base=preferredLag;
        int source=a.informative(base,false);
        paper.put("deviationFromUniformNats",divergence);
        paper.put("excludedLag",excludedLag);paper.put("primaryLag",base);
        List<Node> leaves=new ArrayList<>();
        for(int p=1;p<=10;p++)leaves.add(leaf("cross",p,base));
        for(int lag=1;lag<=3;lag++)if(lag!=base)for(boolean depleted:new boolean[]{false,true})
            leaves.add(leaf("cross",a.informative(lag,depleted),lag));
        // Pure frequency and coarse classes are controls, not discoverable
        // families. Fit the dictionary on causal relational signals.
        leaves.add(leaf("trans2"));leaves.add(leaf("gap",target));
        leaves.add(leaf(TemporalMatrixR24.MATCH,source));leaves.add(leaf(TemporalMatrixR24.PATH,source));
        paper.put("slotEvidenceSpans",Arrays.asList(32,128,512));
        paper.put("anchorSlot",source);
        leaves.add(leaf("crosscond",source));leaves.add(leaf("trans1"));
        for(String law:PermutationSearchR24.LAWS)leaves.add(leaf(law,source));
        // One relational input. Its time scales are never individual births.
        // Both source and lag come from the current training prefix.
        if(offset!=0){
            leaves.add(leaf(RegimeSwitchR24.OP,source));
            paper.put("transportKernel",RegimeSwitchR24.ABI);
        }
        if(leaves.size()>MAX_BASE)throw new IllegalStateException("R24_INDUCTION_COLUMN_CAP");
        // Keep all original inputs. The additional two places are earned
        // from an independent inner split. The anchor is the target itself,
        // never a slot selected with labels of the inner check interval.
        leaves.addAll(WordInductionR24.discover(ctx.data,row,fit,target,target,paper,offset,excludedLag));
        if(leaves.size()>WORD_DICTIONARY)throw new IllegalStateException("R24_WORD_COLUMN_CAP");
        Set<String> unique=new LinkedHashSet<>();
        List<String> names=new ArrayList<>();
        for(Node raw:leaves){
            CooperativeContinuationR26.poll();
            Node standardized=op("zscore",raw);
            if(!unique.add(raw.toString()))continue;
            PolicySpecR27 s=executable(standardized,target,generation,serial,"原子按行对照");
            if(!PolicyContractR30.violations(s).isEmpty())throw new IllegalStateException("R24_ATOM_CONTRACT");
            boolean pair=offset!=0&&limit>=3&&PermutationLearnerR24.scoped(raw.op);
            RegimeSwitchR24.Audit audit=pair&&RegimeSwitchR24.OP.equals(raw.op)?new RegimeSwitchR24.Audit():null;
            double[][] pairFit=pair?fitChannels(ctx,raw,target,row,fit,work.length,audit):null;
            if(audit!=null)paper.put(RegimeReadbackR24.KEY,RegimeReadbackR24.snapshot(audit,target,source,row[fit-1]+1));
            double[] x=pair?pairFit[0]:read(s,true);
            if(x==null)continue;
            long mask=1L<<bases.size();
            Column variable=screen(standardized,x,mask);
            if(offset!=0&&limit>=3&&!PermutationWordR24.supports(raw.op)){
                Node delta=op("zscore",op("lagdiff",raw));
                PolicySpecR27 spec=executable(delta,target,generation,serial,"同一量的时间变化");
                if(!PolicyContractR30.violations(spec).isEmpty())throw new IllegalStateException("R24_DELTA_CONTRACT");
                double[] other=pair?pairFit[1]:read(spec,true);
                Column change=other==null?null:screen(delta,other,mask);
                double levelEvidence=support(variable),changeEvidence=support(change);
                boolean use=change!=null&&changeEvidence>Math.max(0,levelEvidence)+StrictMath.log(2.);
                channelAudit.add(Arrays.asList(raw.toString(),variable==null?null:levelEvidence,
                        change==null?null:changeEvidence,use?"DIFFERENCE":"LEVEL"));
                if(use)variable=change;
            }
            if(variable!=null){
                if(FormulaMechanismR24.hasRelation(variable.expression))relationMask|=1<<bases.size();
                else compare(variable);
                names.add(variable.expression.kids[0].toString());bases.add(variable);
            }
        }
        if(!channelAudit.isEmpty())paper.put("fitInnovations",channelAudit);
        paper.put("atoms",names);
    }
    // A level and its first difference must see the same causal fit stream.
    // Borrow one scoped prediction prefix. Never keep it for a later label
    // permutation, holdout interval, or optimizer, even if the AST is equal.
    static double[][] fitChannels(EvalContextR27 ctx,Node raw,int target,int[] row,int fit,int length){
        return fitChannels(ctx,raw,target,row,fit,length,null);
    }
    private static double[][] fitChannels(EvalContextR27 ctx,Node raw,int target,int[] row,int fit,int length,
                                          RegimeSwitchR24.Audit audit){
        if(!PermutationLearnerR24.scoped(raw.op)||fit<=0||fit>row.length||fit*10>length
                ||row[fit-1]>=ctx.split.trainTo)throw new IllegalArgumentException("R24_FIT_CHANNEL_SHAPE");
        if(row[0]<0)throw new IllegalArgumentException("R24_FIT_CHANNEL_ORDER");
        for(int i=1;i<fit;i++)if(row[i]<=row[i-1])throw new IllegalArgumentException("R24_FIT_CHANNEL_ORDER");
        double[][] out={new double[length],new double[length]};
        double[] x=new double[10],before=new double[10],change=new double[10];
        try(ScopedScoresR31 scores=audit==null?PolicyAstR27.evalLabeledR24(raw,ctx.cache,target,ctx.labels,row[fit-1]+1)
                :PolicyAstR27.transportColumn(ctx,target,raw.ints[0],row[fit-1]+1,audit)){
            for(int i=0;i<fit;i++){
                if((i&31)==0)CooperativeContinuationR26.poll();
                int t=row[i];
                scores.copyRow(t,x);
                for(double value:x)if(!Double.isFinite(value))return new double[2][];
                PolicyAstR27.zScoreRowR24(x,out[0],i*10);
                if(out[1]==null)continue;
                if(t==0||!ctx.data.consecutive(t,1)){out[1]=null;continue;}
                scores.copyRow(t-1,before);
                boolean known=true;
                for(int j=0;j<10;j++){
                    change[j]=x[j]-before[j];
                    known&=Double.isFinite(change[j]);
                }
                if(!known)out[1]=null;
                else PolicyAstR27.zScoreRowR24(change,out[1],i*10);
            }
        }
        return out;
    }
    private double[] read(PolicySpecR27 s){return read(s,false);}
    private double[] read(PolicySpecR27 s,boolean fitOnly){
        double[] x=new double[work.length];
        int n=fitOnly?fit:row.length;
        try(ScopedScoresR31 scores=ctx.borrowScoresR24(s,row[n-1]+1)){
            for(int i=0;i<n;i++){
                if((i&63)==0)CooperativeContinuationR26.poll();
                for(int j=0;j<10;j++){
                    double v=scores.at(row[i]*10+j);
                    if(!Double.isFinite(v))return null;
                    x[10*i+j]=v;
                }
            }
        }
        return x;
    }

    /**
     * Gradient and curvature of multinomial log likelihood at the uniform
     * model, in the direction of a candidate column. A flat row carries
     * no information. The ridge and description penalty are search costs,
     * never a p-value, and never evidence of a realized gain.
     */
    private Column screen(Node n,double[] values,long mask){
        return screen(n,values,mask,-1);
    }
    private Column screen(Node n,double[] values,long mask,int kind){
        double g=0,v=0,first=0;
        int early=0;
        for(int i=0;i<fit;i++){
            int k=10*i;
            double m=0,s=0;
            for(int j=0;j<10;j++)m+=values[k+j];
            m/=10;
            for(int j=0;j<10;j++){double diff=values[k+j]-m;s+=diff*diff;}
            double sd=Math.sqrt(s/10);
            if(!Double.isFinite(sd))return null;
            if(sd<1e-12)continue;
            v++;g+=(values[k+y[i]]-m)/sd;
            if(i<fit/2){first=g;early=(int)v;}
        }
        tested++;
        if(v<fit/4.0)return null;
        int count=Long.bitCount(mask);
        double strength=g*g/(2*(v+8));
        double cost=count*StrictMath.log(baseLimit(paper.get("version")))+(count-1)*StrictMath.log(2*JOIN.length);
        double score=strength-cost-WordInductionR24.charge(n)-(count==4?SubtreeFrontierR24.extra(n):0);
        boolean keep=branches!=null&&kind>=0&&count==2;
        List<Column> kept=related(mask)?layer:descriptors;
        int cap=related(mask)?WIDTH:CONTROL_WIDTH;
        boolean pruned=values==work&&kept.size()>=cap&&kept.get(cap-1).score>=score;
        if(!keep&&pruned)return null;
        if(n.depth()+(g<0?1:0)>limit||n.size()+(g<0?1:0)>BirthGateR27.MAX_NODES)return null;
        Column result=new Column(n,values,mask,g<0,score);
        if(keep)branches.consider(kind,result,fit,first,g-first,early,(int)v-early);
        return pruned?null:result;
    }

    private void join(Column left,Column right,int kind){
        double[] a=left.values,b=right.values;
        // The veto rows do not participate in structure search. They are
        // evaluated again only from the frozen executable and its controls.
        int end=fit*10;
        switch(kind){
            case 0:for(int p=0;p<end;p++)work[p]=a[p]+b[p];break;
            case 1:for(int p=0;p<end;p++)work[p]=a[p]-b[p];break;
            case 2:for(int p=0;p<end;p++)work[p]=a[p]*b[p];break;
            case 3:for(int p=0;p<end;p++)work[p]=Math.min(a[p],b[p]);break;
            case 4:for(int p=0;p<end;p++)work[p]=Math.max(a[p],b[p]);break;
            default:throw new AssertionError();
        }
        Column c=screen(op(JOIN[kind],left.expression,right.expression),work,left.used|right.used,kind);
        if(c==null)return;
        List<Column> kept=related(c.used)?layer:descriptors;
        int cap=related(c.used)?WIDTH:CONTROL_WIDTH;
        for(Column other:kept)if(c.used==other.used&&Math.abs(c.score-other.score)<1e-10)return;
        int rank=0;
        while(rank<kept.size()&&kept.get(rank).score>=c.score)rank++;
        double[] retained=kept.size()==cap?kept.remove(cap-1).values:new double[work.length];
        System.arraycopy(work,0,retained,0,end);
        kept.add(rank,new Column(c.expression,retained,c.used,c.inverted,c.score));
    }
    private void extend(List<Column> prior,int size){
        layer.clear();descriptors.clear();
        for(int i=0;i<prior.size();i++){
            Column left=prior.get(i);
            for(int j=size==2?i+1:0;j<bases.size();j++){
                Column right=bases.get(j);
                if((left.used&right.used)!=0)continue;
                CooperativeContinuationR26.poll();
                for(int kind=0;kind<JOIN.length;kind++)join(left,right,kind);
            }
        }
    }
    private double loss(double[] z,double tau,int from,int to){
        double[] standardized=new double[10],p=new double[10];double total=0;
        for(int i=from;i<to;i++){
            if((i&31)==0)CooperativeContinuationR26.poll();
            if(!ReplayEvaluatorR27.standardize(z,i,standardized))throw new IllegalStateException("R24_SIGNAL_NONFINITE");
            ReplayEvaluatorR27.softmax(standardized,tau,null,p);
            total-=StrictMath.log(Math.max(1e-12,p[y[i]]));
        }
        return total;
    }
    static final class ScaleFit {
        final double temperature,loss;
        ScaleFit(double tau,double value){temperature=tau;loss=value;}
    }
    /** Standardize a fit row once, then compute the entire production grid.
     * Every candidate still sums in increasing time order. The first minimum
     * wins ties exactly as in the column-by-column evaluator. */
    static ScaleFit fitGrid(double[] x,int[] labels,int fit){
        double[] grid=ReplayEvaluatorR27.TEMPERATURES;
        double[] totals=new double[grid.length],standardized=new double[10],p=new double[10];
        for(int row=0;row<fit;row++){
            if((row&15)==0)CooperativeContinuationR26.poll();
            if(!ReplayEvaluatorR27.standardize(x,row,standardized))throw new IllegalStateException("R24_SIGNAL_NONFINITE");
            for(int k=0;k<grid.length;k++){
                ReplayEvaluatorR27.softmax(standardized,grid[k],null,p);
                totals[k]-=StrictMath.log(Math.max(1e-12,p[labels[row]]));
            }
        }
        int best=0;
        for(int k=1;k<totals.length;k++)if(totals[k]<totals[best])best=k;
        return new ScaleFit(grid[best],totals[best]);
    }
    private double admittedTemperature(double[] x){
        return admittedTemperature(x,fitGrid(x,y,fit).temperature);
    }
    private double admittedTemperature(double[] x,double best){
        if(margin(x,best)<=BirthGateR27.MAX_THRESHOLD_R24)return best;
        // Sum of the largest three softmax probabilities is monotone
        // in this nonnegative logit multiplier. So is its order statistic.
        // Find the closest admissible calibration on FIT alone. Never clip
        // the learned rejection cut or choose a scale from test outcomes.
        double lo=.05,hi=best;
        if(margin(x,lo)>BirthGateR27.MAX_THRESHOLD_R24)
            throw new IllegalStateException("R24_NO_ADMISSIBLE_READOUT");
        for(int i=0;i<18;i++){
            double mid=(lo+hi)/2;
            if(margin(x,mid)<=BirthGateR27.MAX_THRESHOLD_R24)lo=mid;
            else hi=mid;
        }
        return lo;
    }
    private PolicySpecR27 make(Node n){
        return executable(n,target,generation,serial,"由训练历史逐层推导，按行对比目标号码与其余九个号码，留段检验并逐个去除输入");
    }
    private static double[] oriented(Column c){
        if(!c.inverted)return c.values;
        double[] out=c.values.clone();
        for(int i=0;i<out.length;i++)out[i]=-out[i];
        return out;
    }
    /** Shape ignores coordinates, windows, coefficient values and direction.
     * Equivalent additive rearrangements share an idea. Strategy identity
     * still binds all actual source slots, signs, and executable semantics. */
    static String idea(Node n){
        if(n.leaf())return n.op;
        if(n.op.equals("if")){
            String a=idea(n.kids[2]),b=idea(n.kids[3]);
            return "split("+idea(n.kids[0])+","+(a.compareTo(b)<=0?a+","+b:b+","+a)+")";
        }
        if(n.op.equals("mul")&&n.kids[0].op.equals("c"))return idea(n.kids[1]);
        if(n.op.equals("neg")||n.op.equals("zscore"))return idea(n.kids[0]);
        List<String> children=new ArrayList<>();
        collect(n,operator(n),children);
        Collections.sort(children);
        return operator(n)+"("+String.join(",",children)+")";
    }
    private static String operator(Node n){
        switch(n.op){
            case "sub":case "add":return "contrast";
            case "min":case "max":return "envelope";
            case "mul":return "interaction";
            default:return n.op;
        }
    }
    private static void collect(Node n,String root,List<String> list){
        for(Node k:n.kids)if(!k.leaf()&&operator(k).equals(root))collect(k,root,list);else list.add(idea(k));
    }
    // The quadratic score is a cheap screen, unreliable for strong
    // interactions. Rerank the shortlist with the production softmax.
    private double evidence(Column c){
        double[] x=oriented(c);
        double cost=c.count*StrictMath.log(baseLimit(paper.get("version")))+(c.count-1)*StrictMath.log(2*JOIN.length);
        if(tree!=null&&tree.function==c)cost=tree.cost;
        else cost+=SubtreeFrontierR24.extra(c.expression);
        return fit*StrictMath.log(10)-fitGrid(x,y,fit).loss-cost-WordInductionR24.charge(c.expression);
    }
    private double pooledBest=Double.NEGATIVE_INFINITY;
    private String pooledExpression;
    private final IdentityHashMap<Column,FitRegimesR24> regimes=new IdentityHashMap<>();
    private double priority(Column c){
        double penalty=discouraged.contains(idea(c.expression))?StrictMath.log(2*baseLimit(paper.get("version"))):0;
        double pooled=evidence(c)-penalty;
        if(offset!=7)return pooled;
        if(pooled>pooledBest){
            pooledBest=pooled;
            pooledExpression=c.oriented().toString();
        }
        FitRegimesR24 study=regimes.get(c);
        if(study==null){
            study=new FitRegimesR24(oriented(c),y,fit);
            regimes.put(c,study);
        }
        return pooled-study.penalty;
    }

    static Node drop(Node n,Node deleted){
        if(n==deleted)return null;
        if(n.kids.length==0||n.op.equals("zscore"))return n;
        if(n.kids.length!=2)throw new IllegalStateException("R24_UNKNOWN_TERM");
        Node a=drop(n.kids[0],deleted),b=drop(n.kids[1],deleted);
        return a==null?b:b==null?a:op(n.op,a,b);
    }
    // Calibrate a refusal margin once, without SELECT evidence or
    // retrospective retuning. Never reduce the original .04 research
    // floor. Equal scores on the cut stay out together. Insufficient
    // variation can legitimately leave a formula with no actions.
    private double margin(double[] x,double tau){
        double[] delta=new double[fit],z=new double[10],p=new double[10];
        int[] order=new int[10];
        for(int i=0;i<fit;i++){
            if((i&31)==0)CooperativeContinuationR26.poll();
            if(!ReplayEvaluatorR27.standardize(x,i,z))throw new IllegalStateException("R24_SELECTOR_ROW");
            ReplayEvaluatorR27.softmax(z,tau,null,p);ReplayEvaluatorR27.top3(p,order);
            delta[i]=p[order[0]]+p[order[1]]+p[order[2]]-StatsR27.BASE;
        }
        Arrays.sort(delta);
        double cut=delta[fit-1-(int)Math.floor(.30*fit)];
        return Math.min(.70,Math.max(.04,Math.nextUp(cut)));
    }
    static PolicySpecR27 calibrated(PolicySpecR27 raw,double tau,double cut){
        if(!Double.isFinite(cut)||cut<.04||cut>.70||!Double.isFinite(tau)||tau<.05||tau>20)
            throw new IllegalArgumentException("R24_INDUCED_CALIBRATION");
        return new PolicySpecR27(raw.ast,raw.position,PolicySpecR27.Rule.MARGIN,cut,0,tau,false,0,0,raw.meta);
    }
    static PolicySpecR27 calibrated(PolicySpecR27 raw,Map<String,Object> record){
        if(!record.containsKey("margin"))return raw; // older, already pinned raw proposal
        return calibrated(raw,JsonR27.num(record.get("fitTemperature")),JsonR27.num(record.get("margin")));
    }
    private Result challenge(Column leader){
        Node learned=leader.oriented();
        PolicySpecR27 p=make(learned);
        if(!PolicyContractR30.violations(p).isEmpty())throw new IllegalStateException("R24_INDUCTION_CONTRACT");
        paper.put("expression",learned.toString());paper.put("idea",idea(learned));
        paper.put("gradientScore",leader.score);paper.put("objective",evidence(leader));paper.put("priority",priority(leader));
        // Re-read the executable representation before exposing the veto
        // period. No alternate winner may be selected after this point.
        PolicySpecR27 baseline=make(comparison.chosen);
        if(!PolicyContractR30.violations(baseline).isEmpty())throw new IllegalStateException("R24_DESCRIPTOR_CONTRACT");
        double[] reference=read(baseline);
        if(reference==null)return result.stop("UNAVAILABLE_DESCRIPTOR_REFERENCE");
        ScaleFit refFit=fitGrid(reference,y,fit);
        comparison.confirm(refFit.loss,refFit.temperature);
        double refTau=admittedTemperature(reference,refFit.temperature);
        double refMargin=margin(reference,refTau);
        double[] x=read(p);
        if(x==null)return result.stop("UNAVAILABLE_FROZEN_INPUTS");
        double[] expected=oriented(leader);
        for(int k=0;k<fit*10;k++)
            if(Math.abs(x[k]-expected[k])>1e-10*(1+Math.abs(x[k])))
                throw new IllegalStateException("R24_INDUCTION_COMPILE_DRIFT");
        ScaleFit scales=fitGrid(x,y,fit);
        double tau=admittedTemperature(x,scales.temperature),cut=margin(x,tau);
        paper.put("unconstrainedTemperature",scales.temperature);
        paper.put("selectorCeiling",BirthGateR27.MAX_THRESHOLD_R24);
        p=calibrated(p,tau,cut);
        paper.put("margin",cut);paper.put("policy",p.policyHash());
        paper.put("structure",FormulaIdentityR341.structure(p));
        int n=row.length-fit,mid=fit+n/2;
        double uniform=StrictMath.log(10);
        double a=(mid-fit)*uniform-loss(x,tau,fit,mid);
        double b=(row.length-mid)*uniform-loss(x,tau,mid,row.length);
        double dev=loss(x,tau,fit,row.length);
        paper.put("fitTemperature",tau);paper.put("vetoLogLoss",dev/n);
        paper.put("vetoGainNats",Arrays.asList(a,b));paper.put("vetoFullRows",n);
        boolean cleared=comparison.measure(refTau,refMargin,loss(reference,refTau,fit,mid),
                loss(reference,refTau,mid,row.length),n,a,b);
        List<Map<String,Object>> removals=new ArrayList<>();
        double weakest=Double.POSITIVE_INFINITY;
        List<ConditionalModelTreeR24.Control> probes=new ArrayList<>();
        if(SubtreeFrontierR24.shape(leader.expression)){
            // Test each original branch alone, in addition to each leaf omission.
            // The development replay receives the same six calibrated controls.
            probes.add(new ConditionalModelTreeR24.Control("DROP_RIGHT",leader.expression.kids[0]));
            probes.add(new ConditionalModelTreeR24.Control("DROP_LEFT",leader.expression.kids[1]));
        }
        if(tree!=null&&leader==tree.function)probes.addAll(tree.controls);
        else for(int i=0;i<bases.size();i++)if((leader.used&(1L<<i))!=0){
            Column base=bases.get(i);
            probes.add(new ConditionalModelTreeR24.Control(base.expression.toString(),drop(leader.expression,base.expression)));
        }
        for(ConditionalModelTreeR24.Control control:probes){
            CooperativeContinuationR26.poll();
            Node reduced=control.reduced;
            if(reduced==null)throw new IllegalStateException("R24_EMPTY_ABLATION");
            PolicySpecR27 ablation=make(reduced);
            double[] r=read(ablation);
            if(r==null)return result.stop("UNAVAILABLE_ABLATION");
            // Give the ablation the same fit-only re-estimation of polarity
            // and temperature. Never choose its sign on the veto labels.
            double positive=admittedTemperature(r),posLoss=loss(r,positive,0,fit);
            for(int k=0;k<r.length;k++)r[k]=-r[k];
            double negative=admittedTemperature(r);
            boolean negate=loss(r,negative,0,fit)<posLoss;
            if(!negate)for(int k=0;k<r.length;k++)r[k]=-r[k];
            double use=negate?negative:positive;
            double advantage=loss(r,use,fit,row.length)-dev;
            weakest=Math.min(weakest,advantage);
            Map<String,Object> test=new LinkedHashMap<>();
            test.put("removed",control.reason);
            test.put("remaining",(negate?op("neg",reduced):reduced).toString());
            test.put("fitTemperature",use);test.put("margin",margin(r,use));
            test.put("fullGainNats",advantage);test.put("n",n);
            removals.add(test);
        }
        paper.put("leaveOneOut",removals);paper.put("weakestGainNats",weakest);
        if(a<=0||b<=0)return result.stop("CHRONOLOGICAL_REVERSAL");
        if(a+b<StrictMath.log(1.0+tested))return result.stop("WEAK_INTERNAL_GAIN");
        if(weakest<=0)return result.stop("REDUNDANT_TERM");
        // Preserve the original scientific birth experiment. Promotion to
        // the live population also requires the cohort comparison, even
        // when this individual program passes every internal ablation.
        paper.put("referenceVeto",!cleared);
        FormulaMechanismR24 relation=new FormulaMechanismR24(p);
        relation.describe(paper);
        if(!relation.substantive)return result.stop("DESCRIPTORS_ARE_CONTROLS");
        result.proposal=p;
        return result.stop("SEND_TO_BIRTH_GATE");
    }
    private Result search(){
        atoms();
        if(bases.size()<2)return result.stop("NO_CONTRAST");
        List<Column> frontier=bases;
        Column leader=null;double top=Double.NEGATIVE_INFINITY;
        for(int size=2;size<=terms;size++){
            extend(frontier,size);
            if(size==4&&branches!=null)branches.expand(this::join);
            if(layer.isEmpty()&&descriptors.isEmpty())break;
            frontier=new ArrayList<>(layer);
            // Descriptor branches remain available for a later relational
            // join but never consume a relational beam position.
            frontier.addAll(descriptors);
            for(Column reference:descriptors)compare(reference);
            for(Column c:layer){
                double score=priority(c);
                if(score>top){top=score;leader=c;}
            }
            Map<String,Object> step=new LinkedHashMap<>();
            step.put("inputs",size);step.put("tested",tested);
            step.put("relationWidth",layer.size());step.put("controlWidth",descriptors.size());
            if(!layer.isEmpty()){
                step.put("best",layer.get(0).oriented().toString());
                step.put("gradientScore",layer.get(0).score);
            }
            if(leader!=null){step.put("priority",top);step.put("chosen",leader.oriented().toString());}
            path.add(step);
        }
        if(terms==MAX_TERMS){
            Map<String,Object> branch=new LinkedHashMap<>();
            ConditionalModelTreeR24 model=new ConditionalModelTreeR24(bases,y,fit,limit,0);
            tree=model.grow(branch);
            tested+=model.evaluations();
            branch.put("evaluated",model.evaluations());
            if(tree!=null){
                boolean qualifies=FormulaMechanismR24.hasRelation(tree.function.expression);
                branch.put("relation",qualifies);
                if(qualifies){
                    double score=priority(tree.function);
                    branch.put("priority",score);
                    if(score>top){top=score;leader=tree.function;}
                }else compare(tree.function);
            }
            paper.put("conditional",branch);
        }
        if(branches!=null)paper.put("subtrees",branches.audit());
        paper.put("model",leader==null?"NONE":tree!=null&&leader==tree.function?"CONDITIONAL_NEWTON":
                SubtreeFrontierR24.shape(leader.expression)?SubtreeFrontierR24.MODEL:"INTERACTION");
        paper.put("search",path);paper.put("tested",tested);
        comparison.freeze(paper,leader==null?null:leader.oriented(),fit);
        if(leader==null)return result.stop("EMPTY_BEAM");
        if(offset==7){
            Map<String,Object> stability=regimes.get(leader).trace(row,ctx.data.ordinals);
            String chosen=leader.oriented().toString();
            stability.put("examined",regimes.size());
            stability.put("pooledExpression",pooledExpression);
            stability.put("pooledBest",pooledBest);
            stability.put("selected",chosen);
            stability.put("selectedPriority",top);
            stability.put("changed",!chosen.equals(pooledExpression));
            paper.put("fitStability",stability);
        }
        if(top<=0){
            paper.put("rejectedIdea",idea(leader.expression));paper.put("gradientScore",leader.score);paper.put("objective",evidence(leader));
            return result.stop("NO_COMPRESSION_GAIN");
        }
        if(comparison.chosen==null)return result.stop("NO_DESCRIPTOR_REFERENCE");
        return challenge(leader);
    }
}
