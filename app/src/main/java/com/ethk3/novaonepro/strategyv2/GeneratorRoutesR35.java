package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;

/**
 * One ordered origin for every draft in the real creation loop, including
 * fallback, empty and vetoed calls. A seat occupied by a null draft and a
 * failed attempt that took no seat are deliberately different. Neither can
 * claim a replay. No generator is called to reconstruct its provenance.
 */
final class GeneratorRoutesR35 {
    static final String KEY="generatorRoutesR35";
    private static final String ABI="GENERATOR_TRIAL_1";
    final List<PolicySpecR27> drafts=new ArrayList<>();
    private final List<List<Object>> calls=new ArrayList<>();
    private final int base;
    GeneratorRoutesR35(int before){base=before;}
    private static void check(boolean valid){
        if(!valid)throw new IllegalStateException("R35_GENERATOR_ROUTE");
    }
    private static String identity(PolicySpecR27 s){
        if(s==null)return null;
        try{return s.policyHash();}
        catch(IllegalArgumentException invalid){
            if(BirthGateR27.candidateContract(s).ok)throw invalid;
            return null;
        }
    }
    private static String producer(PolicySpecR27 s){return s==null||s.meta==null?null:s.meta.operator;}
    private void submit(String channel,String selection,PolicySpecR27 s,boolean seat){
        calls.add(Arrays.asList(channel,selection,seat?base+drafts.size():-1,producer(s),identity(s)));
        if(seat)drafts.add(s);
    }
    void reserve(String channel,String selection,PolicySpecR27 s){submit(channel,selection,s,true);}
    boolean offer(String channel,String selection,PolicySpecR27 s){
        submit(channel,selection,s,s!=null);return s!=null;
    }
    void group(String channel,String selection,List<PolicySpecR27> list){
        if(list.isEmpty())offer(channel,selection,null);
        for(var child:list)reserve(channel,selection,child);
    }
    void publish(Map<String,Object> stats,String dataset,int g){
        var body=new LinkedHashMap<String,Object>();
        body.put("generation",g);body.put("dataset",dataset);body.put("start",base);
        body.put("count",drafts.size());body.put("calls",calls);
        if(stats.containsKey(BranchBudgetR35.KEY))body.put("branches",BranchBudgetR35.seal(stats));
        stats.put(KEY,Arrays.asList(body,seal(body)));
    }
    private static String seal(Map<?,?> m){return StatsR27.sha256(ABI+JsonR27.write(m));}
    static boolean checked(Map<?,?> stats,String digest){
        if(!(stats.get(KEY) instanceof List))return false;
        var routes=(List<?>)stats.get(KEY);
        return routes.size()==2&&digest.equals(routes.get(1))&&digest.equals(seal((Map<?,?>)routes.get(0)));
    }
    private static int integer(Object number){
        check(number instanceof Long||number instanceof Integer);
        return Math.toIntExact(((Number)number).longValue());
    }

    /** Reopen the exact same ordered calls, then bind each one to a draft.
     * No contribution is inferred for pre-upgrade generation snapshots. */
    static final class Index{
        final String root;
        final int[] attempts;
        Index(String root,int size){
            this.root=root;attempts=new int[size];Arrays.fill(attempts,-1);
        }
        void bind(Map<String,Object> row,int slot){
            if(attempts[slot]>=0)row.put("attempt",attempts[slot]);
        }
    }
    @SuppressWarnings("unchecked")
    static Index open(Map<String,Object> stats,String dataset,int g,List<Pending> pending){
        if(!stats.containsKey(KEY))return new Index(null,pending.size());
        var page=(List<?>)stats.get(KEY);
        var body=(Map<?,?>)page.get(0);
        check(page.size()==2&&seal(body).equals(page.get(1))&&dataset.equals(body.get("dataset"))
                &&g==integer(body.get("generation")));
        int next=integer(body.get("start")),count=integer(body.get("count"));
        check(next>=0&&count>=0&&count==integer(stats.get("submittedProposals"))&&next<=pending.size()-count);
        int through=next+count;
        var result=new Index((String)page.get(1),pending.size());
        var calls=(List<List<?>>)body.get("calls");
        if(body.containsKey("branches")||stats.containsKey(BranchBudgetR35.KEY)){
            check(BranchBudgetR35.seal(stats).equals(body.get("branches")));
            BranchBudgetR35.reopen(stats,calls);
        }
        var draws=(List<Map<?,?>>)((Map<?,?>)stats.get(OperatorBudgetR24.KEY)).get("trials");
        int draw=0;
        for(int i=0;i<calls.size();i++){
            CooperativeContinuationR26.poll();
            var row=calls.get(i);
            check(row.size()==5&&row.get(0) instanceof String&&row.get(1) instanceof String);
            int slot=integer(row.get(2));
            if("MUTATION".equals(row.get(0))){
                check(draw<draws.size());
                var ticket=draws.get(draw++);
                check(slot==integer(ticket.get("slot"))&&row.get(1).equals(ticket.get("picked"))
                        &&Objects.equals(row.get(3),ticket.get("producedBy"))&&Objects.equals(row.get(4),ticket.get("proposal")));
            }
            if(slot<0){check(slot==-1&&row.get(3)==null&&row.get(4)==null);continue;}
            check(slot==next++&&slot<through);
            var child=pending.get(slot).spec;
            check(Objects.equals(row.get(4),identity(child))
                    &&(child==null&&row.get(4)==null||Objects.equals(row.get(3),producer(child))));
            result.attempts[slot]=i;
        }
        check(next==through&&draw==draws.size());
        return result;
    }
}
