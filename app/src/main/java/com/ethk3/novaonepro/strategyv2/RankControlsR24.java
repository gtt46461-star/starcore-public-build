package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.AtomReplayR27;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

/** One frozen winner, exact same SELECT positions and labels, equal dense arithmetic.
 * The topology intervention cuts A03 directly, including migration, swap, in/out flow
 * and the parent group mean. It does not claim to erase indirect correlations. */
final class RankControlsR24 {
    static final String[] CUT={"NO_TEMPORAL_A02","NO_TOPOLOGY_A03","NO_SHARED_H2"};
    private static final int[][] INPUT={AtomReplayR27.groupColumnsR24(1),AtomReplayR27.groupColumnsR24(2)};
    static final int VARIANTS=4;
    final int[] rankChanges=new int[3],orderChanges=new int[3],hits=new int[3],changes=new int[3];
    final double[] loss=new double[3],distance=new double[3],hitShift=new double[3];
    int rows;
    String digest=StatsR27.sha256("R24_FIXED_CUTS_1");
    static AtomNetR27.Out cut(AtomNetR27 net,double[] x,int arm){
        if(arm==2)return net.cutSharedR24(x);
        double[] reduced=x.clone();
        for(int column:INPUT[arm])reduced[column]=0;
        return net.rawR24(reduced);
    }
    private static int action(double[] a){
        int[] order=new int[10];ReplayEvaluatorR27.top3(a,order);
        return 1<<order[0]|1<<order[1]|1<<order[2];
    }
    private static boolean orderChanged(double[] a,double[] b){
        for(int i=0;i<10;i++)for(int j=i+1;j<10;j++)
            if((a[i]<a[j])!=(b[i]<b[j]))return true;
        return false;
    }
    void observe(AtomNetR27 net,AtomNetTrainerR27.Sample s,AtomNetR27.Out raw){
        int full=action(raw.pClass);
        ByteBuffer trace=ByteBuffer.allocate(3*11*8);
        for(int arm=0;arm<CUT.length;arm++){
            AtomNetR27.Out out=cut(net,s.x,arm);
            double[] a=NumberRankerAdapterR30.probabilities(out);
            AtomReliabilityR24.probability(out.pHit);
            int mask=action(a);
            if(full!=mask)rankChanges[arm]++;
            if(orderChanged(raw.pClass,a))orderChanges[arm]++;
            if(AtomReliabilityR24.hit(mask,s.cls)==1)hits[arm]++;
            loss[arm]+=RankEvaluationR24.loss(a[s.cls]);
            hitShift[arm]+=Math.abs(out.pHit-raw.pHit);
            trace.putDouble(out.pHit);
            double l1=0;
            for(int i=0;i<10;i++){
                l1+=Math.abs(raw.pClass[i]-a[i]);
                trace.putDouble(a[i]);
            }
            if(l1>1e-12)changes[arm]++;
            distance[arm]+=l1;
        }
        rows++;
        digest=HashingSU1.fields(digest,s.issue,StatsR27.sha256(trace.array()));
    }
    List<Object> summary(AtomNetR27 net,RankEvaluationR24 full){
        full.requireComplete(rows);
        List<Object> results=new ArrayList<>();
        for(int arm=0;arm<CUT.length;arm++){
            Map<String,Object> r=new LinkedHashMap<>();
            r.put("cut",CUT[arm]);r.put("rows",rows);r.put("inputDigest",full.source);
            r.put("controlStream",digest);
            r.put("classCE",loss[arm]/rows);r.put("ceCutMinusFull",loss[arm]/rows-full.cross.mean);
            r.put("top3Hits",hits[arm]);r.put("differentTop3Sets",rankChanges[arm]);
            r.put("changedOrder",orderChanges[arm]);r.put("changedVectors",changes[arm]);
            r.put("meanClassL1",distance[arm]/rows);r.put("rawFrequencyShift",hitShift[arm]/rows);
            r.put("denseMacs",(long)rows*(net.in*AtomNetR27.H1+AtomNetR27.H1*AtomNetR27.H2+11*AtomNetR27.H2));
            r.put("weightsRefit",false);
            int cut=0;double norm=0;
            if(arm<2){
                for(int column:INPUT[arm])for(int j=0;j<AtomNetR27.H1;j++){
                    cut++;norm+=RankEvaluationR24.square(net.w1[j*net.in+column]);
                }
            }else{
                for(double v:net.w2){cut++;norm+=v*v;}
                for(double v:net.b2){cut++;norm+=v*v;}
            }
            r.put("disconnectedParameters",cut);r.put("disconnectedL2",Math.sqrt(norm));
            r.put("response",changes[arm]==0?"NO_RANK_SIGNAL":rankChanges[arm]==0?"SAME_TOP3_SET":"CHANGED_TOP3_SET");
            results.add(r);
        }
        return results;
    }
    void write(DataOutputStream out)throws IOException{
        out.writeInt(rows);out.writeUTF(digest);
        for(int[] a:new int[][]{rankChanges,orderChanges,hits,changes})for(int v:a)out.writeInt(v);
        for(double[] a:new double[][]{loss,distance,hitShift})for(double v:a)out.writeDouble(v);
    }
    static RankControlsR24 read(DataInputStream in,int expected)throws IOException{
        RankControlsR24 r=new RankControlsR24();
        r.rows=in.readInt();r.digest=HashingSU1.sha(in.readUTF());
        if(r.rows!=expected)throw new IOException("R24_RANK_CONTROL_CURSOR");
        for(int[] a:new int[][]{r.rankChanges,r.orderChanges,r.hits,r.changes})
            for(int i=0;i<a.length;i++){
                a[i]=in.readInt();if(a[i]<0||a[i]>r.rows)throw new IOException("R24_RANK_CONTROL_N");
            }
        for(double[] a:new double[][]{r.loss,r.distance,r.hitShift})
            for(int i=0;i<a.length;i++){
                a[i]=in.readDouble();if(!Double.isFinite(a[i])||a[i]<0||a[i]>28L*r.rows)
                    throw new IOException("R24_RANK_CONTROL_MEASURE");
            }
        return r;
    }
}
