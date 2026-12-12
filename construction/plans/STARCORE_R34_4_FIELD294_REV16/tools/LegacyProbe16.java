package com.ethk3.novaonepro;
import java.util.*;
import java.io.*;
import static com.ethk3.novaonepro.DeepModelFamilyR929.*;

public class LegacyProbe16 {
 static final String H="1".repeat(64);
 static ModelCandidate candidate(String id) {
   return new ModelCandidate(id,NumberModelKind.values()[0],RankerKind.values()[0],H,"S","","202611250005",5000,10);
 }
 static Metrics point(String id,double ce,double brier,double hit) {
    return new Metrics(id,500,ce,0.1,0.3,brier,hit,0.2,0.2,100,200);
 }
 static LearningExample ex(int seq,int y) {
    return new LearningExample("Binance1-PK10","20261201000"+seq,"v1",H,new double[]{1.0},y);
 }
 static void require(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
    Metrics base=point("base",2.30,0.090,0.30),a=point("A",2.25,0.084,0.35),b=point("B",2.20,0.086,0.34);
    Map<String,ModelCandidate> cs=new HashMap<>();
    for(String id:List.of("base","A","B"))cs.put(id,candidate(id));
    String first=chooseChampion(List.of(base,a,b),cs,"base").candidateId;
    String second=chooseChampion(List.of(base,b,a),cs,"base").candidateId;
    require(!first.equals(second));
    int collision=0,diverge=0,conflict=0;
    for(int seed=0;seed<100;seed++){
       LearnerConfig cfg=new LearnerConfig(1,5,5,1,0.02,1.0,seed);
       LearnerState one=LearnerState.initial(cfg).update(ex(1,0));
       if(one.update(ex(1,9))==one)conflict++;
       LearnerState l=one.update(ex(2,3)),r=one.update(ex(2,4));
       if(l.stateHash.equals(r.stateHash)&&Arrays.equals(l.encode(),r.encode())){
          collision++;
          for(int n=3;n<=8;n++){
             l=l.update(ex(n,2));r=r.update(ex(n,2));
             if(!Arrays.equals(l.predict(new double[]{1.0},"202612010009"),r.predict(new double[]{1.0},"202612010009"))){
                 diverge++;break;
             }
          }
       }
    }
    require(collision>0&&diverge>0&&conflict==100);
    System.out.println(first+" "+second+" "+conflict+" "+collision+" "+diverge);
    BufferedReader br=new BufferedReader(new InputStreamReader(System.in));
    LearnerState model=LearnerState.initial(new LearnerConfig(10,16,32,2,0.005,1,42));
    int rows=0,hits=0,changed=0,held=0,denied=0;
    for(String line;(line=br.readLine())!=null;){
        String[] p=line.split(" ");
        double[] f=new double[10]; f[Integer.parseInt(p[1])-1]=1;
        int target=Integer.parseInt(p[2])-1;
        double[] pred=model.predict(f,p[0]);
        int rank=1;for(int k=0;k<10;k++)if(pred[k]>pred[target]||pred[k]==pred[target]&&k<target)rank++;
        if(rows>=400){held++;if(rank<=3)hits++;}
        LearningExample ex=new LearningExample("Binance1-PK10",p[0],"v1",p[3],f,target);
        byte[] before=model.encode();
        model=model.update(ex);
        if(!Arrays.equals(before,model.encode()))changed++;
        require(model.update(ex)==model);
        try {model.predict(f,p[0]);throw new AssertionError();}
        catch(IllegalArgumentException expected){denied++;}
        rows++;
    }
    System.out.println(rows+" "+held+" "+hits+" "+changed+" "+denied+" "+model.updates);
 }
}
