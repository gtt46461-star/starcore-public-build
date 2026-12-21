package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.RankDestinationR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;

/**
 * Preserve the parent's calendar exactly. Each destination model can
 * nominate ONE substitution between the two sides of its top-three cut.
 * Learn the paired value of those proposals on the parent's actual
 * opportunities. Rank training is allowed on holds. Policy credit is not.
 */
final class ClockExchangeR24 {
    static final String NAME="calendar_exchange",VERSION="R24_EXCHANGE_CALENDAR_1";
    static final int SPACE=192<<10,UNITS=65536;
    static boolean kind(String op){return NAME.equals(op);}
    static boolean joint(String op){return kind(op)||RankDestinationR24.OP.equals(op);}
    static Node wrap(PolicySpecR27 source,double scale){
        return op(NAME,source.rate,source.ast,constant(scale),constant(source.lr),
                constant(source.lr==0?0:source.forget));
    }
    static String validate(Node n){
        String bad=BranchUpdateR24.validate(n);
        if(bad!=null)return bad;
        if(!Double.isFinite(n.param)||!(n.param>0&&n.param<1))return "RANGE:CALENDAR_EXCHANGE";
        if(n.kids[0].modelPositions!=0||EpisodeRankR24.present(n.kids[0])||RankResponseR24.diagnostic(n.kids[0]))
            return "TYPE:CALENDAR_EXCHANGE_SOURCE";
        return null;
    }
    static boolean preserves(PolicySpecR27 p){
        return ScoreCalendarR24.uses(p)&&p.rate==p.ast.param&&p.lr==0&&p.forget==0&&
                !p.fitTemperature&&p.temperature==1&&p.threshold==0;
    }
    static final class Report {
        int observations,slots,offered,exchanged,scored,wins,losses,interrupted,originalOnly;
        final PathHorizonR24.Log path=new PathHorizonR24.Log();
        final int[] proposed=new int[H],evaluated=new int[H],carried=new int[H];
        List<Object> row(double rate){
            var periods=new ArrayList<Object>();
            for(int h=0;h<H;h++)periods.add(Arrays.asList(MARKS[h],proposed[h],evaluated[h],carried[h]));
            return Arrays.asList(VERSION,rate,observations,slots,offered,exchanged,scored,wins,losses,
                    interrupted,originalOnly,periods,path.record());
        }
    }
    private static void need(boolean ok){if(!ok)throw new IllegalStateException("R24_CALENDAR_EXCHANGE");}

