package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Receives verified historical draws on stdin. Only aggregates leave the process. */
public final class BranchHistoryR24 {
    private static void require(boolean valid){if(!valid)throw new IllegalStateException("REPLAY_DRIFT");}
    public static void main(String[] args)throws Exception{
        BufferedReader in=new BufferedReader(new InputStreamReader(System.in,"UTF-8"));
        for(String scope;(scope=in.readLine())!=null;){
            require(scope.matches("[0-9a-f]{1,8}"));
            List<ReplayDatasetR27.Row> rows=new ArrayList<>();
            for(int i=0;i<5000;i++) {
                String[] f=in.readLine().split(" ");
                long ordinal=(LocalDate.parse(f[0].substring(0,8),DateTimeFormatter.BASIC_ISO_DATE).toEpochDay()
                        -LocalDate.of(2020,1,1).toEpochDay())*1440L+Integer.parseInt(f[0].substring(8));
                int[] p=new int[10];for(int k=0;k<10;k++)p[k]=Integer.parseInt(f[k+3]);
                rows.add(new ReplayDatasetR27.Row(f[0],ordinal,p,Long.parseLong(f[1]),Long.parseLong(f[2]),
                        ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
            }
            ReplayDatasetR27 d=ReplayDatasetR27.of(rows);
            require(d.size()==5000&&d.rejectedRows==0);
            require(ReplayDatasetR27.originalBytesR31(d.originalBytesR31()).datasetHash.equals(d.datasetHash));
            System.out.println(scope+" "+JsonR27.write(verify(d)));
        }
    }
    /** A separate falsification study over each signed-off input hash. KEEP ALL choices
     * inside the development prefix. No union, sealed block access, or future ledger. */
    static Map<String,Object> verify(ReplayDatasetR27 d) {
        int end = SplitR27.of(d,null).selectTo;
        List<Integer> eligible = new ArrayList<>();
        for (int t=128; t<end; t++) {
            if (!d.causal.consecutive(t,128)) continue;
            boolean ready = true;
            for (int i=t-128; i<t; i++)
                ready &= d.recordedDrawKnownByR341(i,d.openTimeR31[t]-5001);
            if (ready) eligible.add(t);
        }
        Map<String,Object> m = new LinkedHashMap<>();
        m.put("dataset",d.datasetHash);
        m.put("eligibleStrictPrefix",eligible.size());
        m.put("prefixTo",end);
        m.put("independent",false);
        m.put("promotion",false);
        m.put("source294",false);
        m.put("fixedPrefix",experiment(d,end,eligible));
        // Additional, explicitly retrospective timing control. Never move a failed
        // endpoint or backfill any missing row in the fixed experiment above.
        List<Integer> timely = new ArrayList<>();
        for (int t : eligible)
            if (t+1<end && d.causal.feedsNext(t) && d.causal.label(t) &&
                    d.recordedDrawKnownByR341(t,d.openTimeR31[t+1]-5001)) timely.add(t);
        m.put("timelyControlOnly",experiment(d,end,timely));
        return m;
    }

    static Map<String,Object> experiment(ReplayDatasetR27 d,int end,List<Integer> eligible) {
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("n",eligible.size());
        m.put("matchesRequiredLengths",eligible.size()>=2057);
        // Smaller predeclared controls have distinct endpoints and can never be counted
        // as a reproduction of the 900/300/857 experiment.
        if (eligible.size() < 512) {m.put("state","INSUFFICIENT");return m;}
        int[] cuts = eligible.size()>=2057 ? new int[]{900,1200,2057} :
                eligible.size()>=896 ? new int[]{512,704,896} : new int[]{256,384,512};
        m.put("keys",cuts);
        int[] dates = new int[cuts[2]];
        for (int i=0;i<dates.length;i++) dates[i]=eligible.get(i);
        int[] unavailable = new int[3];
        for (int q=0;q<3;q++) {
            long cutoff = d.openTimeR31[q==2?end:dates[cuts[q]]]-5001;
            for (int k=q==0?0:cuts[q-1];k<cuts[q];k++)
                if(!d.causal.label(dates[k]) || !d.recordedDrawKnownByR341(dates[k],cutoff)) unavailable[q]++;
        }
        m.put("labelsUnavailableAtCut",unavailable);
        if (unavailable[0]+unavailable[1]+unavailable[2]>0) {
            m.put("state","LATE_OR_UNAVAILABLE");
            return m;
        }
        m.put("state","HISTORICAL_ONLY");
        try (FeatureCacheR27 f=new FeatureCacheR27(d,48)) {
            m.put("study",new Study(f,dates,cuts).run());
        }
        return m;
    }

    static final class Item {
        final PolicySpecR27 policy;
        final int[] mask;
        final int[] hit = new int[3];
        final String behavior, identity;
        final Item a,b;
        int calibratedDifferences;
        Item(PolicySpecR27 p, int[] dates, int[] cuts, FeatureCacheR27 f, Item a, Item b) {
            policy=p; identity=p.policyHash(); this.a=a; this.b=b;
            mask=new int[dates.length];
            double[] raw=PolicyAstR27.eval(p.ast,f,1);
            ReplayEvaluatorR27.Trace actual=ReplayEvaluatorR27.run(p,raw,f.data,f.data.draws,1,
                    dates[0],dates[dates.length-1]+1);
            for (int i=0;i<dates.length;i++) {
                int t=dates[i];
                int ranked=SetIntersectionPolicyR30.mask(raw,10*t);
                require(!actual.skipped[t] && actual.act[t]);
                int selected=0;
                for (int k=0;k<3;k++) selected|=1<<actual.k3[t*3+k];
                require(Integer.bitCount(ranked)==3 && Integer.bitCount(selected)==3);
                if (ranked!=selected) calibratedDifferences++;
                // Keep the original rank-only study separate from the replay decision.
                mask[i]=ranked;
                if ((ranked & (1<<(f.data.draws[t][0]-1)))!=0)
                    hit[i<cuts[0]?0:i<cuts[1]?1:2]++;
            }
            behavior=StatsR27.sha256(Arrays.toString(Arrays.copyOf(mask,cuts[0])));
        }
        int changes(Item other,int limit) {
            int n=0;
            for(int i=0;i<limit;i++) if(mask[i]!=other.mask[i])n++;
            return n;
        }
    }
    static final class Study {
        final FeatureCacheR27 f;
        final int[] dates, cuts;
        final Set<String> known = new HashSet<>(), behaviors = new HashSet<>(), canonical = new HashSet<>();
        Study(FeatureCacheR27 f,int[] dates,int[] cuts){this.f=f;this.dates=dates;this.cuts=cuts;}

        static List<Item> best(List<Item> in,int fold,int count) {
            List<Item> out=new ArrayList<>(in);
            out.sort(Comparator.comparingInt((Item x)->-x.hit[fold]).thenComparing(x->x.identity));
            return out.subList(0,Math.min(out.size(),count));
        }
        Object run() {
            List<Item> candidates=new ArrayList<>();
            for (int pos=1;pos<=10;pos++) for(int[] w:new int[][]{{8,32},{8,128},{32,128}}) {
                PolicySpecR27 p=WindowProbeR24.spec(WindowProbeR24.pair(pos,w[0],w[1]));
                Item x=new Item(p,dates,cuts,f,null,null);
                require(known.add(x.identity)&&canonical.add(FormulaIdentityR341.normalizedPolicy(p)));
                if (behaviors.add(x.behavior)) candidates.add(x);
            }
            Item seed=best(candidates,1,1).get(0);
            Item frequency=new Item(WindowProbeR24.spec(PolicyAstR27.leaf("freq",1,128)),dates,cuts,f,null,null);
            Map<String,Object> result=new LinkedHashMap<>();
            result.put("seeds",candidates.size());
            result.put("seedHits",seed.hit);
            result.put("frequencyHits",frequency.hit);
            List<Object> rounds=new ArrayList<>();
            for (int g=1;g<=3;g++) {
                List<Item> pool=best(candidates,0,8), next=new ArrayList<>();
                int tries=0, repeated=0, collisions=0, calibrated=0, tooLarge=0, equivalent=0, silent=0;
                require(pool.size()==8);
                for(Item a:pool)for(Item b:pool)for(String op:new String[]{"min","max","mul","sub"}) {
                    if (a==b||!"sub".equals(op)&&a.identity.compareTo(b.identity)>=0)continue;
                    tries++;
                    PolicySpecR27 p=BranchR23.propose(a.policy,b.policy,op,g,known);
                    if (p==null){collisions++;continue;}
                    require(p.meta.generation==g && p.meta.parents.equals(Arrays.asList(a.identity,b.identity)));
                    PolicySpecR27 bounded=CrossoverOpsR27.branchR24(a.policy,b.policy,op,g,known);
                    if(bounded==null)tooLarge++;
                    else require(p.fullJson().equals(bounded.fullJson()));
                    require(known.add(p.policyHash()));
                    require(BranchR23.propose(a.policy,b.policy,op,g,known)==null);
                    if(!canonical.add(FormulaIdentityR341.normalizedPolicy(p)))equivalent++;
                    Item z=new Item(p,dates,cuts,f,a,b);
                    calibrated+=z.calibratedDifferences;
                    if(!behaviors.add(z.behavior)){repeated++;continue;}
                    if(z.changes(a,cuts[0])==0||z.changes(b,cuts[0])==0){silent++;continue;}
                    next.add(z);
                }
                require(tries==140 && !next.isEmpty());
                Item picked=best(next,1,1).get(0);
                Map<String,Object> round=new LinkedHashMap<>();
                round.put("generation",g);
                round.put("policyHash",picked.identity);
                round.put("parents",picked.policy.meta.parents);
                round.put("hits",picked.hit);
                round.put("parentAHits",picked.a.hit);
                round.put("parentBHits",picked.b.hit);
                round.put("proposals",tries);
                round.put("exactDuplicate",collisions);
                round.put("canonicalEquivalent",equivalent);
                round.put("repeatedTrajectory",repeated);
                round.put("zeroContribution",silent);
                round.put("distinctDevelopment",next.size());
                round.put("excludedByApplicationComplexity",tooLarge);
                round.put("rankVsProbabilityDifferences",calibrated);
                round.put("beatsBothOnDisplayOnly",picked.hit[2]>Math.max(picked.a.hit[2],picked.b.hit[2]));
                round.put("beatsSeedOnDisplayOnly",picked.hit[2]>seed.hit[2]);
                rounds.add(round);
                candidates=next;
            }
            result.put("rounds",rounds);
            return result;
        }
    }
}
