package com.ethk3.novaonepro.research.slowstage;

import java.util.Arrays;

/**
 * Incremental version of WindowMatrix34. Indices and inverse positions are
 * zero based. The public owner validates a whole row before any eviction.
 * A backward cut is a suffix of exactly the same visible ordered revision.
 */
public final class WindowMatrixR35 {
    private static final int[] LAG={1,2,5,10};
    private final int capacity;
    private final byte[] position;
    private final long[] visible;
    // F[d,k], M[lagIndex,u,d], C[1+sign(u-previous),u,d]
    private final int[] cells=new int[800];
    private int start,size,width;
    private long last;
    public WindowMatrixR35(int width){
        if(width<11||width>5000)throw new IllegalArgumentException("R35_WINDOW_WIDTH");
        this.width=capacity=width;position=new byte[10*capacity];visible=new long[capacity];
    }
    private int slot(int i){return (start+i)%capacity;}
    private int at(int i){return slot(i)*10;}
    private void edge(int s,int d,int lag,int by){
        int a=at(s),b=at(d),base=100+100*lag;
        for(int k=0;k<10;k++)cells[base+10*position[a+k]+position[b+k]]+=by;
    }
    private void change(int from,int by){
        int a=at(from),b=at(from+1),c=at(from+2);
        for(int k=0;k<10;k++){
            int origin=position[b+k],dir=Integer.signum(origin-position[a+k]);
            cells[600+dir*100+origin*10+position[c+k]]+=by;
        }
    }
    private void drop(){
        for(int j=0;j<4;j++)edge(0,LAG[j],j,-1);
        change(0,-1);
        int row=at(0);for(int k=0;k<10;k++)cells[position[row+k]*10+k]--;
        start=slot(1);size--;
    }
    public void shrink(int to){
        if(to<11||to>width||size<to)throw new IllegalArgumentException("R35_WINDOW_SUFFIX");
        while(size>to)drop();
        width=to;
    }
    public void append(long ordinal,long visibleAt,int[] board){
        if(board==null||board.length!=10||ordinal<=0||visibleAt<0||size>0&&ordinal<=last)
            throw new IllegalArgumentException("R35_WINDOW_ORDER");
        int seen=0;
        for(int k:board){
            if(k<0||k>=10||(seen&(1<<k))!=0)throw new IllegalArgumentException("R35_WINDOW_PERMUTATION");
            seen|=1<<k;
        }
        if(size>0&&ordinal-last!=1){
            Arrays.fill(cells,0);start=size=0;
        }
        if(size==width)drop();
        int base=at(size);
        for(int d=0;d<10;d++){
            position[base+board[d]]=(byte)d;
            cells[10*d+board[d]]++;
        }
        visible[slot(size)]=visibleAt;
        for(int j=0;j<4;j++)if(size>=LAG[j])edge(size-LAG[j],size,j,1);
        if(size>=2)change(size-2,1);
        size++;last=ordinal;
    }
    private long maximum(){
        long high=0;
        for(int i=0;i<size;i++)high=Math.max(high,visible[slot(i)]);
        return high;
    }
    public boolean available(long target,long cutoff){
        return size==width&&target>last&&target-last==1&&maximum()<cutoff;
    }
    public Cut cut(long target,long cutoff){
        long high=maximum();
        if(size!=width||target<=last||target-last!=1||high>=cutoff)
            throw new IllegalStateException("R35_WINDOW_UNAVAILABLE");
        return new Cut(target,cutoff,width,high,cells.clone(),position,at(size-2),at(size-1));
    }
    public static final class Cut {
        public final long target,cutoff,latest;
        public final int width;
        private final int[] counts,totals=new int[10],tickets=new int[4];
        private final double[][] z=new double[4][100];
        Cut(long t,long fence,int w,long high,int[] counts,byte[] position,int prior,int now){
            target=t;cutoff=fence;width=w;latest=high;this.counts=counts;
            for(int k=0;k<10;k++){
                int site=position[now+k];
                int active=600+Integer.signum(site-position[prior+k])*100+10*site;
                for(int d=0;d<10;d++)totals[k]+=counts[active+d];
                for(int d=0;d<10;d++){
                    int u=site*10+d,i=d*10+k;
                    z[0][i]=(counts[i]+1d)/(w+10);
                    z[1][i]=(counts[100+u]+1d)/(w+9);
                    for(int j=0;j<4;j++)z[2][i]+=(counts[100+100*j+u]+1d)/(w-LAG[j]+10)/4;
                    z[3][i]=(counts[active+d]+10*z[1][i])/(totals[k]+10d);
                }
            }
            long[] score=new long[10],best={-1,-1,-1,-1};
            for(int d=0;d<10;d++){
                double total=0;for(int k=0;k<10;k++)total+=z[3][10*d+k];
                for(int k=0;k<10;k++)z[3][10*d+k]/=total;
                for(int j=0;j<4;j++){
                    // Never round the shared-denominator arms to decimals.
                    for(int k=0;k<10;k++)score[k]=j==0?counts[10*d+k]:
                            j==1?counts[100+10*position[now+k]+d]:Math.round(1.e9*z[j][10*d+k]);
                    int mask=0;long sum=0;
                    for(int r=0;r<3;r++){
                        int a=-1;
                        for(int k=0;k<10;k++)if((mask&(1<<k))==0&&(a<0||score[k]>score[a]
                                ||score[k]==score[a]&&position[now+k]<position[now+a]))a=k;
                        mask|=1<<a;sum+=score[a];
                    }
                    if(sum>best[j]){best[j]=sum;tickets[j]=(d<<10)|mask;}
                }
            }
        }
        public int[] snapshot(){return counts.clone();}
        public int count(int i){return counts[i];}
        public int support(int token){return totals[token];}
        public double probability(int arm,int cell){return z[arm][cell];}
        public int ticket(int arm){return tickets[arm];}
    }
}
