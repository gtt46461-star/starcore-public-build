package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PositionFlowR24.*;

/**
 * Online conditional probability tree on a changing ten-way support.
 * Each coordinate proposes a split between distinct values. Learn
 * conditional odds against the issued reference mass, never against
 * half the count of digits. The marginal code for an issue is a
 * mixture of the parent and the local alternatives. Only one edge can
 * acquire descendants, after paying for the complete axis search.
 * Descendants earn their own forecasts from subsequent observations.
 */
final class FlowTreeR24 {
    static final int ROOT=(1<<K)-1;
    // A complete tree can separate K digits in ceil(log2(K)) levels.
    static final int NODES=Integer.highestOneBit(K-1)*2-1;
    private static final double PRICE=StrictMath.log(2.*W);
    static final class Frame {
        final int[] epoch=new int[NODES],set=new int[NODES];
        final short[] group=new short[NODES*W];
        final double[] before=new double[NODES*W],factor=new double[NODES*W];
        int visited;
    }
    private static final class Node {
        final int[] count=new int[W],hit=new int[W];
        final double[] expected=new double[W],log=new double[W],high=new double[W];
        int epoch,leader=-1;
        void clear(){
            epoch++;leader=-1;
            Arrays.fill(count,0);Arrays.fill(hit,0);
            Arrays.fill(expected,0.);Arrays.fill(log,0.);Arrays.fill(high,0.);
        }
    }
    private final Node[] model=new Node[NODES];
    private final int[] order=new int[K];
    private final double[] weights=new double[NODES*W],first=new double[NODES*K];
    private final boolean shallow,restart;
    int openings,switches,removed,revoked,children,issues,labels,deepest,trained;
    FlowTreeR24(boolean oneLevel,boolean allowRestart){
        shallow=oneLevel;restart=allowRestart;
        for(int n=0;n<NODES;n++)model[n]=new Node();
    }
    void clear(){for(Node n:model)n.clear();}
    private void drop(int n){
        if(n>=NODES)return;
        model[n].clear();
        drop(2*n+1);drop(2*n+2);
    }
    // Orientation is always lower coordinate first. Never split a tie.
    int group(double[] x,int at,int mask){
        int len=0;
        for(int bits=mask;bits!=0;bits&=bits-1){
            int d=Integer.numberOfTrailingZeros(bits),j=len++;
            while(j>0&&x[at+d]<x[at+order[j-1]]){
                order[j]=order[j-1];j--;
            }
            order[j]=d;
        }
        int best=0,seen=0;double gap=0.;
        for(int i=1;i<len;i++){
            seen|=1<<order[i-1];
            double distance=x[at+order[i]]-x[at+order[i-1]];
            if(distance>gap){gap=distance;best=seen;}
        }
        return best;
    }
    static double mass(double[] p,int mask){
        double sum=0.;
        for(int bits=mask;bits!=0;bits&=bits-1)sum+=p[Integer.numberOfTrailingZeros(bits)];
        return sum;
    }
    // Allocate probability locally. The two children multiply only
    // the contribution made by the selected axis. Other alternatives
    // and the identity keep their own marginal distributions.
    private void issue(Frame f,int index,int set,double[] base,double[] x,int active,double[] out){
        if(index>=NODES||Integer.bitCount(set)<2)return;
        Node node=model[index];
        double total=mass(base,set);
        if(!(total>0.))throw new IllegalStateException("R24_FLOW_ZERO_BRANCH");
        int offset=index*W,start=index*K;
        double pivot=0.;
        int valid=0;
        Arrays.fill(f.group,offset,offset+W,(short)0);
        for(int bits=active;bits!=0;bits&=bits-1){
            int w=Integer.numberOfTrailingZeros(bits);
            int part=group(x,K*w,set);
            if(part==0)continue;
            int a=offset+w;
            double u=mass(base,part)/total;
            if(!(u>0.&&u<1.))continue;
            double e=node.expected[w];
            int y=node.hit[w],m=node.count[w];
            double tilt=((y+.5)/(m-y+.5))*((m-e+.5)/(e+.5));
            if(!(tilt>0.&&Double.isFinite(tilt)))throw new IllegalStateException("R24_FLOW_ODDS");
            f.group[a]=(short)part;f.before[a]=u;f.factor[a]=tilt;
            pivot=Math.max(pivot,node.log[w]);
            valid++;
        }
        if(valid==0)return;
        f.visited|=1<<index;f.epoch[index]=node.epoch;f.set[index]=set;
        if(index>0)children++;
        deepest=Math.max(deepest,Integer.SIZE-Integer.numberOfLeadingZeros(index+1));
        // Ineligible coordinates abstain and return their weight to
        // the parent. Use a common exponent origin on long runs.
        double identity=(2*W-valid)*StrictMath.exp(-pivot);
        double norm=identity;
        for(int w=0;w<W;w++){
            int a=offset+w;
            if(f.group[a]!=0){
                weights[a]=StrictMath.exp(node.log[w]-pivot);
                norm+=weights[a];
            }
        }
        int parent=node.leader,part=parent<0?0:f.group[offset+parent];
        if(!shallow&&part!=0&&index*2+1<NODES){
            issue(f,index*2+1,part,base,x,active,out);
            issue(f,index*2+2,set^part,base,x,active,out);
        }
        // out carries pointwise likelihood ratios, initially one.
        for(int bits=set;bits!=0;bits&=bits-1){
            int d=Integer.numberOfTrailingZeros(bits);
            first[start+d]=identity;
        }
        for(int w=0;w<W;w++){
            int a=offset+w,side=f.group[a];
            if(side==0)continue;
            double u=f.before[a],tilt=f.factor[a];
            double lower=weights[a]/(u*tilt+(1.-u)),upper=lower*tilt;
            for(int bits=set;bits!=0;bits&=bits-1){
                int d=Integer.numberOfTrailingZeros(bits);
                first[start+d]+=((side&(1<<d))!=0?upper:lower)*(parent==w?out[d]:1.);
            }
        }
        for(int bits=set;bits!=0;bits&=bits-1){
            int d=Integer.numberOfTrailingZeros(bits);
            out[d]=first[start+d]/norm;
        }
    }
    void predict(Frame f,double[] base,double[] x,int active,double[] out){
        f.visited=0;Arrays.fill(out,1.);
        issue(f,0,ROOT,base,x,active,out);
        for(int d=0;d<K;d++)out[d]*=base[d];
        issues++;
    }
    void learn(Frame f,int y){
        if(y<0||y>=K)throw new IllegalArgumentException("R24_FLOW_VALUE");
        labels++;
        // Descendants only consume labels whose issued support contains
        // this winner. If an ancestor retired after issue, its subtree
        // has a different epoch and cannot consume the old forecast.
        for(int i=NODES-1;i>=0;i--){
            if((f.visited&(1<<i))==0||(f.set[i]&(1<<y))==0)continue;
            Node node=model[i];
            if(node.epoch!=f.epoch[i]){revoked++;continue;}
            trained++;
            int leader=-1;
            double best=PRICE;
            boolean reset=false;
            for(int w=0;w<W;w++){
                int a=i*W+w;
                if(f.group[a]!=0){
                    boolean in=(f.group[a]&(1<<y))!=0;
                    double u=f.before[a],tilt=f.factor[a];
                    double gain=(in?StrictMath.log(tilt):0.)-StrictMath.log(u*tilt+(1.-u));
                    node.log[w]+=gain;node.high[w]=Math.max(node.high[w],node.log[w]);
                    node.count[w]++;if(in)node.hit[w]++;
                    node.expected[w]+=u;
                    if(restart&&node.high[w]-node.log[w]>PRICE){
                        if(node.leader==w){reset=true;break;}
                    }
                }
                if(node.log[w]>best){best=node.log[w];leader=w;}
            }
            if(reset){
                drop(i);removed++;
            }else if(leader!=node.leader){
                if(node.leader<0)openings++;else switches++;
                node.leader=leader;
                drop(2*i+1);drop(2*i+2);
            }
        }
    }
    int selected(){return model[0].leader;}
}
