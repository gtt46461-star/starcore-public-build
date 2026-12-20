package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.OrbitSpectrumR24.*;

/**
 * A switching context tree in the moving frame of the generated word W.
 * The response is an entire permutation W^-1 D[a]^-1 D[a+1]. Each row
 * learns its own conditional law. To go one level deeper transport the
 * current pointer by W and then backwards through one more observed
 * transition. Thus branch identities depend on both order and position.
 *
 * No node is a credential. All growth and predictive coding here use
 * revealed blocks, including bulk receipts that could not be scored
 * at the original issue. The learning stream has no write path to any
 * action, exposure counter, profit, formal ledger or prediction ticket.
 */
final class TransportTreeR24 {
    static final int LEVELS=12,CAPACITY=1536;
    private final int[] link=new int[CAPACITY*K],visits=new int[CAPACITY];
    private final int[] counts=new int[CAPACITY*K],parentEdge=new int[CAPACITY],touch=new int[CAPACITY];
    private final double[] stop=new double[CAPACITY],use=new double[K];
    private final int[] route=new int[LEVELS+1],inverse=new int[K],w=new int[K],origin=new int[K];
    private final int[][] transition=new int[LEVELS][K];
    private final double[] q=new double[K*K];
    private final Frame frame=new Frame();
    private final int word,pair,depth;
    private final ObservedBlocksR24 schedule;
    private final Audit audit;
    private int used,cursor,learned;
    private boolean ready;

    static int depth(int pair,int word){
        int a=span(pair>>>8),b=span(pair&255),n=ObservedBlocksR24.MIN;
        for(int k=word;k!=0;k>>>=3){
            int j=((k&7)-1)/2;
            n=Math.max(n,1+(j==0?a:j==1?b:a+b));
        }
        return n;
    }

    TransportTreeR24(int pair,int word,int end,Audit audit){
        this.word=word;this.pair=pair;this.audit=audit;
        depth=depth(pair,word);
        if(depth>ObservedBlocksR24.MAX)throw new IllegalArgumentException("R24_TREE_WINDOW");
        schedule=new ObservedBlocksR24(depth,end);
        reset();
    }
    private void clear(int k,int edge){
        int a=k*K;
        Arrays.fill(link,a,a+K,0);Arrays.fill(counts,a,a+K,0);
        visits[k]=0;stop[k]=.5;parentEdge[k]=edge;touch[k]=learned;
    }
    void reset(){
        schedule.reset();ready=false;used=K;cursor=K;learned=0;
        for(int i=0;i<K;i++){clear(i,-1);use[i]=.5;}
    }
    private int grow(int edge){
        int k;
        if(used<CAPACITY)k=used++;
        else{
            // One bounded probe. Never overwrite an internal node, a
            // fresh leaf, or a node on the active path. No hash aliases.
            k=cursor++;
            if(cursor==CAPACITY)cursor=K;
            if(learned-touch[k]<K)return 0;
            for(int x=0;x<K;x++)if(link[k*K+x]!=0)return 0;
            link[parentEdge[k]]=0;
            if(audit!=null)audit.treePruned++;
        }
        clear(k,edge);link[edge]=k;
        if(audit!=null)audit.treeGrown++;
        return k;
    }
    // Only the W operands declared by this policy are read.
    private void basis(int[][] draws,int a){
        int b=span(pair>>>8),h=span(pair&255);
        frame.available=0;
        for(int k=word;k!=0;k>>>=3){
            int j=((k&7)-1)/2;
            if((frame.available&1<<j)!=0)continue;
            int p=a-(j==0?b:j==1?h:b+h);
            relative(draws[a],draws[p],frame.moves[2*j],inverse);
            invert(frame.moves[2*j],frame.moves[2*j+1]);
            frame.available|=1<<j;
        }
        frame.apply(word,w);
        for(int i=0;i<K;i++)origin[draws[a][w[i]]-1]=i;
        for(int j=0;j<LEVELS;j++)relative(draws[a-j],draws[a-j-1],transition[j],inverse);
    }

