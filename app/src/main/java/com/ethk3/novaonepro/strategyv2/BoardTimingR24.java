package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * A learned action rule on a complete field. All ten K3s are fixed before
 * we pick the exposure. Revealing an issue contributes at most one unit of
 * information per component, even if all ten rows are usable. Learning includes
 * waits. Scored probabilities stay with the original model and are not replaced
 * by a selection utility.
 */
final class BoardTimingR24 {
    static final int TAG=-24,CONTEXT=0,CONTRAST=1,CHANGE=2;
    static final String OP="R24_JOINT_ACTION",KEY="boardActionR24";
    static final int COST=4096;
    private static final String[] LABELS={"联合条件校准","同期对照差","跨期结构迁移"};
    private static void check(boolean ok){if(!ok)throw new IllegalArgumentException("R24_JOINT_RULE");}

    // The syntax is independent from the predictor. A complete rule and the
    // estimator it uses must be part of the canonical policy, never its notes.
    static final class Form {
        final int kind,a,b;
        Form(int[] code){
            check(code.length==4&&code[0]==TAG);
            kind=code[1];a=code[2];b=code[3];
            if(kind==SourceMigrationR35.KIND){
                check(a>=0&&a<K&&b>=0&&b<K);
                return;
            }
            if(kind==PooledWaitR35.KIND){
                check(a==0&&b==1); // one canonical spelling, no feature aliases
                return;
            }
            check((kind==BoardComplementR35.KIND||kind==BoardFilterR24.KIND||kind==BoardRenewalR24.KIND||kind==BoardOpportunityR24.KIND||kind>=0&&kind<LABELS.length)&&a>=0&&a<b&&b<BoardRowsR24.N);
        }
        String label(){
            if(kind==SourceMigrationR35.KIND)return "跨期迁移 · 上期位置 "+(a+1)+" → 本期位置 "+(b+1)
                    +" · 来源迁移与未选期命中分别检验，保留原选位和三号码";
            if(kind==PooledWaitR35.KIND)return PooledWaitR35.LABEL+" · 只根据已揭晓的未选期计算，保留原选位置和三号码";
            String name=kind==BoardComplementR35.KIND?BoardComplementR35.LABEL:
                    kind==BoardFilterR24.KIND?BoardFilterR24.LABEL:
                    kind==BoardRenewalR24.KIND?BoardRenewalR24.LABEL:
                    kind==BoardOpportunityR24.KIND?BoardOpportunityR24.LABEL:LABELS[kind];
            String axes=kind==BoardComplementR35.KIND?BoardComplementR35.axis(a)+" × "+BoardComplementR35.axis(b):
                    BoardRowsR24.AXES[a]+" × "+BoardRowsR24.AXES[b];
            return name+" · "+axes+
                    " · 用已揭晓的十位结果动态学习，原选位置和三号码不变";
        }
        int group(BoardRowsR24 rows,int t,int i){
            int z=rows.coordinates(t,i);
            int mask=((z>>>a)&1)|(((z>>>b)&1)<<1);
            if(kind!=CHANGE)return mask;
            int prior=t==0||rows.members(t-1,i)==0?-1:rows.coordinates(t-1,i);
            return prior<0?16+mask:mask+4*(((prior>>>a)&1)|(((prior>>>b)&1)<<1));
        }
    }
    static boolean uses(PolicySpecR27 p){return p!=null&&p.program!=null&&p.program.joint!=null;}
    static RuleProgramR24 rule(int kind,int a,int b){return new RuleProgramR24(TAG,kind,a,b);}

    private static final int GLOBAL=20,ALL=21,ARM=22;
    // Observations with long delays have correspondingly less influence.
    // A context may be shared by several positions, so first pool it inside
    // that issue. Signed peer differences have their own zero-centred prior.
    private static final class Bank {
        final double decay;
        final double[] sum=new double[ARM],weight=new double[ARM];
        Bank(int span){decay=StrictMath.pow(.5,1./span);}
        void tick(){
            for(int j=0;j<ARM;j++){sum[j]*=decay;weight[j]*=decay;}
        }
        void add(int g,double value,double support){
            sum[g]+=value*support;weight[g]+=support;
        }
        double estimate(int bin,int kind){
            double avg=sum[ALL]/(weight[ALL]+32.);
            double selected=(sum[GLOBAL]+24.*avg)/(weight[GLOBAL]+24.);
            double prior=kind==CONTRAST?0.:avg;
            double local=(sum[bin]+12.*prior)/(weight[bin]+12.);
            return kind==CONTRAST?selected+local:selected+(local-avg);
        }
    }
    static final class Record {
        final int t;
        final long due;
        final double[] forecasts=new double[BoardFieldR24.SPANS.length];
        double baseline;
        int waitGroup=-1;
        BoardOpportunityR24.Issued rank;
        BoardRenewalR24.Issued renewal;
        BoardFilterR24.Issued filter;
        Record(int issued,long at){t=issued;due=at;}
    }
    private static final Comparator<Record> ORDER=Comparator.comparingLong((Record r)->r.due).thenComparingInt(r->r.t);

