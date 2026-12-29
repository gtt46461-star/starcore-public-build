package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardTimingR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/** Historical selector induction. No future receipt and no eligibility credit. */
final class BoardActionStudyR24 {
    private BoardActionStudyR24(){}
    static final String VERSION="R24_FIELD_POLICY_V2",LEGACY="R24_FIELD_POLICY_V1";
    static final class Table {
        final int law,a,b;
        final double[] n=new double[4],success=new double[4];
        Table(int type,int first,int second){law=type;a=first;b=second;}
        void observe(int state,double response,double weight){
            int cell=((state>>>a)&1)|(((state>>>b)&1)<<1);
            n[cell]+=weight;success[cell]+=weight*response;
        }
        // Difference of differences: no reward for a purely additive main
        // effect. A single opening has unit total influence across the board.
        double evidence(){
            if(law==SourceMigrationR35.KIND)return MigrationStudyR35.evidence(this);
            if(law==PooledWaitR35.KIND){
                double advantage=1.;
                for(int i=0;i<2;i++){
                    if(n[i]<=0||n[i+2]<=0)return 0.;
                    double lower=StatsR27.wilson((long)success[i],(long)n[i],StatsR27.Z95_ONE_SIDED)[0];
                    double ref=StatsR27.wilson((long)success[i+2],(long)n[i+2],StatsR27.Z95_ONE_SIDED)[0];
                    advantage=Math.min(advantage,lower-Math.max(BoardComplementR35.FLOOR,ref));
                }
                return advantage;
            }
            double v=0.,contrast=0.;
            for(int cell=0;cell<4;cell++){
                if(n[cell]<8.)return 0.;
                v+=1./n[cell];
                contrast+=(cell==0||cell==3?1.:-1.)*success[cell]/n[cell];
            }
            return contrast*contrast/v;
        }
        List<Object> record(){return Arrays.asList(law,a,b,n,success,evidence());}
    }
    static final class Fit {
        final List<Table> terms=new ArrayList<>();
        int count;
        Fit(){this(false,false);}
        Fit(boolean allowRank,boolean focus){
            if(allowRank)for(int a=0;a<BoardRowsR24.N;a++)for(int b=a+1;b<BoardRowsR24.N;b++)
                terms.add(new Table(BoardOpportunityR24.KIND,a,b));
            if(allowRank&&focus)return;
            for(int law=CONTEXT;law<=CHANGE;law++)
                for(int a=0;a<BoardRowsR24.N;a++)for(int b=a+1;b<BoardRowsR24.N;b++)
                    terms.add(new Table(law,a,b));
        }
        void add(BoardFieldR24.Tape tape,int t,int[] result){
            int chosen=tape.at(t)-1;
            if(chosen<0)return;
            var rows=tape.rows;
            int win=0,total=0;
            for(int i=0;i<K;i++){
                int h=(rows.members(t,i)>>>(result[i]-1))&1;
                total+=h;win|=h<<i;
            }
            count++;
            for(int i=0;i<K;i++){
                int h=(win>>>i)&1,state=rows.coordinates(t,i);
                boolean prior=t>0&&rows.members(t-1,i)!=0;
                int before=prior?rows.coordinates(t-1,i):0;
                for(var table:terms){
                    if(table.law==CONTEXT)table.observe(state,h-.30,1./K);
                    // Only the selected position can supply the objective for
                    // an action-ranking child. The other nine determine context.
                    if(table.law==BoardOpportunityR24.KIND&&i==chosen)table.observe(state,h-.30,1.);
                    if(table.law==CONTRAST&&i==chosen)table.observe(state,h-(double)total/K,1.);
                    if(table.law==CHANGE&&prior)table.observe(state^before,h-.30,1./K);
                }
            }
        }
        Table nominate(){
            Table best=null;double gain=0.;
            for(var candidate:terms){
                double x=candidate.evidence();
                if(x>gain){best=candidate;gain=x;}
            }
            return best;
        }
    }
    static final class Comparison {
        int n,base,after,beforeWins,afterWins,added,removed;
        void add(boolean original,boolean proposal,int hit){
            n++;
            if(original){base++;beforeWins+=hit;}
            if(proposal){after++;afterWins+=hit;}
            if(original!=proposal){if(original)removed++;else added++;}
        }
        // Same number of scheduled opportunities in both arms. Use a
        // coverage-aware utility and a separate hit proportion comparison.
        long gain(){return 10L*(afterWins-beforeWins)-3L*(after-base);}
        boolean supported(){
            return n>=40&&after>=8&&base>=8&&added+removed>0&&
                    gain()>=0&&(long)afterWins*base>=(long)beforeWins*after;
        }
        List<Object> record(){return Arrays.asList(n,base,beforeWins,after,afterWins,added,removed,gain(),supported());}
    }
    static boolean renew(Comparison middle,Comparison last){
        if(!keep(middle,last))return false;
        for(var c:Arrays.asList(middle,last)){
            if(c.after<24||c.base<24||100*c.afterWins<WinEnvelopeR24.MIN*c.after||
                    100*(c.afterWins-c.beforeWins)<=WinEnvelopeR24.MIN*(c.after-c.base))return false;
        }
        long gap=Math.abs((long)middle.afterWins*last.after-(long)last.afterWins*middle.after);
        return 100*gap<3L*middle.after*last.after;
    }
    static boolean keep(Comparison middle,Comparison last){
        return middle.supported()&&last.supported()&&middle.gain()+last.gain()>0;
    }
    // Exposure rank, supplied by the old population, is not reused as the
    // new child's outcome. Rotate the research parent with the generation.
    static PolicySpecR27 propose(BoardGrowthR24 g,List<EvolutionLoopR27.Member> owners){
        if(g.generation<1||owners.isEmpty()||g.stats.containsKey(KEY))return null;
        int start=g.generation%owners.size();
        for(int k=0;k<owners.size();k++){
            PolicySpecR27 p=owners.get((start+k)%owners.size()).spec;
            if(p==null||p.meta==null||p.meta.generation>=g.generation||!BoardProgramR24.root(p)||BoardMatchedR24.root(p.ast)||
                    !BoardProgramR24.contract(p)||PolicyContractR30.controlOnly(p)||!g.freshAction(p))continue;
            return train(g,p);
        }
        return null;
    }
    static PolicySpecR27 train(BoardGrowthR24 g,PolicySpecR27 p){
        var c=g.c;var d=c.data;
        int start=c.split.trainFrom,end=c.split.trainTo,n=end-start;
        if(n<600||c.labels!=d.draws||ReplayEvaluatorR27.allowedRowsR24(end)!=end||p==null||BoardMatchedR24.root(p.ast)||
                !BoardProgramR24.root(p)||!BoardProgramR24.contract(p)||PolicyContractR30.controlOnly(p)||
                p.meta==null||p.meta.generation>=g.generation||!g.freshAction(p))return null;
        long base=CreationBudgetR31.costUnits(p,n);
        long estimate=base+(Math.max(BoardOpportunityR24.COST,BoardRenewalR24.COST)+4096L)*n;
        long full=base+(BoardFilterR24.COST+6144L)*n;
        boolean assess=p.program==null&&g.budget.quoteR24(full,full,false);
        boolean rank=assess||g.budget.quoteR24(estimate,estimate,false);
        long withWait=full+2048L*n;
        boolean evaluateWait=assess&&g.budget.quoteR24(withWait,withWait,false);
        long withPool=withWait+512L*n;
        boolean evaluatePool=evaluateWait&&g.budget.quoteR24(withPool,withPool,false);
        long withFlow=withPool+2048L*n;
        boolean evaluateFlow=evaluatePool&&g.budget.quoteR24(withFlow,withFlow,false);
        long units=evaluateFlow?withFlow:evaluatePool?withPool:evaluateWait?withWait:assess?full:rank?estimate:base+(COST+4096L)*n;
        if(!g.budget.quoteR24(units,units,false)||!g.budget.reserveComparisonR24("I13",units))return null;
        var trial=new LinkedHashMap<String,Object>();g.stats.put(KEY,trial);
        trial.put("abi",VERSION);trial.put("parent",p.policyHash());trial.put("dataset",d.datasetHash);
        trial.put("positions",1023);trial.put("family","I13");trial.put("generation",g.generation);
        trial.put("scope","H_TRAIN");trial.put("independent",false);trial.put("formal",false);trial.put("units",units);
        var clock=new BoardCalendarR24(c,start,end,BoardProgramR24.MAX_LAG+1,24);
        int first=clock.cut(1,2),mid=clock.cut(3,4);
        trial.put("cuts",Arrays.asList(start,first,mid,end));
        var reservation=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                (96L<<10)+(evaluateFlow?16384L:0L)+(evaluatePool?8192L:0L)+(evaluateWait?16384L:0L)+d.size()*480L+(assess||BoardFilterR24.uses(p)?
                        BoardFilterR24.BYTES+BoardFilterR24.PER_RECORD*(3L+new BoardQueueR24(d,end).peak(BoardProgramR24.need(p.ast))):0L),
                ()->Thread.currentThread().isInterrupted());
        if(!reservation.acquired())throw new MemoryBudgetR31.CapacityWait(reservation.reason);
        try(var bytes=reservation.lease;var panel=new ReplayEvaluatorR27.RulePassR24(c,p,1.,true)){
            var tape=panel.fieldRows();var baseline=panel.apply(p);
            var fit=new Fit(rank,BoardContrastR24.member(p.ast));
            var change=rank?new BoardRenewalR24.Discovery(clock.cut(1,4)):null;
            var decline=assess?new BoardDeclineR24(clock.cut(1,4)):null;
            var wait=evaluateWait&&start<decline.split&&decline.split<first?new WaitStudyR35(decline.split):null;
            trial.put("rankEligible",rank);
            for(int t=start;t<first;t++){
                if((t&31)==0)CooperativeContinuationR26.poll();
                if(wait!=null)wait.observe(tape,d,baseline,t,g.allowed(t,t<wait.split?wait.split:first));
                if(!g.allowed(t,first)||baseline.skipped[t])continue;
                fit.add(tape,t,d.draws[t]);
                if(decline!=null&&g.allowed(t,t<decline.split?decline.split:first))
                    decline.observe(tape,t,d.draws[t],baseline.act[t]);
                if(change!=null&&t>start&&d.consecutive(t,1)&&!baseline.skipped[t-1]&&
                        g.allowed(t,t<change.cut?change.cut:first))change.add(tape,t,d.draws[t]);
            }
            trial.put("samples",fit.count);
            var best=decline==null?null:decline.choose();
            if(best!=null)trial.put(BoardDeclineR24.KEY,decline.receipt());
            else{
                if(decline!=null)trial.put(BoardDeclineR24.SCREEN,Arrays.asList(decline.split,
                        decline.acts[0],decline.hits[0],decline.acts[1],decline.hits[1]));
                if(wait!=null){
                    best=wait.choose();
                    trial.put(WaitStudyR35.KEY,wait.record());
                    // Alternate discovery priority by generation, never by
                    // the outcome of a later comparison. Pooled and directed
                    // questions can be nested on a homogeneous board.
                    boolean directionFirst=evaluateFlow&&(g.generation&1)==0;
                    if(best==null&&evaluatePool&&!directionFirst)best=wait.pooled(decline.acts,decline.hits,trial);
                    if(best==null&&evaluateFlow)
                        best=MigrationStudyR35.nominate(g,tape,baseline,start,decline.split,first,trial);
                    if(best==null&&directionFirst)best=wait.pooled(decline.acts,decline.hits,trial);
                }
                if(best==null){
                    best=change==null?null:change.choose();
                    if(best==null)best=fit.nominate();
                    else trial.put("renewal",Arrays.asList(change.cut,change.winner[0].record(),change.winner[1].record()));
                }
            }
            if(best==null){trial.put("state","NO_INTERACTION");return null;}
            var logic=rule(best.law,best.a,best.b);
            trial.put("question",best.record());trial.put("code",logic.code());
            var meta=new PolicySpecR27.Meta("I13",OP,Collections.singletonList(p.policyHash()),
                    g.generation,g.generation,"保留十位评分与选位，仅重建出手条件 · "+logic.describe());
            var next=p.withProgram(logic,.30,meta);
            if(p.policyHash().equals(next.policyHash())){trial.put("state","SAME_RULE");return null;}
            // No new search after the first cut. Later periods may only veto
            // the one nominated question. A hit is never reassigned to a peer.
            var changed=panel.apply(next);
            var left=new Comparison();var right=new Comparison();
            for(int t=first;t<end;t++){
                if((t&63)==0)CooperativeContinuationR26.poll();
                if(baseline.skipped[t]!=changed.skipped[t])throw new IllegalStateException("BOARD_OPPORTUNITY_CALENDAR");
                if(!g.allowed(t,t<mid?mid:end)||baseline.skipped[t])continue;
                if(baseline.at(t)!=changed.at(t)||baseline.hit[t]!=changed.hit[t]||baseline.pHit[t]!=changed.pHit[t])
                    throw new IllegalStateException("BOARD_OPPORTUNITY_TARGET");
                for(int k=0;k<3;k++)if(baseline.k3[3*t+k]!=changed.k3[3*t+k])
                    throw new IllegalStateException("BOARD_OPPORTUNITY_K3");
                (t<mid?left:right).add(baseline.act[t],changed.act[t],baseline.hit[t]);
            }
            trial.put("blocks",Arrays.asList(left.record(),right.record()));
            trial.put("tested",next.policyHash());
            // All newly proposed joint rules face the same absolute quality bar.
            // A relative improvement in both blocks can still hide a late collapse.
            boolean supported=renew(left,right);
            trial.put("state",supported?"PROPOSED":"VETO");
            if(supported)trial.put("policy",next.policyHash());
            BoardTrialHistoryR35.spent(g,trial,first,end);
            return supported?next:null;
        }
    }
}
