package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.Cut;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.number;

/** Causal evaluation and resource accounting for the two moment laws.
 * No direct access to a decision, owner, database or qualification. */
final class HankelReviewR24 {
    // Include the 128 frozen disclosures, three mode estimators,
    // conditional partitions, matching workspace and the full 10k tape.
    // Independent allocation checks cover the shared clock and both cuts.
    static final int BYTES=AllocationInputR24.BYTES+(2560<<10);
    static final int WORK=402432;
    static final List<Cut> CONTROLS=Collections.unmodifiableList(Arrays.asList(
            Cut.NO_LEFT,Cut.NO_RIGHT,Cut.FIRST_ORDER,Cut.LINEAR,Cut.RAW_LINEAR,Cut.NO_LINEAR,
            Cut.ONE_LEVEL,Cut.NO_ASSIGNMENT,Cut.OTHER,Cut.RECENT,Cut.NO_PRUNE,
            Cut.NO_REUSE,Cut.NO_REFIT,Cut.POOLED,Cut.NO_RANGE,Cut.NO_RENEWAL,Cut.NO_LONG,Cut.NO_RETRACT,
            Cut.NO_BOUNDARY,Cut.NO_SUBSET,Cut.NO_CHANGE,Cut.NO_CONDITIONAL,Cut.NO_SITE,Cut.NO_MINOR,Cut.NO_EXTENSION,
            Cut.ON_TIME,Cut.OLD_SURFACE,Cut.OLD_FIELD,Cut.FROZEN));
    static final List<Cut> TRAIN=Collections.unmodifiableList(Arrays.asList(
            Cut.LINEAR,Cut.RAW_LINEAR,Cut.NO_RANGE,Cut.NO_BOUNDARY,Cut.NO_CONDITIONAL,Cut.NO_EXTENSION,Cut.OLD_SURFACE,Cut.OLD_FIELD));
    static boolean inactive(Cut cut,HankelBookR24 report){
        return cut==Cut.ON_TIME&&report.delayed+report.leftLate+report.rightLate+report.expired==0
                ||cut==Cut.NO_PRUNE&&report.renewed+report.revoked==0
                ||cut==Cut.NO_RETRACT&&report.revoked==0||cut==Cut.NO_RENEWAL&&report.recent==0
                ||cut==Cut.NO_CHANGE&&report.resolved<2||cut==Cut.NO_SUBSET&&report.resolved==0
                ||(cut==Cut.NO_CONDITIONAL||cut==Cut.NO_SITE||cut==Cut.NO_MINOR)&&report.testedHead==0
                ||cut==Cut.NO_EXTENSION&&report.parked==0
                ||cut==Cut.NO_REUSE&&report.inversions==0
                ||cut==Cut.NO_REFIT&&report.recovered==0||cut==Cut.ONE_LEVEL&&report.maxDepth<2;
    }
    static long attempts(int gen,int arms,Map<?,?> plan,HankelBookR24 audit){
        long q=10*number(plan.get("pilots"))+9*number(plan.get(AllocationPilotR24.PROBES));
        // Pay for the entire response tensor, its two channels, both
        // symmetry classes in selection and all subsequent inductions.
        // Every fulfilled span requires at least TERMS distinct labels,
        // including when the source stream has multiple resets.
        long end=number(((List<?>)plan.get("bounds")).get(1));
        long screens=2L*(end/HankelTraceR24.TERMS)*number(plan.get(HankelScreenR24.PROBES));
        q=Math.addExact(q,Math.multiplyExact(screens+audit.attempts+audit.fits,
                2L*HankelModeR24.TRI+HankelModeR24.PASSES));
        q=Math.addExact(q,2L*audit.started+audit.offered+audit.edits+audit.measured+audit.overturned);
        // Include each offered pair, every populated partition cell
        // and the complete recent break search on decisive feedback.
        q=Math.addExact(q,audit.parked+audit.allocated+audit.contested+audit.cellsUsed+32L*audit.resolved+audit.switches+2L*audit.observedHead);
        return Math.multiplyExact(gen+1L,Math.addExact(q,arms+1L));
    }
    static long[] costs(int fit,int end,long parent,long replay){
        // Each stage is polled independently in the production study.
        // Charge every rebuilt training pass, replay and separate parent.
        long[] result=new long[(2+TRAIN.size())*3+(CONTROLS.size()+1)*2+1];
        int at=0;
        for(int k=0;k<3;k++){
            result[at++]=((long)HankelScreenR24.WORK+16384)*fit;
            result[at++]=(parent+replay+16384)*fit;
            for(Cut ignored:TRAIN)result[at++]=replay*fit;
            if(k==0)continue;
            result[at++]=(parent+replay+4096)*end;
            for(Cut cut:CONTROLS)result[at++]=(cut==Cut.FROZEN?4096:replay)*end;
            result[at-1]+=ChronologyControlR24.units(end-fit);
        }
        result[at]=replay*end;
        return result;
    }
    static HankelBookR24 run(Node n,ReplayDatasetR27 data,int position,int[][] labels,int end,double[] out,
                              Cut cut,boolean inspect){
        type(n);
        if(!HankelScreenR24.kind(n.op)||RankSurfaceR24.invalid(n)!=null||rangeAndCausality(n)!=null)
            throw new IllegalArgumentException("R24_HANKEL_OPERATOR");
        Arrays.fill(out,Double.NaN);
        if(cut==Cut.FROZEN)return null;
        var mode=HankelProgramR24.Cut.valueOf(cut.name());
        var stream=new AllocationInputR24(n.kids[0],n.kids[1],data,position,labels,end,cut==Cut.ON_TIME);
        var p=new HankelProgramR24(HankelScreenR24.PATH.equals(n.op),position,end,mode);
        p.inspect=inspect;
        var clock=new OrbitSpectrumR24.Clock(data);
        int missing=0;
        for(int t=0;t<end;t++){
            if((t&3)==0)CooperativeContinuationR26.poll();
            boolean reset=clock.advance(t);
            p.receive(clock,labels,reset);
            if(stream.read(t))p.issue(t,stream.path,stream.context,out,10*t);
            else missing++;
        }
        p.verify();
        return inspect?HankelBookR24.capture(p,stream,end,missing):null;
    }
    private HankelReviewR24(){}
}
