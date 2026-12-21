package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;

/** TRAIN-only contraction against the residual permutation. Instead of
 * materializing each possible extension, push the assignment covector
 * backwards through the operation. Both directions of the new atom are
 * sparse differences of permutations. All ten terms form a single
 * observation. No hit threshold or action count is used in induction. */
final class RelationAdjointR24 {
    final int[] plus=new int[K],minus=new int[K],px=new int[K],mx=new int[K];
    final double[][] scores=new double[4][K];
    final double[] second=new double[K],first=new double[K];
    final double[] total=new double[4];
    final int[] assigned=new int[K];
    double prior,atom;
    int norm;
    boolean read(Clock c,int instruction,int[] slot){
        int a=c.anchor,step=lag(instruction)*((instruction&STRIDE)==0?1:c.time.t-a);
        if(!c.time.visible(a-step)||!c.time.visible(a-2*step))return false;
        int[] b=c.time.d.draws[a-step],q=c.time.d.draws[a-2*step];
        norm=0;
        for(int i=0;i<K;i++){
            int x=slot[b[i]-1],y=slot[q[i]-1];
            if((instruction&REVERSE)==0){plus[i]=x;minus[i]=y;px[x]=mx[y]=i;}
            else{px[i]=x;mx[i]=y;plus[x]=minus[y]=i;}
            if(x!=y)norm+=2;
        }
        return norm>0;
    }
    void observe(double[] a,int[] y){
        System.arraycopy(y,0,assigned,0,K);
        prior=0.;
        for(int i=0;i<K;i++)prior+=first[i]=a[i*K+y[i]];
    }
    void materialize(double[] b){
        Arrays.fill(b,0.);
        for(int i=0;i<K;i++){b[K*i+plus[i]]+=1.;b[K*i+minus[i]]-=1.;}
    }
    void contract(double[] a){
        // <Y-J/K,A.*B> needs its intercept subtracted. Other outputs
        // are already centered. For selecting a target, exactly center
        // the row AND column terms of the intersection.
        double trace=0.;atom=0.;
        for(int i=0;i<K;i++)trace+=a[i*K+plus[i]]-a[i*K+minus[i]];
        double base=trace/CELLS;
        Arrays.fill(total,0.);
        for(int i=0;i<K;i++){
            int j=assigned[i],x=px[j],z=mx[j],r=K*i,u=plus[i],v=minus[i];
            double forward=a[r+x]-a[r+z],backward=a[K*u+j]-a[K*v+j];
            double right=(u==j?1.:0.)-(v==j?1.:0.);
            atom+=second[i]=right;
            double intersection=a[r+j]*right+base-(a[r+u]-a[r+v]+a[K*x+j]-a[K*z+j])/K;
            int m=K*px[i],n=K*mx[i];
            double rotate=(a[m+x]-a[n+x])-(a[m+z]-a[n+z]);
            total[PATH]+=scores[PATH][i]=forward;
            total[BRACKET]+=scores[BRACKET][i]=forward-backward;
            total[INTERSECT]+=scores[INTERSECT][i]=intersection;
            total[TRANSPORT]+=scores[TRANSPORT][i]=rotate;
        }
    }
    /** Inner-product residualization on complete, jointly available
     * permutations. Freeze the fitted two-dimensional nuisance subspace
     * before looking at the later TRAIN slice. */
    static final class Moments {
        int rows;
        double l,r,z,ll,rr,lr,lz,rz,zz;
        final double[] terms=new double[K*3];
        void see(RelationAdjointR24 f,int role){
            double a=f.prior,b=f.atom,q=f.total[role];
            rows++;l+=a;r+=b;z+=q;
            ll+=a*a;lr+=a*b;rr+=b*b;lz+=a*q;rz+=b*q;zz+=q*q;
            for(int i=0;i<K;i++){
                terms[i]+=f.first[i];terms[i+K]+=f.second[i];terms[i+2*K]+=f.scores[role][i];
            }
        }
        double response(double x,double y){return z-l*x-r*y;}
        double component(int i,double x,double y){return terms[i+2*K]-x*terms[i]-y*terms[i+K];}
        double energy(double x,double y){
            double e=zz+x*x*ll+y*y*rr+2.*(x*y*lr-x*lz-y*rz);
            need(Double.isFinite(e)&&e>=-1.e-7*Math.max(1.,zz));return Math.max(0.,e);
        }
    }
    static final class Fit {
        final Moments first=new Moments(),check=new Moments();
        final long program;
        int target;
        double x,y,discovery,transfer,merit;
        Fit(long w){program=w;}
        boolean solve(int width){
            if(first.rows<2*K||check.rows<2*K)return false;
            double det=first.ll*first.rr-first.lr*first.lr;
            if(!(det>1.e-10*first.ll*first.rr))return false;
            x=(first.lz*first.rr-first.rz*first.lr)/det;
            y=(first.rz*first.ll-first.lz*first.lr)/det;
            double fit=first.energy(x,y),late=check.energy(x,y);
            if(fit<=1.e-9||late<=1.e-9)return false;
            double d=first.response(x,y);
            double sign=d>=0.?1.:-1.;
            discovery=Math.abs(d)/StrictMath.sqrt(fit);
            transfer=sign*check.response(x,y)/StrictMath.sqrt(late);
            // Pay for time spent missing and resist a single hot block.
            // A proposal is still a research proposal, including a weak
            // one. The untouched tail and SELECT decide admission.
            merit=Math.min(discovery,transfer)-StrictMath.sqrt(width/(double)(first.rows+check.rows));
            double best=Double.NEGATIVE_INFINITY;
            for(int i=0;i<K;i++){
                double q=Math.min(sign*first.component(i,x,y)/first.rows,
                        sign*check.component(i,x,y)/check.rows);
                if(q>best){best=q;target=i+1;}
            }
            need(Double.isFinite(merit)&&target>0);
            return true;
        }
    }
}
