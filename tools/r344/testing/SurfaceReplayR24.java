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
    // Fit inputs using the batch clock. Reconstruct the two raw fields
    // without the streaming transport, then form each of the nine
    // expressions explicitly and verify the two chronologically split
    // sums. No call to AllocationPilot, AllocationWord or input cursors.
    static boolean orthogonal(double[] x,double[][] base,int depth){
        for(int row=0;row<10;row++){
            double s=0;
            for(int j=row*10;j<row*10+10;j++)s+=x[j];
            for(int j=row*10;j<row*10+10;j++)x[j]-=s/10;
        }
        for(int k=0;k<10;k++){
            double s=0;
            for(int j=k;j<100;j+=10)s+=x[j];
            for(int j=k;j<100;j+=10)x[j]-=s/10;
        }
        for(int repeat=0;repeat<2;repeat++)for(int i=0;i<depth;i++){
            double dot=0;
            for(int j=0;j<100;j++)dot+=x[j]*base[i][j];
            for(int j=0;j<100;j++)x[j]-=dot/100*base[i][j];
        }
        double sum=0;
        for(var cell:x)sum+=cell*cell;
        double scale=StrictMath.sqrt(sum/100);
        if(scale<1e-10){Arrays.fill(x,0.);return false;}
        for(int j=0;j<100;j++)x[j]/=scale;
        return true;
    }
    void transfer(PolicySpecR27 p,Map<String,Object> m,int begin,int end){
        boolean cyclic=p.ast.op.equals("cycle_field");
        int width=cyclic?6:3,mid=begin+(end-begin)/2;
        double[][][] data=new double[2][10][10*end];
        for(int i=0;i<2;i++)for(int r=0;r<10;r++){
            var raw=p.ast.kids[i];
            var offset=raw.ints.clone();
            if(offset.length>0)offset[0]=1+Math.floorMod(offset[0]+r-p.position,10);
            var source=PolicyAstR27.leaf(raw.op,offset);
            var node=PolicyAstR27.op(i==0?ArrivalPathR24.PATH:ArrivalPathR24.WINDOW,source);
            ArrivalPathR24.fill(node,f.d,r+1,c.labels,end,data[i][r],ArrivalPathR24.Cut.FULL,null);
        }
        double[][] base=new double[2][100];
        int[] count=new int[2*width];double[] sum=new double[2*width];
        int[][] path=cyclic?new int[][]{{0,1,1},{1,0,0},{0,1,0},{1,0,1},{1,1,0},{0,0,1}}:
                new int[][]{{0,0},{0,1},{1,1}};
        double[] y=new double[100];
        for(int k=begin;k<end;k++){
            if(!f.d.causal.label(k))continue;
            int block=k<mid?0:1;
            if(!f.d.legacyIdentityR31&&!f.d.recordedDrawKnownByR341(k,f.d.causal.before(block==0?mid:end)))continue;
            boolean ready=true;
            for(int i=0;i<2;i++){
                for(int r=0;r<10;r++){
                    System.arraycopy(data[i][r],10*k,base[i],10*r,10);
                    for(int a=0;a<10;a++)ready&=Double.isFinite(base[i][10*r+a]);
                }
                orthogonal(base[i],base,i);
            }
            if(!ready)continue;
            for(int j=0;j<width;j++){
                double[] a=base[path[j][0]],b=base[path[j][1]];
                if(cyclic){
                    var h=base[path[j][2]];
                    for(int i=0;i<100;i++){
                        double total=0;
                        for(int row=0;row<100;row+=10){
                            double inner=0;
                            for(int digit=0;digit<10;digit++)inner+=a[i-i%10+digit]*b[row+digit];
                            total+=h[row+i%10]*inner/100;
                        }
                        y[i]=total;
                    }
                }else for(int i=0;i<100;i++)y[i]=a[i]*b[i];
                if(!orthogonal(y,base,2))continue;
                double score=0;
                for(int row=0;row<10;row++)score+=y[10*row+f.d.draws[k][row]-1];
                count[block*width+j]++;sum[block*width+j]+=score*3/10;
            }
        }
        var observed=list(m.get("sums"),width*2);same(count,m.get("rows"));
        double best=0;int term=-1;
        for(int i=0;i<width*2;i++){
            check(Math.abs(sum[i]-JsonR27.num(observed.get(i)))<1.e-8);
            if(i>=width||Math.min(count[i],count[i+width])<10)continue;
            double beta=sum[i]/(1+count[i]);
            double gain=beta*(2*sum[i+width]-count[i+width]*beta);
            if(gain>best){best=gain;term=i;}
        }
        check(term>=0&&Math.abs(best-JsonR27.num(m.get("transfer")))<1.e-8);
        same(term,m.get("term"));
    }
    // Reconstruct shifted fields with full vectors. Independently check
    // every time feature against direct interval sums before refitting.
    private static double limit(double x){return x/StrictMath.sqrt(1.+x*x);}
    private static final class Exposure {
        final HankelModeR24.Mode fit;
        final int born,span;
        int first=-1,last=-1,n;
        double projection,energy;
        Exposure(int t,int count,HankelModeR24.Mode m){born=t;span=count;fit=m;}
        void settle(Point z,int i,double u,double v){
            check(born<=i);
            double ax=0.,bx=0.,aw=0.,bw=0.;
            for(int j=0;j<70;j++){
                ax+=z.x[j]*fit.a[j];bx+=z.x[j]*fit.b[j];
                if(fit.oriented){aw+=z.prev[j]*fit.a[j];bw+=z.prev[j]*fit.b[j];}
            }
            double pred=limit((fit.oriented?.5*(ax*bw-bx*aw):ax*bx)-fit.mean)*limit(fit.strength);
            first=n==0?i:Math.min(first,i);last=Math.max(last,i);
            n++;energy+=pred*pred;projection+=pred*(fit.first*u+fit.second*v);
        }
        List<Object> snapshot(){return Arrays.asList(born,span,fit.key(),first,last,n,projection,energy);}
    }
    private static final class Point {
        Exposure frozen;
        double[] x=new double[70],prev;
        double[][] columns={new double[100],new double[100]};
        boolean a,b;
        int mask;
    }
    private static void direct(double[][] visible,int first,int t,Point f){
        int mask=0;
        for(int bit=0;bit<14;bit++){
            int size=1<<bit;
            if(t-first<size)break;
            double[] left=new double[5],right=left.clone();int nr=0,nl=0;
            for(int j=t-size;j<t;j++){
                if(visible[j]==null)continue;
                boolean newest=bit==0||j>=t-size/2;
                if(newest)nr++;else nl++;
                for(int k=0;k<5;k++)(newest?right:left)[k]+=visible[j][k];
            }
            boolean have=nr>0&&(nl>0||bit==0);
            if(have)mask|=size;
            for(int k=0;k<5;k++){
                double z=!have?0.:bit==0?right[k]:
                        (right[k]/nr-left[k]/nl)*StrictMath.sqrt((double)nl*nr/(nr+nl));
                check(Math.abs(f.x[bit*5+k]-limit(z))<1e-9);
            }
        }
        check(mask==f.mask);
    }
    private static double assigned(double[] x,int[] draw){
        double result=0.;
        for(int i=0;i<10;i++)result+=x[10*i+draw[i]-1];
        return result*3./10.;
    }
    void moment(PolicySpecR27 p,Map<String,Object> m,int begin,int end){
        boolean path=p.ast.op.equals("moment_area");
        var history=new ArrayList<Exposure>();
        double[][][] data=new double[2][10][10*end];
        for(int i=0;i<2;i++)for(int r=0;r<10;r++){
            var raw=p.ast.kids[i];
            var offset=raw.ints.clone();
            if(offset.length>0)offset[0]=1+Math.floorMod(offset[0]+r-p.position,10);
            var source=PolicyAstR27.leaf(raw.op,offset);
            var node=PolicyAstR27.op(i==0?ArrivalPathR24.PATH:ArrivalPathR24.WINDOW,source);
            ArrivalPathR24.fill(node,f.d,r+1,c.labels,end,data[i][r],ArrivalPathR24.Cut.FULL,null);
        }
        check(end<=f.s.trainTo&&end<f.d.size());
        var ledger=new HankelTraceR24(end+1);
        var tensor=new HankelModeR24(path);
        Exposure active=null;
        double[][] visible=new double[end][];
        Point[] points=new Point[end];boolean[] closed=new boolean[end];
        int first=0,tested=0;
        double energy=0.,projection=0.;
        for(int t=0;t<=end;t++){
            long current=f.d.causal.before(t);
            boolean reset=t>0&&(!f.d.consecutive(t,1)||!f.d.legacyIdentityR31&&
                    (current<=0||f.d.causal.before(t-1)<=0||current<=f.d.causal.before(t-1)));
            if(reset){first=t;tensor.begin(70);active=null;}
            ledger.advance(t,reset);
            for(int i=Math.max(first,t-128);i<t;i++){
                Point z=points[i];
                if(z==null||closed[i]||!f.d.causal.label(i))continue;
                if(!f.d.legacyIdentityR31&&!f.d.recordedDrawKnownByR341(i,current))continue;
                closed[i]=true;
                double u=assigned(z.columns[0],c.labels[i]),v=assigned(z.columns[1],c.labels[i]);
                visible[i]=new double[]{u,v,u*v,z.a?(u*u-1)/StrictMath.sqrt(2.):0.,z.b?(v*v-1)/StrictMath.sqrt(2.):0.};
                ledger.record(i,u,v,z.a,z.b);
                if(z.mask==0||path&&z.prev==null)continue;
                if(z.frozen!=null)z.frozen.settle(z,i,u,v);
                tensor.observe(z.x,z.prev,u,v);
                int n=tensor.observed();
                if(n%70==0&&Integer.bitCount(n/70)==1){
                    var direction=tensor.propose();
                    active=direction==null?null:new Exposure(t,n,direction);
                    if(active!=null)history.add(active);
                }
            }
            if(t<begin||t>=end)continue;
            var z=new Point();
            boolean ready=true;
            for(int k=0;k<2;k++)for(int r=0;r<10;r++)for(int j=0;j<10;j++){
                double x=data[k][r][t*10+j];ready&=Double.isFinite(x);
                z.columns[k][r*10+j]=x;
            }
            if(!ready)continue;
            z.a=orthogonal(z.columns[0],z.columns,0);
            z.b=orthogonal(z.columns[1],z.columns,1);
            if(!z.a&&!z.b)continue;
            points[t]=z;
            if(t>first&&points[t-1]!=null)z.prev=points[t-1].x;
            z.mask=ledger.read(z.x);direct(visible,first,t,z);z.frozen=active;
        }
        int best=0;var spans=new ArrayList<Object>();
        for(var h:history)if(h.n>0){
            spans.add(h.snapshot());best=Math.max(best,h.n);
            tested+=h.n;energy+=h.energy;projection+=h.projection;
        }
        same(spans,m.get("schedule"));
        check(best>=70&&energy>0.&&2*projection>energy&&m.size()==6);
        same(path,m.get("oriented"));same(tested,m.get("evaluated"));
        same(energy,m.get("energy"));same(projection,m.get("projection"));same(2*projection-energy,m.get("transfer"));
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
        var matrix=new LinkedHashMap<String,Object>(row(note.get("designs")));
        for(var v:row(note.get("conditionalAssignments")).entrySet()){
            check(v.getKey().equals("swap_field")||v.getKey().equals("cycle_field"));
            check(matrix.put(v.getKey(),v.getValue())==null);
        }
        for(var v:row(note.get("momentDesigns")).entrySet()){
            check(v.getKey().equals("moment_area")||v.getKey().equals("moment_square"));
            check(matrix.put(v.getKey(),v.getValue())==null);
        }
        for(var e:matrix.entrySet()){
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
            if(HankelScreenR24.kind(role))moment(p,row(d.get("transferMode")),cuts[0],cuts[1]);
            if(AllocationPolicyR24.kind(role))transfer(p,row(d.get("allocationScreen")),cuts[0],cuts[1]);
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
        boolean assignment=AllocationPolicyR24.kind(s.ast.op);
        var initial=Arrays.asList(Cut.LINEAR,Cut.RAW_LINEAR,Cut.NO_RANGE,Cut.NO_BOUNDARY,Cut.NO_CONDITIONAL,Cut.NO_EXTENSION,Cut.OLD_SURFACE,Cut.OLD_FIELD);
        boolean temporal=HankelScreenR24.kind(s.ast.op);
        int first=temporal?initial.size():assignment||FactorLawR24.program(s.ast.op)?2:1;
        var rows=list(plan.get("train"),parents.length+first);
        var original=new Audit();var full=cold(s,bounds[1],bounds[4],Cut.FULL,original,null);
        same(SurfaceStudyR24.detail(original),plan.get("learning"));
        boolean ok=true;
        for(int j=0;j<rows.size();j++){
            var r=row(rows.get(j));var spec=j<first?s:parents[j-first];
            Cut cut=j>=first?null:temporal?initial.get(j):assignment?(j==0?Cut.NO_WORD:Cut.OLD_SURFACE):
                    j==0?Cut.LAG_ONLY:Cut.NO_RULES;
            String arm=cut==null?spec.policyHash():cut.name();same(arm,r.get("reference"));
            var alt=cold(spec,bounds[1],bounds[4],cut,null,null);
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
        boolean learned=FactorLawR24.program(s.ast.op);
        boolean assignment=AllocationPolicyR24.kind(s.ast.op);
        boolean temporal=HankelScreenR24.kind(s.ast.op);
        if(temporal)labels.addAll(Arrays.asList("FIRST_ORDER","LINEAR","RAW_LINEAR","NO_LINEAR","ONE_LEVEL",
                "NO_ASSIGNMENT","OTHER","RECENT","NO_PRUNE","NO_REUSE","NO_REFIT","POOLED",
                "NO_RANGE","NO_RENEWAL","NO_LONG","NO_RETRACT","NO_BOUNDARY","NO_SUBSET","NO_CHANGE","NO_CONDITIONAL","NO_SITE","NO_MINOR","NO_EXTENSION","ON_TIME",
                "OLD_SURFACE","OLD_FIELD","FROZEN"));
        else if(assignment)labels.addAll(Arrays.asList("NO_WORD","OLD_SURFACE","NO_PRUNE","UNSPLIT",
                "NO_ASSIGNMENT","OTHER","REORDER","ON_TIME","LOCAL_ONLY","NO_EDIT","BASE_EDIT","LINEAR_EDIT","FROZEN"));
        else {
            labels.addAll(Arrays.asList("MAIN_ONLY","JOINT_ONLY","LAG_ONLY","NO_LINK"));
        if(learned)labels.addAll(Arrays.asList("NO_SWAP","NO_TIME","NO_RULES","ONE_SPLIT",
                "NO_AXES","NO_RESTART","DENSE_ONLY","RAW_RESPONSE"));
        else labels.addAll(Arrays.asList("DENSE_ONLY","RAW_RESPONSE","NO_SWAP","NO_TIME"));
        labels.addAll(Arrays.asList("OTHER","UNSPLIT","ON_TIME","UNCALIBRATED","FROZEN"));
        }
        var controls=list(result.get("controls"),labels.size());
        var physical=new LinkedHashMap<String,Object>();
        for(int k=0;k<labels.size();k++){
            var arm=row(controls.get(k));String name=labels.get(k);same(name,arm.get("arm"));
            var ranks=new byte[t.to];
            var ref=cold(k<donors.length?donors[k]:s,f.s.trainTo,t.to,
                    k<donors.length?null:Cut.valueOf(name),null,ranks);
            same(ref.temperature,arm.get("tau"));
            if(assignment&&Arrays.asList("NO_EDIT","BASE_EDIT","LINEAR_EDIT").contains(name)){
                for(int i=f.s.trainFrom;i<t.to;i++){
                    check(t.skipped[i]==ref.skipped[i]&&t.act[i]==ref.act[i]);
                    if(!t.skipped[i])check(t.pHit[i]==ref.pHit[i]);
                }
            }
            var metrics=new PolicyContrastR24(ref,c);
            same(metrics.summary(),arm.get("control"));same(new PolicyContrastR24.Pair(t,ref,c).summary(),arm.get("paired"));
            int[] actual=compareRows(t,ref,ranks,row(arm.get("exchanges")));
            reopenFold(ref,t,f.s.selectFrom,t.to,row(arm.get("quality")));
            physical.put(name,Arrays.asList(metrics.actions,metrics.hits,metrics.longestLoss,metrics.actionsHash,actual));
            controlCount++;
        }
        long choices=(learned||assignment?8L:3L)*count(note,"pilots",10000000);
        if(temporal){
            var book=audit.temporal;
            choices=10L*count(note,"pilots",10000000)+9L*count(note,"assignmentPilots",10000000);
            choices+=(2L*(training()[1]/70)*count(note,"momentPilots",10000000)+book.attempts+book.fits)*(74L*75+10);
            choices+=2L*book.started+book.offered+book.edits+book.measured+book.overturned;
            choices+=book.parked+book.allocated+book.contested+book.cellsUsed+32L*book.resolved+book.switches+2L*book.observedHead;
            output.put("temporal",book.original);
        }
        if(assignment){
            check(audit.assignment!=null);
            choices+=9L*count(note,"assignmentPilots",10000000)+2L*audit.assignment.attempts+audit.assignment.searches+28L+2L*audit.assignment.pairedChoices;
            output.put("assignment",audit.assignment.record());
        }
        if(learned){
            check(audit.tree!=null);
            choices+=2L*audit.tree.trials;
            output.put("factors",audit.tree.record());
        }
        long attempts=(gen+1L)*(1+labels.size()+choices);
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
        int offers=gate.size(),programs=0,allocations=0,moments=0;
        for(String role:Arrays.asList(JOINT,AREA,TENSOR,FactorLawR24.RANK,FactorLawR24.PATH,FactorLawR24.TRIPLE,"swap_field","cycle_field","moment_square","moment_area")){
            if(!step.containsKey(SurfaceStudyR24.KEY+role))continue;
            var note=row(step.get(SurfaceStudyR24.KEY+role));
            if(!"PROPOSED".equals(note.get("state")))continue;
            String source=FactorLawR24.source(role);
            boolean allocation=AllocationPolicyR24.kind(role);
            boolean temporal=HankelScreenR24.kind(role);
            if(temporal)moments++;
            if(allocation)allocations++;
            var ticket=row(earlier.get(NEXT));
            var choice=row(row(ticket.get(temporal?"momentDesigns":allocation?"conditionalAssignments":"designs")).get(source));
            if(temporal){
                same(note.get("momentPilots"),ticket.get("momentPilots"));
                same(note.get("assignmentPilots"),ticket.get("assignmentPilots"));
                same(note.get("transferMode"),choice.get("transferMode"));
            }
            if(allocation){
                same(note.get("assignmentPilots"),ticket.get("assignmentPilots"));
                same(note.get("allocationScreen"),choice.get("allocationScreen"));
            }
            var design=decode(choice);
            var s=design.child(role,gen);var gateRow=gate.remove(role);same(s.fullJson(),gateRow.get(0));
            var result=row(step.get(SurfaceStudyR24.PAIR+role));
            var out=new LinkedHashMap<String,Object>();
            out.put("formula",s.policyHash());out.put("status",gateRow.get(1));out.put("controlHash",hash(result));
            verifyTraining(note,s,design.parents());
            if(!source.equals(role)||allocation||temporal){
                if(!allocation&&!temporal)programs++;
                // Full old policy against disabled partitions, all raw
                // coordinates including withheld rows and every donor.
                int end=f.s.selectTo;
                double[] x=new double[10*end],y=x.clone(),scratch=x.clone(),other=x.clone();
                var parent=design.child(allocation||temporal?JOINT:source,gen);
                RankSurfaceR24.run(parent.ast,f.d,parent.position,c.labels,end,x,scratch,other,Cut.FULL,null);
                RankSurfaceR24.run(s.ast,f.d,s.position,c.labels,end,y,scratch,other,allocation||temporal?Cut.OLD_SURFACE:Cut.NO_RULES,null);
                check(Arrays.equals(x,y));
                out.put("restoredCells",x.length);
                out.put("previous",parent.policyHash());
                if(temporal){
                    var old=design.child(role.equals("moment_area")?"cycle_field":"swap_field",gen);
                    RankSurfaceR24.run(old.ast,f.d,old.position,c.labels,end,x,scratch,other,Cut.FULL,null);
                    RankSurfaceR24.run(s.ast,f.d,s.position,c.labels,end,y,scratch,other,Cut.OLD_FIELD,null);
                    check(Arrays.equals(x,y));out.put("oldField",old.policyHash());
                }
            }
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
        if(step.containsKey("surfaceSlotsR24")){
            var existing=list(step.get("surfaceSlotsR24"),2);
            same(offers-programs-allocations-moments,existing.get(1));
            if(step.containsKey("factorSlotsR24")){
                var slots=list(step.get("factorSlotsR24"),2);
                same(programs,slots.get(1));same(ResearchSignalR24.number(existing.get(0))-offers+programs+allocations+moments,slots.get(0));
            }else check(programs==0);
            if(step.containsKey("allocationSlotsR24")){
                var slots=list(step.get("allocationSlotsR24"),2);
                same(allocations,slots.get(1));same(ResearchSignalR24.number(existing.get(0))-offers+allocations+moments,slots.get(0));
            }else check(allocations==0);
            if(step.containsKey("momentSlotsR24")){
                var slots=list(step.get("momentSlotsR24"),2);
                same(moments,slots.get(1));same(ResearchSignalR24.number(existing.get(0))-offers+moments,slots.get(0));
            }else check(moments==0);
        }else check(offers==0);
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
