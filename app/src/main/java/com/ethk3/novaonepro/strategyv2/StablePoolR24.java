package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import com.ethk3.novaonepro.AppConfig;
import static com.ethk3.novaonepro.strategyv2.CertificateGateR27.Evidence;

/**
 * Compare only certificates that passed the existing independent-future
 * gates together. This class cannot publish a certificate, update a frozen
 * predictor, choose a cross-lane priority, give consent or post a booking.
 * Each pair is aligned by scheduled issue, including trailing holds.
 */
final class StablePoolR24 {
    static final String KEY="stabilityContestR24", VERSION="R24_SETTLED_CONTEST_1";
    private static final int[] HORIZONS={24,72,240,720};
    private static final double WIN=AppConfig.WIN_NET_PROFIT,LOSS=AppConfig.MISS_LOSS;
    private static void check(boolean good){if(!good)throw new IllegalStateException("R24_STABLE_PREFIX");}
    private static double value(char action){
        if(action=='H')return WIN;
        if(action=='L')return -LOSS;
        check(action=='_');return 0;
    }
    static final class Span {
        final int periods,actions,hits,worst;
        final double net,drawdown,lower;
        Span(String tape,int duration){
            int start=Math.max(0,tape.length()-duration);
            int a=0,h=0,run=0,maximum=0;
            double cash=0,peak=0,down=0;
            for(int i=start;i<tape.length();i++){
                char op=tape.charAt(i);
                cash+=value(op);peak=Math.max(peak,cash);down=Math.max(down,peak-cash);
                if(op=='_')continue;
                a++;
                if(op=='H'){h++;run=0;}else maximum=Math.max(maximum,++run);
            }
            periods=tape.length()-start;actions=a;hits=h;net=cash;worst=maximum;drawdown=down;
            lower=StatsR27.wilson(h,a,StatsR27.Z95_ONE_SIDED)[0];
        }
        Map<String,Object> row(){
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("periods",periods);m.put("acts",actions);m.put("hits",hits);
            m.put("rate",actions==0?null:hits/(double)actions);
            m.put("coverage",actions/(double)periods);m.put("longest",worst);
            m.put("futureNet",net);m.put("futureDrawdown",drawdown);
            m.put("wilsonLowerDescriptive",actions==0?null:lower);return m;
        }
    }
    static String align(long first,long through,long last,String losses){
        check(first>0&&through>=first&&last>=first&&last<=through&&losses!=null
                &&!losses.isEmpty()&&losses.length()<=720&&losses.length()<=last-first+1
                &&losses.charAt(losses.length()-1)!='_');
        int length=(int)Math.min(720,through-first+1);
        char[] line=new char[length];Arrays.fill(line,'_');
        for(int j=0;j<losses.length();j++){
            char v=losses.charAt(j);value(v);
            long distance=through-last+(losses.length()-j-1);
            if(distance<length)line[length-1-(int)distance]=v;
        }
        return new String(line);
    }
    static final class Entry {
        final Evidence e;
        final String tape,digest,prefix,policy;
        final Span[] window=new Span[HORIZONS.length];
        final long through,opportunities;
        final double brier,lower,allDrawdown;
        final long longest;
        Entry(Evidence evidence,long seq,long periods,String tail,double error,long streak,
              double drawdown,String binding,String proof,String executable){
            e=evidence;through=seq;opportunities=periods;tape=tail;
            digest=binding;prefix=proof;policy=executable;
            check(e!=null&&e.policyHash!=null&&CertificateGateR27.evaluate(e).active
                    &&Double.isFinite(e.logE)&&Double.isFinite(e.calibrationQuality)
                    &&periods>=e.acts&&seq>=periods&&tail.length()==Math.min(720,periods)
                    &&streak>=0&&streak<=CertificateGateR27.MAX_LOSS_STREAK
                    &&Double.isFinite(drawdown)&&drawdown>=0&&Double.isFinite(error)&&error>=0&&error<=1
                    &&ResearchDutyR24.hex(binding)&&ResearchDutyR24.hex(proof)&&ResearchDutyR24.hex(executable));
            brier=error;longest=streak;allDrawdown=drawdown;
            lower=StatsR27.wilson(e.hits,e.acts,StatsR27.Z95_ONE_SIDED)[0];
            for(int i=0;i<window.length;i++)window[i]=new Span(tape,HORIZONS[i]);
            Span tailWindow=window[3];
            check(tailWindow.actions<=e.acts&&tailWindow.hits<=e.hits&&
                    tailWindow.actions-tailWindow.hits<=e.acts-e.hits&&tailWindow.worst<=longest);
        }
        static Entry certified(Evidence e,PairedSupportR27.Review review,long through,String cert,String executable){
            check(review!=null&&review.reason==null&&review.agrees(e)&&review.fold!=null);
            var f=review.fold;
            check(f.through()==through&&e.policyHash.equals(f.paid.policyHash)
                    &&e.hits==f.paid.hits&&e.acts==f.paid.acts&&f.quality.exact(f.paid));
            return new Entry(e,through,f.paid.n,align(f.first,through,f.lastAct,f.losses),
                    f.quality.forecast/f.paid.acts,f.quality.longest,f.drawdown,
                    cert,(String)review.record.get("tipProof"),executable);
        }
        Map<String,Object> summary(){
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("experiment",e.policyHash);m.put("executable",policy);m.put("certificate",digest);
            m.put("prefix",prefix);m.put("through",through);m.put("opportunities",opportunities);
            m.put("acts",e.acts);m.put("hits",e.hits);m.put("rate",e.hits/(double)e.acts);
            m.put("wilsonLowerDescriptive",lower);m.put("ece",e.ece);m.put("brier",brier);
            m.put("worst720",e.worstBlock);m.put("allLongest",longest);
            m.put("utilityDrawdown",allDrawdown);m.put("logE",e.logE);
            m.put("futureNet",WIN*e.hits-LOSS*(e.acts-e.hits));
            m.put("calibrationQuality",e.calibrationQuality);
            m.put("paidComparisonFloor",Math.min(e.pairedLcbVsI00,e.pairedLcbVsNull));
            var windows=new LinkedHashMap<String,Object>();
            for(int i=0;i<HORIZONS.length;i++)windows.put(Integer.toString(HORIZONS[i]),window[i].row());
            m.put("windows",windows);return m;
        }
    }
    static double commonFloor(Entry x,Entry base,int span,int contenders){
        check(x.through==base.through&&contenders>0&&span>=0&&span%24==0
                &&span<=Math.min(x.tape.length(),base.tape.length()));
        int count=span/24;
        StatsR27.Moments moments=new StatsR27.Moments();
        for(int b=0;b<count;b++){
            double delta=0;
            for(int i=0;i<24;i++){
                int j=1+24*b+i;
                delta+=value(x.tape.charAt(x.tape.length()-j))-value(base.tape.charAt(base.tape.length()-j));
            }
            moments.add(delta/24);
        }
        // A conservative ordering heuristic only. Never an independent
        // hypothesis test or a replacement for the paid paired ledger.
        double z=Math.max(StatsR27.Z95_ONE_SIDED,StrictMath.sqrt(2*StrictMath.log(20.*contenders)));
        return moments.lcb(z);
    }
    static final class Comparison {
        final String reason;
        final int matched,blocks;
        final double floor;
        Comparison(Entry x,Entry base,int contenders){
            check(x.through==base.through&&contenders>0);
            // Complete, identical 24-issue blocks. Absent actions are
            // zero exposure. A disposal, old hold or sparse run cannot
            // extend the window backwards to an earlier winning streak.
            int count=Math.min(x.tape.length(),base.tape.length())/24;
            blocks=count;matched=count*24;
            floor=commonFloor(x,base,matched,contenders);
            reason=reason(x,base);
        }
        private String reason(Entry x,Entry b){
            if(matched<240)return "SHORT_COMMON_CALENDAR";
            if(!(floor>0))return "NO_ROBUST_PAIRED_GAIN";
            if(x.e.worstBlock<b.e.worstBlock||x.longest>b.longest)return "WEAKER_LONG_STABILITY";
            if(x.brier>b.brier||x.e.ece>b.e.ece)return "WEAKER_CALIBRATION";
            if(x.lower<(LOSS/(WIN+LOSS)))return "FULL_RATE_UNCERTAIN";
            for(int i=0;i<HORIZONS.length;i++){
                Span a=x.window[i],old=b.window[i];
                // Compare like durations. The block score already covers
                // the intersection if a registration was made later.
                if(a.periods!=old.periods){
                    int duration=Math.min(a.periods,old.periods);
                    a=new Span(x.tape,duration);old=new Span(b.tape,duration);
                }
                if(a.drawdown>old.drawdown+1.e-9||a.worst>old.worst)return "HIGHER_DOWNSIDE_"+HORIZONS[i];
                if(a.net+1.e-9<old.net)return "LOWER_NET_"+HORIZONS[i];
                if(i>=2&&a.lower<LOSS/(WIN+LOSS))return "WINDOW_UNCERTAIN_"+HORIZONS[i];
            }
            return "STABLE_GAIN";
        }
    }
    /**
     * The draw INSERT itself increments liveSourceRevision. An old certificate
     * is never current on that basis. Read just the last sealed identity, and
     * only as a comparison reference inside the freshly verified cohort.
     * Neither forecasts nor qualification are taken from this record.
     */
    static String previousSelection(android.database.sqlite.SQLiteDatabase db,long through,long revision,long at){
        if(through<=0||revision<0||at<=0||!MainlineChoiceStoreR31.ready(db)
                ||!SchemaR27.tableExists(db,DecisionClockR24.TABLE))return null;
        String sql="SELECT m.choice_id,m.policy_hash,m.experiment_id,m.gate_contract,m.certificate_digest,"+
                "m.model_state_hash,m.source_revision,m.effective_from_ordinal,m.selection_fence,m.status,m.created_at "+
                "FROM "+DecisionClockR24.TABLE+" p JOIN r31_mainline_choice m ON m.choice_id=p.choice_id WHERE p.id=?";
        try(var c=db.rawQuery(sql,new String[]{Long.toString(through)})){
            if(!c.moveToFirst())return null;
            var old=new MainlineChoiceStoreR31.Choice(c.getString(0),c.getString(1),c.getString(2),c.getString(3),
                    c.getString(4),c.getString(5),c.getLong(6),c.getLong(7),c.getLong(8),c.getString(9));
            long created=c.getLong(10);
            if(created<=0||created>at||old.sourceRevision<0||old.sourceRevision>=revision||
                    !ResearchDutyR24.hex(old.policyHash)||!old.policyHash.equals(old.experimentId)||
                    !ResearchDutyR24.hex(old.modelStateHash)||!ResearchDutyR24.hex(old.certificateDigest)||
                    !(CertificateGateR27.GATE_VERSION+"|"+CertificateGateR27.contract().get("contractHash")).equals(old.gateContract)||
                    !MainlineChoiceStoreR31.choiceId(old.policyHash,old.certificateDigest,through,old.selectionFence).equals(old.choiceId)||
                    !DecisionClockR24.selected(db,through,old,created))return null;
            if("ACTIVE".equals(old.status))return old.policyHash;
            if(!"REVOKED".equals(old.status))return null;
            // Reconciliation normally marks the prior choice retired before
            // appending the next. Explicit withdrawal and expiry have no vote.
            String reason="SOURCE_REVISION_CHANGED";
            String revocation=StatsR27.sha256(old.choiceId+"|"+reason+"|"+revision);
            try(var q=db.rawQuery("SELECT revoked_at FROM r31_mainline_revocation WHERE revocation_id=? "+
                    "AND choice_id=? AND reason=? AND source_revision=?",new String[]{revocation,old.choiceId,
                    reason,Long.toString(revision)})){
                return q.moveToFirst()&&q.getLong(0)>=created&&q.getLong(0)<=at?old.policyHash:null;
            }
        }
    }
    private final long through;
    private final String previous;
    private final Map<String,Entry> verified=new HashMap<>();
    StablePoolR24(long latest,String previous){
        through=latest;this.previous=previous;
    }
    void remember(Entry entry){
        check(entry.through==through&&!verified.containsKey(entry.e.policyHash));
        verified.put(entry.e.policyHash,entry);
    }
    boolean matches(Evidence evidence,String digest){
        Entry x=verified.get(evidence.policyHash);
        return x!=null&&x.e==evidence&&x.digest.equals(digest);
    }
    static final class Decision {
        final String choice;
        final Map<String,Object> record;
        Decision(String name,Map<String,Object> data){
            choice=name;record=Collections.unmodifiableMap(data);
        }
    }
    Decision decide(List<Evidence> committed){return decide(committed,previous);}
    Decision decide(List<Evidence> committed,String previous){return decide(committed,previous,null);}
    Decision decide(List<Evidence> committed,String previous,StateMatchR24 current){
        check(current==null||current.through==through);
        SortedMap<String,Entry> pool=new TreeMap<>();
        for(Evidence e:committed){
            Entry x=verified.get(e.policyHash);
            check(x!=null&&e==x.e&&pool.put(e.policyHash,x)==null&&CertificateGateR27.evaluate(e).active);
        }
        String original=CertificateGateR27.choose(committed);
        boolean retaining=previous!=null&&pool.containsKey(previous);
        Entry base=pool.isEmpty()?null:pool.get(retaining?previous:original);
        List<Evidence> stronger=new ArrayList<>();
        Map<String,Long> reasons=new TreeMap<>();
        Map<String,Object> comparisons=new LinkedHashMap<>();
        String chain=StatsR27.sha256(VERSION+"|"+through);
        for(Entry x:pool.values()){
            chain=StatsR27.sha256(chain+x.e.policyHash+x.prefix+x.digest+x.policy);
            if(x==base)continue;
            var pair=new Comparison(x,base,pool.size()-1);
            if("STABLE_GAIN".equals(pair.reason))stronger.add(x.e);
            reasons.put(pair.reason,reasons.getOrDefault(pair.reason,0L)+1);
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("reason",pair.reason);row.put("blocks",pair.blocks);row.put("matched",pair.matched);
            row.put("netMarginPerPeriod",Double.isFinite(pair.floor)?pair.floor:null);
            row.put("prefix",x.prefix);row.put("certificate",x.digest);
            chain=StatsR27.sha256(chain+JsonR27.write(row));
            comparisons.put(x.e.policyHash,row);
        }
        // Every replacement still has to beat the verified reference in
        // the original pair test, then on a calendar shared by *all* rivals.
        SettledRankR24 ranking=stronger.isEmpty()?null:new SettledRankR24(base,stronger,pool,current);
        boolean replace=ranking!=null&&ranking.best!=null;
        String choice=base==null?null:replace?ranking.best.subject.e.policyHash:base.e.policyHash;
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("version",VERSION);out.put("scope","INDEPENDENT_QUALIFICATION_NOT_BOOKINGS");
        out.put("through",through);out.put("size",pool.size());out.put("incumbent",previous);
        out.put("v1",original);out.put("anchor",base==null?null:base.e.policyHash);
        out.put("selected",choice);out.put("improvements",ranking==null?0:ranking.supported);
        if(ranking!=null){
            out.put("downsideRank",ranking.describe());
            chain=StatsR27.sha256(chain+ranking.chain);
        }
        out.put("result",base==null?"NO_ACTIVE":replace?"STABLE_GAIN":
                retaining?"RETAINED":"V1_REFERENCE");
        if(choice!=null){
            out.put("selectedSummary",pool.get(choice).summary());
            if(replace)out.put("gain",comparisons.get(choice));
            if(!choice.equals(original))out.put("v1Review",comparisons.get(original));
        }
        out.put("allReasons",reasons);out.put("replayHash",chain);
        if(comparisons.size()<=16)out.put("comparisons",comparisons);
        out.put("sha256",StatsR27.sha256(JsonR27.write(out)));
        return new Decision(choice,out);
    }
}
