package com.ethk3.novaonepro;

import java.util.*;
import static com.ethk3.novaonepro.DeepModelFamilyR929.*;

/** DX02. Development comparison only. Never issues a certificate or changes a serving model. */
public final class FairModelsR24 {
    private FairModelsR24(){}
    private static void check(boolean ok,String reason){
        if(!ok)throw new IllegalArgumentException("R929_"+reason);
    }
    private static void part(StringBuilder b,String s){
        b.append(s.length()).append(':').append(s);
    }
    /** Construct before evaluating. An optional order must cover the entire roster. */
    public static final class Plan {
        public final String baseline,registration;
        public final long budget;
        public final Map<String,ModelCandidate> roster;
        public final List<String> calendar,priority;
        public Plan(String baseline,List<ModelCandidate> candidates,List<String> issues,long budget,
                    List<String> priority){
            check(candidates!=null&&!candidates.isEmpty()&&issues!=null&&!issues.isEmpty()&&budget>0&&
                    baseline!=null&&priority!=null,"COMPARISON_INPUT_INVALID");
            var members=new TreeMap<String,ModelCandidate>();
            var hashes=new HashSet<String>();
            for(ModelCandidate c:candidates){
                check(c!=null&&members.put(c.candidateId,c)==null&&hashes.add(c.artifactHash),
                        "REPEATED_MODEL_OR_ID");
            }
            check(baseline.isEmpty()||members.containsKey(baseline),"BASELINE_MISSING");
            check(priority.isEmpty()||!baseline.isEmpty()&&priority.size()==members.size()
                    &&members.keySet().equals(new HashSet<>(priority)),"PRIORITY_INVALID");
            String previous=null;
            for(String issue:issues){
                check(issue!=null&&!issue.trim().isEmpty()&&(previous==null||
                        PitFeatureDagR929.compareIssues(previous,issue)<0),"CALENDAR_NOT_STRICT");
                previous=issue;
            }
            for(ModelCandidate c:members.values())
                check(PitFeatureDagR929.isStrictPast(c.trainedUntilIssue,issues.get(0)),"MODEL_NOT_PIT");
            this.baseline=baseline;this.budget=budget;
            roster=Collections.unmodifiableMap(members);
            calendar=Collections.unmodifiableList(new ArrayList<>(issues));
            this.priority=Collections.unmodifiableList(new ArrayList<>(priority));
            StringBuilder b=new StringBuilder("R24_R929_PLAN|").append(budget).append('|');
            part(b,baseline);
            for(var m:members.values()){part(b,m.candidateId);part(b,m.candidateHash);}
            b.append("|days|");for(String d:calendar)part(b,d);
            b.append("|order|");for(String id:this.priority)part(b,id);
            registration=DeepModelFamilyR929.sha256(b.toString());
        }

        String paired(List<EvaluationCase> cases){
            check(cases!=null&&calendar.size()==cases.size(),"COMPARISON_WINDOW");
            StringBuilder b=new StringBuilder(registration);
            for(int i=0;i<calendar.size();i++){
                EvaluationCase row=cases.get(i);
                check(row!=null&&calendar.get(i).equals(row.issue)&&row.outputs.keySet().equals(roster.keySet()),
                        "CASE_ROSTER_OR_WINDOW");
                part(b,row.caseHash);
            }
            return DeepModelFamilyR929.sha256(b.toString());
        }
    }

    public static final class Review {
        public final String decision,comparison;
        public final ModelCandidate selected;
        public final List<String> eligible,frontier;
        Review(String why,String id,String key,Map<String,ModelCandidate> roster,
                List<String> qualified,List<String> best){
            decision=why;comparison=key;selected=roster.get(id);
            eligible=Collections.unmodifiableList(new ArrayList<>(qualified));
            frontier=Collections.unmodifiableList(new ArrayList<>(best));
        }
    }

