package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.RankTableR24.bucket;

/**
 * Search over score graphs, not selector parameters. We estimate the residual
 * of a second rank conditional on the first rank, separately in three time
 * intervals. Two adjacent intervals must agree about which joint cells carry
 * signal. A larger graph has to improve that agreement, not just add a node.
 * The search can end at one atom. No held-back tail is used to choose a pair.
 */
final class JointGraphR24 {
    static final int HISTORY=4096, MAX_ROWS=1536, MAX_INPUTS=12, MAX_PROBES=128, ADDITIONS=2;
    static final String[] OPS={"sub","mul","min","max","abs"};
    static final int FAMILIES=OPS.length;
    private static final int MIN_FOLD=48;
    private static final class Column {
        final Node ast;
        final double[] z;
        final int mask,op;
        final double merit;
        Column(Node a,double[] values,int mask,int op,double merit){
            ast=a;z=values;this.mask=mask;this.op=op;this.merit=merit;
        }
    }

    static final class Part {
        final int[] n=new int[16],k=new int[16];
        int rows;
        void reset(){
            Arrays.fill(n,0);Arrays.fill(k,0);rows=0;
        }
        // Remove all main effects of the first rank. Estimate its conditional
        // rate within THIS time segment. With a constant second coordinate
        // every cell of the resulting matrix has zero residual.
        void residual(double[] z){
            for(int j=0;j<16;j+=4){
                int acts=n[j]+n[j+1]+n[j+2]+n[j+3];
                int hits=k[j]+k[j+1]+k[j+2]+k[j+3];
                for(int r=j;r<j+4;r++){
                    double expected=acts==0?0:(double)hits*n[r]/acts;
                    z[r]=(k[r]-expected)/StrictMath.sqrt(12+n[r]);
                }
            }
        }
    }
    static double agreement(double[] a,double[] b){
        double result=0;for(int i=0;i<16;i++)result+=a[i]*b[i];return result;
    }
    private final Part[] folds={new Part(),new Part(),new Part()};
    private final double[][] residual=new double[3][16];
    private final double[] row=new double[10];
    private final int start,stop,depth,blocked;
    private int size;
    private final int[] initial,truth,indices;
    private final EvalContextR27 ctx;
    private final PolicySpecR27 parent;
    private final List<Column> pool=new ArrayList<>();
    private final List<Object> stages=new ArrayList<>();
    private final double[] work;
    private int probes;
    private JointGraphR24(EvalContextR27 c,PolicySpecR27 p,int until,int maxDepth,int invalid){
        start=Math.max(c.split.trainFrom,until-HISTORY);stop=until;size=Math.min(MAX_ROWS,stop-start);
        depth=maxDepth;blocked=invalid;ctx=c;parent=p;
        work=new double[10*size];initial=new int[10*size];truth=new int[size];indices=new int[size];
        Arrays.fill(initial,-1);Arrays.fill(truth,-1);
    }

