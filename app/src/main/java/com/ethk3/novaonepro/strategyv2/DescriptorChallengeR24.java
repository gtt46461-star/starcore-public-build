package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.SymbolicInductionR24.*;
import com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * Fit the best descriptive control separately. Its short-list competes on
 * likelihood in FIT, never on the embargo or SELECT. It can veto a program
 * but cannot become one. It may still be a component of a later relation.
 */
final class DescriptorChallengeR24 {
    static final String KEY="descriptorChallenge", ROLE="DESCRIPTOR_REFERENCE";
    static final int CAP=26+CONTROL_WIDTH*(MAX_TERMS-1)+1;
    final Map<String,Object> record=new LinkedHashMap<>();
    private final List<List<Object>> trials=new ArrayList<>();
    Node chosen;
    private int winner=-1;
    private double best=Double.POSITIVE_INFINITY,scale;
    void consider(Node n,double loss,double temperature){
        check(record.isEmpty()&&!FormulaMechanismR24.hasRelation(n)&&trials.size()<CAP);
        check(Double.isFinite(loss)&&loss>=0&&onGrid(temperature));
        if(loss<best){best=loss;winner=trials.size();chosen=n;scale=temperature;}
        trials.add(Arrays.asList(n.toString(),loss,temperature));
    }
    static boolean onGrid(double x){
        for(double t:ReplayEvaluatorR27.TEMPERATURES)if(x==t)return true;
        return false;
    }
    void freeze(Map<String,Object> fit,Node leader,int rows){
        check(record.isEmpty()&&(leader==null||FormulaMechanismR24.hasRelation(leader)));
        record.put("fitRows",rows);record.put("compared",trials);
        record.put("winner",winner);record.put("candidate",leader==null?"":leader.toString());
        record.put("frozen",seal(record));
        fit.put(KEY,record);
    }
    private static String seal(Map<String,Object> r){
        return StatsR27.sha256(JsonR27.write(Arrays.asList(KEY,r.get("fitRows"),r.get("compared"),
                r.get("winner"),r.get("candidate"))));
    }
    void confirm(double loss,double temperature){
        check(chosen!=null&&record.containsKey("frozen")&&close(loss,best)&&temperature==scale);
    }
    static boolean clears(double first,double second){
        return Double.isFinite(first)&&Double.isFinite(second)&&first>0&&second>0;
    }
    boolean measure(double tau,double margin,double early,double late,int n,double a,double b){
        check(early>=0&&late>=0&&n>1&&chosen!=null&&record.containsKey("frozen")&&!record.containsKey("arm"));
        double first=early-((n/2)*StrictMath.log(10)-a);
        double second=late-((n-n/2)*StrictMath.log(10)-b);
        Map<String,Object> arm=new LinkedHashMap<>();
        arm.put("removed",ROLE);arm.put("remaining",chosen.toString());
        arm.put("fitTemperature",tau);arm.put("margin",margin);
        record.put("arm",arm);
        record.put("controlLossNats",Arrays.asList(early,late));
        record.put("incrementNats",Arrays.asList(first,second));
        record.put("bothImproved",clears(first,second));
        return clears(first,second);
    }
    // SELECT must beat the same comparator. If an ablation already
    // evaluates that exact policy, keep the original row and charge once.
    static List<Map<String,Object>> withReference(Map<String,Object> fit,List<Map<String,Object>> removals,PolicySpecR27 spec){
        if(!hasDescriptor(fit.get("version")))return removals;
        verify(fit);
        Map<String,Object> arm=row(row(fit.get(KEY)).get("arm"));
        String key=control(spec,arm).policyHash();
        for(Map<String,Object> old:removals)if(key.equals(control(spec,old).policyHash()))return removals;
        List<Map<String,Object>> joined=new ArrayList<>(removals);
        joined.add(arm);
        return joined;
    }
    static final String POPULATION="populationReference";
    static String disposition(Map<String,Object> fit,PolicySpecR27 policy,List<?> rows){
        if(!hasDescriptor(fit.get("version")))return null;
        Map<String,Object> locked=row(fit.get(KEY));
        String original=control(policy,row(locked.get("arm"))).policyHash();
        boolean found=false,better=true;
        for(Object raw:rows){
            Map<String,Object> arm=row(raw);
            if(original.equals(arm.get("control"))){
                found=true;better&=Boolean.TRUE.equals(arm.get("gain"));
            }
        }
        check(found);
        if(!Boolean.TRUE.equals(locked.get("bothImproved")))return "FIT_DESCRIPTOR_VETO";
        return better?"CLEARED":"SELECT_DESCRIPTOR_VETO";
    }
    // The reference is determined from FIT alone. Reopen just that control,
    // even when an ablation with the same program already paid for it.
    // The cold reader must not trust a rehashed observation or select
    // another descriptor using the outcomes it is about to verify.
    static void reopenSelection(EvalContextR27 c,EvolutionLoopR27.Pending p,
                                Map<String,Object> fit,Map<String,Object> obs){
        if(!hasDescriptor(fit.get("version")))return;
        check(Double.isFinite(p.tau)&&p.tau==c.temperature(p.spec));
        PolicySpecR27 frozen=control(p.spec,row(row(fit.get(KEY)).get("arm")));
        ReplayEvaluatorR27.Trace t=PermutationSearchR24.control(frozen,c,null);
        Map<String,Object> trace=new PolicyContrastR24(t,c).summary();
        Map<String,Object> paired=new PolicyContrastR24.Pair(p.trace,t,c).summary();
        String hash=frozen.policyHash();
        boolean seen=false;
        for(Object raw:(List<?>)obs.get("ablation")){
            Map<String,Object> arm=row(raw);
            if(!hash.equals(arm.get("control")))continue;
            seen=true;
            same(arm.get("trace"),trace);
            same(arm.get("paired"),paired);
        }
        check(seen);
    }
    private static Node parse(Object text){
        check(text instanceof String&&((String)text).length()<=2048);
        Node n=PolicyAstR27.parse((String)text);
        check(n.toString().equals(text)&&n.depth()<=BirthGateR27.MAX_DEPTH&&n.size()<=BirthGateR27.MAX_NODES);
        return n;
    }
    private static void sources(Node n,Set<String> allowed){
        if(n.leaf()){
            check("c".equals(n.op)||allowed.contains(n.toString()));
        }else for(Node c:n.kids)sources(c,allowed);
    }
    private static int inputs(Node n,Set<String> used,Set<String> channels){
        if("zscore".equals(n.op)){
            String raw=n.kids[0].toString();
            check(channels.contains(raw)&&used.add(raw));
            return 1;
        }
        check(Arrays.asList(JOIN).contains(n.op)&&n.kids.length==2);
        return inputs(n.kids[0],used,channels)+inputs(n.kids[1],used,channels);
    }
    private static void checkShape(Object raw,int width,Set<String> channels){
        Node n=parse(raw);
        if("neg".equals(n.op))n=n.kids[0];
        check(inputs(n,new HashSet<>(),channels)==width);
    }
    private static void restoreBeam(Map<String,Object> f,Map<String,Object> r){
        int terms=count(f,"maxInputs",MAX_TERMS);
        check(terms>=2&&f.get("search") instanceof List);
        List<?> levels=(List<?>)f.get("search");check(levels.size()<terms);
        int emitted=0;
        boolean related=false;
        for(Object raw:levels){
            Map<String,Object> level=row(raw);
            int rel=count(level,"relationWidth",WIDTH),c=count(level,"controlWidth",CONTROL_WIDTH);
            check(rel+c>0);emitted+=c;
            if(rel>0)check(FormulaMechanismR24.hasRelation(parse(level.get("best"))));
            related|=rel>0;
            check(related==level.containsKey("chosen"));
            if(related)check(FormulaMechanismR24.hasRelation(parse(level.get("chosen"))));
        }
        if(f.containsKey("conditional")){
            Object qualified=row(f.get("conditional")).get("relation");
            if(Boolean.FALSE.equals(qualified))emitted++;
            else if(Boolean.TRUE.equals(qualified))related=true;
        }
        check(related==!"".equals(r.get("candidate")));
        Set<String> allowed=new HashSet<>();
        check(f.get("atoms") instanceof List);
        List<String> singles=new ArrayList<>();
        for(Object atom:(List<?>)f.get("atoms")){
            Node n=parse(atom);
            if(!FormulaMechanismR24.hasRelation(n))singles.add("(zscore "+n+")");
            if("lagdiff".equals(n.op))n=n.kids[0];
            check(n.leaf()&&allowed.add(n.toString()));
        }
        // Even when a conditional tree ultimately wins, every intermediate
        // level must reference its own recorded fit channels. A leader may
        // recur only unchanged, otherwise it must be a new full-width join.
        Set<String> channels=new HashSet<>();
        for(Object input:(List<?>)f.get("atoms"))channels.add((String)input);
        int width=1;
        String leader=null;
        double score=Double.NEGATIVE_INFINITY;
        for(Object raw:levels){
            Map<String,Object> level=row(raw);
            same(level.get("inputs"),++width);
            boolean has=count(level,"relationWidth",WIDTH)!=0;
            check(has==level.containsKey("best"));
            if(has)checkShape(level.get("best"),width,channels);
            if(!level.containsKey("chosen"))continue;
            String chosen=(String)level.get("chosen");
            double priority=finite(level.get("priority"));
            if(chosen.equals(leader))check(priority==score);
            else{
                check(has&&priority>score);
                checkShape(chosen,width,channels);
            }
            leader=chosen;score=priority;
        }
        int primitive=singles.size();
        check(primitive+emitted<=CAP);
        if(related){
            Node winner=parse(r.get("candidate"));
            check(FormulaMechanismR24.hasRelation(winner));
            sources(winner,allowed);
            if(!"CONDITIONAL_NEWTON".equals(f.get("model"))){
                check(!levels.isEmpty()&&winner.toString().equals(row(levels.get(levels.size()-1)).get("chosen")));
            }
        }
        List<?> pool=list(r.get("compared"),primitive+emitted);
        double loss=Double.POSITIVE_INFINITY;
        int selected=-1;
        for(int i=0;i<pool.size();i++){
            List<?> t=list(pool.get(i),3);
            Node n=parse(t.get(0));
            check(!FormulaMechanismR24.hasRelation(n));sources(n,allowed);
            if(i<primitive){
                String raw=singles.get(i);
                check(n.toString().equals(raw)||n.toString().equals("(neg "+raw+")"));
            }
            double v=finite(t.get(1));
            check(v>=0&&onGrid(finite(t.get(2))));
            if(v<loss){loss=v;selected=i;}
        }
        same(r.get("winner"),selected);
        check(seal(r).equals(r.get("frozen")));
    }
    static void verify(Map<String,Object> f){
        RegimeReadbackR24.verify(f);
        boolean current=VERSION.equals(f.get("version"));
        if(current&&f.containsKey("primaryLag"))check(RegimeSwitchR24.ABI.equals(f.get("transportKernel")));
        else check(!f.containsKey("transportKernel"));
        if(f.get("atoms") instanceof List){
            List<?> inputs=(List<?>)f.get("atoms");
            check(inputs.size()<=wordLimit(f.get("version")));
            for(Object atom:inputs){
                Node n=parse(atom);
                if("lagdiff".equals(n.op))n=n.kids[0];
                if(RegimeSwitchR24.OP.equals(n.op))check(current&&n.ints.length==1&&
                        f.get("anchorSlot") instanceof Number&&n.ints[0]==((Number)f.get("anchorSlot")).doubleValue());
            }
        }
        if(!hasDescriptor(f.get("version"))){
            check(!f.containsKey(KEY));return;
        }
        if(!f.containsKey("model")){
            check(!f.containsKey(KEY)&&!f.containsKey("expression")&&!f.containsKey("policy"));
            return;
        }
        Map<String,Object> r=row(f.get(KEY));
        int train=count(f,"trainRows",MAX_ROWS),fit=count(f,"fitRows",MAX_ROWS);
        check(train>=MIN_ROWS&&fit==train*2/3&&count(r,"fitRows",MAX_ROWS)==fit);
        restoreBeam(f,r);
        if(f.containsKey("expression")){
            check(r.get("candidate").equals(f.get("expression"))&&FormulaMechanismR24.hasRelation(parse(f.get("expression"))));
        }
        if(!r.containsKey("arm")){
            check(r.size()==5&&!f.containsKey("vetoGainNats")&&
                !Arrays.asList("SEND_TO_BIRTH_GATE","DESCRIPTOR_NOT_CLEARED").contains(f.get("result")));
            return;
        }
        check(r.size()==9&&f.containsKey("expression")&&f.containsKey("policy"));
        int selected=count(r,"winner",CAP-1);
        List<?> pool=(List<?>)r.get("compared");
        check(selected<pool.size());
        List<?> original=list(pool.get(selected),3);
        Map<String,Object> arm=row(r.get("arm"));
        check(arm.size()==4&&ROLE.equals(arm.get("removed"))&&original.get(0).equals(arm.get("remaining")));
        double tau=finite(arm.get("fitTemperature")),cut=finite(arm.get("margin"));
        check(tau>=.05&&tau<=finite(original.get(2))&&cut>=.04&&cut<=BirthGateR27.MAX_THRESHOLD_R24);
        int n=count(f,"vetoFullRows",MAX_ROWS);
        check(n==train-fit);
        List<?> pair=list(f.get("vetoGainNats"),2),loss=list(r.get("controlLossNats"),2),
                advantages=list(r.get("incrementNats"),2);
        double zero=StrictMath.log(10),a=finite(pair.get(0)),b=finite(pair.get(1));
        double l=finite(loss.get(0)),h=finite(loss.get(1));
        double first=l-(n/2*zero-a),second=h-((n-n/2)*zero-b);
        check(l>=0&&h>=0&&a<=n/2*zero&&b<=(n-n/2)*zero&&close(n*(zero-finite(f.get("vetoLogLoss"))),a+b));
        check(close(finite(advantages.get(0)),first)&&close(finite(advantages.get(1)),second));
        boolean passed=clears(first,second);
        check(Boolean.valueOf(passed).equals(r.get("bothImproved")));
        if(f.containsKey("referenceVeto"))check(Boolean.valueOf(!passed).equals(f.get("referenceVeto")));
        if("SEND_TO_BIRTH_GATE".equals(f.get("result"))){
            check(f.containsKey("referenceVeto")&&a>0&&b>0&&a+b>=StrictMath.log(1.+count(f,"tested",Integer.MAX_VALUE))
                    &&finite(f.get("weakestGainNats"))>0);
        }
    }
}
