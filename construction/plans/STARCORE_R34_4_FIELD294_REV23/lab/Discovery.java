package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import java.nio.file.*;
/** Offline falsification. No future observations or app writes. */
class Discovery {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static List<Integer> dates=new ArrayList<>();
 int[][] draws=new int[5000][10];
 int t(){return draws.length;}
 double[] nan(){double[] a=new double[10*t()];Arrays.fill(a,Double.NaN);return a;}
 Discovery data=this;
 // SOURCE_METHODS
 static final int N=2057,SEL=900,OBS=1200;
 static int[] actual=new int[N];
 static Map<String,double[]> inputs=new HashMap<>();
 static Map<String,Item> raw=new HashMap<>();
 static Set<String> signatures=new HashSet<>();
 static class Item {
  PolicySpecR27 p;int[] picks=new int[N];int[] score=new int[3];double[] v;Item a,b;
  Item(PolicySpecR27 policy,double[] vector,Item x,Item y){
   p=policy;v=vector;a=x;b=y;
   for(int t=0;t<N;t++){
    int m=mask(vector,t*10);check(Integer.bitCount(m)==3);
    picks[t]=m;if((m&actual[t])!=0)score[t<SEL?0:t<OBS?1:2]++;
   }
  }
  String key(){return p.policyHash();}
  String behavior(){return StatsR27.sha256(Arrays.toString(Arrays.copyOf(picks,SEL)));}
 }
 static double[] combine(String op,double[] a,double[] b){
  double[][] k={a,b};int len=a.length;double[] v=new double[len];
  switch(op){
   // SOURCE_SWITCH
   default:throw new IllegalArgumentException(op);
  }
  return v;
 }
 static int diff(Item x,Item y,int l,int r){
  int n=0;for(int i=l;i<r;i++)if(x.picks[i]!=y.picks[i])n++;return n;
 }
 static Map<String,Object> paired(Item x,Item y){
  int win=0,loss=0,run=0,miss=0;int[] q=new int[4];
  for(int i=OBS;i<N;i++){
   boolean a=(x.picks[i]&actual[i])!=0,b=(y.picks[i]&actual[i])!=0;
   if(a&&!b)win++;if(!a&&b)loss++;
   run=a?0:run+1;miss=Math.max(run,miss);if(a)q[(i-OBS)*4/(N-OBS)]++;
  }
  check(win-loss==x.score[2]-y.score[2]);
  return Map.of("otherHits",y.score[2],"changedK3",diff(x,y,OBS,N),"onlyChild",win,"onlyOther",loss,"maxMissChild",miss,"childQuarters",q);
 }
 static List<Item> best(List<Item> a,int fold,int n){
  List<Item> x=new ArrayList<>(a);
  x.sort(Comparator.comparingInt((Item i)->-i.score[fold]).thenComparing(Item::key));
  return x.subList(0,Math.min(n,x.size()));
 }
 double[] feature(int p,int w,boolean scaled){
  String key=p+"|"+w+"|"+scaled;
  if(inputs.containsKey(key))return inputs.get(key);
  double[] full=freq(p,w),v=new double[10*N];
  if(scaled){double[] z=new double[full.length];rowWise(full,z,1,0);full=z;}
  for(int i=0;i<N;i++)System.arraycopy(full,dates.get(i)*10,v,i*10,10);
  inputs.put(key,v);return v;
 }
 void run(String file,boolean flip)throws Exception{
  List<String> lines=Files.readAllLines(Paths.get(file));check(lines.size()==5000);
  long[] known=new long[5000],ord=new long[5000];
  for(int i=0;i<lines.size();i++){
   String[] row=lines.get(i).split(" ");ord[i]=Long.parseLong(row[1]);known[i]=Long.parseLong(row[3]);
   for(int j=0;j<10;j++)draws[i][j]=Integer.parseInt(row[5+j]);
   if(!row[4].equals("1"))continue;
   for(int k=1;k<=128;k++)check(ord[i]-ord[i-k]==k&&known[i-k]<Long.parseLong(row[2])-5000);
   actual[dates.size()]=1<<(draws[i][0]-1);dates.add(i);
  }
  check(dates.size()==N);if(flip)for(int k=OBS;k<N;k++)actual[k]=actual[k]==512?1:actual[k]*2;List<Item> parents=new ArrayList<>();
  for(int pos=1;pos<=10;pos++)for(int[] ab:new int[][]{{8,32},{8,128},{32,128}}){
   PolicySpecR27 p=ResearchContextR30R1.spec(ResearchContextR30R1.contrast(pos,ab[0],ab[1]));
   Item x=new Item(p,combine("sub",feature(pos,ab[0],true),feature(pos,ab[1],true)),null,null);
   check(signatures.add(x.behavior())&&raw.put(x.key(),x)==null);parents.add(x);
  }
  Item freq=new Item(null,feature(1,128,false),null,null);
  Item baseline=best(parents,1,1).get(0);
  List<Object> rounds=new ArrayList<>();
  for(int gen=1;gen<=3;gen++){
   List<Item> pool=best(parents,0,8),next=new ArrayList<>();int total=0,knownProgram=0,sameBehavior=0;
   check(pool.size()==8);
   for(Item a:pool)for(Item b:pool)for(String op:new String[]{"min","max","mul","sub"}){
    if(a==b||(!op.equals("sub")&&a.key().compareTo(b.key())>=0))continue;
    total++;
    PolicySpecR27 p=BranchR23.propose(a.p,b.p,op,gen,raw.keySet());
    if(p==null){knownProgram++;continue;}
    check(p.meta.generation==gen&&p.meta.parents.equals(Arrays.asList(a.key(),b.key())));
    Item z=new Item(p,combine(op,a.v,b.v),a,b);
    check(raw.put(z.key(),z)==null);
    check(BranchR23.propose(a.p,b.p,op,gen,raw.keySet())==null);
    if(!signatures.add(z.behavior())){sameBehavior++;continue;}
    check(diff(z,a,0,SEL)>0&&diff(z,b,0,SEL)>0);
    next.add(z);
   }
   check(total==140&&!next.isEmpty());
   Item best=best(next,1,1).get(0);
   Map<String,Object> r=new TreeMap<>();r.put("round",gen);r.put("proposals",total);r.put("invalidOrRegistered",knownProgram);
   r.put("repeatBehavior",sameBehavior);r.put("distinct",next.size());r.put("policyHash",best.key());
   r.put("ast",best.p.ast.toString());r.put("hits",best.score);r.put("parents",best.p.meta.parents);
   r.put("left",paired(best,best.a));r.put("right",paired(best,best.b));r.put("frequency128",paired(best,freq));
   r.put("seedChampion",paired(best,baseline));rounds.add(r);parents=next;
  }
  System.out.println(JsonR27.write(Map.of("scope","HISTORICAL_SCORE_RANK_ONLY","split",new int[]{SEL,OBS-SEL,N-OBS},
   "target",1,"seeds",30,"seedHits",baseline.score,"frequencyHits",freq.score,"rounds",rounds)));
 }
 public static void main(String[] args)throws Exception{new Discovery().run(args[0],args.length>1);}
}
