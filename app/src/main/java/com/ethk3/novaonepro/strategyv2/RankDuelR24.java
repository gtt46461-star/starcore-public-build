package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.require;

/**
 * Direct paired evidence for replacing one set of three by another.
 * Both sets must have a strict cut and have been sealed before the label.
 * Shared successes and shared mistakes give no vote to either method.
 * Exposure counts are in decisive disagreements, never in dataset rows.
 */
final class RankDuelR24 {
    private final short[] prefix;
    private final int capacity;
    private short[] prior;
    private long[] bits;
    int size,from,last,n;
    RankDuelR24(int limit){this(limit,false);}
    RankDuelR24(int limit,boolean sparse){
        require(limit>=0&&limit<=10000);
        capacity=limit+1;
        prefix=sparse?null:new short[capacity];
        if(sparse){bits=new long[1];prior=new short[1];}
    }
    void clear(){size=from=last=n=0;}
    private int wins(int count){
        if(prefix!=null)return prefix[count];
        if(count==0)return 0;
        int last=count-1;
        return prior[last>>>6]+Long.bitCount(bits[last>>>6]&(-1L>>>(63-(last&63))));
    }
    private void add(boolean win){
        require(size+1<capacity);
        if(prefix!=null)prefix[size+1]=(short)(prefix[size]+(win?1:0));
        else{
            int bucket=size>>>6;
            if(bucket==bits.length){
                int length=Math.min((capacity+62)/64,bits.length*2);
                bits=java.util.Arrays.copyOf(bits,length);
                prior=java.util.Arrays.copyOf(prior,length);
            }
            if((size&63)==0){prior[bucket]=(short)wins(size);bits[bucket]=0;}
            if(win)bits[bucket]|=1L<<(size&63);
        }
        size++;
    }
    // A distribution on hindsight start points is included in the price.
    // The full record has weight 1/2. Successively shorter suffixes have
    // weight 1/(2*j*(j+1)). This is a development score, not a certificate
    // or an anytime-valid significance test for repeated looks.
    private double gain(int length){
        int i=size-length,m=i+length/2;
        int a=wins(m)-wins(i),b=wins(size)-wins(m);
        if(a*2<=m-i||b*2<=size-m)return Double.NEGATIVE_INFINITY;
        int w=a+b,l=length-w;
        // Relative to equal wins/losses, a uniform-prior integrated
        // Bernoulli likelihood is at least exp(n*KL)/(n+1).
        return w*StrictMath.log(2.*w/length)+(l==0?0.:l*StrictMath.log(2.*l/length))
                -StrictMath.log1p(length);
    }
    double score(boolean multi){
        if(size<2)return Double.NEGATIVE_INFINITY;
        double best=gain(size);
        n=size;last=wins(size);from=0;
        if(!multi)return best;
        int j=1;
        for(int k=Integer.highestOneBit(size-1);k>=2;k>>=1,j++){
            double s=gain(k)-StrictMath.log(j*(j+1.));
            if(s>best){best=s;n=k;from=size-k;last=wins(size)-wins(from);}
        }
        return best-StrictMath.log(2.);
    }
    // Negative votes can update a loss run but cannot by themselves
    // activate a challenger by rolling an old sample out of a suffix.
    double pay(int incumbent,int alternative,int actual,boolean multi){
        if(incumbent==0||alternative==0||((incumbent^alternative)&(1<<actual))==0)
            return Double.NEGATIVE_INFINITY;
        boolean win=(alternative&(1<<actual))!=0;
        add(win);
        return win?score(multi):Double.NEGATIVE_INFINITY;
    }
}
