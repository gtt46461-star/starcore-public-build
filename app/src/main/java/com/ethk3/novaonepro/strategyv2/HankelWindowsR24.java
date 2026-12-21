package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.HankelTraceR24.*;
import static com.ethk3.novaonepro.strategyv2.HankelModeR24.Mode;
import static com.ethk3.novaonepro.strategyv2.HankelProgramR24.Cut;

/**
 * Prequential dictionary of learned quadratic forms. An expanding fit
 * retains distinct earlier scales. A second fit starts at a detected
 * adverse change, without dropping observations from the expanding fit.
 * All coefficients are estimated on later forecasts, using the exact
 * expected responses under the base distribution at their issue time.
 */
final class HankelWindowsR24 {
    // 70..8960 is the complete doubling ladder for the 10,000-row
    // execution envelope. No limit on replacements across executions.
    static final int LEVELS=32-Integer.numberOfLeadingZeros(CAP/TERMS),SIZE=2*LEVELS;
    static final class Prefix {
        final HankelModeR24 fit;
        Mode last;
        int span,attempts;
        Prefix(boolean path){fit=new HankelModeR24(path);}
        void reset(){fit.begin(TERMS);last=null;span=0;}
        boolean add(double[] x,double[] previous,double u,double v){
            fit.observe(x,previous,u,v);
            int at=fit.observed(),units=at/TERMS;
            if(at%TERMS!=0||Integer.bitCount(units)!=1)return false;
            attempts++;span=at;
            last=fit.propose();
            return true;
        }
    }
    static final class Term {
        final Mode mode;
        final int serial,first,span;
        double against=Double.NEGATIVE_INFINITY;
        int observed;
        Term(Prefix p,int serial,int now){
            mode=p.last;span=p.span;first=now;this.serial=serial;
        }
        boolean adverse(double score){
            double v=-StrictMath.log((double)(observed+1)*(observed+2));
            double top=Math.max(against,v);
            against=top+StrictMath.log1p(StrictMath.exp(Math.min(against,v)-top))
                    +StrictMath.log1p(-.5*squash(score));
            observed++;
            return against>StrictMath.log(2.*(serial+1.));
        }
    }
    static final class Exposure {
        final int[] ids=new int[SIZE];
        final double[] z=new double[SIZE];
        final HankelIssueR24.Law initial=new HankelIssueR24.Law(),applied=new HankelIssueR24.Law();
        double u,v;
        int active,used;
    }
    final Prefix lifetime,local;
    private final Term[] terms=new Term[SIZE];
    // Bounded nonnegative least-squares projection in response space.
    // A negative conditional contribution shrinks to zero. Off-diagonal
    // entries remove repeated information from overlapping epochs.
    private final double[] gram=new double[SIZE*SIZE],align=new double[SIZE],beta=new double[SIZE];
    private final boolean enabled,adaptive,expand,retract,oriented;
    private boolean dirty;
    private int localFrom=-1;
    int born,retired,changes,obsoleted,issues,used,learned,stale,maxScale,exposed;
    int common,edits,won,lost,localBorn,localUsed;
    final List<Object> templates=new ArrayList<>();
    double whole,target;
    HankelWindowsR24(boolean path,Cut cut){
        oriented=path;enabled=cut!=Cut.NO_RANGE&&cut!=Cut.LINEAR&&cut!=Cut.RAW_LINEAR;
        adaptive=cut!=Cut.NO_RENEWAL;expand=cut!=Cut.NO_LONG;
        retract=cut!=Cut.NO_RETRACT&&cut!=Cut.NO_PRUNE;
        lifetime=new Prefix(path);local=new Prefix(path);
    }
    private void drop(int slot){
        if(terms[slot]==null)return;
        for(int k=0;k<SIZE;k++)gram[k*SIZE+slot]=gram[slot*SIZE+k]=0.;
        retired++;terms[slot]=null;beta[slot]=align[slot]=0.;dirty=true;
    }
    void reset(){
        for(int i=0;i<SIZE;i++)drop(i);
        localFrom=-1;lifetime.reset();local.reset();
    }
    private void insert(Prefix p,int now,boolean recent){
        if(p.last==null)return;
        int slot=(recent?LEVELS:0)+Integer.numberOfTrailingZeros(p.span/TERMS);
        if(terms[slot]!=null)throw new IllegalStateException("R24_RANGE_DUPLICATE");
        maxScale=Math.max(maxScale,p.span);if(recent)localBorn++;
        terms[slot]=new Term(p,++born,now);
        if(!recent)templates.add(Arrays.asList(now,p.span,p.last.key()));
    }
    private void solve(){
        if(!dirty)return;
        Arrays.fill(beta,0.);
        // Gauss-Seidel coordinate descent. Reconstruct from sufficient
        // statistics alone. No provider order or persisted warm start.
        for(int pass=0;pass<SIZE;pass++){
            double delta=0.;
            for(int j=0;j<SIZE;j++)if(terms[j]!=null){
                double s=align[j];
                for(int k=0;k<SIZE;k++)if(k!=j)s-=gram[j*SIZE+k]*beta[k];
                double next=Math.max(0.,s/(1.+gram[j*SIZE+j]));
                delta=Math.max(delta,Math.abs(next-beta[j]));
                beta[j]=next;
            }
            if(delta<1.e-12)break;
        }
        dirty=false;
    }
    void issue(HankelIssueR24 f,HankelIssueR24.Solver solver,double u,double v){
        var w=f.window;w.u=w.v=0.;w.active=w.used=0;
        if(!enabled||f.mask==0||oriented&&!f.adjacent)return;
        solve();
        boolean shortRange=false;
        for(int j=0;j<SIZE;j++){
            Term term=terms[j];
            if(term==null){w.ids[j]=0;continue;}
            if(f.time<term.first)throw new IllegalStateException("R24_RANGE_EARLY");
            w.ids[j]=term.serial;w.active++;
            var m=term.mode;
            w.z[j]=m.value(f.x,f.previous);
            double value=w.z[j]*beta[j];
            if(value!=0.){
                w.u+=value*m.first;w.v+=value*m.second;w.used++;
                shortRange|=j>=LEVELS;
            }
        }
        if(w.active>0){
            issues++;exposed+=w.active;
            if(w.used>0)used++;
            if(shortRange)localUsed++;
            solver.evaluate(f,w.initial,u,v);
            if(w.used>0)solver.evaluate(f,w.applied,u+w.u,v+w.v);
        }
    }
    private void compare(Exposure w,int actual,double u,double v){
        if(w.used==0)return;
        var a=w.initial;var b=w.applied;
        whole+=b.log(u,v)-a.log(u,v);
        target+=StrictMath.log(b.p[actual]/a.p[actual]);
        if(!a.active()||!b.active())return;
        common++;
        if(a.k3!=b.k3){
            edits++;int hit=b.hit(actual)-a.hit(actual);
            if(hit>0)won++;if(hit<0)lost++;
        }
    }
    private void learn(Exposure w,double u,double v,int now){
        u-=w.initial.expectedU;v-=w.initial.expectedV;
        boolean restart=false;
        for(int j=0;j<SIZE;j++){
            if(w.ids[j]==0)continue;
            var q=terms[j];
            if(q==null||q.serial!=w.ids[j]){stale++;continue;}
            var z=q.mode;
            double value=w.z[j]*(u*z.first+v*z.second);
            if(q.adverse(value)&&retract){
                // A defeated long scale does not erase a younger local
                // fit trained strictly after its own observation period.
                if(adaptive&&(j>=LEVELS||localFrom<0||q.first>=localFrom))restart=true;
                obsoleted++;drop(j);continue;
            }
            align[j]+=value;learned++;dirty=true;
            for(int k=0;k<=j;k++){
                var other=terms[k];
                if(other==null||w.ids[k]!=other.serial)continue;
                var m=other.mode;
                double product=w.z[j]*w.z[k]*(z.first*m.first+z.second*m.second);
                double sum=gram[j*SIZE+k]+product;
                gram[j*SIZE+k]=gram[k*SIZE+j]=sum;
            }
        }
        if(restart){
            for(int k=LEVELS;k<SIZE;k++)drop(k);
            local.reset();localFrom=now;changes++;
        }
    }
    void settle(HankelIssueR24 f,int now,double u,double v,int actual){
        if(!enabled||f.mask==0||oriented&&!f.adjacent)return;
        var w=f.window;
        if(w.active>0){
            compare(w,actual,u,v);
            learn(w,u,v,now);
        }
        if(lifetime.add(f.x,f.previous,u,v)&&(expand||lifetime.span==TERMS))insert(lifetime,now,false);
        if(localFrom>=0&&f.time>=localFrom&&local.add(f.x,f.previous,u,v))insert(local,now,true);
    }
    int attempts(){return lifetime.attempts+local.attempts;}
    void check(){
        int live=0;
        for(var m:terms)if(m!=null)live++;
        if(live+retired!=born||born>attempts()||obsoleted>retired||used>issues||localUsed>used
                ||won+lost>edits||edits>common||common>used||changes>obsoleted
                ||localBorn>born||exposed<stale+learned+obsoleted||!Double.isFinite(whole+target))
            throw new IllegalStateException("R24_RANGE_INVARIANT");
    }
    List<Object> snapshot(){
        check();
        return Arrays.asList(attempts(),born,retired,obsoleted,changes,maxScale,issues,exposed,used,
                learned,stale,common,edits,won,lost,localBorn,localUsed,whole,target);
    }
}
