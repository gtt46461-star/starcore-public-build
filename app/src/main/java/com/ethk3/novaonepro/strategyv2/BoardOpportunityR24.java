package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * Learn when the already chosen K3 is useful. Train on both acted and
 * skipped forecasts. One response per origin, irrespective of how many
 * other positions would have hit. Neither the candidate nor the site's
 * number set can be revised by this learner.
 *
 * For past positives p and negatives n, the mean pair difference is
 * E[x_p - x_n]. Its covariance is Cov[x_p] + Cov[x_n]. Recover these
 * quantities from discounted first and second moments, never materialize
 * the quadratic list of pairs or mistake its size for sample support.
 */
final class BoardOpportunityR24 {
    static final int KIND=8,D=10,COST=12288;
    static final String LABEL="命中与未中配对排序";
    static final double BASE=.30;
    static final class Issued {
        final double[] x=new double[D];
        boolean ranked,original;
        double predict;
    }
    static final class Moments {
        final double[] mean=new double[D],scatter=new double[D*D];
        double mass;
        void fade(double scale){
            mass*=scale;
            for(int i=0;i<scatter.length;i++)scatter[i]*=scale;
        }
        void add(double[] x,double w){
            if(w==0.)return;
            double total=mass+w,share=w/total,scale=share*mass;
            for(int i=0;i<D;i++){
                double a=scale*(x[i]-mean[i]);
                for(int j=0;j<=i;j++)scatter[i*D+j]+=a*(x[j]-mean[j]);
            }
            for(int i=0;i<D;i++)mean[i]+=share*(x[i]-mean[i]);
            mass=total;
        }
    }
    static final class Window {
        final Moments hit=new Moments(),miss=new Moments();
        final double decay;
        // Score the predeclared rank against equal-cost abstentions and
        // the original action on exactly the same opportunities.
        double delta,extra,challenged,win,other,otherWin,rankSquares,otherSquares;
        Window(int span){decay=StrictMath.exp(StrictMath.log(.5)/span);}
        void tick(){
            hit.fade(decay);miss.fade(decay);
            rankSquares*=decay*decay;otherSquares*=decay*decay;
            delta*=decay;extra*=decay;challenged*=decay;win*=decay;other*=decay;otherWin*=decay;
        }
        void observe(Issued q,int success,int delay){
            double w=StrictMath.pow(decay,delay);
            (success==1?hit:miss).add(q.x,w);
            if(q.ranked){challenged+=w;win+=w*success;rankSquares+=w*w;}
            else{other+=w;otherWin+=w*success;otherSquares+=w*w;}
            int diff=(q.ranked?1:0)-(q.original?1:0);
            delta+=w*diff*(100*success-WinEnvelopeR24.MIN);extra+=w*Math.abs(diff);
        }
        boolean supports(){
            // No feedback before both kinds of opportunity have settled.
            // Effective sample sizes for unequal decay weights. Absolute
            // support must still be current; a vanished arm cannot pass.
            return extra>0.&&delta>0.&&challenged>=1.&&other>=1.&&
                    challenged*challenged>=8.*rankSquares&&other*other>=8.*otherSquares&&
                    win*other>otherWin*challenged&&100*win>=WinEnvelopeR24.MIN*challenged;
        }
    }
    final Window[] windows=new Window[BoardFieldR24.SPANS.length];
    final double[] matrix=new double[D*D],beta=new double[D];
    Issued pending;
    BoardOpportunityR24(){
        for(int j=0;j<windows.length;j++)windows[j]=new Window(BoardFieldR24.SPANS[j]);
    }

