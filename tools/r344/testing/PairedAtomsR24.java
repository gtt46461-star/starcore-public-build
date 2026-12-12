package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Receives verified historical draws on stdin. Only aggregates leave the process. */
public final class PairedAtomsR24 {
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
    /** Fixed, historical, within-development comparison. H_CONFIRM and OPEN are never opened.
     * All branches predict all ten positions before observing any outcome of this period. */
    static final class Row {
        final AtomNetTrainerR27.Sample[] labels=new AtomNetTrainerR27.Sample[10];
        final int[] base=new int[10];
        final int index;
        Row(ReplayDatasetR27 d,AtomInputPlanR23 plan,int dense){
            index=plan.sourceRow(dense);
            com.ethk3.novaonepro.AtomReplayR27.VisibleFrame v=plan.frame(dense);
            require(v.lastKnownAt<=plan.cutoff(dense));
            AtomPredrawR24.Inputs x=AtomPredrawR24.Inputs.from(v.frame);
            for(int j=0;j<10;j++){
                base[j]=x.frequency[j];
                labels[j]=new AtomNetTrainerR27.Sample(x.values[j],v.frame.hit[j],d.draws[index][j]-1,
                        AtomNetSessionR30.eventKey(d.issues[index],j+1));
            }
        }
        AtomNetTrainerR27.Sample sample(int j,boolean binary){
            AtomNetTrainerR27.Sample s=labels[j];
            return !binary?s:new AtomNetTrainerR27.Sample(s.x,s.y,-1,s.issue);
        }
    }
    static final class Score {
        int n,hit,longest,miss,win,loss,switched,calibratedN;
        long ns;
        int[] at=new int[10],byPosition=new int[10],preN=new int[10],preHits=new int[10];
        double prob,bs,freqBs,ce,multi,after,matchedRaw;
        StringBuilder actions=new StringBuilder();
        void add(Row row,int pos,AtomReliabilityR24.Position p,boolean binary,boolean calibration){
            int y=row.labels[pos].cls;
            int action=binary?p.frequencyK3:p.rankedK3;
            double confidence=binary?p.frequencyHit:p.rankedMass;
            int ok=AtomReliabilityR24.hit(action,y),frequency=row.labels[pos].y;
            int b=AtomReliabilityR24.bin(confidence);
            if(calibration){preN[b]++;preHits[b]+=ok;return;}
            at[pos]++;byPosition[pos]+=ok;
            hit+=ok;win+=ok*(1-frequency);loss+=(1-ok)*frequency;
            if(action!=p.frequencyK3)switched++;
            miss=ok==1?0:miss+1;longest=Math.max(longest,miss);
            actions.append('|').append(row.index).append('/').append(pos+1).append('/').append(action);
            prob+=confidence;bs+=sq(confidence-ok);freqBs+=sq(p.frequencyHit-frequency);
            ce+=p.classLoss(y);multi+=p.classBrier(y);n++;
            Double post=AtomReliabilityR24.calibrated(preN[b],preHits[b]);
            if(post!=null){after+=sq(post-ok);matchedRaw+=sq(confidence-ok);calibratedN++;}
        }
        static double sq(double x){return x*x;}
        Map<String,Object> out(boolean binary){
            require(n>0);
            Map<String,Object> m=new TreeMap<>();
            m.put("actions",n);m.put("hits",hit);m.put("nAtPosition",at);m.put("hitsAtPosition",byPosition);
            m.put("actionHash",HashingSU1.text(actions.toString()));m.put("meanProbability",prob/n);
            m.put("onlyWinVsFrequency",win);m.put("onlyLossVsFrequency",loss);m.put("changedK3",switched);
            m.put("worstMissRun",longest);m.put("brier",bs/n);m.put("frequencyHitBrier",freqBs/n);
            m.put("classLogLoss",binary?null:ce/n);m.put("classBrier",binary?null:multi/n);
            m.put("calibratedN",calibratedN);m.put("calibratedBrier",calibratedN==0?null:after/calibratedN);
            m.put("pairedRawBrier",calibratedN==0?null:matchedRaw/calibratedN);
            return m;
        }
    }
    static AtomNetSessionR30 train(List<Row> grid,ReplayDatasetR27 d,int nt,int ns,boolean binary){
        int end=grid.get(nt+ns-1).index;
        AtomNetSessionR30 s=new AtomNetSessionR30(HashingSU1.fields("R24_HOST_CONTROL",d.datasetHash,""+nt,""+ns,""+binary),
            d.issues[end],d.ordinals[end],182,10*nt,10*ns,0);
        s.materializedSamples=10L*(nt+ns);s.cachePeriod=24+nt+ns;
        while(!s.ready()){s.work(i->grid.get(i/10).sample(i%10,binary));require(s.units<40000);}
        return s;
    }
    static AtomNetSessionR30 reopened(AtomNetSessionR30 s){
        byte[] raw=s.encode();AtomNetSessionR30 next=AtomNetSessionR30.decode(raw,StatsR27.sha256(raw));
        require(Arrays.equals(raw,next.encode()));return next;
    }
    static Map<String,Object> verify(ReplayDatasetR27 d)throws Exception{
        long t=System.nanoTime(),asOf=0;
        for(long seen:d.knownAtR31)asOf=Math.max(asOf,seen);
        AtomInputPlanR23 p=AtomInputPlanR23.prepare(d,asOf);
        int nt=p.trainRows,ns=p.selectRows/3,cut=nt+ns,calEnd=cut+ns;
        List<Row> grid=new ArrayList<>();
        long lastLabel=0;int late=0;
        for(int r=0;r<p.rows();r++){
            Row row=new Row(d,p,r);
            int i=row.index;
            if(r<cut)lastLabel=Math.max(lastLabel,d.knownAtR31[i]);
            grid.add(row);
        }
        long features=System.nanoTime()-t;
        long[] totalNs=new long[5];long[] trainNs=new long[5];
        String[] names={"frequency","frozen","replayOnlyNoNewLabels","binaryOnly","onlineDual"};
        t=System.nanoTime();
        AtomNetSessionR30 live=train(grid,d,nt,ns,false);
        trainNs[1]=trainNs[2]=trainNs[4]=System.nanoTime()-t;
        AtomNetSessionR30 replay=reopened(live);
        AtomNetR27 immutable=live.trainer.net.copy();
        t=System.nanoTime();AtomNetSessionR30 binary=train(grid,d,nt,ns,true);trainNs[3]=System.nanoTime()-t;
        Score[][] scores=new Score[5][12];
        for(Score[] row:scores)for(int j=0;j<12;j++)row[j]=new Score();
        StringBuilder calendar=new StringBuilder();
        int reopens=0,newReads=0,flips=0,scored=0,calN=0,updates=0,settled=0;
        String priorHash="";
        long[] reopenNs=new long[5];int[] readbacks=new int[5];
        String[] evidence={"","","","",""},firstModel=new String[5],lastModel=new String[5];
        double[] uniform={.1,.1,.1,.1,.1,.1,.1,.1,.1,.1};
        for(int r=cut;r<p.rows();r++){
            Row row=grid.get(r);
            int i=row.index;
            long ord=d.ordinals[i];
            if(lastLabel>=p.cutoff(r)){late++;continue;}
            require(live.consumableR31()&&binary.consumableR31()&&live.trainedThroughOrdinal()<ord);
            boolean calibration=r<calEnd;
            if(calibration)calN++;else scored++;
            calendar.append('|').append(i).append('/').append(ord).append('/').append(p.cutoff(r));
            String current=HashingSU1.bytes(live.trainer.net.encode());
            if(!priorHash.isEmpty()&&!current.equals(priorHash))newReads++;
            priorHash=current;
            AtomNetR27[] networks={null,immutable,replay.trainer.net,binary.trainer.net,live.trainer.net};
            AtomReliabilityR24.Position[][] predictions=new AtomReliabilityR24.Position[5][10];
            int[] choices=new int[5];
            for(int branch=0;branch<5;branch++){
                // Verify optimizer bytes and the probabilities actually consumed
                // after reopening, separately from the timed inference.
                if(networks[branch]!=null){
                    long start=System.nanoTime();
                    byte[] currentBytes=networks[branch].encode();
                    String hash=HashingSU1.bytes(currentBytes);
                    if(firstModel[branch]==null)firstModel[branch]=hash;
                    lastModel[branch]=hash;
                    if(branch==1)require(firstModel[branch].equals(hash));
                    if(settled==0||settled%137==1||r==p.rows()-1){
                        AtomNetR27 back=AtomNetR27.decode(currentBytes);
                        require(Arrays.equals(back.encode(),currentBytes));
                        for(int j=0;j<10;j++){
                            AtomNetR27.Out x=back.forward(row.labels[j].x,null),y=networks[branch].forward(row.labels[j].x,null);
                            require(Double.doubleToLongBits(x.pHit)==Double.doubleToLongBits(y.pHit)&&Arrays.equals(x.pClass,y.pClass));
                        }
                        networks[branch]=back;readbacks[branch]++;
                    }
                    reopenNs[branch]+=System.nanoTime()-start;
                }
                t=System.nanoTime();
                for(int j=0;j<10;j++){
                    AtomNetR27.Out out=branch==0?null:networks[branch].forward(row.labels[j].x,null);
                    predictions[branch][j]=new AtomReliabilityR24.Position(out==null?.30:out.pHit,
                            out==null?uniform:out.pClass,row.base[j]);
                }
                choices[branch]=(branch==0||branch==3)?(int)Math.floorMod(ord,10L):
                        AtomReliabilityR24.choose(predictions[branch]);
                totalNs[branch]+=System.nanoTime()-t;
                int at=choices[branch];AtomReliabilityR24.Position selected=predictions[branch][at];
                String identity=branch==0?"ROLLING_FREQUENCY":lastModel[branch];
                int mask=branch==0||branch==3?selected.frequencyK3:selected.rankedK3;
                evidence[branch]=HashingSU1.fields("R24_MODEL_USE",evidence[branch],identity,p.clock(r),""+at,""+mask);
            }
            // Only now disclose the label, once all predictions and positions are fixed.
            for(int branch=0;branch<5;branch++){
                boolean binaryBranch=branch==0||branch==3;
                for(int j=0;j<10;j++)scores[branch][j].add(row,j,predictions[branch][j],binaryBranch,calibration);
                int rotation=(int)Math.floorMod(ord,10L),best=choices[branch];
                scores[branch][10].add(row,rotation,predictions[branch][rotation],binaryBranch,calibration);
                scores[branch][11].add(row,best,predictions[branch][best],binaryBranch,calibration);
            }
            if(!calibration)for(int j=0;j<10;j++)
                if(predictions[1][j].rankedK3!=predictions[4][j].rankedK3)flips++;
            lastLabel=d.knownAtR31[i];settled++;
            String receipt=HashingSU1.fields("R24_REUSED_DATA_ONLY",p.clock(r),d.issues[i]);
            for(int j=0;j<10;j++){
                t=System.nanoTime();
                // Matched no-feedback negative control. Identical update budget and
                // unchanged joint loss, but every example comes from the original TRAIN pool.
                double[][] xs=new double[64][];int[] y=new int[64],cls=new int[64];
                AtomNetTrainerR27 tr=replay.trainer;
                for(int b=0;b<64;b++){
                    AtomNetTrainerR27.Sample z=tr.buffer.get(tr.rng.nextInt(tr.buffer.size()));
                    xs[b]=z.x;y[b]=z.y;cls[b]=z.cls;
                }
                tr.net.trainBatch(xs,y,cls,tr.onlineLr,tr.rng);
                updates++;
                totalNs[2]+=System.nanoTime()-t;t=System.nanoTime();
                binary.online(row.sample(j,true),d.issues[i],ord,j+1,receipt);
                totalNs[3]+=System.nanoTime()-t;t=System.nanoTime();
                live.online(row.labels[j],d.issues[i],ord,j+1,receipt);
                if(j==5&&settled%137==1){
                    live=reopened(live);require(!live.consumableR31());reopens++;
                }
                totalNs[4]+=System.nanoTime()-t;
            }
            t=System.nanoTime();while(!binary.ready())binary.work(z->grid.get(z/10).sample(z%10,true));
            totalNs[3]+=System.nanoTime()-t;t=System.nanoTime();
            while(!live.ready())live.work(z->grid.get(z/10).sample(z%10,false));
            totalNs[4]+=System.nanoTime()-t;
        }
        require(updates==live.trainer.onlineSteps&&updates==binary.trainer.onlineSteps&&updates==settled*10);
        require(scored+calN+cut+late==p.rows());
        Map<String,Object> summary=new TreeMap<>();
        summary.put("scope","REUSED_ARCHIVE_DEVELOPMENT_SUBSPLIT_NO_CONFIRM_NO_FUTURE");
        summary.put("plan",p.planHash);summary.put("featureMs",features/1000000);summary.put("future",false);
        summary.put("calendar",HashingSU1.text(calendar.toString()));summary.put("train",nt);summary.put("earlyStopSelect",ns);
        summary.put("waitingExcluded",late);summary.put("calibration",calN);summary.put("scored",scored);
        summary.put("reopens",reopens);summary.put("newWeightsRead",newReads);summary.put("dualFlipsVsFrozenAll10",flips);
        summary.put("pairedUnits","PER_TARGET_NOT_TEN_INDEPENDENT_FUTURES");
        for(int b=0;b<5;b++){
            Map<String,Object> m=new TreeMap<>();
            m.put("positions",10);m.put("historicalTrainingSteps",b==0?0:b==3?binary.step:live.step);
            m.put("elapsedTrainingMs",trainNs[b]/1000000);m.put("elapsedCompareMs",totalNs[b]/1000000);
            m.put("firstConsumed",firstModel[b]);m.put("lastConsumed",lastModel[b]);
            m.put("modelReadback",evidence[b]);m.put("reopenedModels",readbacks[b]);m.put("verificationNs",reopenNs[b]);
            m.put("postUpdates",b<2?0:updates);m.put("withNewLabels",b<3?0:updates);m.put("failures",0);
            for(int j=0;j<12;j++)m.put(j==11?"chosen":j==10?"rotation":"position"+(j+1),scores[b][j].out(b==0||b==3));
            summary.put(names[b],m);
        }
        return summary;
    }
}
