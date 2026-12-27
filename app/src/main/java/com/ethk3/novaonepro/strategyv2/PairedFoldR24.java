package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;

/** Replay one immutable prefix in calendar order. All floating-point state
 * is serialized losslessly so a restart uses the same Welford updates and
 * observes the same first e-process crossing as a single pass. */
final class PairedFoldR24 {
    final long first;
    final QualityFoldR24 quality;
    final RegistrationAuditR35 audit;
    final SequentialQualificationR27.State paid;
    final StatsR27.Moments random=new StatsR27.Moments(),shuffled=new StatsR27.Moments();
    long crossed=-1,block=-1,blockActs,blockHits,blockPeriods,eligible,sparse,lastAct=-1;
    double drawdown,peak,worst=Double.NaN,brier,referenceBrier;
    long randomSame,nullSame;
    String losses="",root,behavior;
    PairedFoldR24(long first,String version,SequentialQualificationR27.State owner){
        this(first,version,owner,null);
    }
    PairedFoldR24(long first,String version,SequentialQualificationR27.State owner,String registration){
        this.first=first;quality=new QualityFoldR24(first);
        audit=registration==null||"LEGACY_RESERVED".equals(registration)?null:
                new RegistrationAuditR35(registration,first,owner.globalIndex);
        paid=new SequentialQualificationR27.State(owner.policyHash,owner.globalIndex,owner.targetActRate);
        root=hash("R24_ARM_LEDGER_1",version,first,paid.policyHash,paid.globalIndex,paid.alpha,paid.targetActRate);
        behavior=hash("R24_PAIRED_ACTIONS_1",first);
    }
    long through(){return first+paid.n-1;}
    boolean exact(SequentialQualificationR27.State source){
        return source!=null&&quality.exact(source)&&schema(paid).equals(schema(source));
    }
    private static List<Object> schema(SequentialQualificationR27.State s){
        return Arrays.asList(s.policyHash,s.globalIndex,s.targetActRate,s.alpha,s.n,s.acts,s.hits,s.logUp,s.logDown,
                s.sumU,s.sumU2,s.lastOrdinal,s.state);
    }
    private static double minimum(double prior,long hits,long acts){
        if(acts<20)return prior;
        double rate=hits/(double)acts;return Double.isNaN(prior)?rate:Math.min(prior,rate);
    }
    double worstBlock(){return minimum(worst,blockHits,blockActs);}
    int longest(){
        int streak=0,max=0;
        for(int i=0;i<losses.length();i++){
            if(losses.charAt(i)=='H')streak=0;
            else if(losses.charAt(i)=='L')max=Math.max(max,++streak);
        }
        return max;
    }
    private void action(SupportRowsR24.Original x){
        if(lastAct>=0){
            int gap=(int)Math.min(719,x.ordinal-lastAct-1);
            if(losses.length()+gap>=720)losses=losses.substring(losses.length()+gap-719);
            if(gap>0){char[] skipped=new char[gap];Arrays.fill(skipped,'_');losses+=new String(skipped);}
        }
        losses+=x.hit==1?'H':'L';lastAct=x.ordinal;
        double err=x.mass()-x.hit,base=StatsR27.BASE-x.hit;
        brier+=err*err;referenceBrier+=base*base;
        blockActs++;blockHits+=x.hit;
    }
    boolean add(SupportRowsR24.Original x,SupportRowsR24.Original b,SupportRowsR24.Original z){
        long ordinal=through()+1;
        if(x.ordinal!=ordinal||b.ordinal!=ordinal||z.ordinal!=ordinal||!x.issue.equals(b.issue)||!x.issue.equals(z.issue)
                ||!"CONTROL_NOT_ELIGIBLE".equals(b.state)||!"CONTROL_NOT_ELIGIBLE".equals(z.state))return false;
        String state=paid.observeContiguousR341(ordinal,ordinal,x.act==1,x.hit==1);
        if(!state.equals(x.state))return false;
        // An abstention may have a scored, counterfactual top three in the
        // raw forecast. The signed receipt still has zero ACT utility.
        if(audit!=null)audit.add(ordinal,x.act,x.act*x.hit,b.act,b.act*b.hit,z.act,z.act*z.hit);
        quality.accept(ordinal,x.act==1,x.act*x.hit,x.act==1?x.mass():0,paid);
        if(crossed<0&&!SequentialQualificationR27.ACCUMULATING.equals(state))crossed=ordinal;
        long next=Math.floorDiv(ordinal,720L);
        if(block!=next){
            if(block>=0){
                worst=worstBlock();
                if(blockActs>=20)eligible++;else sparse++;
            }
            block=next;blockPeriods=blockActs=blockHits=0;
        }
        blockPeriods++;
        if(x.act==1)action(x);
        peak=Math.max(peak,paid.sumU);drawdown=Math.max(drawdown,peak-paid.sumU);
        random.add(x.utility-b.utility);shuffled.add(x.utility-z.utility);
        String key=x.behavior();
        if(key.equals(b.behavior()))randomSame++;
        if(key.equals(z.behavior()))nullSame++;
        behavior=hash(behavior,ordinal,key);
        root=hash(root,ordinal,x.proof,b.proof,z.proof);
        return true;
    }
    private static List<Object> pair(StatsR27.Moments m){return Arrays.asList(m.n,m.mean,m.m2);}
    private static long n(List<?> a,int i){return ((Number)a.get(i)).longValue();}
    private static double f(List<?> a,int i){return ((Number)a.get(i)).doubleValue();}
    private static void pair(StatsR27.Moments m,List<?> a){
        m.n=n(a,0);m.mean=f(a,1);m.m2=f(a,2);
    }
    String save(){
        List<Object> row=new ArrayList<>(Arrays.asList(first,schema(paid),pair(random),pair(shuffled),crossed,block,blockActs,
                blockHits,blockPeriods,eligible,sparse,lastAct,drawdown,peak,Double.isFinite(worst)?worst:null,
                brier,referenceBrier,randomSame,nullSame,losses,root,behavior,quality.snapshot()));
        // Leave legacy checkpoint bytes and summary hashes untouched.
        if(audit!=null)row.add(audit.save());
        return JsonR27.write(row);
    }
    void restore(String input){
        List<?> a=(List<?>)JsonR27.parse(input),s=(List<?>)a.get(1);
        paid.n=n(s,4);paid.acts=n(s,5);paid.hits=n(s,6);paid.logUp=f(s,7);paid.logDown=f(s,8);
        paid.sumU=f(s,9);paid.sumU2=f(s,10);paid.lastOrdinal=n(s,11);paid.state=(String)s.get(12);
        pair(random,(List<?>)a.get(2));pair(shuffled,(List<?>)a.get(3));
        crossed=n(a,4);block=n(a,5);blockActs=n(a,6);blockHits=n(a,7);blockPeriods=n(a,8);
        eligible=n(a,9);sparse=n(a,10);lastAct=n(a,11);drawdown=f(a,12);peak=f(a,13);
        worst=a.get(14)==null?Double.NaN:f(a,14);brier=f(a,15);referenceBrier=f(a,16);
        randomSame=n(a,17);nullSame=n(a,18);losses=(String)a.get(19);root=(String)a.get(20);behavior=(String)a.get(21);
        quality.restore((List<?>)a.get(22));
        if(a.size()!=(audit==null?23:24))throw new IllegalArgumentException("R35_PERIOD_CHECKPOINT");
        if(audit!=null)audit.restore((List<?>)a.get(23),paid);
        if(!quality.exact(paid)||!input.equals(save())||paid.n<1||paid.lastOrdinal!=through()||paid.n!=random.n||random.n!=shuffled.n||
                losses.length()>720||!ResearchDutyR24.hex(root)||!ResearchDutyR24.hex(behavior))
            throw new IllegalArgumentException("R24_PAIR_CHECKPOINT");
    }
    static Double finite(double x){return Double.isFinite(x)?x:null;}
    Map<String,Object> summary(){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("qualityFold",hash(quality.snapshot()));
        if(audit!=null)m.put("periodsProofR35",hash(audit.save()));
        m.put("opportunities",paid.n);m.put("acts",paid.acts);m.put("hits",paid.hits);
        m.put("globalIndex",paid.globalIndex);m.put("alpha",paid.alpha);m.put("threshold",paid.threshold());
        m.put("logUp",paid.logUp);m.put("logDown",paid.logDown);m.put("firstCrossing",crossed<0?null:crossed);
        m.put("state",paid.state);m.put("worst720",finite(worstBlock()));m.put("maxLosingStreak",longest());
        m.put("eligibleBlocks",eligible+(blockActs>=20?1:0));m.put("sparseBlocks",sparse+(blockActs<20?1:0));
        m.put("currentBlockPeriods",blockPeriods);m.put("currentBlockActs",blockActs);m.put("currentBlockHits",blockHits);
        m.put("utilityDrawdown",drawdown);m.put("actBrier",paid.acts==0?null:brier/paid.acts);
        m.put("actBssVs030",referenceBrier>0?1-brier/referenceBrier:null);
        m.put("sameRandomActions",randomSame);m.put("sameShuffledActions",nullSame);m.put("behaviorHash",behavior);
        m.put("pairedLcbVsI00",finite(random.lcb(StatsR27.Z95_ONE_SIDED)));
        m.put("pairedLcbVsNull",finite(shuffled.lcb(StatsR27.Z95_ONE_SIDED)));m.put("originals",root);
        return m;
    }
}