    // Features are invariant to a common relabeling of digits and sites.
    // Condition on a learned pair of axes. Count the selected row once.
    static void encode(double[] x,BoardFieldR24.Tape tape,int t,BoardTimingR24.Form f,double mass){
        int selected=tape.at(t)-1,old=t>0?tape.at(t-1)-1:-1;
        var rows=tape.rows;
        int top=rows.members(t,selected);
        int a=0,b=0,pair=0,same=0,shared=0,duplicates=0,retained=0;
        int mask=(1<<f.a)|(1<<f.b);
        int z=rows.coordinates(t,selected)&mask;
        for(int i=0;i<K;i++){
            int state=rows.coordinates(t,i)&mask;
            if((state&(1<<f.a))!=0)a++;
            if((state&(1<<f.b))!=0)b++;
            if(state==mask)pair++;
            if(state==z)same++;
            int m=rows.members(t,i);
            if(Integer.bitCount(m)!=3)throw new IllegalStateException("ACTION_RANK_FIELD");
            int common=Integer.bitCount(m&top);
            if(i!=selected){
                shared+=common;
                duplicates+=common*(common-1)/2;
            }
            if(old>=0)retained+=Integer.bitCount(m&rows.members(t-1,i));
        }
        x[0]=((z>>>f.a)&1)-a/(double)K;
        x[1]=((z>>>f.b)&1)-b/(double)K;
        x[2]=x[0]*x[1];
        x[3]=(K*pair-a*b)*4./(K*K);
        x[4]=(K-same)/(double)K;
        // The intersection size determines the exact covariance of
        // two three-number hits under a uniform shared permutation.
        x[5]=shared/(3.*(K-1))-.30;
        x[6]=duplicates/(3.*(K-1));
        x[7]=old<0?0.:(Integer.bitCount(top&rows.members(t-1,selected))-retained/(double)K)/3.;
        x[8]=old<0?0.:Integer.bitCount(top&rows.members(t-1,old))/3.-.30;
        x[9]=(mass-BASE)/(mass+BASE);
    }
    double estimate(Window v,double[] x){
        double h=v.hit.mass,m=v.miss.mass;
        double odds=StrictMath.log((h+BASE*ScoreCalendarR24.MIN)/(m+(1.-BASE)*ScoreCalendarR24.MIN));
        if(h<=0.||m<=0.)return BASE;
        // Solve a regularized within-pair covariance system. The harmonic
        // support gives rare positives less leverage. The ridge is positive
        // even if two or more of the structural axes coincide.
        double ridge=1./h+1./m;
        for(int i=0;i<D;i++){
            for(int j=0;j<=i;j++){
                int k=i*D+j;
                double a=v.hit.scatter[k]/h+v.miss.scatter[k]/m+(i==j?ridge:0.);
                for(int r=0;r<j;r++)a-=matrix[i*D+r]*matrix[j*D+r];
                if(i==j){
                    if(!(a>0.))throw new IllegalStateException("ACTION_RANK_COVARIANCE");
                    matrix[k]=StrictMath.sqrt(a);
                }else matrix[k]=a/matrix[j*D+j];
            }
            double diff=2.*(v.hit.mean[i]-v.miss.mean[i]);
            for(int j=0;j<i;j++)diff-=matrix[i*D+j]*beta[j];
            beta[i]=diff/matrix[i*D+i];
        }
        for(int i=D-1;i>=0;i--){
            for(int j=i+1;j<D;j++)beta[i]-=matrix[j*D+i]*beta[j];
            beta[i]/=matrix[i*D+i];
            odds+=beta[i]*(x[i]-.5*(v.hit.mean[i]+v.miss.mean[i]));
        }
        return 1./(1.+StrictMath.exp(-Math.max(-6.,Math.min(6.,odds))));
    }
    void tick(){for(var v:windows)v.tick();pending=null;}
    double issue(BoardTimingR24 owner,BoardTimingR24.Record q,int t){
        var r=new Issued();
        encode(r.x,owner.field,t,owner.form,q.baseline);
        double support=0.,p=0.;
        for(int h=0;h<windows.length;h++){
            Window v=windows[h];double weight=owner.ownership[h];
            double opportunity=estimate(v,r.x);
            q.forecasts[h]=opportunity;
            support+=weight*Math.min(v.hit.mass,v.miss.mass);
            p+=weight*opportunity;
        }
        owner.localSupport=support;
        owner.predicted=r.predict=p;owner.advantage=p-BASE;
        q.rank=pending=r;return p;
    }
    void settle(BoardTimingR24 owner,BoardTimingR24.Record q,int hit,int delay){
        if(q.rank==null||delay<0)throw new IllegalStateException("ACTION_RANK_RECEIPT");
        double total=0.;
        for(int i=0;i<windows.length;i++){
            Window v=windows[i];
            v.observe(q.rank,hit,delay);
            double error=q.forecasts[i]-hit;
            owner.ownership[i]*=StrictMath.exp(-2.*error*error*StrictMath.pow(v.decay,delay));
            total+=owner.ownership[i];
        }
        for(int i=0;i<windows.length;i++)
            owner.ownership[i]=.99*owner.ownership[i]/total+.01/windows.length;
        q.rank=null;
    }
    boolean decide(boolean ranked,boolean original,int learned){
        var q=pending;
        if(q==null)throw new IllegalStateException("ACTION_RANK_ISSUE");
        pending=null;
        // Record a challenger even if its action is vetoed. Otherwise the
        // system could never learn whether an abstention was worthwhile.
        q.original=original;
        q.ranked=ranked&&100*q.predict>=WinEnvelopeR24.MIN;
        if(learned<ScoreCalendarR24.MIN||!q.ranked)return false;
        boolean recent=false,longer=false;
        for(int h=0;h<windows.length;h++)if(windows[h].supports()){
            if(h<2)recent=true;else longer=true;
        }
        return recent&&longer;
    }
}
