class Probe {
 static String h="0".repeat(64);
 static List<Models.Draw> all=new ArrayList<>();
 static CandidateAstR952 ast=new CandidateAstR952();
 static String cutoff;
 static int suffix;
 static Probe store=new Probe();
 static void need(boolean ok){if(!ok)throw new AssertionError();}
 List<Models.Draw> getDrawsBeforeIssue(String next,int limit){
   need(next.equals(TargetIssueResolver.next(cutoff).targetIssue));
   List<Models.Draw> a=new ArrayList<>(all.subList(Math.max(0,all.size()-limit),all.size()));
   if(suffix<a.size())a.remove(a.size()-1-suffix);
   return a;
 }
 static List<Models.Draw> select(ModelKind k,boolean bound,int tail,int required){
   suffix=tail;ast.graphSpec.modelKind=k;ast.graphSpec.requiredHistory=required;
   /*SELECT*/
   return history;
 }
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
 static Object prop(DevelopmentTrainerCP9.State s,String k)throws Exception{
   var f=s.getClass().getDeclaredField(k);f.setAccessible(true);return f.get(s);
 }
 static void train(ModelKind k,List<Models.Draw> draws)throws Exception{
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
     int maxHits=-1;
     while(!s.complete()){
       if(s.phase()==DevelopmentTrainerCP9.Phase.VALIDATE&&(int)prop(s,"validationN")==120)maxHits=Math.max(maxHits,(int)prop(s,"hitN"));
       DevelopmentTrainerCP9.step(d,s);
     }
     while(!restart.complete())DevelopmentTrainerCP9.step(d,restart);
     need(Arrays.equals(DevelopmentTrainerCP9.checkpoint(d,s),DevelopmentTrainerCP9.checkpoint(d,restart)));
     var tape=new DataInputStream(new ByteArrayInputStream((byte[])prop(s,"bestTape")));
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
     System.out.printf(Locale.ROOT,"%s=[%d,%d,%d,%d,%d,%.8f,%.8f,%.8f,%.8f]%n",k,s.selectedEpoch()+1,s.executedEpochs(),s.optimizerSteps(),hits,maxHits,ce/120,br/1200,top/120,hits/120.);
   }
 }
 public static void main(String[] args)throws Exception{
   String issue="202601010001";Random rnd=new Random(107);
   for(int i=0;i<5000;i++){
     var r=new Models.Draw();r.issue=issue;r.openTime=1767225600000L+i*60000L;
     for(int j=0;j<10;j++)r.numbers[j]=j+1;
     for(int j=9;j>0;j--){int x=rnd.nextInt(j+1);int tmp=r.numbers[x];r.numbers[x]=r.numbers[j];r.numbers[j]=tmp;}
     all.add(r);cutoff=issue;issue=TargetIssueResolver.next(issue).targetIssue;
   }
   CalibrationCheck.verify(all);
   List<Integer> ns=new ArrayList<>();int gradients=0;
   for(ModelKind k:List.of(ModelKind.SOFTMAX_LINEAR,ModelKind.OVR_LOGISTIC,ModelKind.MLP_D32_16_10,ModelKind.HISTOGRAM_TREE,ModelKind.FIXED_GRAPH)){
     var history=select(k,false,5000,20);
     ns.add(count(history,20));
     if(k!=ModelKind.FIXED_GRAPH)train(k,history);
     if(k!=ModelKind.FIXED_GRAPH&&k!=ModelKind.HISTOGRAM_TREE)gradients+=gradient(k);
   }
   var m=ModelKind.MLP_D32_16_10;
   ns.add(count(select(m,true,5000,20),20));
   ns.add(count(select(ModelKind.EXPERT_HEDGE,true,5000,20),20));
   ns.add(count(select(m,false,800,20),20));
   ns.add(count(select(m,false,441,20),20));
   ns.add(count(select(m,false,5000,4300),4300));
   for(boolean bound:new boolean[]{false,true}){
     try{select(m,bound,440,20);throw new AssertionError("gap accepted");}
     catch(DevelopmentProductionCP12.Wait e){need(e.reason.equals("WAIT_HISTORY"));}
   }
   System.out.println("gradients="+gradients);
   System.out.println("trainN="+ns);
   System.out.println("developmentN="+count(DevelopmentProductionCP12.selectHistoryCP12(all,20,false),20));
 }
}
// In-memory substitutes for Android JSON containers. No database or UI.
class JSONException extends RuntimeException {}
class JSONObject extends TreeMap<String,Object>{
 static final Object NULL=new Object();
 String optString(String k,String x){return (String)getOrDefault(k,x);}
 String getString(String k){return (String)get(k);}
 double getDouble(String k){return ((Number)get(k)).doubleValue();}
 double optDouble(String k,double x){return ((Number)getOrDefault(k,x)).doubleValue();}
 JSONArray getJSONArray(String k){return (JSONArray)get(k);}
}
class JSONArray extends ArrayList<Object>{
 JSONArray(){}
 JSONArray(double[] a){for(double x:a)add(x);}
 JSONArray(int[] a){for(int x:a)add(x);}
 void put(Object x){add(x);}
 int length(){return size();}
 double getDouble(int i){return ((Number)get(i)).doubleValue();}
 int getInt(int i){return ((Number)get(i)).intValue();}
}
class ResearchWorkBudgetR927{static void checkpoint(){}}
class CalibrationCheck {
 /*QUALIFY*/
 static void verify(List<Models.Draw> all){
   for(int successes: new int[]{11,12}){
     double[] s=new double[241],y=new double[241];
     Arrays.fill(s,.4);
     for(int i=0;i<120;i++){y[i]=i%40<successes?1:0;y[121+i]=y[i];}
     JSONObject m=ResearchLogisticCalibrationR932.fitCompared(s,y);
     double[] other=y.clone();
     for(int i=120;i<241;i++)other[i]=1-y[i];
     Probe.need(m.equals(ResearchLogisticCalibrationR932.fitCompared(s,other)));
     ResearchLogisticCalibrationR932.validate(m,s,y);
     m.put("study_hash",Probe.h);m.put("evidence_hash",Probe.h);
     m.put("quality_policy_hash",QUALITY_POLICY_HASH_CP12);
     m.put("fit_first",all.get(0).issue);m.put("fit_last",all.get(119).issue);
     m.put("embargo_issue",all.get(120).issue);m.put("validation_first",all.get(121).issue);m.put("validation_last",all.get(240).issue);
     Qualification q=evaluateQualityCP12(m,Probe.h);Probe.need(q.qualified());
     System.out.printf(Locale.ROOT,"constantScore%d=[\"%s\",\"%s\",%.8f,%.8f,%.8f]%n",successes*3,m.getString("selected_kind"),q.state,q.ece,q.brier,q.baselineBrier);
   }
 }
}
