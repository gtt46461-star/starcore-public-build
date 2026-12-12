package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Receives verified historical draws on stdin. Only aggregates leave the process. */
public final class RecordedAtomsR24 {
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
    static Map<String,Object> verify(ReplayDatasetR27 d)throws Exception{
        long t=System.nanoTime(),asOf=0;
        for(long seen:d.knownAtR31)asOf=Math.max(asOf,seen);
        AtomInputPlanR23 p=AtomInputPlanR23.prepare(d,asOf);
        ReplayDatasetR27 reopened=ReplayDatasetR27.originalBytesR31(p.payload());
        require(p.planHash.equals(AtomInputPlanR23.prepare(reopened,asOf).planHash));
        SplitR27 split=SplitR27.of(d,null);
        int dense=0,skipped=0,late=0,serial=0;
        java.security.MessageDigest md=java.security.MessageDigest.getInstance("SHA-256");
        long preceding=0;
        for(int i=24;i<split.selectTo;i++){
            long at=d.openTimeR31[i]-5000;
            int w=0;
            while(w<480&&i>w&&d.ordinals[i-w-1]+w+1==d.ordinals[i]&&d.recordedDrawKnownByR341(i-w-1,at))w++;
            if(w<24){skipped++;continue;}
            if(!d.recordedDrawKnownByR341(i,i<split.trainTo?p.trainBoundary:p.boundary)){late++;continue;}
            require(p.sourceRow(dense)==i&&p.depth(dense)==w&&p.issue(dense).equals(d.issues[i]));
            require((dense<p.trainRows)==(i<split.trainTo));
            if(preceding>=at)serial++;
            preceding=d.knownAtR31[i];
            com.ethk3.novaonepro.AtomReplayR27.VisibleFrame exact=p.frame(dense);
            com.ethk3.novaonepro.AtomReplayR27.VisibleFrame external=
                com.ethk3.novaonepro.AtomReplayR27.buildAsOf(reopened,i,at);
            require(exact.lastKnownAt<=at&&exact.historyHash.equals(external.historyHash));
            require(Arrays.deepEquals(exact.frame.values,external.frame.values)
                    &&Arrays.deepEquals(exact.frame.present,external.frame.present)
                    &&Arrays.deepEquals(exact.frame.k3,external.frame.k3));
            for(int pos=0;pos<10;pos++){
                int num=d.draws[i][pos];
                require(exact.frame.actual[pos]==num&&exact.frame.position[pos]==pos+1
                    &&exact.frame.hit[pos]==(Arrays.binarySearch(exact.frame.k3[pos],num)>=0?1:0));
            }
            md.update(p.clock(dense).getBytes("UTF-8"));md.update(exact.historyHash.getBytes("UTF-8"));
            dense++;
        }
        require(dense==p.rows()&&skipped==p.shortOrLate&&late==p.lateTrainLabels+p.lateSelectLabels);
        Map<String,Object> v=new TreeMap<>();
        v.put("scope","REUSED_HISTORY_ONLY");v.put("future",false);v.put("dataset",d.datasetHash);
        v.put("plan",p.planHash);v.put("clocks",HashingSU1.bytes(md.digest()));
        v.put("readback",dense);v.put("positions",dense*10);v.put("train",p.trainRows);v.put("select",p.selectRows);
        v.put("initial",24);v.put("shortOrLate",skipped);v.put("lateLabels",late);
        v.put("blockedIfSerial",serial);v.put("elapsedMs",(System.nanoTime()-t)/1000000);
        return v;
    }
}