    final Form form;
    final ReplayDatasetR27 d;
    final int[][] labels;
    final BoardFieldR24.Tape field;
    final PriorityQueue<Record> pending=new PriorityQueue<>(ORDER);
    final Bank[] bank=new Bank[BoardFieldR24.SPANS.length];
    final double[] successes=new double[GLOBAL],support=new double[GLOBAL];
    final double[] ownership=new double[BoardFieldR24.SPANS.length];
    BoardOpportunityR24 opportunity;
    BoardRenewalR24 renewal;
    BoardFilterR24 filter;
    BoardComplementR35 complement;
    PooledWaitR35 pooled;
    SourceMigrationR35 migration;
    int learned,last=-1;
    private long cutoff=-1;
    double predicted,advantage,comparison,localSupport;
    BoardTimingR24(Form f,ReplayDatasetR27 source,int[][] y,BoardFieldR24.Tape tape){
        check(f!=null&&source!=null&&y!=null&&tape!=null);
        form=f;d=source;labels=y;field=tape;reset();
    }
    private void reset(){
        opportunity=form.kind==BoardOpportunityR24.KIND?new BoardOpportunityR24():null;
        renewal=form.kind==BoardRenewalR24.KIND?new BoardRenewalR24():null;
        filter=form.kind==BoardFilterR24.KIND?new BoardFilterR24():null;
        complement=form.kind==BoardComplementR35.KIND?new BoardComplementR35():null;
        if(form.kind==SourceMigrationR35.KIND){
            if(migration==null)migration=new SourceMigrationR35(form.a,form.b);
            else migration.discontinuity();
        }
        pooled=form.kind==PooledWaitR35.KIND?new PooledWaitR35():null;
        learned=0;pending.clear();Arrays.fill(ownership,1./ownership.length);
        for(int j=0;j<bank.length;j++)bank[j]=new Bank(BoardFieldR24.SPANS[j]);
    }
    private void settle(Record q,int t){
        int then=q.t,site=field.at(then)-1,win=0,chosen=-1;
        check(then<t&&site>=0&&site<K);
        if(filter!=null){filter.settle(this,q,t);learned++;return;}
        if(opportunity!=null||renewal!=null||complement!=null||pooled!=null||migration!=null){
            int number=labels[then][site];
            check(number>=1&&number<=K);
            int hit=(field.rows.members(then,site)>>>(number-1))&1;
            if(migration!=null)migration.settle(q,labels[then][form.b],hit);
            else if(pooled!=null)pooled.settle(q,hit);
            else if(complement!=null)complement.settle(q,hit,t-then-1);
            else if(renewal!=null)renewal.settle(this,q,hit,t-then-1);
            else opportunity.settle(this,q,hit,t-then-1);
            learned++;
            return;
        }
        Arrays.fill(successes,0.);Arrays.fill(support,0.);
        int[] draw=labels[then];
        for(int i=0;i<K;i++){
            int bin=form.group(field.rows,then,i),v=draw[i];
            check(v>=1&&v<=K);
            int hit=(field.rows.members(then,i)>>>(v-1))&1;
            win+=hit;
            if(i==site)chosen=hit;
            successes[bin]+=hit;support[bin]++;
        }
        double mean=(double)win/K;
        double ref=chosen-q.baseline,total=0.;
        for(int h=0;h<bank.length;h++){
            var b=bank[h];
            double w=StrictMath.pow(b.decay,t-then-1);
            b.add(ALL,mean-.30,w);b.add(GLOBAL,chosen-.30,w);
            for(int bin=0;bin<GLOBAL;bin++){
                double n=support[bin];
                if(n==0)continue;
                double y=successes[bin]/n;
                if(form.kind==CONTRAST){
                    if(n==K)continue;
                    // Conditional forecast compared with the disjoint group
                    // in this very draw. No other timestamp is substituted.
                    double contrast=y-(win-successes[bin])/(K-n);
                    b.add(bin,contrast*(K-n)/K,w*n/K);
                }else b.add(bin,y-.30,w*n/K);
            }
            double err=chosen-q.forecasts[h];
            double excess=err*err-ref*ref;
            // Fixed-share Brier experts. A long successful prefix must not
            // monopolize a new regime. The same one chosen hit trains every
            // expert, including on periods in which this child abstained.
            ownership[h]*=StrictMath.exp(-2.*excess);
            total+=ownership[h];
        }
        double share=1./BoardFieldR24.SPANS[1];
        for(int h=0;h<bank.length;h++)ownership[h]=(1.-share)*ownership[h]/total+share/bank.length;
        learned++;
    }
    // Advance on every scheduled row, even when the current site is absent.
    void advance(int t){
        check(t==last+1);last=t;
        long now=d.causal.before(t);
        if(t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(cutoff<=0||now<=cutoff)))reset();
        cutoff=now;
        if(!d.legacyIdentityR31&&now<=0)return;
        if(complement!=null)complement.tick();
        else if(filter!=null)filter.tick();
        else if(renewal!=null)renewal.tick();
        else if(opportunity!=null)opportunity.tick();
        else if(pooled==null&&migration==null)for(Bank b:bank)b.tick();
        while(!pending.isEmpty()&&(d.legacyIdentityR31||pending.peek().due<=now)){
            if(pending.size()>1)CooperativeContinuationR26.poll();
            Record r=pending.remove();
            check(d.legacyIdentityR31||d.recordedDrawKnownByR341(r.t,now));
            settle(r,t);
        }
    }
    private int emitted=-1;
    double utility(int t,double mass){
        int site=field.at(t)-1;
        check(last==t&&emitted<t&&site>=0&&site<K&&Double.isFinite(mass)&&mass>=0&&mass<=1.+1e-12);
        emitted=t;
        Record r=new Record(t,d.legacyIdentityR31?t:d.knownAtR31[t]);
        r.baseline=Math.min(1.,mass);
        if(migration!=null){
            double priority=migration.issue(this,r,site);
            retain(r,t);return priority;
        }
        if(pooled!=null||complement!=null){
            double priority=pooled!=null?pooled.issue(this,r,site):complement.issue(this,r,site);
            retain(r,t);return priority;
        }
        if(filter!=null){
            double priority=filter.issue(this,r,t);
            retain(r,t);return priority;
        }
        if(opportunity!=null||renewal!=null){
            double value=renewal!=null?renewal.issue(this,r,t):opportunity.issue(this,r,t);
            retain(r,t);return value;
        }
        int bin=form.group(field.rows,t,site);
        double total=0.,gain=0.,reliability=0.;
        for(int i=0;i<bank.length;i++){
            Bank b=bank[i];
            double g=b.estimate(bin,form.kind);
            double odds=Math.max(.001,Math.min(.999,.30+g));
            r.forecasts[i]=odds;
            // Only scores frozen before their outcomes can alter expert odds.
            double w=ownership[i];
            total+=w;gain+=w*g;
            reliability+=w*b.weight[bin]/(12.+b.weight[bin]);
        }
        comparison=0.;localSupport=0.;
        for(int i=0;i<bank.length;i++){
            Bank b=bank[i];
            comparison+=ownership[i]*b.sum[GLOBAL]/(b.weight[GLOBAL]+24.);
            localSupport+=b.weight[bin];
        }
        predicted=Math.max(.001,Math.min(.999,.30+gain/total));
        advantage=predicted-.30;
        retain(r,t);
        // Conservatively blend with the original ranking when local support
        // is sparse. This quantity is for ordering only; never stored as pHit.
        double rho=reliability/total;
        return rho*predicted+(1.-rho)*r.baseline;
    }
    private void retain(Record r,int t){
        // No decision depends on the eventual reveal timestamp.
        if(!field.holdLearning&&!d.causal.placeholder(t)&&(d.legacyIdentityR31||d.recordedDrawKnownByR341(t,Long.MAX_VALUE)))
            pending.add(r);
    }
    boolean accept(boolean ranked,boolean reference){
        if(migration!=null)return migration.decide(ranked,reference);
        if(pooled!=null)return pooled.decide(ranked,reference);
        if(complement!=null)return complement.decide(ranked,reference);
        if(filter!=null)return filter.decide(ranked,reference,learned);
        if(renewal!=null)return renewal.decide(ranked,reference,learned,predicted);
        if(opportunity!=null)return opportunity.decide(ranked,reference,learned);
        if(learned<ScoreCalendarR24.MIN||localSupport==0.)return false;
        if(form.kind==CONTEXT)return reference&&ranked&&advantage>0.;
        if(form.kind==CONTRAST)return ranked&&advantage>Math.max(0.,comparison);
        // A changed relationship may add as well as remove exposures. The
        // prior score alone cannot activate a negatively learned transition.
        return advantage>0.&&(reference&&advantage>=comparison||ranked&&advantage>comparison);
    }
}
