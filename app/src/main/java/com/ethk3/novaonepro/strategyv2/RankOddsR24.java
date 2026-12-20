package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RankFieldR24.*;

/**
 * Conditional residuals of the full forecaster in its own coordinates.
 * A direction i -> j asks whether the surprise at i in the PREVIOUS
 * observable issue explains a residual at j NOW. Both endpoints may be
 * interaction features, so an edge can condition a joint law on another
 * joint law. The orientation, strength, posterior odds and reset times
 * are fitted from receipts. There is no response table in the policy.
 *
 * Let u_j(d) be centred under the frozen base distribution p, with
 * |u| <= 1. Each path has normalized density p(d)*(1+b*v_i*u_j(d)),
 * |b| < 1, v_i the earlier revealed surprise. Its prequential score
 * relative to the base is log1p(b*v_i*u_j(y)). Keep one unit of prior
 * mass on the unmodified forecast and distribute one unit over ALL
 * paths. This is an online coding comparison, not inferential evidence.
 */
final class RankOddsR24 {
    static final int PATHS=DIM*DIM,WORK=6144;
    static final double PRICE=StrictMath.log(PATHS);
    static final class Frame {
        int t=-1;
        boolean linked;
        final double[][] residual=new double[DIM][K];
        final double[] exposure=new double[PATHS],past=new double[DIM];
        final int[] identity=new int[PATHS];
        void observe(int y,double[] out){
            for(int i=0;i<DIM;i++)out[i]=residual[i][y];
        }
    }
    private final double[] score=new double[PATHS],information=new double[PATHS];
    private final double[] logOdds=new double[PATHS],reverse=new double[PATHS];
    private final int[] epoch=new int[PATHS],count=new int[PATHS];
    private final double[] projection=new double[DIM];
    private final boolean mayRestart;
    int scored,changed,resets,stale,alone,dominant,edge=-1;
    double high;
    RankOddsR24(boolean mayRestart){this.mayRestart=mayRestart;}
    void clear(){
        for(int i=0;i<PATHS;i++)restart(i);
    }
    private void restart(int i){
        score[i]=information[i]=logOdds[i]=reverse[i]=0.;
        epoch[i]++;count[i]=0;
    }
    double odds(int path){return logOdds[path];}
    int samples(int path){return count[path];}
    double coefficient(int path){
        // A signed, online ridge estimate of residual slope with
        // bounded influence. No branch searches historical win rates.
        double s=score[path];
        return s/(1.+information[path]+Math.abs(s));
    }
    boolean issue(Frame f,int t,double[][] x,double[] p,boolean active,double[] previous){
        f.t=t;f.linked=previous!=null;
        for(int j=0;j<DIM;j++){
            var u=f.residual[j];
            double mean=dot(x[j],p),range=0.;
            for(int d=0;d<K;d++){
                u[d]=x[j][d]-mean;range=Math.max(range,Math.abs(u[d]));
            }
            if(range<1.e-10)Arrays.fill(u,0.);
            else for(int d=0;d<K;d++)u[d]/=range;
        }
        if(!f.linked)return active;
        System.arraycopy(previous,0,f.past,0,DIM);
        System.arraycopy(epoch,0,f.identity,0,PATHS);
        Arrays.fill(projection,0.);
        int leader=0;
        for(int k=1;k<PATHS;k++)if(logOdds[k]>logOdds[leader])leader=k;
        double max=Math.max(PRICE,logOdds[leader]);
        double weight=StrictMath.exp(PRICE-max);
        for(int k=0;k<PATHS;k++){
            double exposure=f.exposure[k]=coefficient(k)*previous[k/DIM];
            double w=StrictMath.exp(logOdds[k]-max);
            weight+=w;projection[k%DIM]+=w*exposure;
        }
        // A prediction that was flat retains its hold unless at least
        // one individual path pays the entire direction index code.
        boolean paid=logOdds[leader]>PRICE;
        if(!active&&!paid)return false;
        if(paid){
            dominant++;
            if(logOdds[leader]>high){high=logOdds[leader];edge=leader;}
        }
        double norm=0.,motion=0.,lo=1.,hi=0.;
        for(int d=0;d<K;d++){
            double r=0.;
            for(int j=0;j<DIM;j++)r+=projection[j]*f.residual[j][d];
            double before=p[d];
            p[d]*=1.+r/weight;
            if(!(p[d]>0.)||!Double.isFinite(p[d]))throw new IllegalStateException("R24_PATH_SUPPORT");
            motion+=Math.abs(before-p[d]);norm+=p[d];
            lo=Math.min(lo,p[d]);hi=Math.max(hi,p[d]);
        }
        if(Math.abs(norm-1.)>1.e-8)throw new IllegalStateException("R24_PATH_DENSITY");
        for(int d=0;d<K;d++)p[d]/=norm;
        if(motion>1.e-10)changed++;
        if(hi-lo<=1.e-11)return false;
        if(!active)alone++;
        return true;
    }
    void settle(Frame f,int now,int y){
        if(f.t<0||now<=f.t||y<0||y>=K)throw new IllegalStateException("R24_PATH_TICKET");
        f.t=-1;
        if(!f.linked)return;
        scored++;
        for(int k=0;k<PATHS;k++){
            // A delayed observation cannot train a path that replaced
            // the original one while the outcome was outstanding.
            if(f.identity[k]!=epoch[k]){stale++;continue;}
            double z=f.residual[k%DIM][y],x=f.past[k/DIM]*z,tilt=f.exposure[k]*z;
            double value=StrictMath.log1p(tilt);
            logOdds[k]+=value;
            score[k]+=x;information[k]+=x*x;count[k]++;
            if(!mayRestart)continue;
            // Accumulating support for the opposite sign relative to
            // the predictions that were actually available. Charge for
            // a direction and a possible start before dropping a path.
            reverse[k]=Math.max(0.,reverse[k]+StrictMath.log1p(-tilt)-value);
            if(reverse[k]>PRICE+StrictMath.log1p(count[k])){
                restart(k);resets++;
            }
        }
    }
    Map<String,Object> record(){
        var m=new LinkedHashMap<String,Object>();
        m.put("scored",scored);m.put("changed",changed);m.put("dominant",dominant);
        m.put("reopened",alone);m.put("retired",resets);m.put("stale",stale);
        m.put("edge",edge);m.put("peak",high);return m;
    }
}
