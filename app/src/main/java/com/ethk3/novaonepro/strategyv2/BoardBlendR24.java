package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Two independent whole-permutation forecasters, followed by one selector.
 * The fixed equal mixture is a falsification arm. No parent role, earned
 * credit or action is copied by the mix. The executable contains both
 * programs by value so eviction cannot change an old prediction.
 */
final class BoardBlendR24 {
    static final String OP="field_blend";
    static final int WIDTH=9,FEATURES=4;
    static boolean blend(Node n){return n!=null&&OP.equals(n.op);}
    static boolean fixed(Node n){return blend(n)&&n.ints.length==WIDTH&&n.ints[0]==0;}
    static Node arm(Node n,int index){
        if(index<0||index>1||!blend(n)||n.ints.length!=WIDTH)throw new IllegalArgumentException("FIELD_ARM");
        int j=1+4*index,code=n.ints[j],a=n.ints[j+1],b=n.ints[j+2],gene=n.ints[j+3];
        if(!BoardPreferenceR24.registered(code)||gene<0||gene>0&&(!BoardPreferenceR24.validGene(gene-1)||BoardPreferenceR24.law(gene-1)!=code))
            throw new IllegalArgumentException("FIELD_PARENT_CODE");
        return gene==0?leaf(BoardPreferenceR24.provider(code),a,b):leaf(BoardPreferenceR24.OP,a,b,gene-1);
    }
    static boolean legal(Node n){
        if(!blend(n)||n.ints.length!=WIDTH||n.ints[0]<0||n.ints[0]>2)return false;
        try{
            var a=arm(n,0);var b=arm(n,1);
            return valid(a)&&valid(b)&&a.toString().compareTo(b.toString())<0
                    &&!underlying(a).equals(underlying(b));
        }catch(IllegalArgumentException invalid){return false;}
    }
    static void put(int[] out,int index,Node n){
        int i=1+index*4;
        out[i]=BoardPreferenceR24.index(BoardPreferenceR24.base(n));
        out[i+1]=n.ints[0];out[i+2]=n.ints[1];
        out[i+3]=BoardPreferenceR24.OP.equals(n.op)?n.ints[2]+1:0;
    }
    static Node join(Node a,Node b,boolean learn){
        if(blend(a)||blend(b)||!valid(a)||!valid(b)||underlying(a).equals(underlying(b)))
            throw new IllegalArgumentException("FIELD_PARENT_PAIR");
        int[] code=new int[WIDTH];code[0]=learn?1:0;
        boolean first=a.toString().compareTo(b.toString())<0;
        put(code,0,first?a:b);put(code,1,first?b:a);
        return leaf(OP,code);
    }
    static boolean contested(Node n){return blend(n)&&n.ints.length==WIDTH&&n.ints[0]==2;}
    static Node contest(Node a,Node b){
        int[] args=join(a,b,true).ints.clone();args[0]=2;
        return leaf(OP,args);
    }
    static Node equal(Node n){return join(arm(n,0),arm(n,1),false);}
    static String shape(Node n,boolean broad){
        String a=relation(arm(n,0),broad),b=relation(arm(n,1),broad);
        // Parent order and numerical lags cannot invent a mechanism.
        return (fixed(n)?"EQUAL(":contested(n)?"PAIRED_COMPETITION(":"CONDITIONAL_BLEND(")+(a.compareTo(b)<0?a+","+b:b+","+a)+")";
    }
    static String describe(Node n){
        return "十位联选 · "+(fixed(n)?"等权对照":contested(n)?"配对择优融合":"条件融合")+" · "+label(arm(n,0))+" × "+label(arm(n,1));
    }
    private static String label(Node n){return explain(n).substring("十位联选 · ".length());}

