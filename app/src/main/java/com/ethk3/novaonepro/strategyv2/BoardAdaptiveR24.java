package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;

/**
 * Local response of a whole assignment. Every training case is a permutation.
 * No local coefficient is fitted to a result until that exact forecast is due.
 * Twenty partially pooled regressions share one field fit per horizon.
 */
final class BoardAdaptiveR24 extends BoardAlignmentR24 {
    static final String LOCAL="field_local",ORBIT="field_monodromy",GRAPH="field_contraction";
    static final int F=4,FEATURES=F*CELL,SHORT=FEATURES,LONG=SHORT+CELL,
            CHOSEN=LONG+CELL,PAYLOAD=CHOSEN+K;
    static boolean supports(String law){return BoardGeometryR24.supports(law)||LOCAL.equals(law)||ORBIT.equals(law)||GRAPH.equals(law);}
    static String source(String law){
        if(BoardGeometryR24.supports(law))return BoardGeometryR24.source(law);
        if(LOCAL.equals(law))return "I01";
        if(ORBIT.equals(law))return "I02";
        if(GRAPH.equals(law))return "I09";
        throw new IllegalArgumentException("ASSIGNMENT_RESPONSE");
    }
    static String name(String law){
        if(BoardGeometryR24.supports(law))return BoardGeometryR24.title(law);
        if(LOCAL.equals(law))return "位置与路径的分层校准";
        if(ORBIT.equals(law))return "置换环路的回流";
        if(GRAPH.equals(law))return "跨尺度交替路径";
        throw new IllegalArgumentException("ASSIGNMENT_RESPONSE");
    }
    static String detail(String law){
        if(BoardGeometryR24.supports(law))return BoardGeometryR24.describe(law);
        if(LOCAL.equals(law))return "把短、中、长和超长期分配差分别投影到位置与路径端点，学习局部反向或同向响应。";
        if(ORBIT.equals(law))return "比较沿置换环前进、回退及二次回流的分配变化，学习环路在哪些位置仍有预测力。";
        if(GRAPH.equals(law))return "跨三个时段计算位置到号码、号码到另一位置、另一位置到目标号码的路径合力，扣除重复边。";
        return "";
    }
    static boolean member(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));
        return supports(BoardPreferenceR24.base(n));
    }
    final String law;
    final int[] row=new int[K],column=new int[K],inverse=new int[K];
    private final int[] from=new int[K],to=new int[K];
    final double[] buffer=new double[CELL],columns=new double[K];
    final Bank fast=new Bank(SPANS[1]),slow=new Bank(SPANS[2]);
    final double[] odds=new double[K];
    int last=-1,updates;
    final BoardGeometryR24 geometry;
    BoardAdaptiveR24(String op){
        source(op);law=op;
        geometry=BoardGeometryR24.supports(law)?new BoardGeometryR24():null;
    }

    // A and B are the two data-derived paths, expressed in the same
    // coordinate frame. M = B o inverse(A) is the observable relative map.
    void context(Ticket q,int[] previous){
        for(int i=0;i<K;i++)q.context[q.row[i]]=q.column[previous[i]-1];
    }
    static double centered(Ticket q,int h,int i,int j){
        return q.predictions[h*CELL+i*K+j]-1./K;
    }
    void inputs(Ticket q,double[] x){
        if(geometry!=null){geometry.inputs(law,q,x);return;}
        for(int i=0;i<K;i++){
            row[q.row[i]]=i;
            column[q.column[i]]=i;
            inverse[q.context[i]]=i;
        }
        // Telescoping contrasts separate a persistent edge from movement
        // at each scale. The alternative laws replace the three contrasts
        // with different operators, not different window constants.
        boolean graph=GRAPH.equals(law),orbit=ORBIT.equals(law);
        for(int e=0;e<CELL;e++)x[e]=q.predictions[3*CELL+e]-1./K;
        if(!graph){
            // Compile each scale's ten source and destination addresses only
            // once. Reuse the two private scratch arrays before regression.
            for(int h=0;h<3;h++){
                for(int i=0;i<K;i++){
                    int a=q.row[i],b=q.column[i];
                    if(orbit){
                        if(h==0){a=q.context[a];b=q.context[b];}
                        if(h==1){a=inverse[a];b=inverse[b];}
                        if(h==2){a=q.context[q.context[a]];b=inverse[inverse[b]];}
                    }
                    from[i]=h*CELL+row[a]*K;
                    to[i]=column[b];
                }
                for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                    int offset=from[i]+to[j];
                    x[(h+1)*CELL+i*K+j]=(q.predictions[offset]-1./K)
                            -(q.predictions[offset+CELL]-1./K);
                }
            }
        }else{
            contract(q,0,1,2,x,CELL);
            contract(q,2,1,0,x,2*CELL);
            contract(q,1,3,1,x,3*CELL);
        }
    }

    // Contract the centered residual matrices A B^T C. Exclude returning to
    // the same position and immediately traversing the target edge twice.
    // Remove the row and column offsets introduced by these exclusions.
    void contract(Ticket q,int a,int b,int c,double[] x,int base){
        for(int i=0;i<K;i++)for(int k=0;k<K;k++){
            double sum=0.;
            if(i!=k)for(int j=0;j<K;j++)sum+=centered(q,a,i,j)*centered(q,b,k,j);
            buffer[i*K+k]=sum;
        }
        Arrays.fill(columns,0.);
        double scale=0.;
        for(int i=0;i<K;i++){
            double avg=0.;
            for(int j=0;j<K;j++){
                double sum=0.,first=centered(q,a,i,j);
                for(int k=0;k<K;k++)if(k!=i)
                    sum+=(buffer[i*K+k]-first*centered(q,b,k,j))*centered(q,c,k,j);
                x[base+i*K+j]=sum;
                avg+=sum;
            }
            for(int j=0;j<K;j++)columns[j]+=(x[base+i*K+j]-=avg/K);
        }
        for(int e=0;e<CELL;e++){
            double v=(x[base+e]-=columns[e%K]/K);
            scale+=v*v;
        }
        // Only normalize an observed feature, never a missing matrix.
        double norm=StrictMath.sqrt(.1/(1.e-12+scale));
        for(int e=0;e<CELL;e++)x[base+e]*=norm;
    }
    static final class Regression {
        final double[] gram=new double[F*F],target=new double[F],beta=new double[F];
        void decay(double d){
            for(int j=0;j<gram.length;j++)gram[j]*=d;
            for(int j=0;j<F;j++)target[j]*=d;
        }
        void add(double[] x,int edge,double y,double w){
            BoardMomentR35.add4(gram,target,w,y,x[edge],x[CELL+edge],x[2*CELL+edge],x[3*CELL+edge]);
        }
        /** Solve (X'WX + I)b = X'Wy + prior. Signed responses are
         * intentional. An unsupported local axis inherits the shared fit. */
        void solve(double[] prior,double[] l){
            for(int i=0;i<F;i++){
                double y=target[i]+(prior==null?0.:prior[i]);
                for(int j=0;j<=i;j++){
                    double v=gram[i*F+j]+(i==j?1.:0.);
                    for(int k=0;k<j;k++)v-=l[i*F+k]*l[j*F+k];
                    if(i==j)l[i*F+j]=StrictMath.sqrt(v);
                    else y-=(l[i*F+j]=v/l[j*F+j])*beta[j];
                }
                beta[i]=y/l[i*F+i];
            }
            for(int i=F-1;i>=0;i--){
                double z=beta[i];
                for(int j=i+1;j<F;j++)z-=l[j*F+i]*beta[j];
                beta[i]=z/l[i*F+i];
            }
        }
    }
    static final class Bank {
        final Regression field=new Regression();
        final Regression[] site=new Regression[K],path=new Regression[K];
        final double[] scratch=new double[F*F];
        final double retention;
        int settled=-1;
        Bank(int span){
            retention=StrictMath.pow(.5,1./span);
            for(int i=0;i<K;i++){site[i]=new Regression();path[i]=new Regression();}
        }
        void update(Ticket q,int[] y,int time){
            if(settled>time||time<=q.issued)throw new IllegalStateException("ASSIGNMENT_TIME");
            if(settled>=0&&time!=settled){
                double d=StrictMath.pow(retention,time-settled);
                field.decay(d);
                for(int i=0;i<K;i++){site[i].decay(d);path[i].decay(d);}
            }
            settled=time;
            // A late label is credited to its own issue. It cannot change
            // the original forecasts or earn a full fresh sample a second time.
            double w=StrictMath.pow(retention,time-q.issued-1);
            for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                int e=i*K+j;
                double residual=(y[i]==j+1?1.:0.)-1./K;
                field.add(q.hidden,e,residual,w/K);
                site[i].add(q.hidden,e,residual,w);
                path[q.column[j]].add(q.hidden,e,residual,w);
            }
            field.solve(null,scratch);
            for(int i=0;i<K;i++){
                site[i].solve(field.beta,scratch);
                path[i].solve(field.beta,scratch);
            }
        }
        void forecast(Ticket q,int offset){
            double[] x=q.hidden;
            for(int i=0;i<K;i++)for(int j=0;j<K;j++){
                int e=i*K+j;
                double z=0.;
                var a=site[i].beta;var b=path[q.column[j]].beta;
                for(int k=0;k<F;k++)z+=.5*(a[k]+b[k])*x[k*CELL+e];
                x[offset+e]=Math.max(.005,Math.min(.95,1./K+z));
            }
            balance(x,offset);
        }
    }
    @Override void score(Ticket q,double[] p){
        if(q.hidden==null)q.hidden=new double[PAYLOAD];
        double[] x=q.hidden;
        inputs(q,x);
        fast.forecast(q,SHORT);slow.forecast(q,LONG);
        for(int i=0;i<K;i++){
            double w=x[CHOSEN+i]=1./(1.+StrictMath.exp(-odds[i]));
            for(int e=i*K;e<(i+1)*K;e++)p[e]=w*x[SHORT+e]+(1.-w)*x[LONG+e];
        }
        balance(p,0);
    }
    static double disagreement(Ticket q,int i,int mask){
        double w=q.hidden[CHOSEN+i];
        return StrictMath.sqrt(w*(1.-w))*Math.abs(mass(q.hidden,SHORT+i*K,mask)-mass(q.hidden,LONG+i*K,mask));
    }
    @Override void learn(Ticket q,int[] y){reveal(q,y,q.issued+1);}
    void reveal(Ticket q,int[] y,int arrival){
        if(q.hidden==null||q.masks[0]==0)return;
        if(last>arrival||arrival<=q.issued)throw new IllegalStateException("ASSIGNMENT_REVEAL");
        double prior=last<0?0.:StrictMath.pow(fast.retention,arrival-last);
        double weight=StrictMath.pow(fast.retention,arrival-q.issued-1);
        for(int i=0;i<K;i++){
            int edge=i*K+y[i]-1;
            double logRatio=StrictMath.log(q.hidden[SHORT+edge]/q.hidden[LONG+edge]);
            // Equal opportunity to recover after reversals. Only the
            // forecast sealed before this draw supplies the evidence.
            double x=prior*odds[i]+weight*logRatio;
            double z=StrictMath.exp(Math.max(-40.,Math.min(40.,x)));
            odds[i]=StrictMath.log((.995*z+.005)/(.005*z+.995));
        }
        last=arrival;
        fast.update(q,y,arrival);slow.update(q,y,arrival);updates++;
    }
}