    private int newLeaf;
    private int path(int pos,boolean train){
        newLeaf=0;
        int node=pos,x=pos,k=0;
        route[0]=node;
        while(k<LEVELS){
            if(train)touch[node]=learned;
            x=transition[k][w[x]];
            int edge=node*K+x,child=link[edge];
            // Score the existing path before its first extension is trained.
            if(child==0&&train&&visits[node]>=K)newLeaf=grow(edge);
            if(child==0)break;
            route[++k]=node=child;
        }
        if(train){
            touch[node]=learned;
            if(audit!=null)audit.treeDepth=Math.max(audit.treeDepth,k);
        }
        return k;
    }

    // A universal switching prior. A subtree can regain weight after
    // a long flat interval. The sequence of updates is prequential.
    private static double prior(double p,int n){
        return .5+(p-.5)*n/(n+2.);
    }
    private double direct(int k,int y){
        return (counts[k*K+y]+.5)/(visits[k]+K*.5);
    }
    private void learn(int pos,int y){
        int last=path(pos,true);
        if(newLeaf!=0){visits[newLeaf]++;counts[newLeaf*K+y]++;}
        double prob=0.,weight=prior(use[pos],visits[pos]);
        for(int j=last;j>=0;j--){
            int k=route[j];
            double simple=direct(k,y);
            if(j==last)prob=simple;
            else{
                double fraction=prior(stop[k],visits[k]);
                prob=fraction*simple+(1.-fraction)*prob;
                stop[k]=fraction*simple/prob;
            }
            visits[k]++;counts[k*K+y]++;
        }
        use[pos]=weight*prob/(weight*prob+(1.-weight)/K);
    }
    private void forecast(int pos){
        int last=path(pos,false);
        double weight=prior(use[pos],visits[pos]);
        for(int y=0;y<K;y++){
            double prob=direct(route[last],y);
            for(int j=last-1;j>=0;j--){
                int k=route[j];double a=prior(stop[k],visits[k]);
                prob=a*direct(k,y)+(1.-a)*prob;
            }
            q[pos*K+y]=weight*prob+(1.-weight)/K;
        }
    }

    void advance(Clock c,int[][] labels){
        ready=schedule.advance(c);
        for(int j;(j=schedule.take(c))>=0;){
            if((learned&15)==0)CooperativeContinuationR26.poll();
            if(j-depth<c.first||j>=c.t||!c.visible(j))throw new IllegalStateException("R24_TREE_TIME");
            basis(c.d.draws,j-1);
            int[] outcome=labels[j];
            int seen=0;
            for(int i=0;i<K;i++){
                int y=outcome[i]-1;
                if(y<0||y>=K||(seen&1<<y)!=0)throw new IllegalArgumentException("R24_TREE_LABEL");
                seen|=1<<y;
                learn(i,origin[y]);
            }
            learned++;
            if(audit!=null){
                audit.treeLearned++;
                if(c.t-j>MAX_LAG)audit.treeBulk++;
            }
        }
    }

    // Conditional on excluding the target's slot from each of the other
    // nine assignments. This star factor does not assume those nine are
    // mutually compatible. Use log products, no enumeration of 10! paths.
    static void exclude(double[] matrix,int target,int[] origin,double[] z){
        for(int d=0;d<K;d++){
            int k=origin[d];
            double value=StrictMath.log(matrix[target*K+k]);
            for(int j=0;j<K;j++)if(j!=target)value+=StrictMath.log1p(-matrix[j*K+k]);
            z[d]=value;
        }
    }
    boolean predict(Clock c,int target,double[] z){
        if(!ready||learned==0||c.source!=c.t-1)return false;
        basis(c.d.draws,c.t-1);
        for(int slot=0;slot<K;slot++)forecast(slot);
        exclude(q,target,origin,z);
        if(audit!=null)audit.treePredicted++;
        return true;
    }
}
