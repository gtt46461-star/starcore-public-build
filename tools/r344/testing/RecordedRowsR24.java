package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Receives verified historical draws on stdin. Only aggregates leave the process. */
public final class RecordedRowsR24 {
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
    static Map<String,Object> verify(ReplayDatasetR27 d){
        int[] counts={0,0,0},excluded={0,0,0};
        SplitR27 split=SplitR27.of(d,null);
        long asOf=d.knownAtR31[d.size()-1];
        for(int i=0;i<split.selectTo;i++){
            int role=i<split.trainTo?0:1;
            if(i<24){excluded[0]++;continue;}
            long at=d.openTimeR31[i]-5000;
            CausalRowsR24.Window w=d.causal.window(i,480,at,"ATOM/R23");
            if(w.contiguous<24){excluded[1]++;continue;}
            if(!d.causal.label(i)||d.knownAtR31[i]>asOf){excluded[2]++;continue;}
            counts[role]++;
            if(w.contiguous>=128)counts[2]++;
        }
        require(counts[0]+counts[1]+excluded[0]+excluded[1]+excluded[2]==split.selectTo);
        Map<String,Object> result=d.causal.report(asOf);
        result.put("exclusionInitialShortLate",excluded);
        result.put("countsTrainSelectAtLeast128",counts);
        result.put("sealedAvailable",split.holdoutAvailable);
        result.put("sourceRows",d.size());
        result.put("independentFuture",false);
        return result;
    }
}
