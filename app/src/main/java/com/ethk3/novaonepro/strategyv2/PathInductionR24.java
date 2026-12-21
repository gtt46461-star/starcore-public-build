package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.OrthogonalPathR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * Induce a pair of paths by fitting permutation residuals. The input is
 * a descriptive tape from BEFORE this data set and the training fold.
 * No hit indicator or SELECT label enters the path grammar. Historical
 * slopes do not initialize policy outcomes, balances or qualification.
 */
final class PathInductionR24 {
    static final int WIDTH=MARKS.length;
    static final String OP="R24_INDUCED_PATH";
    static final class Coordinates {
        final int[] observations=new int[WIDTH];
        final double[] response=new double[WIDTH],variance=new double[WIDTH];
        final double[] before=new double[K],after=new double[K];
        int early,late;
        int n(){int n=0;for(int a:observations)n+=a;return n;}
        double z(int from,int end){
            double x=0,v=0;
            for(int h=from;h<end;h++){x+=response[h];v+=variance[h];}
            return v>0?x/StrictMath.sqrt(v):0.;
        }
        List<Object> rows(){
            var list=new ArrayList<Object>();
            for(int h=0;h<WIDTH;h++)
                list.add(Arrays.asList(MARKS[h],observations[h],response[h],variance[h]));
            return list;
        }
    }
    // Match a proposed extension to the residual left after the current
    // word. A label is a full permutation. Agreement with the anchor
    // alone earns zero. Both temporal directions compete at each lag.
    static int extend(PathArchiveR24 tape,int anchor,int gen,int phase,long cutoff){
        int start=tape.lower(MARKS[WIDTH-1]);
        int middle=start+(tape.n-start)/2;
        double best=Double.NEGATIVE_INFINITY;int winner=0;
        int[] a=new int[K];
        // The rotating octave examines long memories as the population
        // grows. The near dictionary is never dropped.
        for(int k=0;k<12;k++){
            int letter=k<6?k+1:7+Math.floorMod(6*(gen%5)+k-6+5*phase,29);
            int lag=lag(letter);
            if(anchor==letter||anchor==(letter|64))continue;
            double f=0.,b=0.,g=0.,q=0.,ef=0.,eb=0.,eg=0.,eq=0.;
            int n=0,m=0;
            for(int t=start;t<tape.n;t++){
                if((t&127)==0)CooperativeContinuationR26.poll();
                if(!tape.witness(t,cutoff)||!tape.visible(t,t-lag)||!tape.path(t,anchor,a))continue;
                int offset=(t-lag)*K;
                int plus=0,minus=0,ea=0,er=0;
                for(int j=0;j<K;j++){
                    int y=tape.forward[t*K+j];
                    // Integer derivative of two competing routes.
                    int x=phase%2==0?tape.forward[offset+a[j]]:a[tape.forward[offset+j]];
                    int z=phase%2==0?tape.reverse[offset+a[j]]:a[tape.reverse[offset+j]];
                    if(x!=a[j]){ea++;if(y==x)plus++;if(y==a[j])plus--;}
                    if(z!=a[j]){er++;if(y==z)minus++;if(y==a[j])minus--;}
                }
                if(t<middle){f+=plus;b+=minus;ef+=ea;eb+=er;n++;}
                else{g+=plus;q+=minus;eg+=ea;eq+=er;m++;}
            }
            if(n<20||m<20)continue;
            for(int dir=0;dir<2;dir++){
                double l=dir==0?f:b,r=dir==0?g:q;
                double left=dir==0?ef:eb,right=dir==0?eg:eq;
                if(left<=0||right<=0)continue;
                // Sign reversal is useful to a negative contrast. A
                // reversal BETWEEN halves, however, is not persistent.
                double u=l/StrictMath.sqrt(left),v=r/StrictMath.sqrt(right);
                double strength=Math.abs(u+v)-Math.abs(u-v);
                if(strength>best){best=strength;winner=letter|(dir<<6);}
            }
        }
        return winner;
    }
    static Coordinates measure(PathArchiveR24 data,Node node,long cutoff){
        var result=new Coordinates();var frame=new Frame();var field=new Field();
        int low=data.lower(MARKS[WIDTH-1]),mid=low+(data.n-low)/2;
        for(int t=low;t<data.n;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            if(!data.witness(t,cutoff)||!data.path(t,node.ints[0],frame.a)||
                    !data.path(t,node.ints[1],frame.b))continue;
            frame.complete();
            if(!field.form(node.op,frame))continue;
            long age=data.ordinal[data.n-1]-data.ordinal[t];int h=0;
            while(age>=MARKS[h])h++;
            double sum=0.;
            for(int j=0;j<K;j++){
                double x=field.value[j*K+data.forward[t*K+j]];
                sum+=x;
                if(t<mid)result.before[j]+=x;
                else result.after[j]+=x;
            }
            if(t<mid)result.early++;else result.late++;
            result.observations[h]++;result.response[h]+=sum;result.variance[h]+=field.variance();
        }
        return result;
    }
    static int target(Coordinates c){
        int slot=-1;double best=Double.NEGATIVE_INFINITY;
        for(int j=0;j<K;j++){
            double x=c.before[j]/StrictMath.sqrt(c.early),y=c.after[j]/StrictMath.sqrt(c.late);
            double value=Math.abs(x+y)-Math.abs(x-y);
            if(value>best){best=value;slot=j+1;}
        }
        return slot;
    }
    static final class Parent {
        final int a,b;
        final String id;
        final boolean keep;
        final String diagnosis;
        Parent(int x,int y,String hash,boolean transfer){this(x,y,hash,transfer,"NONE");}
        Parent(int x,int y,String hash,boolean transfer,String reason){
            a=x;b=y;id=hash;keep=transfer;diagnosis=reason;
        }
    }
    private static int splice(int word,int letter){
        // Fold an old word into the new generation without exceeding the
        // interpreter stack. Adjacent inverse pairs are not new rules.
        if(length(word)==LETTERS)word>>>=7;
        if((last(word)^letter)==64)letter^=64;
        return push(word,letter);
    }
    static Node make(String op,int a,int b){
        Node n=PolicyAstR27.leaf(op,Math.min(a,b),Math.max(a,b));
        if(!legal(n))return null;
        return n;
    }
    static final class Hypothesis {
        final Node ast,challenge;
        final Coordinates archive,check,adapt;
        final String origin;
        final List<String> parents;
        Hypothesis(Node node,Coordinates earlier,Coordinates later,String reason,List<String> from,Node tested,Coordinates trial){
            challenge=tested;adapt=trial;
            ast=node;archive=earlier;check=later;origin=reason;parents=from;
        }
        PolicySpecR27 emit(int generation){
            int pos=target(check);
            var meta=new PolicySpecR27.Meta(ORDER.equals(contrast(ast.op))?"I05":REWIRE.equals(contrast(ast.op))?"I06":"I08",
                    OP,parents,generation,generation,OrthogonalPathR24.describe(ast)+" · "+origin+" · 正交位置残差，近段另验");
            return new PolicySpecR27(ast,pos,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,1,false,0,0,meta);
        }
    }
    private static boolean supported(Coordinates s){return s.early>=20&&s.late>=20;}
    // The two disjoint older bands must independently support the same
    // sign, also observed in the current training data. Only then may a
    // long motif displace the local one. No numeric prior is inherited.
    static boolean transfer(Coordinates older,Coordinates recent){
        if(!supported(older)||!supported(recent))return false;
        int cut=WIDTH-2;
        double sign=Math.signum(older.z(cut,WIDTH));
        return sign!=0&&sign*older.z(cut,WIDTH)>1.&&sign*older.z(0,cut)>1.&&sign*recent.z(0,WIDTH)>0.;
    }
    static Hypothesis induce(String op,int phase,int gen,PathArchiveR24 historical,PathArchiveR24 train,
                             long cutoff,Parent prior,Parent sibling){
        int anchor=prior==null?1:prior.keep?prior.a:PathRevisionR24.redirect(train,prior,gen,phase,cutoff);
        int local=extend(train,anchor,gen,phase,cutoff);
        if(local==0)return null;
        List<String> parents=new ArrayList<>();
        String origin="本期训练";
        int a=anchor,b=local;
        if(prior!=null&&prior.keep){
            parents.add(prior.id);
            if(sibling!=null&&sibling.keep&&!prior.id.equals(sibling.id)){
                b=splice(sibling.b,local);
                parents.add(sibling.id);origin="跨机制重组";
            }else{
                b=splice(prior.b,local);origin="扩展已测路径";
            }
        }else if(prior!=null){
            origin=anchor==(prior.b&127)?"弱段重建":"跨窗映射重组";parents.add(prior.id);
        }
        var current=make(op,a,b);
        if(current==null)return null;
        Coordinates older=null,recent=null,probe=null;Node tested=null;
        if(historical!=null){
            int far=extend(historical,b,gen,phase+1,cutoff);
            if(far!=0){
                var shared=make(op,splice(a,far),b);
                if(shared!=null&&!shared.equals(current)){
                    older=measure(historical,shared,cutoff);
                    tested=shared;var trial=measure(train,shared,cutoff);probe=trial;
                    if(transfer(older,trial)){
                        recent=trial;current=shared;origin+="＋跨期路径";
                    }
                }
            }
        }
        if(recent==null)recent=measure(train,current,cutoff);
        if(!supported(recent))return null;
        return new Hypothesis(current,older,recent,origin,parents,tested,probe);
    }
    private PathInductionR24(){}
}
