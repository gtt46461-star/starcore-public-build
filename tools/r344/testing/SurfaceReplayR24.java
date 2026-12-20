package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoundHistoryR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.*;
import static com.ethk3.novaonepro.strategyv2.SurfaceDesignR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.hash;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/**
 * Host reader for exposed development. Re-open the selected operands
 * against published births and source rows. Refit from a cold start for
 * EVERY control, including those sharing computation in the application.
 * No call to propose, measure, compare, admission, or the tape.
 */
public final class SurfaceReplayR24 {
    private final Frame f;
    private final EvalContextR27 c;
    private final Map<String,Map<String,Object>> executed=new HashMap<>();
    private final Set<String> checked=new HashSet<>();
    private int pilots,trained,measured,controlCount;
    SurfaceReplayR24(Frame f,EvalContextR27 c,List<Map<String,Object>> events){
        this.f=f;this.c=c;
        for(var e:events)if(count(e,"frame",100000)==f.index)
            check(executed.put((String)e.get("hash"),e)==null);
    }
    static int mask(Trace t,int i){
        if(t.skipped[i])return 0;
        int value=0;
        for(int j=0;j<3;j++)value|=1<<t.k3[i*3+j];
        check(Integer.bitCount(value)==3&&value<1024);return value;
    }
    void checkIssued(PolicySpecR27 s,int g,Trace t){
        String id=s.policyHash();var e=executed.get(id);
        check(e!=null&&count(e,"arm",Integer.MAX_VALUE)==g&&s.canonical().equals(e.get("formula"))
                &&s.position==t.position&&Double.valueOf((String)e.get("temperature"))==t.temperature
                &&t.to==f.s.selectTo&&t.to<=f.s.holdoutFrom);
        var proof=new StringBuilder();int actions=0,hits=0;
        for(int i=f.s.selectFrom;i<t.to;i++){
            int b=mask(t,i);char v=b==0?'x':!t.act[i]?'-':t.hit[i]==1?'1':'0';
            if(t.act[i]&&b!=0){actions++;hits+=t.hit[i];}
            proof.append(f.d.ordinals[i]).append('/').append(b).append('/').append(v).append(',');
            check(v==((String)e.get("tape")).charAt(i-f.s.selectFrom));
        }
        check(StatsR27.sha256(proof.toString()).equals(e.get("proof"))
                &&actions==count(e,"actions",t.to)&&hits==count(e,"hits",actions));
        checked.add(id);
    }
    static double logVolume(double[] m){
        // Independent Gaussian elimination on I + X'X, no ridge solver.
        var a=new double[4][4];int p=0;
        for(int i=0;i<4;i++)for(int j=0;j<=i;j++)a[i][j]=a[j][i]=m[p++]+(i==j?1:0);
        double v=0;
        for(int k=0;k<4;k++){
            check(a[k][k]>0);v+=StrictMath.log(a[k][k]);
            for(int j=k+1;j<4;j++){
                double ratio=a[j][k]/a[k][k];
                for(int h=k+1;h<4;h++)a[j][h]-=ratio*a[k][h];
            }
        }
        return v;
    }
    void confirmMatrix(PolicySpecR27 p,Map<String,Object> expected,int from,int end){
        check(from==f.s.trainFrom&&from<end&&end<=f.s.trainTo);
        double[][] inputs=new double[3][10*end],x=new double[8][10],m=new double[2][10];
        for(int j=0;j<p.ast.kids.length;j++){
            var n=PolicyAstR27.op(j==0?ArrivalPathR24.PATH:ArrivalPathR24.WINDOW,p.ast.kids[j]);
            ArrivalPathR24.fill(n,f.d,p.position,c.labels,end,inputs[j],ArrivalPathR24.Cut.FULL,null);
        }
        var field=new RankFieldR24();int[] size=new int[2],span=new int[2];
        for(int t=from;t<end;t++){
            if(f.d.causal.reset(t))field.reset();
            int r=2*(t-from+1)>end-from?1:0;span[r]++;
            boolean ready=p.ast.kids.length==3?field.tensor(inputs[0],inputs[1],inputs[2],10*t,Cut.FULL,x):
                    field.read(t,inputs[0],inputs[1],10*t,AREA.equals(p.ast.op),x);
            if(!ready)continue;
            size[r]++;int pos=0;
            for(int i=4;i<8;i++)for(int j=4;j<=i;j++){
                double v=0;for(int digit=0;digit<10;digit++)v+=x[i][digit]*x[j][digit];
                m[r][pos++]+=v/10;
            }
        }
        same(span,expected.get("span"));same(size,expected.get("rows"));
        var lower=list(expected.get("lower"),20);var weights=list(expected.get("volume"),2);
        double signal=Double.POSITIVE_INFINITY;
        for(int j=0;j<2;j++){
            for(int k=0;k<10;k++)same(m[j][k],lower.get(j*10+k));
            double v=logVolume(m[j]);check(Math.abs(v-JsonR27.num(weights.get(j)))<1e-8);
            signal=Math.min(signal,v*size[j]/span[j]);
        }
        check(signal>0&&Math.abs(signal-JsonR27.num(expected.get("value")))<1e-8);
    }
    int[] training(){
        var visible=new ArrayList<Integer>();
        for(int i=f.s.trainFrom;i<f.s.trainTo;i++)if(f.d.causal.depth(i)>0)visible.add(i+1);
        int n=visible.size();check(n>=384);
        int third=n-Math.min(512,n/4),first=third/2,second=(first+third)/2;
        return new int[]{f.s.trainFrom,visible.get(first-1),visible.get(second-1),visible.get(third-1),f.s.trainTo};
    }
    void donors(Map<String,Object> step,int g){
        var note=row(step.get(NEXT));var ledger=row(step.get(BirthCohortR24.KEY));
        var ids=(List<?>)step.get("birthPolicyHashes");var out=list(ledger.get("outcomes"),ids.size());
        check(new HashSet<>(ids).size()==ids.size()&&f.d.datasetHash.equals(ledger.get("dataset"))
                &&SplitR27.SELECT.equals(ledger.get("role"))&&count(ledger,"rows",10000)==f.s.selectSize()
                &&count(ledger,"generation",100000)==g&&step.get("birthBuildR24").equals(ledger.get("build")));
        String seal=hash(Arrays.asList("COHORT_1",ids,ledger.get("build"),g,f.d.datasetHash,SplitR27.SELECT,f.s.selectSize(),out));
        check(seal.equals(ledger.get("digest"))&&seal.equals(note.get("cohort")));
        check(Collections.frequency(out,"SURVIVED")==count(step,"survivors",ids.size()));
        int[] cuts=training();
        check(cuts!=null&&count(note,"from",10000)==cuts[0]&&count(note,"end",10000)==cuts[1]);
        for(var e:row(note.get("designs")).entrySet()){
            var d=row(e.getValue());String role=e.getKey();
            var pair=decode(d);var p=pair.child(role,g+1);pilots++;
            for(String tag:Arrays.asList("path","context","interval")){
                if(!d.containsKey(tag)){check(tag.equals("interval")&&!role.equals(TENSOR));continue;}
                var source=row(d.get(tag));String id=(String)source.get("id");
                int j=count(source,"index",ids.size()-1);
                check(ids.get(j).equals(id)&&out.get(j).equals(source.get("outcome")));
                if(!checked.contains(id)){
                    var s=PolicySpecR27.parse((String)source.get("donor"));var event=executed.get(id);
                    check(event!=null&&id.equals(s.policyHash()));
                    double scale=Double.valueOf((String)event.get("temperature"));
                    checkIssued(s,g,c.selectTrace(s,scale));c.releaseRetiredR31(s);
                }
            }
            confirmMatrix(p,row(d.get("matrix")),cuts[0],cuts[1]);
        }
    }
    Trace cold(PolicySpecR27 s,int until,int end,Cut mode,Audit receipt,byte[] ranks){
        check(until<=f.s.trainTo&&end<=f.s.selectTo&&end<=f.s.holdoutFrom&&c.labels==f.d.draws);
        double[] raw=null;
        if(mode!=null){
            raw=new double[end*10];
            RankSurfaceR24.run(s.ast,f.d,s.position,c.labels,end,raw,new double[raw.length],
                    new double[raw.length],mode,receipt);
        }
        try(var scores=mode==null?c.borrowScoresR24(s,end):PolicyAstR27.ScopedScoresR31.legacy(raw)){
            double t=mode==null?ReplayEvaluatorR27.fitTemperatureScopedR31(s,scores,c.labels,f.s.trainFrom,until,f.d):1;
            return ranks==null?ReplayEvaluatorR27.runScopedR31(s,scores,f.d,c.labels,t,f.s.trainFrom,end):
                    ReplayEvaluatorR27.rankedControlR24(s,scores,f.d,c.labels,t,f.s.trainFrom,end,ranks);
        }
    }
    void verifyTraining(Map<String,Object> plan,PolicySpecR27 s,PolicySpecR27[] parents){
        int[] bounds=training();same(plan.get("bounds"),bounds);
        var rows=list(plan.get("train"),parents.length+1);
        var original=new Audit();var full=cold(s,bounds[1],bounds[4],Cut.FULL,original,null);
        same(SurfaceStudyR24.detail(original),plan.get("learning"));
        boolean ok=true;
        for(int j=0;j<rows.size();j++){
            var r=row(rows.get(j));var spec=j==0?s:parents[j-1];
            String arm=j==0?"LAG_ONLY":spec.policyHash();same(arm,r.get("reference"));
            var alt=cold(spec,bounds[1],bounds[4],j==0?Cut.LAG_ONLY:null,null,null);
            same(alt.temperature,r.get("scale"));var folds=list(r.get("folds"),3);boolean success=true;
            for(int k=1;k<=3;k++){
                var a=reopenFold(alt,full,bounds[k],bounds[k+1],row(folds.get(k-1)));
                success&=k==3?a.stronger():a.adequate()&&a.value()>0;
            }
            same(success,r.get("passed"));ok&=success;
        }
        same(ok,plan.get("trainGain"));trained++;
    }
    ArrivalFitnessR24.Fold reopenFold(Trace a,Trace b,int start,int end,Map<String,Object> m){
        var v=new ArrivalFitnessR24.Fold();
        for(int i=start;i<end;i++)if(f.d.causal.label(i)&&(f.d.legacyIdentityR31||
                f.d.recordedDrawKnownByR341(i,f.d.causal.before(end))))v.add(a,b,f.d,i);
        var o=v.summary();o.put("squaredUtilityDelta",v.noise);same(o,m);return v;
    }
    // Build two independent sets of signed counts. Only successes on
    // changed seats contribute to rank; timing holds the reference fixed.
    static final String[] COUNTS={"compared","changed","won","lost","one","added","removed",
            "opened","openedHits","held","heldHits","third","thirdWon","thirdLost"};
    int[] compareRows(Trace a,Trace b,byte[] ranks,Map<String,Object> issued){
        int[] r=new int[COUNTS.length];
        for(int i=f.s.selectFrom;i<f.s.selectTo;i++){
            int left=mask(a,i),right=mask(b,i);
            if(left*right==0)continue;
            int actual=1<<(c.labels[i][a.position-1]-1);
            check(a.hit[i]==((left&actual)==0?0:1)&&b.hit[i]==((right&actual)==0?0:1));
            int mark=1<<ranks[i];check((mark&right)>0);
            if(a.act[i]&&!b.act[i]){r[7]++;r[8]+=b.hit[i];}
            if(!a.act[i]&&b.act[i]){r[9]++;r[10]+=b.hit[i];}
            if(!a.act[i])continue;
            r[0]++;
            if(left==right)continue;
            r[1]++;int pos=a.hit[i]>b.hit[i]?1:0,neg=a.hit[i]<b.hit[i]?1:0;
            r[2]+=pos;r[3]+=neg;
            if(Integer.bitCount(left&right)==2){
                r[4]++;r[5]+=pos;r[6]+=neg;
                if((left&mark)==0){r[11]++;r[12]+=pos;r[13]+=neg;}
            }
        }
        for(int j=0;j<r.length;j++)same(r[j],issued.get(COUNTS[j]));
        same(r[2]-r[3],issued.get("rankGain"));same(r[8]-r[10]-StatsR27.BASE*(r[7]-r[9]),issued.get("timeGain"));
        return r;
    }
    void verification(Map<String,Object> note,Map<String,Object> result,PolicySpecR27 s,
                      PolicySpecR27[] donors,int gen,Map<String,Object> output){
        var audit=new Audit();
        var t=cold(s,f.s.trainTo,f.s.selectTo,Cut.FULL,audit,null);
        same(SurfaceStudyR24.detail(audit),result.get("learning"));
        var full=new PolicyContrastR24(t,c);
        checkIssued(s,gen,t);same(full.summary(),result.get("full"));
        var labels=new ArrayList<String>();
        for(var source:donors)labels.add(source.policyHash());
        labels.add("NO_LEFT");labels.add("NO_RIGHT");
        if(s.ast.kids.length==3){labels.add("NO_THIRD");labels.add("PAIR_ONLY");}
        labels.addAll(Arrays.asList("MAIN_ONLY","JOINT_ONLY","LAG_ONLY","NO_LINK","DENSE_ONLY",
                "RAW_RESPONSE","NO_SWAP","NO_TIME","OTHER","UNSPLIT","ON_TIME","UNCALIBRATED","FROZEN"));
        var controls=list(result.get("controls"),labels.size());
        var physical=new LinkedHashMap<String,Object>();
        for(int k=0;k<labels.size();k++){
            var arm=row(controls.get(k));String name=labels.get(k);same(name,arm.get("arm"));
            var ranks=new byte[t.to];
            var ref=cold(k<donors.length?donors[k]:s,f.s.trainTo,t.to,
                    k<donors.length?null:Cut.valueOf(name),null,ranks);
            same(ref.temperature,arm.get("tau"));
            var metrics=new PolicyContrastR24(ref,c);
            same(metrics.summary(),arm.get("control"));same(new PolicyContrastR24.Pair(t,ref,c).summary(),arm.get("paired"));
            int[] actual=compareRows(t,ref,ranks,row(arm.get("exchanges")));
            reopenFold(ref,t,f.s.selectFrom,t.to,row(arm.get("quality")));
            physical.put(name,Arrays.asList(metrics.actions,metrics.hits,metrics.longestLoss,metrics.actionsHash,actual));
            controlCount++;
        }
        long attempts=(gen+1L)*(1+labels.size()+3L*count(note,"pilots",10000000));
        same(ChronologyControlR24.run(c,t,attempts).audit,result.get("calendar"));
        output.put("arms",physical);output.put("summary",full.summary());measured++;
    }
    void generation(Map<String,Object> step,Map<String,Object> earlier,int gen){
        check(count(step,"generation",100000)==gen&&count(step,"holdoutAccesses",0)==0);
        same(step.get(PREVIOUS),earlier==null?null:earlier.get(NEXT));
        SurfaceReceiptR24.append(new StringBuilder(),step,gen,f.d.datasetHash);
        var record=new LinkedHashMap<String,Object>();int before=pilots;
        donors(step,gen);
        var gate=new TreeMap<String,List<?>>();
        for(Object line:(List<?>)step.get("surfaceGateR24")){
            var tuple=list(line,4);
            var policy=PolicySpecR27.parse((String)tuple.get(0));
            check(gate.put(policy.ast.op,tuple)==null);
        }
        int offers=gate.size();
        for(String role:LAWS){
            if(!step.containsKey(SurfaceStudyR24.KEY+role))continue;
            var note=row(step.get(SurfaceStudyR24.KEY+role));
            if(!"PROPOSED".equals(note.get("state")))continue;
            var design=decode(row(row(row(earlier.get(NEXT)).get("designs")).get(role)));
            var s=design.child(role,gen);var gateRow=gate.remove(role);same(s.fullJson(),gateRow.get(0));
            var result=row(step.get(SurfaceStudyR24.PAIR+role));
            var out=new LinkedHashMap<String,Object>();
            out.put("formula",s.policyHash());out.put("status",gateRow.get(1));out.put("controlHash",hash(result));
            verifyTraining(note,s,design.parents());
            if("BORN".equals(gateRow.get(1))){
                same(1.,gateRow.get(3));
                verification(note,result,s,design.parents(),gen,out);
            }else{
                same("NOT_EXECUTED",result.get("state"));same(gateRow.get(1),result.get("gate"));
                same(gateRow.get(2),result.get("reason"));check(gateRow.get(3)==null);
            }
            record.put(role,out);
        }
        check(gate.isEmpty());
        if(step.containsKey("surfaceSlotsR24"))same(offers,list(step.get("surfaceSlotsR24"),2).get(1));
        var result=new LinkedHashMap<String,Object>();
        result.put("frame",f.index);result.put("generation",gen);result.put("source",hash(step));
        result.put("profile",record);result.put("nominated",pilots-before);
        result.put("formal",false);result.put("independent",false);
        System.out.println(JsonR27.write(result));
    }
    public static void main(String[] args)throws Exception{
        var frames=frames();var steps=DesignReplayR24.load(args[0],"kind","generation");
        var events=DesignReplayR24.load(args[1],"part","DEVELOP");int total=0;
        for(Frame f:frames)try(var cache=new FeatureCacheR27(f.d);var ctx=new EvalContextR27(cache,f.s,null)){
            var reader=new SurfaceReplayR24(f,ctx,events);
            int g=0;Map<String,Object> previous=null;
            for(var step:steps)if(count(step,"frame",frames.size()-1)==f.index){
                reader.generation(step,previous,g++);previous=step;total++;
            }
            if(g==0)continue;
            var m=new LinkedHashMap<String,Object>();
            m.put("frame",f.index);m.put("generations",g);m.put("matrices",reader.pilots);
            m.put("trained",reader.trained);m.put("replayed",reader.measured);m.put("arms",reader.controlCount);
            m.put("programs",reader.checked.size());m.put("holdoutAccesses",0);m.put("formal",false);m.put("independent",false);
            System.err.println(JsonR27.write(m));
        }
        check(total==steps.size()&&total>0);
    }
}