    /** Comparable metrics for a single-position development tape or a
     * complete ten-position evaluation. Never mix those two domains. */
    public static final class Point {
        public final String id,artifact,comparison;
        public final int periods;
        public final double crossEntropy,brier,rankOneHitRate;
        public final long p95CostNs;
        public Point(String id,String artifact,String comparison,int periods,
                     double ce,double brier,double hit,long p95){
            this.id=id;this.artifact=artifact;this.comparison=comparison;this.periods=periods;
            crossEntropy=ce;this.brier=brier;rankOneHitRate=hit;p95CostNs=p95;
        }
    }
    public static final class Selection {
        public final String selected,reason;
        public final List<String> qualified,frontier;
        Selection(String id,String why,List<String> good,List<String> best){
            selected=id;reason=why;qualified=Collections.unmodifiableList(good);
            frontier=Collections.unmodifiableList(best);
        }
    }
    private static boolean valid(double x){return Double.isFinite(x)&&x>=0&&x<=1;}
    private static boolean improves(Point a,Point base){
        return a.crossEntropy+1e-9<base.crossEntropy&&a.brier<=base.brier+1e-9
                &&a.rankOneHitRate+1e-9>=base.rankOneHitRate&&a.p95CostNs<=base.p95CostNs;
    }
    // Component comparisons here are exact. Applying an epsilon to each pair
    // can create a non-transitive relation and even an empty frontier.
    private static boolean dominates(Point a,Point b){
        return a.crossEntropy<=b.crossEntropy&&a.brier<=b.brier&&a.rankOneHitRate>=b.rankOneHitRate
                &&a.p95CostNs<=b.p95CostNs&&(a.crossEntropy<b.crossEntropy||a.brier<b.brier
                ||a.rankOneHitRate>b.rankOneHitRate||a.p95CostNs<b.p95CostNs);
    }
    private static boolean equal(Point a,Point b){
        return a.crossEntropy==b.crossEntropy&&a.brier==b.brier&&a.rankOneHitRate==b.rankOneHitRate
                &&a.p95CostNs==b.p95CostNs;
    }
    /** A development screen can redirect research, never a live prediction. */
    public static Selection paired(Collection<Point> points,String baseline,int length,long max,
                                   String comparison,Collection<String> participants,List<String> priority){
        check(points!=null&&participants!=null&&length>0&&max>0&&comparison!=null&&!comparison.isEmpty(),
                "PAIRED_REGISTRATION");
        var byId=new TreeMap<String,Point>();
        var artifacts=new HashSet<String>();
        for(Point p:points){
            check(p!=null&&p.id!=null&&!p.id.isEmpty()&&byId.put(p.id,p)==null&&p.artifact!=null&&
                    !p.artifact.isEmpty()&&artifacts.add(p.artifact),"PAIRED_IDENTITY");
            check(p.periods==length&&comparison.equals(p.comparison)&&p.p95CostNs>0&&p.p95CostNs<=max&&
                    Double.isFinite(p.crossEntropy)&&p.crossEntropy>=0&&valid(p.brier)&&valid(p.rankOneHitRate),
                    "PAIRED_WINDOW_COST_OR_METRIC");
        }
        check(participants.size()==byId.size()&&new HashSet<>(participants).equals(byId.keySet())&&
                byId.containsKey(baseline)&&priority!=null&&(priority.isEmpty()||
                priority.size()==byId.size()&&byId.keySet().equals(new HashSet<>(priority))),"PAIRED_ROSTER");
        return select(byId,baseline,true,priority);
    }
    private static Selection select(SortedMap<String,Point> byId,String baselineId,boolean registered,List<String> priority){
        List<String> qualified=new ArrayList<>(),best=new ArrayList<>();
        for(var p:byId.values())if(improves(p,byId.get(baselineId)))qualified.add(p.id);
        for(String id:qualified){
            boolean dominated=false;
            for(String challenger:qualified){
                if(dominates(byId.get(challenger),byId.get(id))){dominated=true;break;}
            }
            if(!dominated)best.add(id);
        }
        String selected=baselineId;
        String reason="BASELINE_RETAINED";
        if(!best.isEmpty()){
            boolean tie=true;
            for(String id:best)tie&=equal(byId.get(id),byId.get(best.get(0)));
            if(registered&&!priority.isEmpty()){
                for(String id:priority)if(best.contains(id)){selected=id;break;}
                reason="REGISTERED_ORDER";
            }else if(!tie)reason="TRADEOFF_REQUIRES_INDEPENDENT_COMPARISON";
            else if(!registered)reason="WAIT_COMMON_INPUTS";
            else{
                selected=best.get(0);
                reason=best.size()==1?"UNIQUE_FRONTIER":"EXACT_TIE_STABLE_ID";
            }
        }
        return new Selection(selected,reason,qualified,best);
    }
    public static Review review(List<Metrics> metrics,Map<String,ModelCandidate> candidates,String baselineId){
        check(metrics!=null&&!metrics.isEmpty()&&candidates!=null&&baselineId!=null,"CHAMPION_INPUT");
        var byId=new TreeMap<String,Metrics>();
        for(Metrics m:metrics){
            check(m!=null&&m.candidateId!=null&&byId.put(m.candidateId,m)==null,"DUPLICATE_METRIC");
        }
        Metrics base=byId.get(baselineId);
        check(base!=null,"BASELINE_MISSING");
        check(byId.keySet().equals(candidates.keySet()),"CHAMPION_ROSTER");
        Plan plan=base.plan;
        if(plan!=null){
            check(plan.baseline.isEmpty()||plan.baseline.equals(baselineId),"CHANGED_BASELINE");
            check(plan.roster.keySet().equals(candidates.keySet()),"CHANGED_ROSTER");
        }
        var points=new TreeMap<String,Point>();
        Set<String> artifacts=new HashSet<>();
        for(Metrics m:byId.values()){
            ModelCandidate c=candidates.get(m.candidateId);
            check(c!=null&&c.candidateId.equals(m.candidateId)&&artifacts.add(c.artifactHash),"MODEL_IDENTITY");
            check(m.issueN>0&&m.issueN==base.issueN&&base.comparison.equals(m.comparison)
                    &&(m.plan==null)==(plan==null),"WINDOW_OR_BUDGET_MISMATCH");
            if(plan!=null)check(m.issueN==plan.calendar.size()&&plan.registration.equals(m.plan.registration)
                    &&plan.roster.get(m.candidateId).candidateHash.equals(c.candidateHash)
                    &&m.p95CostNs<=plan.budget,"CHANGED_PLAN_OR_MODEL");
            check(m.medianCostNs>=0&&m.p95CostNs>=m.medianCostNs&&m.p95CostNs<=c.maximumCostNs
                    &&Double.isFinite(m.crossEntropy)&&m.crossEntropy>=0&&valid(m.brier)
                    &&valid(m.rankOneHitRate),"INVALID_METRIC_OR_COST");
            points.put(m.candidateId,new Point(m.candidateId,c.artifactHash,m.comparison,m.issueN,
                    m.crossEntropy,m.brier,m.rankOneHitRate,m.p95CostNs));
        }
        var result=select(points,baselineId,plan!=null,plan==null?Collections.emptyList():plan.priority);
        return new Review(result.reason,result.selected,base.comparison,candidates,result.qualified,result.frontier);
    }
}
