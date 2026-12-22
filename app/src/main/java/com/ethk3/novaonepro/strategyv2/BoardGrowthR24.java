package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * The generation clock may inspect TRAIN only. Discover signed paths by
 * measuring agreement of successive whole permutations. A separate interval
 * supplies transfer matrices; the trailing intervals score unseen edges
 * using their logarithmic loss across the entire field. Even a preferred
 * candidate has to pass the ordinary selection and confirmation process.
 */
final class BoardGrowthR24 {
    static final String KEY="boardGrowthR24",CHANGE="R24_BOARD_REWIRE",JOIN="R24_BOARD_POOL";
    final EvalContextR27 c;
    final CreationBudgetR31 budget;
    final Map<String,Object> stats;
    final int generation;
    final List<Map<String,Object>> trials=new ArrayList<>();
    final Set<String> used=new HashSet<>(),laws=new HashSet<>();
    final IdentityHashMap<Node,Map<String,Object>> issued=new IdentityHashMap<>();
    BoardGrowthR24(EvalContextR27 context,CreationBudgetR31 paid,int gen,Map<String,Object> results){
        c=context;budget=paid;generation=gen;stats=results;
    }
    boolean allowed(int i,int limit){
        var d=c.data;
        return i>=c.split.trainFrom&&i<limit&&i>0&&d.causal.depth(i)>0&&d.causal.label(i)
                &&!d.causal.placeholder(i)&&(d.legacyIdentityR31||d.recordedDrawKnownByR341(i,d.causal.before(limit)));
    }
    static final class Dependency {
        final int lag;
        final int[] inverse=new int[K];
        int n,forward,backward;
        Dependency(int r){lag=r;}
        void enroll(int[] current,int[] earlier,int[] next){
            for(int j=0;j<K;j++)inverse[current[j]-1]=j;
            for(int i=0;i<K;i++){
                if(next[i]==earlier[i])backward++;
                if(earlier[inverse[next[i]-1]]==current[i])forward++;
            }
            n++;
        }
        int signed(){return forward>backward?lag:-lag;}
        // Under an unrelated permutation the expected number of fixed
        // points is one per issue, not one independent event per edge.
        double score(){return n<16?Double.NEGATIVE_INFINITY:(Math.max(forward,backward)-n)/StrictMath.sqrt(n);}
    }
    List<Dependency> relationships(int start,int limit){
        Dependency[] lags=new Dependency[MAX_LAG];
        for(int i=0;i<lags.length;i++)lags[i]=new Dependency(i+1);
        for(int t=start;t<limit;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            if(!allowed(t,limit))continue;
            int support=Math.min(t-start,visible(c.data,t,MAX_LAG+1));
            for(Dependency d:lags){
                if(d.lag>=support)break;
                d.enroll(c.data.draws[t-1],c.data.draws[t-1-d.lag],c.labels[t]);
            }
        }
        var available=new ArrayList<Dependency>();
        for(Dependency edge:lags)if(edge.n>=16)available.add(edge);
        available.sort(Comparator.comparingDouble(Dependency::score).reversed().thenComparingInt(z->z.lag));
        return available;
    }
    static final class Proposal {
        final Node n;
        final BoardFieldR24.Stream stream;
        final BoardFieldR24.Ticket ticket=new BoardFieldR24.Ticket();
        final BoardFieldR24.View fitted=new BoardFieldR24.View(4096);
        final double[] gain=new double[2];
        final int[] count=new int[2];
        int train;
        Proposal(Node law,ReplayDatasetR27 d){n=law;stream=new BoardFieldR24.Stream(n,d);}
        void observe(int t,int[] labels,int part){
            stream.coordinate(ticket,t);
            if(stream.alignment!=null){
                if(part<0)for(var b:stream.bank)b.tick();
                stream.forecast(ticket);
                if(part<0){
                    stream.alignment.learn(ticket,labels);
                    for(int h=0;h<stream.bank.length;h++)stream.bank[h].add(ticket,labels,0,false,false,h*K*K);
                    train++;
                }else{
                    for(int i=0;i<K;i++)gain[part]+=StrictMath.log(K*stream.p[i*K+labels[i]-1])/K;
                    count[part]++;
                }
                return;
            }
            if(part<0){
                fitted.add(ticket,labels,0,stream.relation,stream.pool,0);train++;
            }else{
                fitted.distribution(ticket,stream.relation,stream.pool,0);
                double delta=0.;
                for(int i=0;i<K;i++)delta+=StrictMath.log(K*ticket.predictions[i*K+labels[i]-1]);
                gain[part]+=delta/K;count[part]++;
            }
        }
        double score(){
            if(train<48||count[0]<16||count[1]<16)return Double.NEGATIVE_INFINITY;
            return Math.min(gain[0]/count[0],gain[1]/count[1]);
        }
    }
    static int grow(int w,int edge){
        int q=extend(w,edge);
        if(q<0)q=extend(w,-edge);
        return q<0?extend(0,edge):q;
    }
    private void submit(List<Proposal> list,String law,int a,int b,PolicySpecR27 parent,PolicySpecR27 other){
        Node n=leaf(law,a,b);
        if(!valid(n)||used.contains(n.toString())||parent!=null&&n.equals(parent.ast)
                ||other!=null&&n.equals(other.ast))return;
        for(var q:list)if(n.equals(q.n))return;
        list.add(new Proposal(n,c.data));
    }
    PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other){
        String law=parent!=null&&structured(parent.ast.op)?parent.ast.op:null;
        if(other!=null&&structured(other.ast.op)&&(parent==null||!structured(parent.ast.op)))law=other.ast.op;
        return create(rng,parent,other,law);
    }
    PolicySpecR27 create(StatsR27.SplitMix rng,PolicySpecR27 parent,PolicySpecR27 other,String law){
        if(law!=null&&!structured(law))throw new IllegalArgumentException("R24_BOARD_PROVIDER");
        String family=family(law);
        int start=c.split.trainFrom,end=c.split.trainTo,n=end-start;
        if(n<300||ReplayEvaluatorR27.allowedRowsR24(end)!=end||
                parent!=null&&(!root(parent)||parent.meta==null||parent.meta.generation>=generation)
                ||other!=null&&(parent==null||!root(other)||other.meta==null||other.meta.generation>=generation||
                        parent.policyHash().equals(other.policyHash())))return null;
        long units=(law==null?16384L:49152L)*n;
        if(!budget.quoteR24(units,units,false)||!budget.reserveComparisonR24(family,units))return null;
        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                768L<<10,()->Thread.currentThread().isInterrupted());
        if(!claim.acquired())throw new MemoryBudgetR31.CapacityWait(claim.reason);
        try(var lease=claim.lease){
            int fit=start+n/4,freeze=start+2*n/3,late=freeze+(end-freeze)/2;
            var links=relationships(start,fit);
            if(links.size()<2)return null;
            int slot=0;
            for(var trial:trials)if(family.equals(trial.get("family")))slot++;
            int first=Math.floorMod(generation+slot,links.size());
            int a=links.get(first).signed(),b=links.get((first+1)%links.size()).signed();
            int u=extend(0,a);
            int x=parent==null?0:parent.ast.ints[0],y=parent==null?0:parent.ast.ints[1];
            List<Proposal> list=new ArrayList<>();
            if(law!=null){
                int v=other==null?y:other.ast.ints[1];
                int w=other==null?x:other.ast.ints[0];
                if(parent==null)submit(list,law,0,0,null,null);
                submit(list,law,grow(x,a),v,parent,other);
                submit(list,law,w,grow(y,b),parent,other);
            }else if(other==null){
                if(parent==null){
                    submit(list,TRANSPORT,0,0,null,null);
                    submit(list,TRANSPORT,0,u,null,null);
                }
                submit(list,RELATION,grow(x,a),y,parent,null);
                submit(list,TRANSPORT,x,grow(grow(y,b),a),parent,null);
                submit(list,POOL,grow(x,a),grow(y,b),parent,null);
            }else{
                int j=other.ast.ints[0],k=other.ast.ints[1];
                submit(list,POOL,x,k,parent,other);
                submit(list,POOL,grow(x,a),k,parent,other);
                submit(list,RELATION,j,y,parent,other);
                submit(list,RELATION,grow(j,b),y,parent,other);
                submit(list,TRANSPORT,x,grow(k,b),parent,other);
            }
            if(list.isEmpty())return null;
            int depth=1;
            for(var q:list)depth=Math.max(depth,need(q.n));
            for(int t=fit;t<end;t++){
                if((t&7)==0)CooperativeContinuationR26.poll();
                if(visible(c.data,t,depth)<depth||!allowed(t,t<freeze?freeze:t<late?late:end))continue;
                if(law!=null&&t<freeze&&!c.data.legacyIdentityR31&&
                        !c.data.recordedDrawKnownByR341(t,c.data.causal.before(t+1)))continue;
                for(var q:list)q.observe(t,c.labels[t],t<freeze?-1:t<late?0:1);
            }
            var trial=new LinkedHashMap<String,Object>();
            trials.add(trial);stats.put(KEY,trials);
            trial.put("scope","H_TRAIN");trial.put("formal",false);trial.put("independent",false);
            trial.put("family",family);trial.put("generation",generation);trial.put("units",units);
            trial.put("positions",1023);trial.put("cuts",Arrays.asList(start,fit,freeze,late,end));
            trial.put("paths",Arrays.asList(a,b));
            var report=new ArrayList<Object>();trial.put("laws",report);
            Proposal best=null;
            for(var q:list){
                double value=q.score();
                report.add(Arrays.asList(q.n.toString(),q.train,q.count[0],q.count[1],q.gain[0],q.gain[1]));
                if(!Double.isFinite(value))continue;
                boolean fresh=!laws.contains(q.n.op),oldFresh=best!=null&&!laws.contains(best.n.op);
                if(best==null||fresh&&!oldFresh||fresh==oldFresh&&value>best.score())best=q;
            }
            if(best==null){trial.put("state","NOT_ENOUGH_CONNECTED_EDGES");return null;}
            String[] sources=parent==null?new String[0]:other==null?new String[]{parent.policyHash()}:
                                    new String[]{parent.policyHash(),other.policyHash()};
            String kind=parent==null?"GENERATE":other==null?CHANGE:JOIN;
            String why=explain(best.n)+" · 10 个位置同步学习，逐期选位 · 建模 "+best.train+" 期 · 后两段 "+
                    best.count[0]+" / "+best.count[1]+" 期";
            var proposed=policy(best.n,IdeaFamilyR27.meta(family,kind,generation,rng.state,why,sources));
            trial.put("state","PROPOSED");trial.put("parents",Arrays.asList(sources));
            trial.put("program",best.n.toString());
            issued.put(best.n,trial);used.add(best.n.toString());laws.add(best.n.op);
            return proposed;
        }
    }
    PolicySpecR27 join(List<PolicySpecR27> archive,StatsR27.SplitMix rng){
        if(archive.size()<2)return null;
        int start=rng.nextInt(archive.size());PolicySpecR27 left=null;
        for(int i=0;i<archive.size();i++){
            PolicySpecR27 p=archive.get((start+i)%archive.size());
            if(!root(p)||p.meta==null||p.meta.generation>=generation)continue;
            if(left==null)left=p;
            else if(!left.policyHash().equals(p.policyHash()))return create(rng,left,p);
        }
        return null;
    }
    void bind(List<PolicySpecR27> births){
        for(var p:births)if(p!=null&&issued.containsKey(p.ast))issued.get(p.ast).put("policy",p.policyHash());
    }
}
