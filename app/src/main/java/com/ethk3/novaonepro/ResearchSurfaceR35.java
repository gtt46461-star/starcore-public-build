package com.ethk3.novaonepro;

import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

/**
 * Marginal position/token posterior and the complete, ordered single-site K3 surface.
 * No authorization, scoring after the draw or path to an official action lives here.
 * The v1 control combines a published concentration prior, observations at the site,
 * and the transition of each token from its most recent site. It remains replayable
 * even when a later experiment publishes another policy.
 */
final class ResearchSurfaceR35 {
    static final String POLICY="position-flow-dirichlet-v1";
    private static final int MAGIC=0x53334101;
    private static final long SCALE=1000000000000L;
    private static final int[] INDEX=new int[1200];
    static {
        int n=0;
        for(int p=0;p<10;p++)for(int i=0;i<8;i++)for(int j=i+1;j<9;j++)for(int k=j+1;k<10;k++)
            INDEX[n++]=(p<<12)|(i<<8)|(j<<4)|k;
    }

    static final class Decision {
        final String action,reason,digest;
        final double[] probabilities;
        final int[] order;
        private final byte[] wire;
        private Decision(String action,String reason,double[] probabilities,int[] order,byte[] proof){
            this.action=action;this.reason=reason;this.probabilities=probabilities;
            this.order=order;wire=proof;digest=StatsR27.sha256(proof);
        }
        byte[] proof(){return wire.clone();}
    }
    private static void need(boolean ok,String code){if(!ok)throw new IllegalStateException("R35_SURFACE_"+code);}

    static double[] concentrations(byte[] original){
        need(original.length==808,"MODEL_LENGTH");
        ByteBuffer bytes=ByteBuffer.wrap(original);
        need(bytes.getInt()==10&&bytes.getInt()==10,"MODEL_DIMENSION");
        double[] alpha=new double[100];
        for(int i=0;i<100;i++){
            double a=bytes.getDouble();
            need(a>0d&&a<1.e12,"POSTERIOR");
            alpha[i]=a;
        }
        return alpha;
    }

    static double[] predict(List<Models.Draw> history,double[] alpha){
        need(history.size()>=12&&history.size()<=5000&&alpha.length==100,"INPUT");
        int[] frequency=new int[100],flow=new int[100],last=new int[10];
        boolean first=true;
        for(Models.Draw draw:history){
            int seen=0;
            need(draw.numbers.length==10,"WIDTH");
            for(int p=0;p<10;p++){
                int k=draw.numbers[p]-1;
                need(k>=0&&k<10&&(seen&1<<k)==0,"PERMUTATION");
                seen|=1<<k;
                frequency[p*10+k]++;
                if(!first)flow[last[k]*10+p]++;
                last[k]=p;
            }
            first=false;
        }
        double[] out=new double[100];
        for(int p=0;p<10;p++){
            double total=0;
            for(int k=0;k<10;k++)total+=alpha[10*p+k];
            for(int k=0;k<10;k++){
                int i=10*p+k;
                double posterior=alpha[i]/total;
                double marginal=(frequency[i]+1d)/(history.size()+10);
                double migration=(flow[10*last[k]+p]+1d)/(history.size()+9);
                out[i]=(posterior+marginal+migration)/3d;
            }
        }
        return out;
    }

    static int mask(int index){
        need(index>=0&&index<1200,"INDEX");
        int x=INDEX[index];
        return ((x>>12)<<10)|(1<<((x>>8)&15))|(1<<((x>>4)&15))|(1<<(x&15));
    }
    static double sum(double[] cells,int index){
        int m=mask(index),p=10*(m>>>10);double value=0;
        for(int a=m&1023;a!=0;a&=a-1)value+=cells[p+Integer.numberOfTrailingZeros(a)];
        return value;
    }
    static boolean hit(int index,int[] row){
        int m=mask(index);
        return (m&(1<<row[m>>>10]))!=0;
    }

    static String ticket(int index){
        need(index>=0&&index<1200,"INDEX");
        int x=INDEX[index];
        return (1+(x>>12))+"-"+(1+((x>>8)&15))+"-"+(1+((x>>4)&15))+"-"+(1+(x&15));
    }

    // Quantize atoms before addition so score ties are transitive across all
    // 1200 actions. Break ties by site, then the ascending numeric triple.
    static long[] rank(double[] p){
        need(p.length==100,"DIMENSION");
        long[] atom=new long[100],key=new long[1200];
        for(int site=0;site<10;site++){
            double sum=0d;
            for(int j=10*site;j<10*site+10;j++){
                need(p[j]>=0d&&p[j]<=1d,"PROBABILITY");
                sum+=p[j];atom[j]=Math.round(p[j]*SCALE);
            }
            need(Math.abs(1d-sum)<1.e-9,"NORMALIZATION");
        }
        for(int i=0;i<INDEX.length;i++){
            int x=INDEX[i],b=10*(x>>12);
            long mass=atom[b+((x>>8)&15)]+atom[b+((x>>4)&15)]+atom[b+(x&15)];
            key[i]=((SCALE-mass)<<11)+i;
        }
        Arrays.sort(key);
        return key;
    }

    static Decision order(ShadowFrameR35 frame,double[] probabilities,String policy,byte[] provenance){
        long[] keys=rank(probabilities);
        int[] index=new int[1200];
        for(int i=0;i<1200;i++)index[i]=(int)(keys[i]&2047);
        boolean pass=(SCALE-(keys[0]>>11))<=300000000002L;
        String action=pass?"PASS":ticket(index[0]),reason=pass?"NO_EDGE_OVER_UNIFORM":"TOP_K3";
        try{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream(4096+provenance.length);
            try(DataOutputStream out=new DataOutputStream(bytes)){
                out.writeInt(MAGIC);out.writeUTF(policy);out.writeUTF(frame.id);out.writeUTF(frame.version);
                out.writeUTF(frame.modelHash);out.writeUTF(frame.source.id);
                out.writeInt(provenance.length);out.write(provenance);
                for(double p:probabilities)out.writeDouble(p);
                for(int ordinal:index)out.writeShort(ordinal);
                out.writeUTF(action);out.writeUTF(reason);
            }
            return new Decision(action,reason,probabilities.clone(),index,bytes.toByteArray());
        }catch(IOException impossible){throw new IllegalStateException("R35_SURFACE_ENCODE",impossible);}
    }

    static Decision decide(StageClock ledger,ShadowFrameR35 frame){
        StageClock.Model published=ledger.model(frame.game,frame.version);
        byte[] model=published==null?ShadowFrameR35.seed():published.bytes();
        need(StatsR27.sha256(model).equals(frame.modelHash),"CHECKPOINT");
        return order(frame,VisibleMatrixSnapshot.build(frame.source).baseline(concentrations(model)),POLICY,new byte[0]);
    }

    static void verify(StageClock ledger,ShadowFrameR35 frame,Decision expected){
        need(expected.action.equals(ledger.status(frame.game,frame.target,frame.lane)),"ACTION");
        need(Arrays.equals(expected.wire,ledger.original(frame.game,frame.target,frame.lane,false)),"PROOF");
    }
    static Decision replay(StageClock ledger,ShadowFrameR35 frame){
        Decision expected=decide(ledger,frame);
        verify(ledger,frame,expected);
        return expected;
    }
}
