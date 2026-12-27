package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * One active development partition. The generation sheet retains each
 * original comparison. A changed source starts at the neutral prior. The
 * current checkpoint may reconstruct sums only from these ordered debits.
 */
final class CreditBookR35 {
    static final String KEY="developmentCreditR35", ABI="R35_PAIRED_ALL_PARENT_COST_V1";
    static final int CAP=4096;
    static final String UNBOUND=StatsR27.sha256(ABI);
    private String partition=UNBOUND,previous="";
    private String digest=initial(partition,previous);
    private final Map<String,List<String>> events=new LinkedHashMap<>();
    private final Map<String,double[]> totals=new TreeMap<>();
    private static String initial(String scope,String previous){
        return StatsR27.sha256(JsonR27.write(Arrays.asList(ABI,scope,previous)));
    }
    static String scope(EvalContextR27 ctx,String source){
        var s=ctx.split;
        return StatsR27.sha256(JsonR27.write(Arrays.asList(ABI,PolicySpecR27.SCHEMA,
                OperatorBudgetR24.VERSION,source,ctx.data.datasetHash,ctx.data.provenanceHashR31,
                ctx.cache.sourceForCreditR35(s.selectTo),SplitR27.TRAIN,s.trainFrom,s.trainTo,
                SplitR27.SELECT,s.selectFrom,s.selectTo,labels(ctx))));
    }
    private static String labels(EvalContextR27 ctx){
        if(ctx.labels==ctx.data.draws)return "ORIGINAL";
        String head="CONTROL";
        for(int start=ctx.split.trainFrom;start<ctx.split.selectTo;start+=128){
            ExecutionBudgetR26.poll();
            int end=Math.min(start+128,ctx.split.selectTo);
            head=StatsR27.sha256(head+Arrays.deepToString(Arrays.copyOfRange(ctx.labels,start,end)));
        }
        return head;
    }

