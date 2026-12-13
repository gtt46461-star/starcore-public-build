package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

/** Streaming SELECT pass on the very same position, label and network outputs.
 * A draw is a cluster. Never use the ten marginal positions as independent trials.
 * This is development data even on the ONLINE rollback path. */
final class RankEvaluationR24 {
    static final int BLOCK=720;
    static final int RAW_LL=0,RAW_BR=1,BASE_LL=2,BASE_BR=3,CE=4,HALF_BR=5,
            HIT=6,MASS=7,RANK_BR=8,HIT_COUNT=9,WIDTH=10;
    int rows,seenMask;
    String issue="",first="",stream=StatsR27.sha256("R24_SELECT_CLUSTER_V1");
    String source=StatsR27.sha256("R24_SAME_SELECT_AND_LABELS_V1");
    // Unscaled column sums, ten position summaries plus an overall summary.
    final double[][] sums=new double[11][WIDTH];
    final double[][] bins=new double[10][3];
    final double[] pending=new double[WIDTH];
    final StatsR27.Moments gain=new StatsR27.Moments(),cross=new StatsR27.Moments();
    double blockLoss,blockHit,worstLoss,minHit=1;
    int blocks;
    String blockStart="",worstStart="",worstEnd="";
    static double loss(double p){return -Math.log(Math.max(1e-12,p));}
    static double square(double v){return v*v;}

    static String input(AtomNetTrainerR27.Sample s,int position,int width){
        if(s==null||s.x==null||s.x.length!=width||width<10||s.y<0||s.y>1||s.cls<0||s.cls>9
            ||s.issue==null||s.issue.length()!=16||position<1||position>10)
            throw new IllegalArgumentException("R24_RANK_EXAMPLE");
        String key=s.issue.substring(0,12);
        if(!AtomNetSessionR30.eventKey(key,position).equals(s.issue))
            throw new IllegalArgumentException("R24_RANK_POSITION");
        for(int p=0;p<10;p++)if(s.x[width-10+p]!=(p+1==position?1:0))
            throw new IllegalArgumentException("R24_RANK_ONE_HOT");
        return key;
    }
    void observe(AtomNetTrainerR27.Sample s,AtomNetR27.Out raw,int width){
        int p=rows%10;
        String key=input(s,p+1,width);
        if((p==0?key.compareTo(issue)<=0:!key.equals(issue))||(seenMask&(1<<s.cls))!=0)
            throw new IllegalArgumentException("R24_RANK_DRAW_SEQUENCE");
        AtomReliabilityR24.probability(raw.pHit);
        double[] a=NumberRankerAdapterR30.probabilities(raw);
        int[] order=new int[10];ReplayEvaluatorR27.top3(a,order);
        int match=0;
        double br=0,mass=0;
        for(int c=0;c<10;c++){
            br+=square(a[c]-(c==s.cls?1:0));
            if(c<3){mass+=a[order[c]];if(order[c]==s.cls)match=1;}
        }
        // s.y belongs to the historical frequency policy. Never score the ranked
        // K3 with that label or replace its probability mass with the hit head.
        double[] values={loss(s.y==1?raw.pHit:1-raw.pHit),square(s.y-raw.pHit),
                loss(s.y==1?StatsR27.BASE:1-StatsR27.BASE),square(s.y-StatsR27.BASE),
                loss(a[s.cls]),br*.5,match,mass,square(mass-match),s.y};
        int bin=Math.min(9,(int)(10*mass));
        bins[bin][0]++;bins[bin][1]+=mass;bins[bin][2]+=match;
        for(int i=0;i<WIDTH;i++){
            pending[i]+=values[i];sums[p][i]+=values[i];sums[10][i]+=values[i];
        }
        if(rows==0)first=key;
        if(rows%(BLOCK*10)==0)blockStart=key;
        issue=key;seenMask|=1<<s.cls;
        // Hash every observed input, both labels and both raw outputs in order.
        // The applied hit branch is a deterministic choice on the complete pass.
        ByteBuffer b=ByteBuffer.allocate(8*(width+11)+8);
        for(double x:s.x)b.putDouble(x);
        b.putInt(s.y).putInt(s.cls);
        source=HashingSU1.fields(source,s.issue,StatsR27.sha256(Arrays.copyOf(b.array(),b.position())));
        b.putDouble(raw.pHit);
        for(double x:a)b.putDouble(x);
        stream=HashingSU1.fields(stream,s.issue,StatsR27.sha256(b.array()));
        if(++rows%10==0){
            gain.add((pending[BASE_BR]-pending[RAW_BR])/10);
            cross.add(pending[CE]/10);
            blockLoss+=pending[CE]/10;blockHit+=pending[HIT]/10;
            if(rows%(BLOCK*10)==0){
                if(blocks==0||blockLoss/BLOCK>worstLoss){
                    worstLoss=blockLoss/BLOCK;worstStart=blockStart;worstEnd=issue;
                }
                minHit=Math.min(minHit,blockHit/BLOCK);
                blocks++;blockLoss=0;blockHit=0;blockStart="";
            }
            seenMask=0;Arrays.fill(pending,0);
        }
    }

