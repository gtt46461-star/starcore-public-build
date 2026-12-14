package com.ethk3.novaonepro.strategyv2;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;

/** The V2 IID sensitivity report, never a forecast of successful action.
 * A start has probability b=q^r at the beginning or a=(1-q)b otherwise.
 * Subsequent starts need r+1 places. Prefixes through time t-r-1 are
 * independent of that start. Thus S(t)=S(t-1)-a*S(t-r-1) for survival.
 * For long samples expand (1-b z^r)/(1-z+a z^(r+1)). The event tail
 * is 1-U(n)+b U(n-r) where U(t)=sum_i C(t-r*i,i)(-a)^i.
 */
final class StreakTailR24 {
    static final int DIRECT=8192;
    static double compute(long n,int r,double q){
        if(n<0||q<0||q>1||!Double.isFinite(q))throw new IllegalArgumentException("R24_RUN_INPUT");
        if(r<=0)return 1;
        if(n<r||q==0)return 0;
        if(q==1)return 1;
        double b=Math.pow(q,r),a=(1-q)*b;
        if(b==0||n==r)return b;
        // S(t-r-1)>=S(t-1), hence S(n)<=exp(-(n-r)*a).
        if((n-r)*a>=39)return 1;
        if(n<=DIRECT){
            double[] earlier=new double[r+1];
            double tail=b;earlier[0]=b;
            for(int i=1;i<=n-r;i++){
                int pos=i%(r+1);
                tail+=a*(1-earlier[pos]);
                earlier[pos]=tail;
            }
            return Math.min(1,tail);
        }
        double mu=a*n;
        // In the infinite series, absolute term i is bounded by mu^i/i!.
        // mu<40 (r*a<=1). Beyond i=208 the whole tail is below 1e-55.
        double result;
        if(mu<3)result=b+expansion(n,r,a,b);
        else{
            MathContext mc=new MathContext(54);
            BigDecimal v=BigDecimal.valueOf(b),term=BigDecimal.ONE,step=BigDecimal.valueOf(-a),sum=v;
            int max=(int)Math.min(208,n/(r+1L));
            for(int i=1;i<=max;i++){
                if((i&7)==0)CooperativeContinuationR26.poll();
                term=term.multiply(step,mc);
                long top=n-(long)r*i;
                BigDecimal weight=v.multiply(choose(top-r,i),mc).subtract(choose(top,i),mc);
                sum=sum.add(term.multiply(weight,mc),mc);
            }
            result=sum.doubleValue();
        }
        return Math.max(0,Math.min(1,result));
    }
    static double expansion(long n,int r,double a,double b){
        double sum=0;
        int max=(int)Math.min(40,n/(r+1L));
        for(int i=1;i<=max;i++){
            double first=1,other=1;
            long top=n-(long)r*i;
            for(int j=0;j<i;j++){
                first*=(-a*(top-j))/(j+1);
                other*=(-a*Math.max(0,top-r-j))/(j+1);
            }
            sum+=b*other-first;
        }
        return sum;
    }
    static BigDecimal choose(long n,int i){
        if(n<i)return BigDecimal.ZERO;
        BigInteger c=BigInteger.ONE;
        for(int j=1;j<=i;j++)
            c=c.multiply(BigInteger.valueOf(n-j+1)).divide(BigInteger.valueOf(j));
        return new BigDecimal(c);
    }
    private StreakTailR24(){}
}
