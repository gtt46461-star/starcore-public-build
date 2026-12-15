package com.ethk3.novaonepro;

import java.util.*;
import java.util.function.BooleanSupplier;

/** QF01. Frozen predictability is a ranking score, never a K3 probability.
 * Cross-version totals are an explicitly exposed legacy sensitivity study. */
public final class ShadowOrderingR24 {
    public static final String PROTOCOL="R24_R35_PRIOR_PAID_TOP15_TOP30_V1";
    public static final String ARCHIVE="EXPOSED_CROSS_VERSION_ONLY";
    public static final String UNKNOWN="MODEL_OR_SELECTION_NOT_RECONCILED";
    public static final String NO_PROBABILITY="UNPROVEN_SHADOW_NO_FROZEN_CALIBRATION";
    private ShadowOrderingR24(){}
    public static final class Row {
        public final String target,version,original;
        public final long commit,settled;
        public final double score;
        public final int hit;
        Row(String target,String version,String original,long commit,long settled,double score,int hit){
            if(!TargetIssueResolver.isValid(target)||version==null||version.isEmpty()||ARCHIVE.equals(version)||
                    original==null||original.isEmpty()||commit<=0||settled<0||
                    !Double.isFinite(score)||score<0||score>1||
                    (hit!=-1&&hit!=0&&hit!=1)||(hit<0?settled!=0:settled<=commit))
                throw new IllegalArgumentException("R24_SHADOW_ORIGINAL");
            this.target=target;this.version=version;this.original=original;this.commit=commit;this.settled=settled;
            this.score=score==0?0:score;this.hit=hit;
        }
        String day(){return target.substring(0,8);}
        boolean paid(){return hit>=0;}
    }
    public static final class Count {
        public int n,paid,hits;
        void add(Row r){n++;if(r.paid()){paid++;hits+=r.hit;}}
        void plus(Count c){n+=c.n;paid+=c.paid;hits+=c.hits;}
        public Double rate(){return paid==0?null:hits/(double)paid;}
        List<Integer> wire(){return Arrays.asList(n,paid,hits);}
    }
    public static final class Day {
        public final String day;
        public final long before;
        public final int priorPaid,priorLate;
        public final Double top15,top30;
        public final Count all=new Count(),high=new Count(),broad=new Count();
        public final String evidence;
        Day(String day,List<Row> rows,List<Row> earlier,long dayOpening){
            this.day=day;
            long first=dayOpening;
            for(Row r:rows)first=Math.min(first,r.commit);
            before=first;
            var available=new ArrayList<Double>();
            // Use only prior days and only labels visible before the FIRST
            // commit. Never refit when a late label arrives during that day.
            for(Row r:earlier)if(r.paid()&&r.settled<first)available.add(r.score);
            available.sort(Comparator.reverseOrder());
            priorPaid=available.size();priorLate=earlier.size()-priorPaid;
            top15=cut(available,15);top30=cut(available,30);
            StringBuilder b=new StringBuilder();
            for(Row r:rows){
                boolean a=top15!=null&&r.score>=top15,wide=top30!=null&&r.score>=top30;
                all.add(r);if(a)high.add(r);if(wide)broad.add(r);
                b.append(r.target).append('|').append(r.original).append('|').append(r.commit)
                        .append('|').append(r.settled).append('|').append(Double.toHexString(r.score))
                        .append('|').append(r.hit).append('|').append(a).append('|').append(wide).append('\n');
            }
            evidence=V51ChecksumEngine.sha256(b.toString());
        }
        static Double cut(List<Double> desc,int pct){
            return desc.isEmpty()?null:desc.get((desc.size()*pct+99)/100-1);
        }
    }

    public static final class Study {
        public final String version;
        public final List<Day> days;
        public final Count warmup=new Count(),all=new Count(),high=new Count(),broad=new Count();
        public final String digest;
        Study(String version,List<Row> rows,BooleanSupplier stop,Map<String,Long> openings){
            this.version=version;
            List<Day> daily=new ArrayList<>();
            Map<String,List<Row>> groups=new TreeMap<>();
            for(Row r:rows)groups.computeIfAbsent(r.day(),key->new ArrayList<>()).add(r);
            List<Row> earlier=new ArrayList<>();
            StringBuilder b=new StringBuilder(PROTOCOL).append('|').append(version);
            for(var entry:groups.entrySet()){
                if(stop!=null&&stop.getAsBoolean())throw new java.util.concurrent.CancellationException();
                Day day=new Day(entry.getKey(),entry.getValue(),earlier,openings.getOrDefault(entry.getKey(),Long.MAX_VALUE));
                daily.add(day);earlier.addAll(entry.getValue());
                if(day.priorPaid==0)warmup.plus(day.all);
                else{all.plus(day.all);high.plus(day.high);broad.plus(day.broad);}
                b.append('|').append(day.day).append('|').append(day.priorPaid).append('|').append(day.priorLate)
                        .append('|').append(day.top15).append('|').append(day.top30).append('|').append(day.evidence);
            }
            days=Collections.unmodifiableList(daily);digest=V51ChecksumEngine.sha256(b.toString());
        }
        public boolean archive(){return ARCHIVE.equals(version);}
        public Map<String,Object> details(){
            Map<String,Object> out=new LinkedHashMap<>();
            out.put("protocol",PROTOCOL);out.put("version",version);out.put("identity",digest);
            out.put("canGrant",false);out.put("independentFuture",false);
            out.put("estimatedTarget","R35_FROZEN_K3_SELECTED_ACTION_RANK");
            out.put("role",archive()?"EXPOSED_MIXED_LEGACY_AUDIT_ONLY":"WITHIN_VERSION_DEVELOPMENT");
            out.put("brier",null);out.put("logLoss",null);out.put("calibrationError",null);
            out.put("probabilityMissing",NO_PROBABILITY);
            out.put("denominators",Arrays.asList("frozen","paid","hits"));
            out.put("warmup",warmup.wire());out.put("all",all.wire());
            out.put("top15",high.wire());out.put("top30",broad.wire());
            List<Object> detail=new ArrayList<>();
            for(Day day:days)detail.add(Arrays.asList(day.day,day.before,day.priorPaid,day.priorLate,
                    day.top15,day.top30,day.all.wire(),day.high.wire(),day.broad.wire(),day.evidence));
            out.put("columns",Arrays.asList("day","before","priorPaid","priorLate","cut15","cut30","all","top15","top30","evidence"));
            out.put("byDay",detail);
            return out;
        }
    }
    static List<Study> compare(List<Row> original,BooleanSupplier stop){
        return compare(original,stop,Collections.emptyMap());
    }
    static List<Study> compare(List<Row> original,BooleanSupplier stop,Map<String,Long> openings){
        var ordered=new ArrayList<>(original);
        ordered.sort(Comparator.comparing(r->r.target));
        var groups=new TreeMap<String,List<Row>>();
        String previous=null;
        for(Row r:ordered){
            if(r.target.equals(previous))throw new IllegalArgumentException("R24_DUPLICATE_SHADOW");
            previous=r.target;
            if(!UNKNOWN.equals(r.version))groups.computeIfAbsent(r.version,k->new ArrayList<>()).add(r);
        }
        List<Study> results=new ArrayList<>();
        if(!ordered.isEmpty())results.add(new Study(ARCHIVE,ordered,stop,openings));
        for(var g:groups.entrySet())results.add(new Study(g.getKey(),g.getValue(),stop,openings));
        return Collections.unmodifiableList(results);
    }
}
