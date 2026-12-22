package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import java.util.*;

/** Project a proposed interaction outside the span of the three actual
 * causal forecasts. The zero-logit score and information are accumulated
 * as full ten-class contrasts or nine paired winner/competitor contrasts.
 * Only a direction supported by two separate training blocks may grow.
 * Training tail labels are read after the topology and coefficients freeze.
 */
final class CouplingFitR24 {
    private static final int K=10,P=3,F=4;
    private final boolean ranking;
    private final Node[] inputs;
    private final double[][] x;
    private final int[] answer;
    private final int start,middle,freeze,end;
    private final int[] valid=new int[3];
    private final double[] term=new double[K];
    int law=-1,queries;
    double strength;
    double selectionGain;
    int earlyToLateWins,earlyToLateLosses,challengers;
    int confirmed;
    double tailGain;
    int tailWins,tailLosses;
    int fittedOnly,equalOnly;
    // Compare the first-block ordering once on the second block.
    // No later label is used to select the challenger or its inputs.
    boolean unresolved(){
        return fittedOnly+equalOnly>0&&fittedOnly-equalOnly<=StrictMath.sqrt(fittedOnly+equalOnly);
    }
    Node nested,linear;
    double[] linearWeights,jointWeights;
    CouplingFitR24(Node[] inputs,double[][] x,int[] y,int start,int middle,int freeze,int end,boolean ranking){
        if(inputs.length!=P||x.length!=P||start<0||start>=middle||middle>=freeze||freeze>=end
                ||end>y.length)throw new IllegalArgumentException("R24_COUPLING_PARTITION");
        this.inputs=inputs;this.x=x;this.answer=y;
        this.start=start;this.middle=middle;this.freeze=freeze;this.end=end;this.ranking=ranking;
    }
    static final class SystemFit {
        final double[] g=new double[F],a=new double[F*F],v=new double[F],mean=new double[F];
        int n;
        void score(double[][] values,int offset,double[] interaction,int y,boolean pairs){
            n++;
            if(pairs){
                for(int j=0;j<K;j++)if(j!=y){
                    for(int i=0;i<P;i++)v[i]=values[i][offset+y]-values[i][offset+j];
                    v[P]=interaction[y]-interaction[j];
                    for(int i=0;i<F;i++){
                        g[i]+=.5*v[i]/(K-1);
                        for(int k=0;k<=i;k++)a[F*i+k]+=.25*v[i]*v[k]/(K-1);
                    }
                }
            }else{
                Arrays.fill(mean,0.);
                for(int j=0;j<K;j++){
                    for(int i=0;i<P;i++)mean[i]+=values[i][offset+j]/K;
                    mean[P]+=interaction[j]/K;
                }
                for(int j=0;j<K;j++){
                    for(int i=0;i<P;i++)v[i]=values[i][offset+j]-mean[i];
                    v[P]=interaction[j]-mean[P];
                    for(int i=0;i<F;i++){
                        if(j==y)g[i]+=v[i];
                        for(int k=0;k<=i;k++)a[i*F+k]+=v[i]*v[k]/K;
                    }
                }
            }
        }
        static SystemFit combine(SystemFit b,SystemFit c){
            var out=new SystemFit();out.n=b.n+c.n;
            for(int i=0;i<F;i++)out.g[i]=b.g[i]+c.g[i];
            for(int i=0;i<F*F;i++)out.a[i]=b.a[i]+c.a[i];
            return out;
        }
        // Ridge is in units of each coordinate's empirical information.
        // Adding a coordinate requires nonzero unexplained variation.
        double[] fit(int dim){
            var lower=new double[F*F];var beta=g.clone();
            for(int i=0;i<dim;i++)for(int j=0;j<=i;j++){
                double z=a[F*i+j];
                if(i==j)z+=1.+StrictMath.sqrt(Math.max(0.,z));
                for(int k=0;k<j;k++)z-=lower[F*i+k]*lower[F*j+k];
                if(i==j){
                    if(!(z>0.)||!Double.isFinite(z))throw new IllegalStateException("R24_COUPLING_INFORMATION");
                    lower[F*i+i]=StrictMath.sqrt(z);
                }else lower[F*i+j]=z/lower[F*j+j];
            }
            for(int i=0;i<dim;i++){
                for(int k=0;k<i;k++)beta[i]-=lower[F*i+k]*beta[k];
                beta[i]/=lower[F*i+i];
            }
            for(int i=dim-1;i>=0;i--){
                for(int k=i+1;k<dim;k++)beta[i]-=lower[F*k+i]*beta[k];
                beta[i]/=lower[F*i+i];
                beta[i]=Math.min(1.,Math.max(-1.,beta[i]));
            }
            if(dim==P)beta[P]=0.;
            return beta;
        }
        double scoreAgainst(double[] base){
            double numerator=g[P],scale=a[P*F+P];
            if(!(scale>1.e-9))return 0.;
            for(int i=0;i<P;i++)numerator-=base[i]*a[P*F+i];
            // A duplicate can look useful when ridge shrinks its parent.
            // Project off the unpenalised span first, including singular
            // and permuted parents. Evaluate the cross-fitted residual
            // score against the original scale, never a tiny denominator.
            double[] gram=a.clone();
            for(int i=0;i<F;i++)for(int j=0;j<i;j++)gram[F*j+i]=gram[F*i+j];
            for(int step=0;step<P;step++){
                int pivot=0;
                for(int i=1;i<P;i++)if(gram[F*i+i]>gram[F*pivot+pivot])pivot=i;
                double d=gram[F*pivot+pivot];
                if(!(d>1.e-10))break;
                for(int i=0;i<F;i++)if(i!=pivot)
                    for(int j=0;j<F;j++)if(j!=pivot)
                        gram[F*i+j]-=gram[F*i+pivot]*gram[F*pivot+j]/d;
                for(int i=0;i<F;i++)gram[F*pivot+i]=gram[F*i+pivot]=0.;
            }
            return gram[F*P+P]>scale*1.e-8?numerator/StrictMath.sqrt(scale):0.;
        }
    }

