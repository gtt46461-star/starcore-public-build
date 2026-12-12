package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** REV20/train/probe.inc evaluated against the actual application classes.
 * The fixed test seed is synthetic. No action, outbox or future trial. */
public final class RollingProbeR24Test {
 private static final String h=String.join("",Collections.nCopies(64,"0"));
 private static String cutoff;
 private static void need(boolean valid){assertTrue(valid);}
 static DevelopmentInputCP9.Input decode(List<Models.Draw> draws)throws Exception{
   String header="{\"bindings\":[],\"build\":\"probe\",\"game\":\"PK10\",\"revision\":\"SCDEV1\",\"scheduleRevision\":\"TARGET_ISSUE_RESOLVER_R980\",\"sourceManifestHash\":\""+h+"\"}";
   var head=new DevelopmentInputCP9.Header(header);var raw=new ByteArrayOutputStream();
   var rec=DevelopmentInputCP9.write(raw,head,draws);
   need(rec.byteCount<=524288);
   return DevelopmentInputCP9.read(new ByteArrayInputStream(raw.toByteArray()),rec.byteCount,rec.inputHash,head,new MemoryBudgetCP4(4L<<20));
 }
 static int count(List<Models.Draw> draws,int req)throws Exception{
   try(var input=decode(draws)){
     var split=input.split(req);
     need(split.trainFirst>=req && split.trainEnd==split.embargo && split.validationFirst==split.embargo+1
          &&split.validationEnd==draws.size()&&split.validationEnd-split.validationFirst==120
          &&input.issue(split.validationEnd-1).equals(cutoff));
     return split.trainN;
   }
 }
 static Modern modern(ModelKind kind,int n){
   var fam=switch(kind){case MLP_D32_16_10->CandidateAstR952.Family.NEURAL;case OVR_LOGISTIC->CandidateAstR952.Family.LOGISTIC;case HISTOGRAM_TREE->CandidateAstR952.Family.TREE;default->CandidateAstR952.Family.LINEAR;};
   int[] tree=kind==ModelKind.HISTOGRAM_TREE?new int[]{-1}:new int[0];
   double[] leaf=new double[10*tree.length];Arrays.fill(leaf,.1);
   return new Modern(kind,fam,2,1,0,n,47,cutoff,h,h,h,h,new double[1],new double[]{1},new double[Modern.expectedWeights(kind,2,1,0)],tree,new double[tree.length],tree,tree,leaf,List.of());
 }
 static int gradient(ModelKind kind){
   Modern m=modern(kind,300);
   double[] w=m.weights(),x={.6,1};
   for(int i=0;i<w.length;i++)w[i]=.004+.0001*(i%67);
   m=m.withWeights(w);
   double[] g=m.lossGradient(x,4);
   for(int i=0;i<w.length;i++){
     double hold=w[i],eps=1e-5;
     w[i]=hold+eps;double plus=m.withWeights(w).trainingLoss(x,4);
     w[i]=hold-eps;double minus=m.withWeights(w).trainingLoss(x,4);
     w[i]=hold;
     need(Math.abs(g[i]-(plus-minus)/(2*eps))<1e-8);
   }
   return w.length;
 }
 static int train(ModelKind k,List<Models.Draw> draws)throws Exception{
   try(var input=decode(draws)){
     var sp=input.split(20);
     List<DevelopmentTrainerCP9.Row> rows=new ArrayList<>();
     for(int i=sp.trainFirst;i<sp.validationEnd;i++)if(i!=sp.embargo)
       rows.add(new DevelopmentTrainerCP9.Row(input.issue(i),h,new double[]{input.actual(i-1,1)},new boolean[]{true},input.actual(i,1)));
     var d=new DevelopmentTrainerCP9.Dataset(modern(k,sp.trainN),h,h,List.of("n0"),List.of("REJECT"),rows,sp.trainN);
     var s=DevelopmentTrainerCP9.start(d);
     while(s.phase()!=DevelopmentTrainerCP9.Phase.VALIDATE)DevelopmentTrainerCP9.step(d,s);
     if(k==ModelKind.MLP_D32_16_10)System.out.println("stepsEpoch1="+s.optimizerSteps());
     need(s.normalizerCount(0)==sp.trainN);
     var restart=DevelopmentTrainerCP9.restore(d,DevelopmentTrainerCP9.checkpoint(d,s));

     while(!s.complete()){
       DevelopmentTrainerCP9.step(d,s);
     }
     while(!restart.complete())DevelopmentTrainerCP9.step(d,restart);
     need(Arrays.equals(DevelopmentTrainerCP9.checkpoint(d,s),DevelopmentTrainerCP9.checkpoint(d,restart)));
     var tape=new DataInputStream(new ByteArrayInputStream(s.validationTapeR24()));
     int hits=0;double ce=0,br=0,top=0;
     for(int i=sp.validationFirst;i<sp.validationEnd;i++){
       need(input.issue(i).equals(tape.readUTF())&&h.equals(tape.readUTF()));
       double[] p=new double[10];Integer[] order=new Integer[10];
       for(int j=0;j<10;j++){p[j]=tape.readDouble();order[j]=j;}
       int y=tape.readUnsignedByte();need(y==input.actual(i,1)-1);
       Arrays.sort(order,(a,b)->Double.compare(p[b],p[a]));
       for(int j=0;j<3;j++){if(order[j]==y)hits++;top+=p[order[j]];}
       ce-=Math.log(Math.max(1e-15,p[y]));
       for(int j=0;j<10;j++){double e=p[j]-(j==y?1:0);br+=e*e;}
     }
     need(tape.available()==0&&hits==s.validationHits()&&Math.abs(ce/120-s.validationCE())<1e-12&&Math.abs(br/1200-s.validationBrier())<1e-12);
     System.out.printf(Locale.ROOT,"%s=[%d,%d,%d,%d,%d,%.8f,%.8f,%.8f,%.8f]%n",k,s.selectedEpoch()+1,s.executedEpochs(),s.optimizerSteps(),hits,sp.trainN,ce/120,br/1200,top/120,hits/120.);
     return hits;
   }
 }