    // Source versions start over after process death. Bind both scalar and
    // ten-position programs to their immutable rows instead. Only inspect
    // the permitted development prefix. No inference and no holdout read.
    static String surfaces(ModelSurfaceProviderR30.Source src,int end){
        if(src==ModelSurfaceProviderR30.NONE)return "NO_MODELS";
        var board=src instanceof BoardArchiveR24.Bound?((BoardArchiveR24.Bound)src).joint:src;
        String head="MODELS";
        StringBuilder pending=new StringBuilder(16384);
        for(int i=0;i<end;i++){
            if((i&63)==0)ExecutionBudgetR26.poll();
            for(int p=1;p<=10;p++){
                var s=src.at(i,p);
                if(s!=null)append(pending,i,p,'S',s);
                if(board!=src){
                    var alternate=board.at(i,p);
                    if(alternate!=s&&alternate!=null)append(pending,i,p,'B',alternate);
                }
                if(pending.length()>16000){head=StatsR27.sha256(head+pending);pending.setLength(0);}
            }
        }
        return StatsR27.sha256(head+pending);
    }
    private static void append(StringBuilder dst,int row,int pos,char mode,ModelSurfaceProviderR30.Surface s){
        dst.append(mode).append(row).append('/').append(pos).append('/').append(s.position)
           .append('/').append(s.targetOrdinal).append('/').append(s.modelHash)
           .append('/').append(s.historyHash.length()).append('/').append(s.historyHash)
           .append('/').append(s.probabilityHash).append('/').append(s.trainedThroughOrdinal)
           .append('/').append(s.modelAvailableAt).append('/').append(s.featureThroughOrdinal)
           .append('/').append(s.featureAvailableAt).append('/').append(s.preparedAt)
           .append('/').append(s.frozenAt).append('/').append(s.deadlineAt).append('|');
    }
    boolean bind(String scope){
        if(partition.equals(scope))return false;
        if(!events.isEmpty())previous=digest;
        partition=scope;events.clear();totals.clear();digest=initial(partition,previous);
        return true;
    }
    String partition(){return partition;}
    String proof(){return digest;}
    double support(String op){double[] t=totals.get(op);return t==null?0:t[1];}
    double mean(String op){double[] t=totals.get(op);return t==null?0:t[0]/t[1];}
    boolean full(){return events.size()>=CAP;}
    String key(String op,String parents,String child,String window){
        return StatsR27.sha256(JsonR27.write(Arrays.asList(partition,op,parents,child,window)));
    }
    boolean contains(String id){return events.containsKey(id);}
    boolean book(String op,String id,double gain,double debit){
        if(op==null||op.isEmpty()||!hash(id)||!Double.isFinite(gain)||!Double.isFinite(debit)||debit<0)
            throw new IllegalArgumentException("R35_CREDIT_VALUE");
        var row=Collections.unmodifiableList(Arrays.asList(op,id,Double.toHexString(gain),Double.toHexString(debit)));
        List<String> existing=events.get(id);
        if(existing!=null){
            if(!existing.equals(row))throw new IllegalStateException("R35_CONFLICTING_CREDIT");
            return false;
        }
        if(full())return false;
        double[] t=totals.get(op);
        if(t==null)t=new double[2];
        double next=t[0]+(gain-debit);
        if(!Double.isFinite(next))throw new IllegalArgumentException("R35_CREDIT_NONFINITE_SUM");
        String head=StatsR27.sha256(digest+JsonR27.write(row));
        events.put(id,row);t[0]=next;t[1]++;totals.put(op,t);digest=head;
        return true;
    }
    void write(Map<String,Object> m){
        Map<String,Object> aggregate=new TreeMap<>();
        for(var e:totals.entrySet())aggregate.put(e.getKey(),Arrays.asList(e.getValue()[0],e.getValue()[1]));
        m.put("operator",aggregate);m.put("creditedExperiments",new ArrayList<>(events.keySet()));
        Map<String,Object> body=new LinkedHashMap<>();
        body.put("partition",partition);body.put("priorReceipt",previous);body.put("head",digest);
        body.put("events",new ArrayList<>(events.values()));m.put(KEY,body);
    }
    private static boolean hash(String s){return s!=null&&s.matches("[a-f0-9]{64}");}
    private static void require(boolean valid){
        if(!valid)throw new IllegalArgumentException("R35_OPERATOR_CREDIT_PROOF");
    }
    static CreditBookR35 read(Map<?,?> m){
        var b=new CreditBookR35();
        if(!m.containsKey(KEY)){
            // Unpartitioned aggregates can still be audited from the old
            // snapshot. No trusted source, cost or original per-experiment key.
            b.previous=StatsR27.sha256(JsonR27.write(Arrays.asList("PRE_R35",m.get("operator"),m.get("creditedExperiments"))));
            b.digest=initial(b.partition,b.previous);
            return b;
        }
        try{
            Map<?,?> body=(Map<?,?>)m.get(KEY);
            b.partition=(String)body.get("partition");b.previous=(String)body.get("priorReceipt");
            require(hash(b.partition)&&(b.previous.isEmpty()||hash(b.previous)));
            b.digest=initial(b.partition,b.previous);
            List<?> original=(List<?>)body.get("events");
            require(original.size()<=CAP);
            for(Object x:original){
                var r=(List<?>)x;
                require(r.size()==4&&b.book((String)r.get(0),(String)r.get(1),
                        Double.parseDouble((String)r.get(2)),Double.parseDouble((String)r.get(3))));
            }
            Map<String,Object> recomputed=new LinkedHashMap<>();b.write(recomputed);
            for(var e:recomputed.entrySet())require(JsonR27.write(e.getValue()).equals(JsonR27.write(m.get(e.getKey()))));
            return b;
        }catch(ClassCastException|NullPointerException|IllegalStateException rejected){
            throw new IllegalArgumentException("R35_OPERATOR_CREDIT_SHAPE",rejected);
        }
    }
}