    // Each edge joins independently fitted forecasts. Reflected edges
    // and hinges can distinguish disagreement from co-movement.
    private void interaction(int q,int t){
        int i=q%P,k=(i+1)%P,h=(i+2)%P;
        for(int j=0;j<K;j++){
            int at=t*K+j;
            double a=x[i][at],b=x[k][at],c=x[h][at];
            if(!ranking){
                term[j]=q<3?a*b:q<6?Math.abs(a+b):Math.min(a,b);
            }else{
                term[j]=q<3?(a>0.?b:-b):q<6?(a>b?c:-c):(a>0.?c:-c);
            }
        }
    }
    Node interaction(int q){
        int i=q%P;
        Node a=inputs[i],b=inputs[(i+1)%P],c=inputs[(i+2)%P];
        if(!ranking)return q<3?op("mul",a,b):q<6?op("abs",op("add",a,b)):op("min",a,b);
        Node routed=q<3?b:c;
        return op("if",a,q>=3&&q<6?b:constant(0.),routed,op("neg",routed));
    }
    private static Node weighted(Node x,double beta){return op("mul",constant(beta),x);}
    private Node equation(double[] beta,int q){
        Node lhs=op("add",weighted(inputs[0],beta[0]),weighted(inputs[1],beta[1]));
        Node rhs=weighted(inputs[2],beta[2]);
        if(q<0)return op("add",lhs,rhs);
        // Keep even the deepest conditional within the executable tree.
        return op("add",op("add",lhs,rhs),weighted(interaction(q),beta[P]));
    }
    Node train(){
        // Cross-fit the *nuisance* components. A component explaining
        // only its contemporaneous parent cannot claim complementary value.
        SystemFit best=null;double price=StrictMath.sqrt(2.*StrictMath.log(9.));
        for(int q=0;q<9;q++){
            var a=new SystemFit();var b=new SystemFit();
            for(int t=start;t<freeze;t++){
                if((t&31)==0)CooperativeContinuationR26.poll();
                if(answer[t]<0)continue;
                interaction(q,t);
                (t<middle?a:b).score(x,t*K,term,answer[t],ranking);
            }
            if(q==0){
                valid[0]=a.n;valid[1]=b.n;
                if(a.n<48||b.n<48)return null;
                linearWeights=SystemFit.combine(a,b).fit(P);
                linear=equation(linearWeights,-1);
                double[] first=a.fit(P),equal={1.,1.,1.,0.};
                for(int t=middle;t<freeze;t++)if(answer[t]>=0){
                    if((t&31)==0)CooperativeContinuationR26.poll();
                    boolean f=topThree(first,t),r=topThree(equal,t);
                    if(f&&!r)fittedOnly++;if(!f&&r)equalOnly++;
                }
            }
            double early=a.scoreAgainst(b.fit(P)),late=b.scoreAgainst(a.fit(P));
            queries++;
            if(early*late<=0.)continue;
            double shared=Math.min(Math.abs(early),Math.abs(late));
            double[] base=a.fit(P),step=a.fit(F);
            if(step[P]*early<=0.)continue;
            // The gradient can prefer a correlated surrogate that ranks
            // the wrong triple. Commit coefficients on the first segment,
            // then assess *both* the objective and the actual K=3 action
            // on the next. No use of the final training tail in this vote.
            int wins=0,losses=0;
            double gain=0.;
            challengers++;
            for(int t=middle;t<freeze;t++)if(answer[t]>=0){
                if((t&31)==0)CooperativeContinuationR26.poll();
                interaction(q,t);
                boolean hit=topThree(step,t),ref=topThree(base,t);
                if(hit!=ref){if(hit)wins++;else losses++;}
                gain+=loss(base,t)-loss(step,t);
            }
            if(!(gain>0.)||wins<losses)continue;
            double value=(wins-losses)+gain;
            if(value<=selectionGain)continue;
            var joint=SystemFit.combine(a,b);
            double[] weights=joint.fit(F);
            if(weights[P]*early<=0.)continue;
            selectionGain=value;earlyToLateWins=wins;earlyToLateLosses=losses;
            law=q;strength=shared;best=joint;jointWeights=weights;
        }
        if(best==null)return linear;
        nested=equation(jointWeights,law);
        // The tail cannot pick the second-best expression or refit
        // weights. Compare one frozen challenger to the additive parent.
        double sum=0.,sum2=0.;
        for(int t=freeze;t<end;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            if(answer[t]<0)continue;
            interaction(law,t);
            boolean hit=topThree(jointWeights,t),ref=topThree(linearWeights,t);
            if(hit!=ref){if(hit)tailWins++;else tailLosses++;}
            double g=loss(linearWeights,t)-loss(jointWeights,t);
            valid[2]++;sum+=g;sum2+=g*g;
        }
        tailGain=sum;
        // This is a construction veto, never independent validation.
        if(valid[2]>=48&&tailWins>=tailLosses&&sum>0.&&sum>price*StrictMath.sqrt(sum2)){
            confirmed=1;return nested;
        }
        return linear;
    }
    private double raw(double[] b,int t,int j){
        int offset=t*K+j;
        return (b[0]*x[0][offset]+b[1]*x[1][offset]+b[2]*x[2][offset])+b[P]*term[j];
    }
    private boolean topThree(double[] b,int t){
        int y=answer[t],higher=0;double v=raw(b,t,y);
        for(int j=0;j<K;j++)if(j!=y){
            double z=raw(b,t,j);
            if(z>v||(z==v&&j<y))if(++higher==3)return false;
        }
        return true;
    }
    private double loss(double[] b,int t){
        double y=raw(b,t,answer[t]),s=0.,shift=0.;
        if(!ranking)for(int j=0;j<K;j++)shift=Math.max(shift,raw(b,t,j)-y);
        for(int j=0;j<K;j++){
            if(ranking&&j==answer[t])continue;
            double v=raw(b,t,j)-y;
            if(ranking)s+=(Math.max(v,0.)+StrictMath.log1p(StrictMath.exp(-Math.abs(v))))/(K-1);
            else s+=StrictMath.exp(v-shift);
        }
        return ranking?s:shift+StrictMath.log(s);
    }
    int[] counts(){return valid.clone();}
}