    double mean(int i){return sums[10][i]/rows;}
    double calibration(){
        double total=0;
        for(double[] bin:bins)total+=Math.abs(bin[1]-bin[2]);
        return total/rows;
    }
    boolean fallback(){return gain.n<BrierSkillR27.MIN_N||gain.lcb(StatsR27.Z95)<=0;}
    double appliedLoss(){return mean(fallback()?BASE_LL:RAW_LL);}
    double appliedBrier(){return mean(fallback()?BASE_BR:RAW_BR);}
    void requireComplete(int expected){
        if(rows!=expected||rows==0||rows%10!=0||cross.n!=gain.n||gain.n!=rows/10)
            throw new IllegalArgumentException("R24_INCOMPLETE_RANK_SELECT");
    }
    Map<String,Object> summary(){
        requireComplete(rows);
        Map<String,Object> r=new LinkedHashMap<>();
        r.put("sampleScope","ORIGINAL_SELECT_REUSED_DEVELOPMENT_ONLY");
        r.put("firstIssue",first);r.put("lastIssue",issue);r.put("sampleDigest",stream);r.put("inputDigest",source);
        r.put("draws",cross.n);r.put("positions",rows);r.put("policy","PER_POSITION_TOP3_TEN_WAY");
        r.put("rawFrequencyLogloss",mean(RAW_LL));r.put("rawFrequencyBrier",mean(RAW_BR));
        r.put("referenceReadout",fallback());r.put("appliedFrequencyLogloss",appliedLoss());
        r.put("appliedFrequencyBrier",appliedBrier());r.put("frequencyHitRate",mean(HIT_COUNT));
        r.put("classCrossEntropy",cross.mean);r.put("periodSE",cross.n>1?cross.se():null);
        r.put("classBrierHalfSumTen",mean(HALF_BR));r.put("rankedK3HitRate",mean(HIT));
        r.put("rankedK3MeanMass",mean(MASS));r.put("rankedK3Brier",mean(RANK_BR));
        r.put("rankedK3ECE10",calibration());r.put("complete720Blocks",blocks);
        r.put("worst720CE",blocks==0?null:worstLoss);r.put("worst720First",blocks==0?null:worstStart);
        r.put("worst720Last",blocks==0?null:worstEnd);r.put("lowest720Top3",blocks==0?null:minHit);
        r.put("tailDraws",cross.n%BLOCK);r.put("tailCE",cross.n%BLOCK==0?null:blockLoss/(cross.n%BLOCK));
        r.put("tailTop3",cross.n%BLOCK==0?null:blockHit/(cross.n%BLOCK));
        List<Object> positions=new ArrayList<>();
        for(int i=0;i<10;i++){
            Map<String,Object> v=new LinkedHashMap<>();
            v.put("position",i+1);
            v.put("classCE",sums[i][CE]/cross.n);
            v.put("classBrierHalfSumTen",sums[i][HALF_BR]/cross.n);
            v.put("rawFrequencyLogloss",sums[i][RAW_LL]/cross.n);
            v.put("appliedFrequencyLogloss",sums[i][fallback()?BASE_LL:RAW_LL]/cross.n);
            v.put("appliedFrequencyBrier",sums[i][fallback()?BASE_BR:RAW_BR]/cross.n);
            v.put("frequencyHitRate",sums[i][HIT_COUNT]/cross.n);
            v.put("rankedK3HitRate",sums[i][HIT]/cross.n);
            v.put("rankedK3Mass",sums[i][MASS]/cross.n);
            positions.add(v);
        }
        r.put("positionMeans",positions);
        r.put("formalActions",0);r.put("independentFuture",false);
        return r;
    }

