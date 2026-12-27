package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.check;
import static com.ethk3.novaonepro.strategyv2.MatrixReceiptR24.n;

/** Selection has a single set of exposed labels per cohort. The stability
 * tie-breaker can actually read the older prefix, even on a failed test.
 * Replay preparation does not constitute new independent evidence. */
final class SelectionExposureR35 {
    static final String PROTOCOL="R35_SELECT_EXPOSED_1";
    static final int[] WINDOWS={500,1500,Integer.MAX_VALUE};
    final int first,end;
    final int[] starts=new int[3];
    private final BitSet seen=new BitSet(),primary=new BitSet(),prior=new BitSet();
    private final List<Object> rounds=new ArrayList<>();
    private int bypass,turn;

    SelectionExposureR35(SplitR27 split){
        first=split.selectFrom;end=split.selectTo;
        check(first>=0&&end>=first&&end<=1_000_000);
        for(int i=0;i<3;i++)starts[i]=Math.max(first,end-WINDOWS[i]);
    }
    void primary(ReplayEvaluatorR27.Trace trace){read(primary,trace,starts[turn],end);}
    void older(ReplayEvaluatorR27.Trace trace){bypass++;read(prior,trace,first,starts[turn]);}
    private void read(BitSet out,ReplayEvaluatorR27.Trace t,int from,int to){
        check(t.from<=from&&to<=t.to&&to<=t.skipped.length);
        for(int i=from;i<to;i++)if(!t.skipped[i])out.set(i-first);
    }
    boolean finish(int entered){
        int before=seen.cardinality();
        seen.or(primary);seen.or(prior);
        int delta=seen.cardinality()-before;
        rounds.add(Arrays.asList(starts[turn],end,bypass,encode(primary),encode(prior),delta,seen.cardinality(),entered));
        turn++;bypass=0;primary.clear();prior.clear();
        return delta>0;
    }
    private static String encode(BitSet mask){return Base64.getEncoder().encodeToString(mask.toByteArray());}
    private static BitSet decode(Object raw,int min,int max){
        check(raw instanceof String&&((String)raw).length()<=4*((max+23)/24));
        BitSet set=BitSet.valueOf(Base64.getDecoder().decode((String)raw));
        check(encode(set).equals(raw)&&set.length()<=max&&(set.isEmpty()||set.nextSetBit(0)>=min));
        return set;
    }
    private static String hash(Object dataset,int gen,List<?> values){
        return StatsR27.sha256(JsonR27.write(Arrays.asList(PROTOCOL,dataset,gen,values)));
    }
    List<?> record(String dataset,int gen){
        while(turn<3)finish(0);
        var values=Arrays.asList(first,end,rounds);
        return Arrays.asList(values,hash(dataset,gen,values));
    }
    static final class Reader {
        final int first,end;
        private final List<?> rounds;
        private final BitSet seen=new BitSet();
        int turn;
        Reader(Object raw,String dataset,int gen){
            var pair=list(raw,2);
            var values=list(pair.get(0),3);
            check(hash(dataset,gen,values).equals(pair.get(1)));
            first=n(values,0);end=n(values,1);check(first<=end);
            rounds=list(values.get(2),3);
        }
        private static List<?> list(Object o,int size){
            check(o instanceof List&&((List<?>)o).size()==size);
            return (List<?>)o;
        }
        int advance(int entered,int passed){
            var r=list(rounds.get(turn),8);
            int from=n(r,0),count=n(r,2),before=seen.cardinality();
            check(from==Math.max(first,end-WINDOWS[turn])&&end==n(r,1)&&n(r,7)==entered&&count<=passed);
            BitSet main=decode(r.get(3),from-first,end-first);
            BitSet prior=decode(r.get(4),0,from-first);
            check((entered>0||main.isEmpty())&&(count>0||prior.isEmpty())&&(count==0||from>first));
            seen.or(main);seen.or(prior);
            int delta=seen.cardinality()-before;
            check(delta==n(r,5)&&seen.cardinality()==n(r,6));
            turn++;
            return delta;
        }
    }
}
