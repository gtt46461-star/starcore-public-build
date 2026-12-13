package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;

/** One calendar sample per position and endpoint. Each recorded target has
 * a complete permutation, so the eligible ordinal set is shared by all 30
 * cells of a window, but the observations remain distinct. */
final class WindowExposureR24 {
    static final String KEY="selectOpportunitiesR24";
    static final String TEST="PREDECLARED_BINOMIAL_SCORE_1_96";
    final int size,from,to;
    final ReplayDatasetR27 data;
    final Map<String,Object> object=new LinkedHashMap<>();
    final List<Object> ranges=new ArrayList<>();
    final int[] support;
    final boolean[] accepted;
    final int count;
    final String digest;
    final long cutoff;

    static String target(ReplayDatasetR27 d,int end){
        if(end<=0||end>d.size())throw new IllegalArgumentException("STRUCTURE_BASE");
        String base=d.issues[end-1];
        TargetIssueResolver.Resolution next=TargetIssueResolver.next(base);
        if(!next.valid){
            if(d.legacyIdentityR31&&base.matches("S[0-9]{11}"))return null;
            throw new IllegalArgumentException("STRUCTURE_CALENDAR");
        }
        if(TargetIssueResolver.sequenceOrdinalSU1(base)!=d.ordinals[end-1]||
            TargetIssueResolver.sequenceOrdinalSU1(next.targetIssue)!=Math.addExact(d.ordinals[end-1],1))
            throw new IllegalArgumentException("STRUCTURE_ORDINAL_MISMATCH");
        return next.targetIssue;
    }

    static long cutoff(ReplayDatasetR27 d,int end){
        long base=d.openTimeR31[end-1];
        return base>0&&base<=Long.MAX_VALUE-55000?base+55000:-1;
    }

    static boolean prefix(ReplayDatasetR27 d,int end,int size){
        if(end<size+1||d.ordinals[end-1]-d.ordinals[end-1-size]!=size)return false;
        if(d.legacyIdentityR31)return true;
        long cut=cutoff(d,end);
        for(int i=end-size-1;i<end;i++)if(!d.recordedDrawKnownByR341(i,cut))return false;
        return true;
    }

    WindowExposureR24(ReplayDatasetR27 d,int from,int to,int size){
        if(from<0||to<=from||to>d.size())throw new IllegalArgumentException("STRUCTURE_RANGE");
        this.size=size;this.from=from;this.to=to;this.data=d;
        accepted=new boolean[to-from];
        long start=d.ordinals[from],last=d.ordinals[to-1];
        long span=last-start+1;
        if(span<=0||span>1000000)throw new IllegalArgumentException("STRUCTURE_SPAN");
        support=new int[(int)((span+63)/64)];
        cutoff=cutoff(d,to);
        int kept=0,unseen=0,broken=0,late=0;
        long first=-1,previous=-1;
        for(int t=from;t<to;t++){
            if((t&127)==0)CooperativeContinuationR26.poll();
            if(t<size+1||!d.consecutive(t,size+1)){broken++;continue;}
            if(!d.legacyIdentityR31&&!d.causal.consecutive(t,size+1)){late++;continue;}
            if(!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(t,cutoff)){unseen++;continue;}
            long ordinal=d.ordinals[t];
            accepted[t-from]=true;kept++;
            support[(int)((ordinal-start)/64)]++;
            if(first<0||ordinal!=previous+1){
                if(first>=0)ranges.add(Arrays.asList(first,previous));
                first=ordinal;
            }
            previous=ordinal;
        }
        if(first>=0)ranges.add(Arrays.asList(first,previous));
        count=kept;
        object.put("role","SELECT");object.put("fromOrdinal",start);
        object.put("throughOrdinal",last);object.put("lookbackRows",size);
        object.put("eligibleSelectIssueCount",count);object.put("ordinalRanges",ranges);
        object.put("supportByFixed64",support);object.put("missingCalendar",span-(to-from));
        object.put("shortOrBroken",broken);object.put("latePrefix",late);
        object.put("unknownResult",unseen);object.put("cutoff",cutoff);
        object.put("visibility",d.legacyIdentityR31?"REPLAY_ONLY_NO_CAPTURE_CLAIM":CausalRowsR24.ABI);
        digest=StatsR27.sha256(JsonR27.write(object));
        object.put("opportunitiesHash",digest);
    }

    void cell(Map<String,Object> cell,int position,int endpoint){
        cell.put("position",position);cell.put("window",size);cell.put("lookbackRows",size);
        cell.put("target",StructureStudyR30R1.TARGETS[endpoint]);
        cell.put("baselineProbability",StructureStudyR30R1.baseline(endpoint));
        cell.put("opportunitiesHash",digest);cell.put("eligibleSelectIssueCount",count);
        cell.put("supportCalendarIssues",count);
        cell.put("test",TEST);
    }
}
