package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.leaf;

/**
 * Causal multi-resolution correction of the discovered model. Each
 * scale gets a full transition field, its physical slope, the two-step
 * dependence residual and the antisymmetric path-order field. For each
 * field retain the requested row and its contraction through the learned
 * expression. A class-shared fit learns a signed log-likelihood correction
 * relative to this formula, not an independent recommendation.
 *
 * One-step forecasts are dated and compared against the unchanged
 * formula on the same draws. Only the complete, on-time matrices have
 * votes. Training-only backfills can teach the conditional map but may
 * not choose the scale. Later data cannot repair a missing period.
 */
final class MatrixScalesR24 {
    static final int D=8;
    static final int[] MARKS={10,100,360,1000,2000,4000,8000};
    static int band(int width){return width<32?0:width<128?1:width<720?2:3;}
    static String title(int width){
        switch(band(width)){
            case 0:return "短期";
            case 1:return "中期";
            case 2:return "长期";
            default:return "超长期";
        }
    }
    static final class Log {
        final WindowTimingR24.Log schedules=new WindowTimingR24.Log();
        final MatrixRecallR24.Log recall=new MatrixRecallR24.Log();
        final FragmentFitR24.Log fragments=new FragmentFitR24.Log();
        final MatrixProductsR24.Log products=new MatrixProductsR24.Log();
        final int[] seen=new int[MARKS.length],trained=new int[MARKS.length],historical=new int[MARKS.length];
        final double[] weight=new double[MARKS.length],gain=new double[MARKS.length];
        int issued,settled,latest=-1,continuous,swaps,recovered,harmed,referenceHits,hits;
        double baseShare,logGain,brierGain;
        Map<String,Object> record(){
            var r=new LinkedHashMap<String,Object>();
            r.put("latest",latest);r.put("continuous",continuous);
            r.put("paired",Arrays.asList(issued,settled,swaps,recovered,harmed,referenceHits,hits));
            r.put("gain",Arrays.asList(logGain,brierGain,baseShare));
            var marks=new ArrayList<Object>();
            for(int i=0;i<MARKS.length;i++)marks.add(Arrays.asList(MARKS[i],seen[i],trained[i],
                    historical[i],weight[i],gain[i]));
            r.put("windows",marks);r.put("recall",recall.record());
            r.put("products",products.record());r.put("fragments",fragments.record());
            r.put("schedules",schedules.record());return r;
        }
        void check(){
            recall.check(issued,settled);products.check(issued,settled);
            require(settled<=issued&&swaps<=settled&&recovered+harmed<=swaps
                    &&referenceHits+recovered-harmed==hits&&hits<=settled&&referenceHits<=settled
                    &&Double.isFinite(logGain+brierGain));
            for(int i=0;i<MARKS.length;i++)require(trained[i]<=seen[i]&&seen[i]<=issued
                    &&Double.isFinite(weight[i]+gain[i]));
        }
    }
    static final class Prediction {
        final double[] x=new double[D*K],p=new double[K];
        boolean ready;
    }
    static final class Scale {
        MatrixCommonR24 common;
        int index;
        final int ticks,position;
        final MatrixWindowR24 motion,paths;
        final double[] scratch=new double[N];
        final double[] beta=new double[D],diag=new double[D],g=new double[D];
        final Prediction issue=new Prediction(),history=new Prediction();
        final double level,slope,bridge,turn;
        double odds;
        int localPaid;
        Scale(int size,int pos){
            ticks=size;position=pos;
            motion=new MatrixWindowR24(leaf(FLOW,0,ticks-1));
            paths=new MatrixWindowR24(leaf(TWIST,0,ticks-1));
            double edges=ticks-1.,pairs=ticks-2.;
            level=1./StrictMath.sqrt(edges);
            slope=1./StrictMath.sqrt(edges*(edges*edges-1.)/3.);
            bridge=1./(pairs*StrictMath.sqrt(pairs));turn=1./StrictMath.sqrt(2.*pairs);
            clear();
        }
        void clear(){
            Arrays.fill(beta,0.);Arrays.fill(diag,1.);
            issue.ready=history.ready=false;odds=1.;localPaid=0;
        }
        void measure(Prediction f,LagWordR24.Coordinates path,int anchor,double[] expression){
            if(common!=null)common.measure(index,this,f,path,anchor,expression);
            else compute(f,path,anchor,expression);
        }
        void compute(Prediction f,LagWordR24.Coordinates path,int anchor,double[] expression){
            motion.read(path,anchor,scratch);paths.read(path,anchor,scratch);
            // Contract before multiplying the two single-step means.
            // This is exactly X[target,:] times the 100-cell residual.
            double[] x=f.x;
            Arrays.fill(x,0.);
            double n=ticks-1.,m=ticks-2.;
            int time=2*anchor-ticks+2;
            for(int i=0;i<K;i++){
                double transport=expression[position*K+i];
                double cumulative=0.;
                for(int k=0;k<K;k++)cumulative+=expression[position*K+k]*paths.front[k*K+i];
                for(int j=0;j<K;j++){
                    int cell=i*K+j;
                    double value=motion.count[cell]-n/K;
                    double trend=2.*motion.time[cell]-time*motion.count[cell];
                    double direction=paths.direct[cell]-paths.reverse[cell];
                    int q=D*j;
                    x[q+4]+=transport*value;
                    x[q+5]+=transport*trend;
                    x[q+6]+=transport*m*paths.direct[cell]-cumulative*paths.back[cell];
                    x[q+7]+=transport*direction;
                    if(i==position){
                        x[q]=value;x[q+1]=trend;x[q+2]=m*paths.direct[cell];x[q+3]=direction;
                    }
                }
            }
            for(int j=0;j<K;j++){
                int q=D*j;
                for(int k=0;k<K;k++)x[q+2]-=paths.front[position*K+k]*paths.back[k*K+j];
                for(int k=0;k<=4;k+=4){
                    x[q+k]*=level;x[q+k+1]*=slope;x[q+k+2]*=bridge;x[q+k+3]*=turn;
                }
                for(int k=0;k<D;k++){
                    double v=x[q+k];
                    x[q+k]=v/(1.+Math.abs(v));
                }
            }
        }
        void prepare(Prediction f,LagWordR24.Coordinates path,int anchor,double[] expression,
                     double[] base,int start){
            measure(f,path,anchor,expression);
            double total=0.;
            for(int j=0;j<K;j++){
                double delta=0.;
                for(int k=0;k<D;k++)delta+=beta[k]*f.x[j*D+k];
                total+=f.p[j]=base[start+j]*StrictMath.exp(delta);
            }
            require(total>0.&&Double.isFinite(total));
            for(int j=0;j<K;j++)f.p[j]/=total;
            f.ready=true;
        }
        void train(Prediction f,int y){
            require(f.ready);
            for(int k=0;k<D;k++){
                double u=-f.x[D*y+k];
                for(int j=0;j<K;j++)u+=f.p[j]*f.x[D*j+k];
                g[k]=u;
            }
            MatrixModelR24.step(beta,diag,g,StrictMath.sqrt(D));
        }
    }
    final Scale[] scales=new Scale[MARKS.length];
    final Log audit;
    final double[] mix=new double[MARKS.length];
    final int skip;
    int pending=-1,baseMask,predictedMask;
    double priorMass,newMass;
    final double[] prior=new double[K],updated=new double[K],forHistory=new double[K];
    final SetReliabilityR24 calibration=new SetReliabilityR24(false);
    final MatrixRecallR24 recall;
    final MatrixContextR24 context;
    final MatrixProductsR24 products;
    final WindowTimingR24 timing;
    final FragmentFitR24 fragments;
    final byte[] unusedSigns=new byte[MatrixContextR24.FIELDS];
    double calibrated;
    MatrixScalesR24(int pos,int end,MatrixPolicyR24.Cut mode,Log log){
        audit=log;skip=excluded(mode);
        for(int j=0;j<MARKS.length;j++)if(MARKS[j]<end&&band(MARKS[j])!=skip)
            scales[j]=new Scale(MARKS[j],pos);
        recall=mode==MatrixPolicyR24.Cut.NO_RECALL?null:
                new MatrixRecallR24(scales,pos,mode!=MatrixPolicyR24.Cut.ONE_CONTEXT,log.recall);
        context=recall==null?new MatrixContextR24(scales,pos):recall.geometry;
        products=new MatrixProductsR24(context,mode,log.products);
        timing=mode==MatrixPolicyR24.Cut.NO_TIMING_CREDIT||mode==MatrixPolicyR24.Cut.NO_SCALE?
                null:new WindowTimingR24(log.schedules,mode!=MatrixPolicyR24.Cut.NO_DIRECTION_PROOF);
        fragments=new FragmentFitR24(pos,end,skip,mode,log.fragments);
    }
    void share(MatrixCommonR24 common){
        if(common==null||common.fields==null)return;
        for(int j=0;j<MARKS.length;j++){
            if(scales[j]!=null){scales[j].common=common;scales[j].index=2*j;}
            if(j>0&&context.earlier[j-1]!=null){
                Scale old=context.earlier[j-1];old.common=common;old.index=2*j-1;
            }
        }
    }
    void clear(){
        pending=-1;
        for(var s:scales)if(s!=null)s.clear();
        calibration.clear();
        if(recall!=null)recall.clear();
        products.clear();fragments.clear();if(timing!=null)timing.clear();
    }
    void backfill(LagWordR24.Coordinates path,int anchor,int length,double[] expression,
                  MatrixModelR24 base,int y){
        if(length<MARKS[0]||base.count==0)return;
        base.predict(expression,0,forHistory,0);
        for(int j=0;j<MARKS.length&&MARKS[j]<=length;j++){
            Scale s=scales[j];if(s==null)continue;
            s.prepare(s.history,path,anchor,expression,forHistory,0);
            s.train(s.history,y);audit.historical[j]++;
        }
        if(recall!=null&&recall.separate)recall.backfill(scales,path,anchor,length,expression,y);
        else context.encode(scales,path,anchor,length,expression,true,unusedSigns);
        products.backfill(scales,context,length,forHistory,y);
    }
    // A telescoping code assigns decreasing prior odds to later scales.
    // Its normalizer includes only complete windows at this issue. The
    // final replay length can never change the prefix.
    int issue(int t,LagWordR24.Coordinates path,int length,double[] expr,
              double[] base,int offset,int key,double[] output,int at){
        require(key!=0&&length>0&&t>0);
        pending=-1;double total=1.;
        System.arraycopy(base,offset,prior,0,K);System.arraycopy(prior,0,updated,0,K);
        Arrays.fill(mix,0.);
        for(int j=0;j<MARKS.length;j++){
            Scale s=scales[j];
            if(s==null)continue;
            s.issue.ready=false;
            if(length<s.ticks)continue;
            s.prepare(s.issue,path,t-1,expr,base,offset);
            double w=s.odds/((j+1.)*(j+2.));
            mix[j]=w;total+=w;
            for(int i=0;i<K;i++)updated[i]+=w*s.issue.p[i];
        }
        require(Double.isFinite(total));
        for(int j=0;j<K;j++)updated[j]/=total;
        if(recall!=null)recall.issue(scales,path,t-1,length,expr,prior,mix,total,updated);
        else context.encode(scales,path,t-1,length,expr,false,unusedSigns);
        fragments.issue(path.data,t,length,expr,prior,updated,scales);
        products.issue(scales,context,length,updated);
        System.arraycopy(updated,0,output,at,K);
        int next=calibration.seal(updated,0);
        if(next==0)return 0;
        calibrated=products.calibrate(next,calibration.shrink(next));
        audit.baseShare=1./total;audit.latest=t;audit.continuous=length;
        System.arraycopy(mix,0,audit.weight,0,mix.length);
        for(int j=0;j<MARKS.length;j++)if(audit.weight[j]>0.){
            audit.weight[j]/=total;audit.seen[j]++;
        }
        baseMask=key&SetReliabilityR24.MASK;
        predictedMask=next&SetReliabilityR24.MASK;
        priorMass=SetReliabilityR24.mass(baseMask,prior,0);
        newMass=SetReliabilityR24.mass(predictedMask,updated,0);
        pending=t;audit.issued++;
        return next;
    }
    void settle(int i,int y){
        if(i!=pending)return;
        pending=-1;audit.settled++;
        if(timing!=null)timing.settle(i,y);
        if(recall!=null)recall.settle(y);
        products.settle(i,y);fragments.settle(y);
        int b=(baseMask&(1<<y))==0?0:1,a=(predictedMask&(1<<y))==0?0:1;
        if(baseMask!=predictedMask)audit.swaps++;
        audit.referenceHits+=b;audit.hits+=a;
        if(a>b)audit.recovered++;if(a<b)audit.harmed++;
        audit.logGain+=StrictMath.log(updated[y]/prior[y]);
        audit.brierGain+=(priorMass-b)*(priorMass-b)-(newMass-a)*(newMass-a);
        for(int j=0;j<MARKS.length;j++){
            Scale s=scales[j];
            if(s==null||!s.issue.ready)continue;
            double ratio=s.issue.p[y]/prior[y];require(ratio>0.&&Double.isFinite(ratio));
            audit.gain[j]+=StrictMath.log(ratio);
            audit.trained[j]++;
            double q=s.odds*ratio,share=1./(2.+(++s.localPaid));
            // Contrast against the unchanged predictor. Give either side
            // a decreasing chance to recover after an observed reversal.
            s.odds=((1.-share)*q+share)/((1.-share)+share*q);
            s.train(s.issue,y);
        }
    }
    static int excluded(MatrixPolicyR24.Cut cut){
        switch(cut){
            case NO_SHORT:return 0;
            case NO_MIDDLE:return 1;
            case NO_LONG:return 2;
            case NO_EXTENDED:return 3;
            default:return -1;
        }
    }
}