    // Coordinate crossover is distinct from conditional averaging. Recover
    // a unique pair of donor axes and remove one donor at a time while
    // preserving the clock, readout and any appended symbol.
    static int replaceAxis(int inherited,int source,int alternative){
        int x=substitute(BoardJourneyR24.raw(inherited),BoardJourneyR24.raw(source),BoardJourneyR24.raw(alternative));
        return x>=0&&inherited>=BoardJourneyR24.TAG?BoardJourneyR24.TAG|x:x;
    }
    private static int substitute(int inherited,int source,int alternative){
        if(source==alternative)return -1;
        if(inherited==source)return alternative;
        if(symbols(inherited)!=symbols(source)+1)return -1;
        int packed=inherited>>>(symbols(source)*6);
        int symbol=(packed&32)!=0?-(packed&31):packed;
        if(symbol==0||extend(source,symbol)!=inherited)return -1;
        return extend(alternative,symbol);
    }
    static Node[] reductions(Node child,Node a,Node b){
        if(blend(child)||blend(a)||blend(b))return null;
        Node[] candidate=null;
        for(int r=0;r<2;r++){
            int[] x=(r==0?a:b).ints,y=(r==0?b:a).ints;
            int row=replaceAxis(child.ints[0],x[0],y[0]),column=replaceAxis(child.ints[1],y[1],x[1]);
            if(row<0||column<0)continue;
            int[] rmX=child.ints.clone(),rmY=child.ints.clone();
            rmX[0]=row;rmY[1]=column;
            Node one=leaf(child.op,rmX),two=leaf(child.op,rmY);
            if(!valid(one)||!valid(two)||one.equals(child)||two.equals(child))continue;
            if(candidate!=null)return null;
            candidate=r==0?new Node[]{one,two}:new Node[]{two,one};
        }
        return candidate;
    }
    // At each horizon estimate E[(Y-midpoint)'(A-B)|x] via ridge.
    // The quadratic term in the Brier risk is ||A-B||². A draw supplies
    // ONE joint observation, never ten independent wins. All covariates and
    // the rival predictions are copied before the draw is visible.
    static final class Fit {
        final double[] g=new double[FEATURES*FEATURES],b=new double[FEATURES];
        final double[] l=new double[g.length],coef=new double[FEATURES];
        final double retain;
        double advantage;
        Fit(int span){retain=StrictMath.pow(.5,1./span);}
        void clock(){
            for(int i=0;i<g.length;i++)g[i]*=retain;
            for(int i=0;i<b.length;i++)b[i]*=retain;
            advantage*=retain;
        }
        double weight(double[] x){
            // Cholesky with a strictly positive prior centred on 50/50.
            for(int i=0;i<FEATURES;i++){
                for(int j=0;j<=i;j++){
                    int ij=i*FEATURES+j;
                    double s=g[ij]+(i==j?1.:0.);
                    for(int k=0;k<j;k++)s-=l[i*FEATURES+k]*l[j*FEATURES+k];
                    l[ij]=i==j?StrictMath.sqrt(s):s/l[j*FEATURES+j];
                }
                double s=b[i];
                for(int j=0;j<i;j++)s-=l[i*FEATURES+j]*coef[j];
                coef[i]=s/l[i*FEATURES+i];
            }
            double y=0.;
            for(int i=FEATURES-1;i>=0;i--){
                for(int j=i+1;j<FEATURES;j++)coef[i]-=l[j*FEATURES+i]*coef[j];
                coef[i]/=l[i*FEATURES+i];y+=x[i]*coef[i];
            }
            if(!Double.isFinite(y))throw new IllegalStateException("FIELD_FIT_NONFINITE");
            return Math.max(-.5,Math.min(.5,y));
        }
        void add(Ticket q,int h,double signal,int age){
            double w=age==0?1.:StrictMath.pow(retain,age),pred=q.hidden[FEATURES+h];
            advantage+=w*pred*(2.*signal-pred*q.energy);
            for(int i=0;i<FEATURES;i++){
                b[i]+=w*signal*q.hidden[i];
                for(int j=0;j<=i;j++)g[i*FEATURES+j]+=w*q.energy*q.hidden[i]*q.hidden[j];
            }
        }
    }
    final Stream a,b;
    final Fit[] fits=new Fit[SPANS.length];
    final boolean fixed,adaptive;
    BoardContestR24 contest;
    BoardBlendR24(Node n,ReplayDatasetR27 d){this(n,d,null);}
    BoardBlendR24(Node n,ReplayDatasetR27 d,FeatureCacheR27 input){
        if(!legal(n))throw new IllegalArgumentException("INVALID_FIELD_BLEND");
        fixed=fixed(n);adaptive=contested(n);a=new Stream(arm(n,0),d,input);b=new Stream(arm(n,1),d,input);
        reset();
    }
    void reset(){
        for(int i=0;i<fits.length;i++)fits[i]=new Fit(SPANS[i]);
        contest=adaptive?new BoardContestR24():null;
    }
    void tick(){
        if(contest!=null)contest.tick();
        for(Fit f:fits)f.clock();
    }
    void learn(Ticket q,int[] y,int t){
        if(fixed)return;
        if(contest!=null)contest.settle(q,y,t);
        double signal=-q.hidden[FEATURES+fits.length];
        for(int i=0;i<K;i++)signal+=q.delta[i*K+y[i]-1];
        for(int h=0;h<fits.length;h++)fits[h].add(q,h,signal,t-q.issued-1);
    }
    void skip(Stream out,int[][] labels,int t){
        a.d=out.d;b.d=out.d;
        a.advance(labels,t,false);b.advance(labels,t,false);
    }
    boolean forecast(Stream out,Ticket q,int[][] labels,int t,boolean collect){
        // Prefix reuse may swap the replay buffer on the last live row.
        a.d=out.d;b.d=out.d;
        var left=a.advance(labels,t,collect);
        var right=b.advance(labels,t,collect);
        if(left==null||right==null)return false;
        score(out,q,left,right,t);
        if(contest!=null)contest.choose(out,q,a,left,b,right);
        return true;
    }
    void score(Stream out,Ticket q,Ticket left,Ticket right,int t){
        if(q.hidden==null)q.hidden=new double[FEATURES+fits.length+1];
        double[] x=q.hidden;
        q.issued=t;q.energy=0.;
        double center=0.,coincidence=0.,reservoir=0.;
        for(int i=0;i<CELL;i++){
            double d=q.delta[i]=a.p[i]-b.p[i];
            q.energy+=d*d;center+=.5*(a.p[i]+b.p[i])*d;
        }
        for(int i=0;i<K;i++){
            coincidence+=Integer.bitCount(left.masks[i]&right.masks[i]);
            reservoir+=left.mass[i]-right.mass[i];
        }
        x[0]=1.;x[1]=coincidence/(3.*K);x[2]=center/K;x[3]=reservoir/K;
        x[FEATURES+fits.length]=center;
        double max=-Double.MAX_VALUE,total=0.,offset=0.;
        for(Fit f:fits)max=Math.max(max,f.advantage);
        for(int h=0;h<fits.length;h++)total+=out.alpha[h]=StrictMath.exp(fits[h].advantage-max);
        double second=0.;
        for(int h=0;h<fits.length;h++){
            out.alpha[h]=.99*out.alpha[h]/total+.01/fits.length;
            double z=x[FEATURES+h]=fixed?0.:fits[h].weight(x);
            offset+=z*out.alpha[h];second+=z*z*out.alpha[h];
        }
        double w=Math.max(0.,Math.min(1.,.5+offset));
        double uncertainty=StrictMath.sqrt(Math.max(0.,second-offset*offset));
        for(int i=0;i<CELL;i++)out.p[i]=w*a.p[i]+(1.-w)*b.p[i];
        // The K3 set is taken from the combined distribution, not a
        // retrospective vote on either parent's chosen site.
        for(int i=0;i<K;i++){
            int k=q.masks[i]=top(out.p,i*K);
            double l=mass(a.p,i*K,k),r=mass(b.p,i*K,k);
            double ml=a.rank[i]-left.mass[i],mr=b.rank[i]-right.mass[i];
            q.mass[i]=mass(out.p,i*K,k);
            out.rank[i]=q.mass[i]+w*ml+(1.-w)*mr-uncertainty*Math.abs(l-r);
        }
    }
}