    private void prepare(){
        try(ScopedScoresR31 s=ctx.borrowScoresR24(parent,stop)){
            // Count only parent rows with an available result at the fit cutoff.
            // Bound calendar reach AND support. Restore chronological order and
            // never slide a cutoff, bridge a missing feature or impute a result.
            int candidates=0;
            for(int t=stop-1;t>=start&&candidates<size;t--){
                if((t&31)==0)CooperativeContinuationR26.poll();
                if(!RankRepairR24.known(ctx.data,t,stop))continue;
                if(!ReplayEvaluatorR27.standardizeScopedR31(s,t,row))continue;
                indices[candidates++]=t;
            }
            size=candidates;
            Arrays.sort(indices,0,size);
            for(int r=0;r<size;r++){
                int t=indices[r];
                if(!ReplayEvaluatorR27.standardizeScopedR31(s,t,row))throw new IllegalStateException("R24_JOINT_ROW");
                truth[r]=ctx.labels[t][parent.position-1]-1;
                for(int j=0;j<10;j++)initial[10*r+j]=4*bucket(row,j);
            }
        }
    }
    private double score(double[] values,int[] support){
        for(Part p:folds)p.reset();
        for(int t=0;t<size;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(truth[t]<0||!Double.isFinite(values[10*t]))continue;
            Part fold=folds[t*3/size];
            System.arraycopy(values,t*10,row,0,10);
            fold.rows++;
            for(int j=0;j<10;j++){
                int key=initial[10*t+j]+bucket(row,j);
                fold.n[key]++;
                if(j==truth[t])fold.k[key]++;
            }
        }
        for(int i=0;i<3;i++){
            if(support!=null)support[i]=folds[i].rows;
            if(folds[i].rows<MIN_FOLD)return Double.NEGATIVE_INFINITY;
            folds[i].residual(residual[i]);
        }
        return Math.min(agreement(residual[0],residual[1]),agreement(residual[1],residual[2]));
    }
    private void input(Node atom){
        if(pool.size()>=MAX_INPUTS||RouteGuardR24.same(parent.ast,atom))return;
        for(Column c:pool)if(RouteGuardR24.same(c.ast,atom))return;
        var probe=parent.withAst(atom,parent.meta);
        if(!BirthGateR27.candidateContract(probe).ok)return;
        double[] v=new double[10*size];
        try(ScopedScoresR31 s=ctx.borrowScoresR24(probe,stop)){
            for(int i=0;i<size;i++){
                if((i&63)==0)CooperativeContinuationR26.poll();
                if(truth[i]>=0&&ReplayEvaluatorR27.standardizeScopedR31(s,indices[i],row))
                    System.arraycopy(row,0,v,i*10,10);
                else Arrays.fill(v,i*10,i*10+10,Double.NaN);
            }
        }
        double merit=score(v,null);
        if(Double.isFinite(merit))pool.add(new Column(atom,v,1<<pool.size(),-1,merit));
    }
    private void inputs(){
        int pos=parent.position;
        // The domain consists of atomic coordinates, never complete strategies.
        // Draw-conditioned and permutation features have separate causal caches.
        int anchor=PermutationSearchR24.reference(pos,parent.meta.seed);
        if(ReceiptMatrixR24.supports(parent.ast.op)){
            int src=parent.ast.ints[0];
            String other=ReceiptMatrixR24.ORBIT.equals(parent.ast.op)
                    ?ReceiptMatrixR24.TRANSITION:ReceiptMatrixR24.ORBIT;
            input(leaf(other,src));input(leaf(other,anchor));input(leaf(parent.ast.op,anchor));
        }
        input(leaf("trans1"));input(leaf("trans2"));
        input(leaf("perm_route",anchor));input(leaf("renewal_odds",anchor));
        input(leaf("route_mlp",anchor));input(leaf("regime_transport",anchor));
        input(leaf("gaprank",pos));input(leaf("crosscond",anchor));
        for(int delta=0;delta<10&&pool.size()<MAX_INPUTS;delta++)
            input(leaf("crosscond",1+(pos-1+delta)%10));
    }
    static Node combine(Node x,Node y,int index){
        Node a="zscore".equals(x.op)?x:op("zscore",x);
        Node b="zscore".equals(y.op)?y:op("zscore",y);
        return index==4?op("abs",op("sub",a,b)):op(OPS[index],a,b);
    }
    private static double merge(double a,double b,int op){
        switch(op){
            case 0:return a-b;
            case 1:return a*b;
            case 2:return Math.min(a,b);
            case 3:return Math.max(a,b);
            case 4:return Math.abs(a-b);
            default:throw new IllegalArgumentException("R24_JOINT_OPERATOR");
        }
    }
    private Column extend(Column seed){
        Column winner=seed;
        for(Column next:pool){
            if((seed.mask&next.mask)!=0)continue;
            for(int join=0;join<OPS.length&&probes<MAX_PROBES;join++){
                if(join==blocked)continue;
                CooperativeContinuationR26.poll();
                Node right=combine(seed.ast,next.ast,join);
                if(!BirthGateR27.fitsR24(op(RankTableR24.OP,parent.ast,right),depth))continue;
                for(int i=0;i<10*size;i++)work[i]=merge(seed.z[i],next.z[i],join);
                double merit=score(work,null);probes++;
                // A larger expression must earn a nonzero increase. The score
                // is exploratory and cannot authorize its own deployment.
                if(merit>winner.merit&&merit>seed.merit+.015)
                    winner=new Column(right,null,seed.mask|next.mask,join,merit);
            }
        }
        if(winner==seed)return seed;
        // Re-materialize through the actual compiler before a subsequent
        // mutation. No approximation or stale parent column can be inherited.
        var q=parent.withAst(winner.ast,parent.meta);
        double[] v=new double[10*size];
        try(ScopedScoresR31 s=ctx.borrowScoresR24(q,stop)){
            for(int i=0;i<size;i++){
                if((i&31)==0)CooperativeContinuationR26.poll();
                if(truth[i]>=0&&ReplayEvaluatorR27.standardizeScopedR31(s,indices[i],row))
                    System.arraycopy(row,0,v,i*10,10);
                else Arrays.fill(v,i*10,i*10+10,Double.NaN);
            }
        }
        double measured=score(v,null);
        // Nearly tied cells can collapse under floating point normalization.
        // The deployed graph has the last word.
        return measured>seed.merit+.015
                ?new Column(winner.ast,v,winner.mask,winner.op,measured):seed;
    }
    private void evidence(Column col){
        int[] rows=new int[3];
        double merit=score(col.z,rows);
        if(merit!=col.merit)throw new IllegalStateException("R24_JOINT_DRIFT");
        Map<String,Object> part=new LinkedHashMap<>();
        part.put("right",col.ast.toString());part.put("operator",col.op);
        part.put("rows",rows);part.put("agreement",merit);
        part.put("evidence",StatsR27.sha256(JsonR27.write(Arrays.asList(
                residual[0],residual[1],residual[2]))));
        stages.add(part);
    }
    static Node derive(EvalContextR27 c,PolicySpecR27 p,int until,int depth,int blocked,
                       Map<String,Object> study){
        if(c.labels!=c.data.draws||until>c.split.trainTo||until<1||p.meta==null
                ||p.meta.seed<0||blocked< -1||blocked>=FAMILIES)
            throw new IllegalArgumentException("R24_JOINT_DISCOVERY_CLOCK");
        if(until-c.split.trainFrom<3*MIN_FOLD)return null;
        var q=new JointGraphR24(c,p,until,depth,blocked);
        q.prepare();
        study.put("available",q.size);
        if(q.size>0){
            study.put("firstUsed",q.indices[0]);study.put("lastUsed",q.indices[q.size-1]);
            study.put("fitCalendar",StatsR27.sha256(JsonR27.write(Arrays.copyOf(q.indices,q.size))));
        }
        if(q.size>=3*MIN_FOLD)q.inputs();
        study.put("start",q.start);study.put("stop",q.stop);study.put("inputs",q.pool.size());
        study.put("stages",q.stages);study.put("blocked",blocked);
        if(q.pool.size()<2){
            study.put("unavailable",q.size<3*MIN_FOLD?"TOO_FEW_PARENT_SCORES":"INSUFFICIENT_OVERLAP");
            return null;
        }
        Column best=q.pool.get(0);
        for(Column atom:q.pool)if(atom.merit>best.merit)best=atom;
        q.evidence(best);
        for(int level=0;level<ADDITIONS;level++){
            Column larger=q.extend(best);
            if(larger==best)break;
            q.evidence(larger);best=larger;
        }
        study.put("probes",q.probes);study.put("choice",best.op);
        study.put("agreement",best.merit);
        if(best.merit<=0)return null;
        return op(RankTableR24.OP,p.ast,best.ast);
    }
    static long bytes(int rows){return 65536L+10L*Math.min(MAX_ROWS,rows)*(8L*(MAX_INPUTS+4)+4);}
}
