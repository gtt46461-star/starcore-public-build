package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** Read-only R09 orientation: the first index is the parent, the second the child.
 * Each side can tie independently. Such a date has no joint cell. */
public final class ExpertChoicesR24 {
    private ExpertChoicesR24(){}
    private static void check(boolean ok){
        if(!ok)throw new IllegalArgumentException("R09_BOARD_COUNTS");
    }
    private static int count(Object value){
        check(value instanceof Long||value instanceof Integer);
        long n=((Number)value).longValue();
        check(n>=0&&n<=Integer.MAX_VALUE);
        return (int)n;
    }
    private static List<?> items(Object value,int n){
        check(value instanceof List&&((List<?>)value).size()==n);
        return (List<?>)value;
    }
    public static List<Integer> read(Map<?,?> p){
        check(Boolean.TRUE.equals(p.get("gateVerifiedR24"))&&
                ExpertFieldGainR24.ABI.equals(p.get("jointLossR24"))&&count(p.get("position"))==0);
        int all=count(p.get("matchedBoards")),both=count(p.get("rankedBoards"));
        int changes=count(p.get("siteDifferences")),scored=count(p.get("n"));
        check(changes<=both&&both<=all&&scored<=all&&scored==64L*count(p.get("completeBlocks")));
        List<?> totals=items(p.get("siteChoicesR24"),20),pairs=items(p.get("sitePairsR24"),100);
        List<Integer> result=new ArrayList<>(100);
        long left=0,right=0,sum=0,off=0;
        long[] rows=new long[10],cols=new long[10];
        for(int i=0;i<100;i++){
            int n=count(pairs.get(i));
            result.add(n);sum+=n;rows[i/10]+=n;cols[i%10]+=n;
            if(i/10!=i%10)off+=n;
        }
        for(int j=0;j<10;j++){
            int a=count(totals.get(j*2)),b=count(totals.get(j*2+1));
            check(rows[j]<=a&&cols[j]<=b);
            left+=a;right+=b;
        }
        check(sum==both&&off==changes&&left+right-both<=all);
        return Collections.unmodifiableList(result);
    }
}
