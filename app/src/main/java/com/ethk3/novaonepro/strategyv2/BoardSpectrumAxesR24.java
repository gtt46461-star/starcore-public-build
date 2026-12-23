package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardSpectrumSpaceR24.*;

/**
 * Propose directed paths by their ability to encode a complete unseen
 * permutation in the discovery slice. The two confirmation slices do
 * not update the discovery distribution. All directions have the same
 * dates. The later programme race and the selector see no fitted counts.
 */
final class BoardSpectrumAxesR24 {
    static final String KEY="spectrumDiscoveryR24";
    static final int WORDS=2*MAX_LAG,ARMS=2*WORDS;
    static final long WORK=65536L,HEAP=160L<<10;
    final int[][] fit=new int[ARMS][BINS];
    final double[][] gain=new double[2][ARMS];
    final int[] n=new int[3];
    final int[] older=new int[K],recent=new int[K],path=new int[K],out=new int[K];
    final BoardSpectrumSpaceR24 space;
    int row,column;
    BoardSpectrumAxesR24(BoardGrowthR24 g,String law,int from,int end,int a,int b){
        if(!BoardSpectrumR24.kind(law)||from<g.c.split.trainFrom||end>g.c.split.trainTo||
                end<=from||end!=ReplayEvaluatorR27.allowedRowsR24(end))
            throw new IllegalArgumentException("SPECTRUM_DISCOVERY_SCOPE");
        space=space(BoardSpectrumR24.ORDER.equals(law));
        var d=g.c.data;
        int mid=from+(end-from)/2,cut=mid+(end-mid)/2;
        for(int t=from+MAX_LAG+1;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            int part=t<mid?0:t<cut?1:2;
            if(visible(d,t,MAX_LAG+1)<=MAX_LAG||!g.allowed(t,part==0?mid:part==1?cut:end))continue;
            int[] last=d.draws[t-1],truth=g.c.labels[t];
            for(int i=0;i<K;i++)recent[last[i]-1]=i;
            for(int lag=1;lag<=MAX_LAG;lag++){
                int[] past=d.draws[t-1-lag];
                for(int i=0;i<K;i++)older[past[i]-1]=i;
                for(int j=0;j<2;j++){
                    int word=(lag-1)*2+j;
                    for(int i=0;i<K;i++)path[i]=j==0?older[last[i]-1]:recent[past[i]-1];
                    for(int i=0;i<K;i++)out[path[i]]=recent[truth[i]-1];
                    int pivot=BoardSpectrumR24.anchor(path,space.crossings);
                    record(part,word,pivot);
                    for(int i=0;i<K;i++)out[i]=path[recent[truth[i]-1]];
                    record(part,word+WORDS,pivot);
                }
            }
            n[part]++;
        }
        row=nominate(0,a);
        column=nominate(WORDS,b);
    }
    private void record(int part,int arm,int pivot){
        int b=space.classify(out,pivot);
        if(part==0){++fit[arm][b];return;}
        double nullMass=(double)space.size[b]/TOTAL;
        gain[part-1][arm]+=StrictMath.log((BINS-1.+fit[arm][b]/nullMass)/(BINS-1.+n[0]));
    }
    private int nominate(int first,int fallback){
        int winner=fallback;
        for(int k=first;k<first+WORDS;k++){
            double value=score(k);
            if(value>strength(first,winner)&&value>0.)winner=BoardMotionAxesR24.signed(k-first);
        }
        return winner;
    }
    private double score(int k){
        if(n[0]<2*K||n[1]<K||n[2]<K)return 0.;
        return Math.min(gain[0][k]/n[1],gain[1][k]/n[2]);
    }
    private double strength(int first,int word){
        return score(first+2*(Math.abs(word)-1)+(word<0?1:0));
    }
    List<Object> report(){
        return Arrays.asList(n[0],n[1],n[2],row,column,strength(0,row),strength(WORDS,column));
    }
}