    // Compute a signed paired gain before updating any weights. The
    // unchanged cases pay nothing. A single high reward on an unchanged
    // ticket cannot finance a swap. Late disclosures cannot buy credit.
    static int outcome(int movement,int y){
        return movement==0?0:y==movement%K?1:y==movement/K?-1:0;
    }
    static final class Credit {
        // A prequential one-sided bet against equal paired chances.
        // Separate recently-disclosed outcomes catch a reversal before
        // a large archive could forget the earlier direction.
        double gain,risk,wealth,logGain;
        long latest;
        int settled,hits,misses,history;
        void reset(){
            latest=0;settled=hits=misses=history=0;gain=risk=logGain=0;wealth=1;
        }
        Credit(){reset();}
        void advance(long at,int span){
            if(latest!=0&&at!=latest){
                need(at>latest);
                double w=StrictMath.exp(-.6931471805599453*(at-latest)/span);
                gain*=w;risk*=w*w;logGain*=w;
            }
            latest=at;
        }
        void settle(int delta,double logRatio,long at,int span){
            advance(at,span);settled++;
            if(delta==0)return;
            double stake=Math.min(.5,Math.max(0.,gain/(risk+2)));
            wealth=.99*wealth*(1+stake*delta)+.01;
            wealth=Math.min(wealth,1.e12);
            gain+=delta;risk+=1;logGain+=delta*logRatio;
            if(delta>0)hits++;else misses++;
            history=(history<<1)|(delta>0?1:0);
        }
        double support(long at,int span){
            advance(at,span);
            int n=hits+misses;
            if(n<4||wealth<=1.||logGain<=0||!(gain>0))return 0;
            int k=Math.min(8,n);
            if(2*Integer.bitCount(history&((1<<k)-1))<k)return 0;
            return gain/(2.+risk)*Math.min(1.,StrictMath.log(wealth));
        }
    }
    private final Credit[] route=new Credit[EXPERTS];
    private final Credit elected=new Credit();
    final PathHorizonR24 horizon;
    private final double[] support=new double[EXPERTS];
    private final Node node;
    private final int target;
    private final Cut cut;
    private final Report audit;
    private final double[] bias=new double[K],z=new double[K],original=new double[K],prior=new double[K];
    private final int[] top=new int[K],test=new int[K],guard=new int[3],offer=new int[EXPERTS];
    private final double[] jointValue=new double[K*K];
    private final ReplayEvaluatorR27.SelectorStateR31 decision;
    private int last=-1,mask,electedMove,usedMove;
    private boolean acting;
    ClockExchangeR24(Node n,int position,Cut cut,Report audit){
        String problem=validate(n);if(problem!=null)throw new IllegalArgumentException(problem);
        this.cut=cut;this.audit=audit;node=n;target=position-1;
        horizon=new PathHorizonR24(audit==null?null:audit.path);
        Arrays.setAll(route,i->new Credit());
        var source=new PolicySpecR27(n.kids[0],position,PolicySpecR27.Rule.SCORE_QUANTILE,0,n.param,
                n.kids[1].param,false,n.kids[2].param,n.kids[3].param,null);
        decision=new ReplayEvaluatorR27.SelectorStateR31(source);
    }
    // The last vote is immutable until this point. Only a label
    // available at the very next decision can grade a timing-sensitive
    // change. The separate destination tables can still learn late rows.
    private void close(int y,long at){
        if(!acting)return;
        for(int i=0;i<EXPERTS;i++){
            int m=offer[i];
            if(m==0)continue;
            double log=StrictMath.log(prior[m/K]/prior[m%K]);
            route[i].settle(outcome(m,y),log,at,MARKS[i/A]);
            if(audit!=null)audit.evaluated[i/A]++;
        }
        int m=electedMove;
        if(m!=0){
            elected.settle(outcome(m,y),StrictMath.log(prior[m/K]/prior[m%K]),at,MARKS[H-1]);
            if(audit!=null&&usedMove!=0){
                audit.scored++;int delta=outcome(usedMove,y);
                if(delta>0)audit.wins++;
                if(delta<0)audit.losses++;
            }
        }
    }
    void forget(){
        for(var c:route)c.reset();elected.reset();horizon.reset();
    }
    boolean begin(ReplayDatasetR27 d,ScoreInputR31 input,int[][] labels,int t,long before,double[] out){
        decision.beginRow(d,t);
        boolean reset=d.causal.reset(t);
        if(reset)Arrays.fill(bias,0);
        boolean time=d.legacyIdentityR31||t>0&&d.recordedDrawKnownByR341(t-1,before);
        if(t>0&&last==t-1&&cut!=Cut.FROZEN&&!d.causal.placeholder(t-1)){
            if(!reset&&time&&d.causal.label(t-1)){
                int y=labels[t-1][target]-1;
                need(y>=0&&y<K);
                if(cut!=Cut.NO_CONTEXT)horizon.learn(labels[t-1]);
                close(y,d.ordinals[t]);
                ReplayEvaluatorR27.updateR24(bias,node.kids[2].param,node.kids[3].param,y,prior);
            }else if(audit!=null&&usedMove!=0)audit.interrupted++;
        }
        last=-1;acting=false;electedMove=usedMove=0;
        horizon.clear();Arrays.fill(support,0.);Arrays.fill(offer,0);Arrays.fill(jointValue,0);
        if(!ReplayEvaluatorR27.logitsR24(node.kids[0],input,t,z))return false;
        if(RankResponseR24.unit(node.kids[0],node.kids[1].param,bias))input.copyRow(t,original);
        else ReplayEvaluatorR27.softmax(z,node.kids[1].param,bias,original);
        for(double v:original)if(!(v>0&&v<=1))return false;
        ReplayEvaluatorR27.top3(original,top);
        for(int j=0;j<3;j++)guard[j]=top[j]+1;
        Arrays.sort(guard);
        if(!ReplayEvaluatorR27.pitReplaySampleR30(decision.spec,d,t,guard,original))return false;
        double mass=original[top[0]]+original[top[1]]+original[top[2]];
        acting=decision.step(d.ordinals[t],mass,original);
        System.arraycopy(original,0,out,t*K,K);
        System.arraycopy(original,0,prior,0,K);
        mask=(1<<top[0])|(1<<top[1])|(1<<top[2]);
        last=t;
        if(audit!=null){audit.observations++;if(acting)audit.slots++;}
        return true;
    }
    void copy(double[] into){System.arraycopy(original,0,into,0,K);}
    // Reject any pair whose tie handling changes another member of
    // the top three. Compare the exact readout used by live scoring.
    private boolean achievable(int i,int j,double[] out,int at){
        double a=original[i],b=original[j];if(!(a>b))return false;
        original[i]=b;original[j]=a;
        ReplayEvaluatorR27.top3(original,test);
        int next=(1<<test[0])|(1<<test[1])|(1<<test[2]);
        boolean exact=next==((mask^(1<<i))|(1<<j));
        for(int k=0;k<3;k++)exact&=original[test[k]]==prior[top[k]];
        if(exact&&out!=null)System.arraycopy(original,0,out,at,K);
        original[i]=a;original[j]=b;
        return exact;
    }
    // Zeros of the assignment matrix are excluded by the KT prior.
    // Compare every feasible exchange, including the first two ranks.
    // The calendar is already frozen. A hold can never become a bet.
    boolean nominate(int id,double[] table,int offset,long ordinal){
        if(!acting||cut==Cut.FROZEN)return false;
        double lift=0;int chosen=0;
        for(int k=0;k<3;k++){
            int i=top[k];
            for(int j=0;j<K;j++)if((mask&(1<<j))==0){
                double difference=table[offset+j]-table[offset+i];
                if(difference>lift&&achievable(i,j,null,0)){
                    lift=difference;chosen=i*K+j;
                }
            }
        }
        offer[id]=chosen;
        if(chosen==0)return false;
        if(audit!=null)audit.proposed[id/A]++;
        double w=cut==Cut.NO_GATE?1.:route[id].support(ordinal,MARKS[id/A]);
        support[id]=w*lift;
        return w>0;
    }
    boolean finish(long ordinal,double[] out,int at){
        horizon.freeze();
        if(!acting)return false;
        for(int i=0;i<EXPERTS;i++)if(offer[i]!=0)
            jointValue[offer[i]]+=support[i]*(cut==Cut.NO_CONTEXT?1.:horizon.weight(i));
        for(int i=1;i<jointValue.length;i++)
            if(jointValue[i]>jointValue[electedMove])electedMove=i;
        if(electedMove==0)return false;
        if(audit!=null)audit.offered++;
        // An expert that wins an adaptive contest must still generalize
        // as the actual elected stream. Settle even vetoed choices.
        if(cut!=Cut.NO_GATE&&elected.support(ordinal,MARKS[H-1])<=0)return false;
        usedMove=electedMove;
        need(achievable(usedMove/K,usedMove%K,out,at));
        if(audit!=null)audit.exchanged++;
        return true;
    }
}
