package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * A TRAIN selector spends both veto blocks, even when it loses. Keep the
 * last issue per executable parent in the private cursor. A new fit may
 * overlap old development data, but neither veto block may overlap one
 * already opened for that parent. No SELECT or confirmation label is read.
 */
final class BoardTrialHistoryR35 {
    static final String KEY="boardVetoCursorR35", RANGE="vetoIssuesR35";
    private static final String ABI="R35_BOARD_TRAIN_VETO_1";
    // Bound the private cursor even for unending mobile research. Only
    // compact expired entries. Never evict an active veto to make room.
    static final int CAPACITY=256;
    private final Map<String,Long> through=new TreeMap<>();
    private long closed=Long.MIN_VALUE;
    private String last;
    private static void check(boolean ok){
        if(!ok)throw new IllegalStateException("R35_BOARD_VETO_CURSOR");
    }
    private static long integer(Object x){
        check(x instanceof Long||x instanceof Integer);
        return ((Number)x).longValue();
    }
    private static String hash(Object x){return StatsR27.sha256(ABI+JsonR27.write(x));}
    private static String id(Object x){
        check(x instanceof String&&((String)x).matches("[0-9a-f]{64}"));
        return (String)x;
    }
    private BoardTrialHistoryR35(Map<String,Object> stats){
        if(!stats.containsKey(KEY))return;
        check(stats.get(KEY) instanceof List);
        var raw=(List<?>)stats.get(KEY);
        check(raw.size()==5&&ABI.equals(raw.get(0))&&raw.get(2) instanceof Map);
        closed=integer(raw.get(1));
        var entries=(Map<?,?>)raw.get(2);
        check(!entries.isEmpty()&&entries.size()<=CAPACITY);
        for(var entry:entries.entrySet()){
            long n=integer(entry.getValue());
            check(n>closed);
            through.put(id(entry.getKey()),n);
        }
        last=id(raw.get(3));
        check(hash(raw.subList(0,4)).equals(raw.get(4)));
    }
    private Object snapshot(){
        var row=new ArrayList<Object>(Arrays.asList(ABI,closed,new TreeMap<>(through),last));
        row.add(hash(row));
        return row;
    }
    private boolean permits(String parent,long first){
        if(first<=through.getOrDefault(parent,closed))return false;
        // Pruning is local to this proposed transaction. If the study
        // cannot run, no bound or receipt is written to genStats.
        if(through.size()<CAPACITY||through.containsKey(parent))return true;
        for(long n:through.values())if(n<first)return true;
        return false;
    }
    private void record(String parent,long first,long end,Object trial){
        check(first<=end&&permits(parent,first));
        if(!through.containsKey(parent)&&through.size()==CAPACITY){
            closed=Collections.min(through.values());
            through.values().removeIf(v->v<=closed);
        }
        through.put(parent,end);
        last=hash(trial);
    }
    static BoardTrialHistoryR35 open(Map<String,Object> stats){return new BoardTrialHistoryR35(stats);}
    private Integer boundary;
    private int cut(BoardGrowthR24 g){
        if(boundary==null){
            var split=g.c.split;
            boundary=new BoardCalendarR24(g.c,split.trainFrom,split.trainTo,
                    BoardProgramR24.MAX_LAG+1,24).cut(1,2);
        }
        return boundary;
    }
    boolean available(BoardGrowthR24 g,PolicySpecR27 p){
        if(through.isEmpty())return true;
        if(g.c.split.trainSize()<600||ReplayEvaluatorR27.allowedRowsR24(g.c.split.trainTo)!=g.c.split.trainTo)
            return false;
        String parent=p.policyHash();
        if(closed==Long.MIN_VALUE&&through.size()<CAPACITY&&!through.containsKey(parent))return true;
        return permits(parent,g.c.data.ordinals[cut(g)]);
    }
    static void spent(BoardGrowthR24 g,Map<String,Object> trial,int first,int end){
        long from=g.c.data.ordinals[first],to=g.c.data.ordinals[end-1];
        trial.put(RANGE,Arrays.asList(from,to));
        // Copy on write. stepBirth rolls back by restoring the previous
        // map on a suspended, cancelled or faulted generation.
        var cursor=open(g.stats);
        cursor.record(id(trial.get("parent")),from,to,trial);
        g.stats.put(KEY,cursor.snapshot());
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c){
        return carry(stats,c,-1);
    }
    static Object carry(Map<String,Object> stats,EvalContextR27 c,int expectedGeneration){
        var cursor=open(stats);
        Object raw=stats.get(BoardTimingR24.KEY);
        if(raw==null)return stats.get(KEY);
        check(raw instanceof Map);
        var row=(Map<?,?>)raw;
        boolean tested="VETO".equals(row.get("state"))||"PROPOSED".equals(row.get("state"));
        if(!tested){
            check(!row.containsKey(RANGE)&&!row.containsKey("blocks")&&!row.containsKey("tested"));
            return stats.get(KEY);
        }
        String parent=id(row.get("parent")),dataset=id(row.get("dataset"));
        int gen=Math.toIntExact(integer(row.get("generation")));
        check(gen>=1&&(expectedGeneration<0||gen==expectedGeneration));
        check(!stats.containsKey("datasetHash")||dataset.equals(stats.get("datasetHash")));
        check("H_TRAIN".equals(row.get("scope"))&&"I13".equals(row.get("family"))
                &&Boolean.FALSE.equals(row.get("formal"))&&Boolean.FALSE.equals(row.get("independent")));
        boolean same=c.data.datasetHash.equals(dataset);
        check(row.get("cuts") instanceof List);
        var cuts=(List<?>)row.get("cuts");
        check(cuts.size()==4);
        int start=Math.toIntExact(integer(cuts.get(0))),fit=Math.toIntExact(integer(cuts.get(1))),
                mid=Math.toIntExact(integer(cuts.get(2))),end=Math.toIntExact(integer(cuts.get(3)));
        check(start>=0&&start<fit&&fit<mid&&mid<end&&end-start>=600);
        if(same){
            check(start==c.split.trainFrom&&end==c.split.trainTo);
            var calendar=new BoardCalendarR24(c,start,end,BoardProgramR24.MAX_LAG+1,24);
            check(fit==calendar.cut(1,2)&&mid==calendar.cut(3,4));
        }
        if(!row.containsKey(RANGE)){
            // An old snapshot has no digest of the veto blocks. Recompute
            // the verdict before accepting it. Never remap old offsets into
            // a different dataset or reopen an unlocatable parent's trial.
            check(!stats.containsKey(KEY));
            BoardActionNoteR24.append(new StringBuilder(),stats,gen,dataset);
            long bound=same?c.data.ordinals[end-1]:DevelopmentPairsR35.previousTrainUpperBound(stats,dataset,gen);
            cursor.record(parent,same?c.data.ordinals[fit]:bound,bound,row);
            return cursor.snapshot();
        }
        check(row.get(RANGE) instanceof List);
        var issues=(List<?>)row.get(RANGE);
        check(issues.size()==2);
        long from=integer(issues.get(0)),to=integer(issues.get(1));
        check(from<to&&Objects.equals(cursor.through.get(parent),to)&&hash(row).equals(cursor.last));
        if(same)check(c.data.ordinals[fit]==from&&c.data.ordinals[end-1]==to);
        return stats.get(KEY);
    }
}
