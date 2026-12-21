package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.RelationAdjointR24.Fit;

/**
 * The matrix contraction nominates one direction per algebraic operation.
 * The selected operation must now fit the actual conditional experiment
 * on its own clock. One Newton projection at the uninformative origin,
 * then the same frozen tilt in each of three later TRAIN blocks. Missing
 * rows get zero evidence on the unchanged calendar, never an imputed hit.
 */
final class CircuitResolverR24 {
    final CircuitDiscoveryR24 screen;
    final boolean rotate;
    final List<Object> ledger=new ArrayList<>();
    Result best;
    CircuitResolverR24(CircuitDiscoveryR24 source,String role){
        need(kind(role));screen=source;rotate=CYCLE.equals(role);
    }
    static final class Result {
        final Fit fit;
        double slope,curvature,scale;
        int seen;
        final double[] gains=new double[3],squares=new double[3];
        final int[] checks=new int[3];
        double conservative,whole;
        Result(Fit f){fit=f;}
        void observe(double[] x,int[] y,boolean rotation){
            double u=0.,v=0.;
            for(int i=0;i<K;i++)for(int j=i+1;j<K;j++){
                int a=y[i],b=y[j];
                double tie=x[K*i+a]+x[K*j+b];
                if(!rotation){
                    double d=(tie-x[K*i+b]-x[K*j+a])*.5;
                    u+=d;v+=d*d;
                }else for(int k=j+1;k<K;k++){
                    int c=y[k];
                    double mark=tie+x[K*k+c];
                    double f=mark-(x[K*i+b]+x[K*j+c]+x[K*k+a]);
                    double r=mark-(x[K*i+c]+x[K*j+a]+x[K*k+b]);
                    double m=(f+r)/3.;
                    u+=m;v+=(f*f+r*r)/3.-m*m;
                }
            }
            double n=rotation?120.:45.;
            slope+=u/n;curvature+=v/n;seen++;
        }
        void freeze(){
            need(curvature>=0.&&Double.isFinite(slope+curvature));
            // The feature has fixed Euclidean norm sqrt(K-1).
            // Keep the log weight range inside the permanent solver.
            scale=Math.max(-4.,Math.min(4.,slope/(1.+curvature)));
        }
        void hold(double gain,int block){
            gains[block]+=gain;squares[block]+=gain*gain;checks[block]++;
        }
        boolean finish(int span){
            if(seen<2*K||curvature<=0.||scale==0.)return false;
            double low=Double.POSITIVE_INFINITY,total=0.;
            for(int b=0;b<3;b++){
                if(checks[b]==0)return false;
                int n=((b+1)*span+2)/3-(b*span+2)/3;
                need(checks[b]<=n);
                total+=gains[b];
                low=Math.min(low,(gains[b]-StrictMath.sqrt(squares[b]))/n);
            }
            conservative=low;whole=total/span;
            return Double.isFinite(low+whole);
        }
        Object record(boolean valid){
            return Arrays.asList(fit.program,fit.target,seen,slope,curvature,scale,checks,
                    gains,squares,valid?conservative:null,valid?whole:null);
        }
    }
    Result run(){
        need(ledger.isEmpty());
        var frame=new RelationFrameR24();
        var loss=new ExchangeLossR24();
        var heat=new double[CELLS];var answer=new int[K];
        for(Fit f:screen.heads)if(f!=null){
            var clock=new Clock(screen.d);
            var data=new Result(f);
            for(int t=0;t<screen.end;t++){
                if((t&31)==0)CooperativeContinuationR26.poll();
                if(t==screen.middle)data.freeze();
                clock.advance(t);
                if(!screen.resolved(clock)||!frame.load(clock,f.program,false)||!frame.extra)continue;
                frame.answer(screen.d.draws[t],answer);
                if(t<screen.middle){
                    data.observe(frame.detail,answer,rotate);continue;
                }
                for(int i=0;i<CELLS;i++)heat[i]=frame.detail[i]*data.scale;
                loss.compute(rotate,heat,answer);
                data.hold(loss.gain,(t-screen.middle)*3/(screen.end-screen.middle));
            }
            boolean ok=data.finish(screen.end-screen.middle);
            ledger.add(data.record(ok));
            if(ok&&(best==null||data.conservative>best.conservative
                    ||data.conservative==best.conservative&&data.whole>best.whole))best=data;
        }
        return best;
    }
    Map<String,Object> receipt(){
        var m=new LinkedHashMap<String,Object>();
        m.put("proposals",ledger);m.put("role",rotate?CYCLE:SWAP);
        if(best!=null){
            m.put("expression",form(best.fit.program,false));
            m.put("shape",form(best.fit.program,true));m.put("target",best.fit.target);
            m.put("value",best.whole);m.put("floor",best.conservative);
        }
        return m;
    }
}
