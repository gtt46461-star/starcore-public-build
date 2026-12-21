package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.GateV2R29.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;

/** Sufficient statistics of the authenticated three-arm calendar. All
 * additions have the same order as the full reference walk. Never used for
 * training. The fixed bins and complete blocks are determined before labels. */
final class QualityFoldR24 {
    static final String VERSION="R24_FUTURE_ACT_FOLD_2";
    final WinEnvelopeR24 envelope=new WinEnvelopeR24();
    final long first,firstBlock;
    final long[] counts=new long[BINS],hits=new long[BINS];
    final double[] sum=new double[BINS];
    final long[] fullActs=new long[MIN_BLOCKS],fullHits=new long[MIN_BLOCKS];
    long acts,totalHits,seen,lastOrdinal=-1,firstCrossing=-1;
    long streak,longest,intervalActs,intervalHits,priorActs,priorHits,driftPairs;
    double min=1,max,forecast,reference,crossUp,crossDown,peakDrop;
    String crossing=SequentialQualificationR27.ACCUMULATING;
    QualityFoldR24(long first){
        this.first=first;
        firstBlock=Math.floorDiv(first,BLOCK)+(first%BLOCK==0?0:1);
    }
    void accept(long ordinal,boolean act,int hit,double mass,SequentialQualificationR27.State original){
        if(ordinal!=first+seen||hit<0||hit>1||!act&&hit!=0||act&&!probability(mass)||
                original.lastOrdinal!=ordinal||original.n!=seen+1)
            throw new IllegalArgumentException("R24_BAD_PREFIX_OBSERVATION");
        if(lastOrdinal>=0&&Math.floorDiv(lastOrdinal,BLOCK)!=Math.floorDiv(ordinal,BLOCK)){
            if(intervalActs>=20&&priorActs>=20){
                peakDrop=Math.max(peakDrop,priorHits/(double)priorActs-intervalHits/(double)intervalActs);
                driftPairs++;
            }
            priorActs=intervalActs;priorHits=intervalHits;
            intervalActs=intervalHits=0;
        }
        lastOrdinal=ordinal;seen++;
        if(firstCrossing<0&&!SequentialQualificationR27.ACCUMULATING.equals(original.state)){
            firstCrossing=ordinal;crossing=original.state;crossUp=original.logUp;crossDown=original.logDown;
        }
        if(!act)return;
        int k=bin(mass);
        counts[k]++;hits[k]+=hit;sum[k]+=mass;
        acts++;totalHits+=hit;envelope.add(hit==1);
        streak=hit==1?0:streak+1;longest=Math.max(longest,streak);
        min=Math.min(min,mass);max=Math.max(max,mass);
        double err=mass-hit,base=StatsR27.BASE-hit;
        forecast+=err*err;reference+=base*base;
        intervalActs++;intervalHits+=hit;
        long b=Math.floorDiv(ordinal,BLOCK)-firstBlock;
        if(b>=0&&b<MIN_BLOCKS){fullActs[(int)b]++;fullHits[(int)b]+=hit;}
    }
    boolean exact(SequentialQualificationR27.State x){
        if(seen!=x.n||lastOrdinal!=x.lastOrdinal||first+seen-1!=lastOrdinal||
                acts!=x.acts||totalHits!=x.hits||!x.state.equals(crossing)||x.globalIndex<=0||
                Double.compare(x.alpha,SequentialQualificationR27.alpha(x.globalIndex))!=0)return false;
        if(firstCrossing<0)return SequentialQualificationR27.ACCUMULATING.equals(crossing)&&
                x.logUp<x.threshold()&&x.logDown<x.threshold();
        if(firstCrossing<first||firstCrossing>lastOrdinal)return false;
        if(SequentialQualificationR27.QUALIFIED.equals(crossing))return crossUp>=x.threshold();
        return SequentialQualificationR27.NOT_BETTER.equals(crossing)&&crossUp<x.threshold()&&crossDown>=x.threshold();
    }
    private static List<Long> list(long[] v){
        var r=new ArrayList<Long>();for(long x:v)r.add(x);return r;
    }
    List<Object> snapshot(){
        return Arrays.asList(VERSION,first,seen,lastOrdinal,acts,totalHits,list(counts),list(hits),sum,
                list(fullActs),list(fullHits),min,max,forecast,reference,streak,longest,
                firstCrossing,crossing,crossUp,crossDown,intervalActs,intervalHits,priorActs,priorHits,driftPairs,peakDrop,envelope.tape());
    }
    static long n(List<?> a,int i){return (Long)a.get(i);}
    static double d(List<?> a,int i){return ((Number)a.get(i)).doubleValue();}
    static void load(long[] array,List<?> values){
        if(array.length!=values.size())throw new IllegalArgumentException("R24_BINS");
        for(int i=0;i<array.length;i++)array[i]=n(values,i);
    }
    void restore(List<?> row){
        if(row.size()!=28||!VERSION.equals(row.get(0))||first!=n(row,1))throw new IllegalArgumentException("R24_FOLD_VERSION");
        seen=n(row,2);lastOrdinal=n(row,3);acts=n(row,4);totalHits=n(row,5);
        load(counts,(List<?>)row.get(6));load(hits,(List<?>)row.get(7));
        for(int i=0;i<BINS;i++)sum[i]=d((List<?>)row.get(8),i);
        load(fullActs,(List<?>)row.get(9));load(fullHits,(List<?>)row.get(10));
        min=d(row,11);max=d(row,12);forecast=d(row,13);reference=d(row,14);
        streak=n(row,15);longest=n(row,16);
        firstCrossing=n(row,17);crossing=(String)row.get(18);crossUp=d(row,19);crossDown=d(row,20);
        intervalActs=n(row,21);intervalHits=n(row,22);priorActs=n(row,23);priorHits=n(row,24);
        driftPairs=n(row,25);peakDrop=d(row,26);
        envelope.restore((String)row.get(27),acts,totalHits);
        long n=0,total=0;
        for(int k=0;k<BINS;k++){
            if(counts[k]<0||hits[k]<0||hits[k]>counts[k]||sum[k]<0||sum[k]>counts[k])
                throw new IllegalArgumentException("R24_SUPPORT_COUNTS");
            n+=counts[k];total+=hits[k];
        }
        if(n!=acts||total!=totalHits||streak<0||longest<streak||longest>acts||acts>seen||
                acts>0&&(!probability(min)||!probability(max)||min>max))
            throw new IllegalArgumentException("R24_SUPPORT_STATE");
    }
    Calibration calibration(){
        Calibration c=new Calibration();c.n=acts;
        System.arraycopy(counts,0,c.count,0,BINS);
        double[] sy=new double[BINS];
        for(int i=0;i<BINS;i++)sy[i]=hits[i];
        return GateV2R29.finish(c,sum,sy);
    }
    Map<String,Object> drift(){
        var m=new LinkedHashMap<String,Object>();
        boolean tail=priorActs>=20&&intervalActs>=20;
        m.put("elapsedPairs",driftPairs);
        m.put("worstElapsedDrop",driftPairs==0?null:peakDrop);
        m.put("priorActs",priorActs);m.put("priorHits",priorHits);
        m.put("currentActs",intervalActs);m.put("currentHits",intervalHits);
        m.put("currentMinusPrior",tail?intervalHits/(double)intervalActs-priorHits/(double)priorActs:null);
        m.put("tailComplete",lastOrdinal>=0&&lastOrdinal%BLOCK==BLOCK-1);
        return m;
    }
    /** An unproved page has no measured hit/coverage value. It cannot be
     * replaced with a subset of the rows that happened to be readable. */
    static Evidence report(SQLiteDatabase db,String id,long through,PairedSupportR27.Review original,
                           SequentialQualificationR27.State paid){
        Evidence out=new Evidence();
        out.policyHash=id;out.latestOrdinal=through;out.sequentialState=paid.state;out.qualificationPrefix=paid.lastOrdinal;
        out.registeredOrdinal=original.scope!=null?original.scope.first:QualificationInboxR29.calendarStart(db,id);
        out.registrationOrigin=QualificationGapRepairR30R1.text(db,"SELECT origin FROM r29_qual_calendar WHERE experiment_id=?",id);
        out.opportunities=out.registeredOrdinal<0?0:Math.max(0,through-out.registeredOrdinal+1);
        var fold=original.fold;
        if(original.reason!=null||fold==null||!fold.exact(paid)||!fold.quality.exact(paid)||
                out.registeredOrdinal!=fold.first||through!=fold.through()||out.opportunities!=paid.n){
            out.pendingProof=original.reason==null?"PAID_PREFIX_NOT_EXACT":original.reason;
            out.inputHash=hash(VERSION,id,out.registeredOrdinal,through,out.pendingProof,paid.n,paid.lastOrdinal);
            return out;
        }
        out.inputHash=hash(VERSION,id,original.record,fold.root,fold.quality.snapshot());
        out.fold=fold.quality;
        out.frozen=paid.n;out.rawSettledActs=out.actDecisions=out.settledActs=paid.acts;
        out.rawHits=out.hits=paid.hits;
        return out;
    }
}
