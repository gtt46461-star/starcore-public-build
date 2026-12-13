package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Receives verified historical draws on stdin. Only aggregates leave the process. */
public final class RankHistoryR24 {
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
    private static Map<String,Object> verify(ReplayDatasetR27 d)throws Exception{
        long at=0;
        for(long t:d.knownAtR31)at=Math.max(at,t);
        AtomInputPlanR23 p=AtomInputPlanR23.prepare(d,at);
        AtomNetSessionR30 a=AtomNetSessionR30.rankedR24(p,0);
        AtomNetSessionR30 b=AtomNetSessionR30.causal(p,0);
        require(a.input==b.input&&a.selectCount==b.selectCount&&!a.datasetHash.equals(b.datasetHash));
        List<AtomNetTrainerR27.Sample> rows=new ArrayList<>();
        for(int i=0;i<p.rows();i++){
            ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
            require(AtomNetRuntimeR30.appendPositionInputs(batch,p,a)==10);
            String hashes=(String)batch.ops.get(10).args[9];
            require(p.sourceRow(i)<p.selectTo);
            for(int j=0;j<10;j++){
                Object[] v=batch.ops.get(j).args;
                String key=(String)v[2];
                AtomInputStoreR24.verify(p,Collections.singletonMap(i,hashes),i*10+j,key,
                        AtomNetPublicationR31.sampleHash(v));
                double[] x=new double[a.input];
                try(DataInputStream in=new DataInputStream(new ByteArrayInputStream((byte[])v[4]))){
                    for(int k=0;k<x.length;k++)x[k]=in.readDouble();
                    require(in.read()==-1);
                }
                int cls=(Integer)v[6];
                require(cls+1==d.draws[p.sourceRow(i)][j]);
                rows.add(new AtomNetTrainerR27.Sample(x,(Integer)v[5],cls,AtomNetSessionR30.eventKey(key,j+1)));
            }
            a.cachePeriod++;b.cachePeriod++;
            a.materializedSamples+=10;b.materializedSamples+=10;
        }
        Map<String,Object> result=new TreeMap<>();
        result.put("scope","EXPOSED_HISTORICAL_DEVELOPMENT_ONLY");
        result.put("plan",p.planHash);result.put("train",p.trainRows);result.put("select",p.selectRows);
        result.put("holdoutInputs",0);
        result.put("independent",false);result.put("certificates",0);
        for(AtomNetSessionR30 s:new AtomNetSessionR30[]{b,a}){
            List<Object> passes=new ArrayList<>();
            int chosen=0;
            long start=System.nanoTime();
            while(!s.ready()){
                int e=s.epoch;
                double prior=s.best;
                require(s.units<100000);
                s.work(rows::get);
                if(s.epoch!=e){
                    if(s.best<prior)chosen=s.epoch;
                    if(s.ranking!=null){
                        String text=s.ranking.receipt;
                        require(text!=null);
                        passes.add(JsonR27.parse(text));
                    }
                }
            }
            long elapsed=System.nanoTime()-start;
            byte[] session=s.encode();
            AtomNetSessionR30 restored=AtomNetSessionR30.decode(session,StatsR27.sha256(session));
            require(Arrays.equals(session,restored.encode())&&restored.consumableR31());
            AtomNetR27 reopened=AtomNetR27.decode(restored.trainer.net.encode());
            RankEvaluationR24 evaluate=new RankEvaluationR24();
            RankControlsR24 controls=new RankControlsR24();
            double effective=0;
            for(int j=s.trainCount;j<rows.size();j++){
                AtomNetTrainerR27.Sample row=rows.get(j);
                AtomNetR27.Out out=reopened.rawR24(row.x);
                evaluate.observe(row,out,s.input);
                controls.observe(reopened,row,out);
                double hit=reopened.forward(row.x,null).pHit;
                effective+=Math.pow(row.y-hit,2);
            }
            evaluate.requireComplete(s.selectCount);
            Map<String,Object> run=new TreeMap<>();
            run.put("input",evaluate.source);
            run.put("epoch",chosen);run.put("epochsRun",s.epoch);run.put("actualBatches",s.step);
            run.put("selectedAdam",reopened.updatesR24());run.put("elapsedNanos",elapsed);
            run.put("ce",evaluate.cross.mean);run.put("rawBinaryLogLoss",evaluate.mean(RankEvaluationR24.RAW_LL));
            run.put("halfBrier",evaluate.mean(RankEvaluationR24.HALF_BR));
            run.put("effectiveBinaryBrier",effective/s.selectCount);
            run.put("effectiveFrequencyFallback",reopened.referenceHitReadoutR341());
            run.put("rankedK3Rate",evaluate.mean(RankEvaluationR24.HIT));run.put("ece",evaluate.calibration());
            run.put("selectedModel",StatsR27.sha256(reopened.encode()));
            run.put("order",RankSelectionR24.orderHash(s.order));
            run.put("cuts",controls.summary(reopened,evaluate));
            if(s.ranking!=null){
                require(evaluate.stream.equals(s.ranking.winner.stream));
                require(controls.digest.equals(s.ranking.controls.digest)&&controls.rows==s.selectCount);
                require(Math.abs(effective/s.selectCount-evaluate.appliedBrier())<1e-12);
                require(chosen==s.ranking.selected);
                require(reopened.updatesR24()==chosen*((s.trainCount+63)/64));
                require(evaluate.source.equals(((Map<?,?>)result.get("binary")).get("input")));
                run.put("validation",evaluate.summary());run.put("passes",passes);
            }
            result.put(s.ranking==null?"binary":"rank",run);
        }
        return result;
    }
}
