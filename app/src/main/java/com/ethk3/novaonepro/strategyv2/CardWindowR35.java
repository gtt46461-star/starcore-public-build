package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.CardRowsR35.*;
import static com.ethk3.novaonepro.strategyv2.CardTreeR35.*;

/** Immutable TRAIN partitions. The probe bank is label blind, earlier than
 * every fit and common across generations. Its outcomes are never read for
 * scoring. Development labels own non-overlapping future ordinals. */
final class CardWindowR35 {
    static final int N=500,PRETRAIN=96,READOUT=48,BLOCK=32,BLOCKS=3,
            VALIDATE=BLOCK*BLOCKS,WIDTH=HISTORY+PRETRAIN+READOUT+VALIDATE;
    static final String ABI="CARD_24_96_48_3X32_FROZEN_1";
    final ReplayDatasetR27 d;
    final int end;
    final int[] probes=new int[N];
    final String probe;
    final int base;
    final long initial;
    private static void poll(){CooperativeContinuationR26.poll();}
    static CardWindowR35 first(ReplayDatasetR27 d,SplitR27 split){
        if(d.legacyIdentityR31||d.rejectedRows!=0||split.trainSize()<N+HISTORY+WIDTH
                ||ReplayEvaluatorR27.allowedRowsR24(split.trainTo)!=split.trainTo)return null;
        int[] rows=new int[N];
        int used=0;
        for(int i=split.trainFrom+HISTORY;i<split.trainTo&&used<N;i++){
            if((i&63)==0)poll();
            if(available(d,i,split.trainFrom,split.trainTo))rows[used++]=i;
        }
        if(used<N)return null;
        return new CardWindowR35(d,split,rows);
    }
    private CardWindowR35(ReplayDatasetR27 d,SplitR27 split,int[] indices){
        this.d=d;end=split.trainTo;
        System.arraycopy(indices,0,probes,0,N);
        base=probes[N-1]+1;initial=d.ordinals[split.trainFrom];
        probe=hash(ABI,"LEX_K3_FIRST_SITE_CUT_TIE_ABSTAIN",prefix(base-1),indices,d.ordinals[base-1],d.openTimeR31[base-1]);
    }
    String prefix(int stop){
        require(stop>0&&stop<=end);
        String chain=ABI;
        for(int i=0;i<stop;i+=64){
            poll();
            var values=new ArrayList<Object>();
            for(int j=i;j<Math.min(stop,i+64);j++)
                values.add(Arrays.asList(d.issues[j],d.ordinals[j],d.openTimeR31[j],d.knownAtR31[j],
                        d.readerAbiR31[j],d.knowledgeScopeR31[j],d.provenanceRecordedR31[j],d.draws[j]));
            chain=hash(chain,values);
        }
        return chain;
    }
    final class Segment {
        final int start,fit,head,score,stop;
        final long first,last;
        final String prefix;
        Segment(int start){
            this.start=start;fit=start+HISTORY;head=fit+PRETRAIN;score=head+READOUT;stop=score+VALIDATE;
            require(start>=base&&stop<=end);
            first=d.ordinals[start];last=d.ordinals[stop-1];
            prefix=prefix(stop);
        }
        boolean legal(){
            for(int t=fit;t<stop;t++){
                if(!available(d,t,start,end)||!d.causal.label(t)
                        ||!d.recordedDrawKnownByR341(t,d.openTimeR31[t]+4000)
                        ||d.knownAtR31[t]>=d.openTimeR31[t]+4000)return false;
            }
            return true;
        }
        CardRowsR35 at(int t){return visible(d,t,start,stop);}
        CardFieldR35 train(){
            require(legal());
            var field=new CardFieldR35();
            for(int t=fit;t<head;t++){
                if((t&3)==0)poll();
                field.train(at(t),d.draws[t]);
            }
            return field;
        }
    }
    Segment next(int start){
        require(start>=base);
        return start>end-WIDTH?null:new Segment(start);
    }
    CardRowsR35 probe(int index){return visible(d,probes[index],0,end);}
}
