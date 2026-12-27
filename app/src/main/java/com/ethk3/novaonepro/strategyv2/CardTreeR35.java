package com.ethk3.novaonepro.strategyv2;

import java.nio.ByteBuffer;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.CardRowsR35.*;
import static com.ethk3.novaonepro.strategyv2.CardFieldR35.*;

/** A cold multinomial head over a frozen mechanism and zero, one or two
 * frozen programs. Removing an edge rebuilds the complete calculation,
 * including the interaction, routing and optimizer, from its cold state. */
final class CardTreeR35 {
    private static final String ABI="R35_CARD_TREE_1";
    enum Node { FLOW,INTERACTION,PATH,COMPETITION,CHANGE,AGREEMENT }
    static final Node[] NODES=Node.values();
    private static final int[] TRIPLES=new int[120],CODE=new int[1024];
    static {
        int rank=0;
        for(int i=0;i<10;i++)for(int j=i+1;j<10;j++)for(int k=j+1;k<10;k++){
            int mask=(1<<i)|(1<<j)|(1<<k);
            TRIPLES[rank]=mask;CODE[mask]=++rank;
        }
    }
    static String hash(Object... items){return StatsR27.sha256(ABI+JsonR27.write(Arrays.asList(items)));}
    static int code(int p,int bits){
        require(p>=0&&p<10&&bits>0&&bits<1024&&CODE[bits]>0);
        return p*120+CODE[bits];
    }
    static int site(int code){require(code>0&&code<=1200);return (code-1)/120;}
    static int bits(int code){require(code>0&&code<=1200);return TRIPLES[(code-1)%120];}
    static boolean correct(int code,int[] labels){return code!=0&&hit(bits(code),labels[site(code)]);}
    static final class Vote {
        final int proposal,action;
        final double prob,margin;
        Vote(double[] a){
            int top=0;double q=-1;
            for(int p=0;p<10;p++){
                int mask=mask(a,p);
                double m=mass(a,p,mask);
                if(m>q){q=m;top=code(p,mask);}
            }
            proposal=top;prob=q;
            double lo=1,hi=0;
            for(int d=0;d<10;d++){
                double v=a[10*site(top)+d];
                if((bits(top)&(1<<d))!=0)lo=Math.min(lo,v);else hi=Math.max(hi,v);
            }
            margin=lo-hi;
            // This is the research action only. Keep an unmasked vote even
            // when an exact cut tie makes the strategy abstain.
            action=q>.3+1e-10&&margin>1e-10?top:0;
        }
    }
    /** Ephemeral memoization within exactly one visible input, never across
     * targets, parameter updates or calendar partitions. */
    static final class Input {
        final CardRowsR35 x;
        final IdentityHashMap<CardFieldR35,Frame> fields=new IdentityHashMap<>();
        final IdentityHashMap<CardTreeR35,double[]> frozen=new IdentityHashMap<>();
        Input(CardRowsR35 x){this.x=x;}
        Frame read(CardFieldR35 m){
            Frame f=fields.get(m);
            if(f==null){f=m.predict(x);fields.put(m,f);}
            return f;
        }
        double[] read(CardTreeR35 program){
            double[] v=frozen.get(program);
            if(v==null){
                require(program.sealed);
                v=program.forward(this,null);
                frozen.put(program,v);
            }
            return v;
        }
    }
    final CardFieldR35 field;
    final Law law;
    final Node node;
    final CardTreeR35[] parents;
    final String[] edges;
    final String trial,phenotype;
    final int depth;
    final String kernel;
    private final double[] weight;
    private final long frozenThrough;
    private long last=-1;
    private int updates;
    private boolean sealed;
    int updates(){return updates;}
    long through(){return last;}
    String operation(){return parents.length==0?"SEED":parents.length==1?"MUTATE":"FUSE";}
    CardTreeR35(String trial,CardFieldR35 field,Law law,Node node,CardTreeR35... ancestors){
        require(ancestors.length<=2&&trial!=null&&trial.matches("[0-9a-f]{64}"));
        this.trial=trial;this.field=field;this.law=law;this.node=node;
        frozenThrough=field.through();
        kernel=law.kernel;
        parents=ancestors.clone();
        int length=0;
        edges=new String[parents.length];String[] structures=new String[parents.length];
        for(int i=0;i<parents.length;i++){
            CardTreeR35 parent=parents[i];
            require(parent!=null&&parent.sealed&&parent.updates>0&&(field.steps()==0||parent.last<frozenThrough));
            length=Math.max(length,parent.depth);
            edges[i]=parent.trial;structures[i]=parent.phenotype;
            require(!trial.equals(parent.trial));
        }
        require(length<4&&(edges.length<2||(!edges[0].equals(edges[1])&&!structures[0].equals(structures[1]))));
        depth=length+1;
        phenotype=hash(kernel,node.name(),Arrays.asList(structures));
        // No shared weights and no inherited counters. Parent slots and
        // their interaction are absent from a cold single-arm experiment.
        weight=new double[4+parents.length*2+(parents.length==2?1:0)];
        weight[0]=1;
        for(int i=0;i<parents.length;i++)weight[4+2*i]=.5;
    }
    CardTreeR35 drop(int i){
        require(i>=0&&i<parents.length);
        return new CardTreeR35(hash("DROP",trial,i),field,law,node,
                parents.length==1?new CardTreeR35[0]:new CardTreeR35[]{parents[1-i]});
    }
    byte[] coefficients(){
        ByteBuffer b=ByteBuffer.allocate(weight.length*8);
        for(double w:weight){require(Double.isFinite(w));b.putDouble(w);}
        return b.array();
    }
    String state(){return hash(field.numerical(),StatsR27.sha256(coefficients()));}
    void seal(){require(!sealed&&updates>0);sealed=true;}
    void load(byte[] bytes,String expected,int steps,long through){
        require(field.steps()>0&&!sealed&&updates==0&&steps>0&&through>frozenThrough&&bytes.length==weight.length*8
                &&hash(field.numerical(),StatsR27.sha256(bytes)).equals(expected));
        ByteBuffer b=ByteBuffer.wrap(bytes);
        for(int i=0;i<weight.length;i++){double v=b.getDouble();require(Double.isFinite(v)&&Math.abs(v)<=4);weight[i]=v;}
        last=through;updates=steps;seal();
    }
    private static double log(double q){return StrictMath.log(Math.max(.0001,q)*10);}
    private double transform(Frame f,int p,int d,double base){
        int i=p*10+d;
        var x=f.x;
        switch(node){
            case FLOW:
                return log(f.get(law)[x.source[d]*10+x.at(p,1)]);
            case INTERACTION:
                return (x.from(d,1)==(p+1)%10?1:-.1)*(x.age[i]==0?0:1.0/x.age[i]);
            case PATH:
                // Compose the last two position maps with different lags.
                return (x.from(x.at(x.source[d],2),3)==p?1:0)-.1;
            case COMPETITION:
                double other=0;
                for(int q=0;q<10;q++)if(q!=p)other=Math.max(other,f.get(law)[q*10+d]);
                return StrictMath.tanh(base-log(other));
            case CHANGE:
                return f.lagged[i]-f.lagged[10*x.source[d]+x.at(p,2)];
            case AGREEMENT:
                return (f.get(Law.H02)[i]-.1)*(f.get(Law.H04)[i]-.1)*10;
            default:throw new AssertionError();
        }
    }
    private double[] forward(Input input,int[] y){
        require(field.through()==frozenThrough);
        Frame f=input.read(field);
        double[] root=f.get(law),output=new double[SIZE],v=new double[10*weight.length];
        double[] gradient=y==null?null:new double[weight.length];
        double[] left=parents.length>0?input.read(parents[0]):null;
        double[] right=parents.length==2?input.read(parents[1]):null;
        for(int p=0;p<10;p++){
            for(int d=0;d<10;d++){
                int i=p*10+d,k=d*weight.length;
                double base=log(root[i]);
                double h=transform(f,p,d,base);
                v[k]=base;v[k+1]=h;
                v[k+2]=base*StrictMath.tanh(h);
                v[k+3]=f.x.source[d]==p?1:0;
                if(left!=null){
                    v[k+4]=log(left[i]);
                    v[k+5]=StrictMath.tanh(base-v[k+4])*h;
                }
                if(right!=null){
                    v[k+6]=log(right[i]);
                    v[k+7]=StrictMath.tanh(base-v[k+6])*h;
                    v[k+8]=StrictMath.tanh(v[k+4])*StrictMath.tanh(v[k+6]);
                }
                double z=0;
                for(int j=0;j<weight.length;j++)z+=weight[j]*v[k+j];
                output[i]=z;
            }
            normalize(output,p*10,true);
            if(y!=null)for(int d=0;d<10;d++){
                double residual=(y[p]==d+1?1:0)-output[p*10+d];
                for(int j=0;j<weight.length;j++)gradient[j]+=residual*v[d*weight.length+j];
            }
        }
        if(y!=null){
            for(int j=0;j<weight.length;j++)weight[j]=clip(.999*weight[j]+.014*gradient[j],-4,4);
            updates++;last=input.x.target;
        }
        return output;
    }
    double[] distribution(Input input){return forward(input,null);}
    Vote predict(Input input){return new Vote(distribution(input));}
    Vote update(Input input,int[] y){
        require(field.steps()>0&&!sealed&&input.x.target>frozenThrough&&input.x.target>last);
        permutation(y);
        return new Vote(forward(input,y));
    }
}