 @Test public void pairedWindowsAndAll854Differentials()throws Exception{
   List<Models.Draw> all=new ArrayList<>();
   String issue="202601010001";Random rnd=new Random(107);
   for(int i=0;i<5000;i++){
     var r=new Models.Draw();r.issue=issue;r.openTime=1767225600000L+i*60000L;
     for(int j=0;j<10;j++)r.numbers[j]=j+1;
     for(int j=9;j>0;j--){int x=rnd.nextInt(j+1);int tmp=r.numbers[x];r.numbers[x]=r.numbers[j];r.numbers[j]=tmp;}
     all.add(r);cutoff=issue;issue=TargetIssueResolver.next(issue).targetIssue;
   }

   int coordinates=0;
   List<Models.Draw> small=all.subList(5000-441,5000);
   assertEquals(300,count(small,20));assertEquals(1200,count(all,20));
   assertEquals(659,count(all.subList(4200,5000),20));
   try(DevelopmentInputCP9.Input missing=decode(all.subList(4560,5000))){
     assertEquals("WAIT_HISTORY",assertThrows(IllegalArgumentException.class,()->missing.split(20)).getMessage());
   }
   int[][] expected={{38,38},{38,40},{40,35},{36,33}};
   int ix=0;
   for(ModelKind kind:new ModelKind[]{ModelKind.SOFTMAX_LINEAR,ModelKind.OVR_LOGISTIC,ModelKind.MLP_D32_16_10,ModelKind.HISTOGRAM_TREE}){
     if(kind!=ModelKind.HISTOGRAM_TREE)coordinates+=gradient(kind);
     int a=train(kind,small),b=train(kind,all);
     assertArrayEquals(kind.name(),expected[ix++],new int[]{a,b});
     System.out.println("R24_PAIR_107 "+kind+" window300="+a+" window1200="+b+" validation=120 synthetic=true");
   }
   assertEquals(854,coordinates);System.out.println("R24_COORDINATES "+coordinates+" atol=1e-8");
 }
}
