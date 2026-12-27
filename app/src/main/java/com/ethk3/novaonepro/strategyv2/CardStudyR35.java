package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.CardTreeR35.hash;
import static com.ethk3.novaonepro.strategyv2.CardRowsR35.require;

/** A bounded TRAIN study invoked by the existing generation worker. A
 * completed allocation can nominate one ordinary cold board search on a
 * later call. The search cannot read the probe votes or carry weights,
 * confirmations, ancestry credit or any decision rights into that policy. */
final class CardStudyR35 {
    static final String KEY="causalCardStudyR35";
    private static final int SEATS=8;
    private static final long HEAP=12L<<20;
    private final BoardGrowthR24 board;
    private final String source;
    private final Map<String,Object> result=new LinkedHashMap<>();
    private final Map<String,Object> report;
    private String route;
    private long seed;
    CardStudyR35(BoardGrowthR24 board,String source,Map<String,Object> stats){
        this.board=board;this.source=source;report=stats;
        result.put("scope","TRAIN");result.put("formal",false);
        result.put("generation",board.generation);result.put("dataset",board.c.data.datasetHash);
    }
    private CardPublicationR35.Prepared stop(String reason){
        result.put("outcome",reason);save();return null;
    }
    private void save(){report.put(KEY,Arrays.asList(result,hash(result)));}
    static long units(int slots){
        // Fixed plus adaptive, cold plus post-fit, both possible removals.
        // Cap also covers the two fixed teachers and previous frozen fields.
        final long rows=CardWindowR35.WIDTH+CardWindowR35.N;
        return rows*(6L*65536+2L*slots*5*4096);
    }
    CardPublicationR35.Prepared advance(SQLiteDatabase reader){
        var c=board.c;
        if(c.labels!=c.data.draws||!c.data.foldsR35||source==null||source.isEmpty())return stop("UNPINNED_CONTEXT");
        if(c.split.trainSize()<CardWindowR35.WIDTH+CardWindowR35.N+CardRowsR35.HISTORY)
            return stop("WAIT_INPUT");
        var tail=new CardPublicationR35.Tail(reader);
        if(c.data.ordinals[c.split.trainTo-1]-tail.last<CardWindowR35.WIDTH)return stop("WAIT_FRESH_CALENDAR");
        long cost=units(SEATS);
        if(!board.budget.quoteR24(cost,cost,false))return stop("WAIT_BUDGET");
        var memory=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                HEAP,()->Thread.currentThread().isInterrupted());
        if(!memory.acquired())return stop("WAIT_RESEARCH_MEMORY");
        try(var lease=memory.lease){
            var window=CardWindowR35.first(c.data,c.split);
            if(window==null||window.next(CardPublicationR35.after(window,tail.last))==null)return stop("WAIT_LEGAL_FRAME");
            if(!board.budget.reserveComparisonR24(KEY,cost))return stop("WAIT_BUDGET");
            result.put("units",cost);
            CardFactoryR35.History h;
            try{
                h=CardPublicationR35.open(reader,window,source,SEATS,null);
            }catch(IllegalArgumentException invalid){
                if(!"R35_CARD_INPUT".equals(invalid.getMessage()))throw invalid;
                return stop("QUARANTINE_CHANGED_PREFIX_OR_CHECKPOINT");
            }
            var factory=new CardFactoryR35(window,h,source,SEATS);
            factory.run();
            var page=new CardPublicationR35.Prepared(factory);
            result.put("receipt",page.receipt);result.put("round",factory.round);
            result.put("previous",h.parentDigest);result.put("outcome",factory.outcome);
            result.put("read",h.plan.key);result.put("next",factory.next.key);
            if(factory.field!=null){
                result.put("first",factory.firstUse);
                route=h.route;seed=factory.seed;
                if(route!=null)result.put("requested",route);
            }
            save();
            return page;
        }
    }
    boolean requested(){return route!=null;}
    PolicySpecR27 commission(){
        require(requested()&&!result.containsKey("attempt"));
        var draft=board.create(new StatsR27.SplitMix(seed),null,null,route);
        if(draft!=null){
            require(BoardProgramR24.contract(draft)&&draft.meta!=null&&draft.meta.parents.isEmpty()
                    &&draft.meta.generation==board.generation);
            result.put("draft",draft.policyHash());
        }
        result.put("attempt",draft==null?"NO_PRODUCT":"SUBMITTED");save();
        return draft;
    }
    static void checkDraft(Map<String,Object> stats,List<EvolutionLoopR27.Pending> pending,EvalContextR27 c,int generation){
        if(!stats.containsKey(KEY))return;
        List<?> page=(List<?>)stats.get(KEY);
        var row=(Map<?,?>)page.get(0);
        require(page.size()==2&&hash(row).equals(page.get(1))&&"TRAIN".equals(row.get("scope"))
                &&Boolean.FALSE.equals(row.get("formal"))&&c.data.datasetHash.equals(row.get("dataset"))
                &&((Number)row.get("generation")).intValue()==generation);
        if(row.get("draft")==null)return;
        for(var p:pending)if(p.spec!=null&&p.spec.policyHash().equals(row.get("draft"))){
            require(BoardProgramR24.contract(p.spec)&&p.spec.meta!=null&&p.spec.meta.parents.isEmpty()
                    &&p.spec.meta.generation==generation);return;
        }
        throw new IllegalStateException("R35_CARD_DRAFT_MISSING");
    }
}