    private static double value(DataInputStream in,boolean signed)throws IOException{
        double v=in.readDouble();
        if(!Double.isFinite(v)||!signed&&v<0)throw new IOException("R24_RANK_NONFINITE");
        return v;
    }
    void write(DataOutputStream out)throws IOException{
        out.writeInt(rows);out.writeInt(seenMask);out.writeInt(blocks);
        for(String key:new String[]{issue,first,stream,source,blockStart,worstStart,worstEnd})out.writeUTF(key);
        for(double[] a:sums)for(double v:a)out.writeDouble(v);
        for(double[] a:bins)for(double v:a)out.writeDouble(v);
        for(double v:pending)out.writeDouble(v);
        for(StatsR27.Moments m:new StatsR27.Moments[]{gain,cross}){
            out.writeLong(m.n);out.writeDouble(m.mean);out.writeDouble(m.m2);
        }
        out.writeDouble(blockLoss);out.writeDouble(blockHit);out.writeDouble(worstLoss);out.writeDouble(minHit);
    }
    static RankEvaluationR24 read(DataInputStream in,int max)throws IOException{
        RankEvaluationR24 e=new RankEvaluationR24();
        e.rows=in.readInt();e.seenMask=in.readInt();e.blocks=in.readInt();
        e.issue=in.readUTF();e.first=in.readUTF();e.stream=HashingSU1.sha(in.readUTF());e.source=HashingSU1.sha(in.readUTF());
        e.blockStart=in.readUTF();e.worstStart=in.readUTF();e.worstEnd=in.readUTF();
        if(e.rows<0||e.rows>max||e.seenMask<0||e.seenMask>=1024||Integer.bitCount(e.seenMask)!=e.rows%10
                ||e.blocks!=e.rows/(10*BLOCK)||(e.rows==0?!e.issue.isEmpty()||!e.first.isEmpty()
                :e.issue.length()!=12||e.first.length()!=12||e.issue.compareTo(e.first)<0))
            throw new IOException("R24_RANK_CURSOR");
        for(double[] a:e.sums)for(int i=0;i<a.length;i++)a[i]=value(in,false);
        double count=0;
        for(double[] a:e.bins){
            for(int i=0;i<a.length;i++)a[i]=value(in,false);
            count+=a[0];
        }
        if(count!=e.rows)throw new IOException("R24_RANK_BINS");
        for(int i=0;i<WIDTH;i++)e.pending[i]=value(in,false);
        for(StatsR27.Moments m:new StatsR27.Moments[]{e.gain,e.cross}){
            m.n=in.readLong();m.mean=value(in,m==e.gain);m.m2=value(in,false);
            if(m.n!=e.rows/10)throw new IOException("R24_RANK_PERIODS");
        }
        e.blockLoss=value(in,false);e.blockHit=value(in,false);e.worstLoss=value(in,false);e.minHit=value(in,false);
        if(e.rows%10==0&&e.rows>0&&(Math.abs(e.mean(CE)-e.cross.mean)>1e-10
            ||Math.abs(e.mean(BASE_BR)-e.mean(RAW_BR)-e.gain.mean)>1e-10))
            throw new IOException("R24_RANK_MOMENTS");
        return e;
    }
}
