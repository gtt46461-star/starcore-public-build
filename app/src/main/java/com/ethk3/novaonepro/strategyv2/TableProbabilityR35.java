package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import java.util.*;

/** Read the stored wires. No normalization or evaluation with today's model. */
final class TableProbabilityR35 {
    private TableProbabilityR35(){}
    private static long integer(Map<String,Object> row,String name){
        Object n=row.get(name);
        if(!(n instanceof Long))throw new IllegalArgumentException("MISSING_INTEGER_"+name);
        return (long)n;
    }
    static void read(String id,Cursor cursor,Map<String,Object> row){
        int index=cursor.getColumnIndexOrThrow("probabilities");
        byte[] bytes=ProbabilityOriginalR24.raw(cursor,index);
        row.put("probabilityDigestR35",StatsR27.sha256(bytes));
        String expected=null;
        boolean live="T03".equals(id);
        if(live){
            String state=String.valueOf(row.get("freeze_status"));
            long act=integer(row,"act");
            long a=integer(row,"n1"),b=integer(row,"n2"),c=integer(row,"n3");
            if(!"FROZEN".equals(state)){
                if(!("SKIPPED_GAP".equals(state)||"DEADLINE_MISSED".equals(state)||"ABSTAIN_SET_SUPPORT".equals(state))
                        ||act!=0||a!=0||b!=0||c!=0||!ProbabilityOriginalR24.abstention(bytes))
                    throw new IllegalArgumentException("R35_ABSTENTION_ORIGINAL_CONFLICT");
                row.put("probabilityStateR35",state);
                return;
            }
            if((act!=0&&act!=1)||a<1||a>10||b<1||b>10||c<1||c>10||a==b||b==c||a==c)
                throw new IllegalArgumentException("R35_PROBABILITY_INVALID_FROZEN_ACTION");
        }else{
            expected=String.valueOf(row.get("probability_hash"));
        }
        double[] p=ProbabilityOriginalR24.decode(bytes,expected,PitGuardR30.PROB_SUM_TOLERANCE);
        long position=integer(row,"position");
        if(position<1||position>10)throw new IllegalArgumentException("R35_PROBABILITY_POSITION");
        if(!live){
            ModelSurfaceProviderR30.archived((String)row.get("model_hash"),(String)row.get("history_hash"),p,
                    integer(row,"target_ordinal"),integer(row,"trained_through_ordinal"),integer(row,"model_available_at"),
                    integer(row,"feature_through_ordinal"),integer(row,"feature_available_at"),(int)position,
                    integer(row,"prepared_at"),integer(row,"frozen_at"),integer(row,"deadline_at"));
        }
        var values=new ArrayList<Double>(p.length);
        for(double x:p)values.add(x);
        row.put("probabilityVectorR35",values);
        row.put("probabilityStateR35","READ_ORIGINAL");
    }
}
