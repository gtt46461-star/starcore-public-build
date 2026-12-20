package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.io.*;
import java.time.*;
import java.time.format.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/**
 * Local diagnostic on overlapping, already exposed archives. No shared selection
 * ranges in the follow-up denominator. Freeze the executable AND its original
 * temperature at discovery. Never fit or reselect it on the later results.
 * No visit to HOLDOUT, live store, permissions, or a production ledger.
 */
public final class BoundHistoryR24 {
    static final class Frame {
        final int index;
        final ReplayDatasetR27 d;
        final SplitR27 s;
        final long start,last;
        final int known,observed;
        Frame(int k,ReplayDatasetR27 x){
            index=k;d=x;s=SplitR27.of(x,null);
            require(s.trainTo==s.selectFrom&&s.selectTo<=s.holdoutFrom&&s.selectSize()>0);
            start=d.ordinals[s.selectFrom];last=d.ordinals[s.selectTo-1];
            int available=0,ready=0;
            for(int j=s.trainFrom;j<s.trainTo;j++)if(d.causal.label(j))available++;
            for(int j=s.selectFrom;j<s.selectTo;j++)if(d.causal.label(j))ready++;
            known=available;observed=ready;
        }
        void audit(){
            var r=new LinkedHashMap<String,Object>();
            r.put("kind","frame");r.put("frame",index);r.put("identity",d.datasetHash);
            r.put("train",s.trainSize());r.put("trainReady",known);
            r.put("select",s.selectSize());r.put("selectReady",observed);
            r.put("start",start);r.put("end",last);r.put("holdoutAccesses",0);
            System.err.println(JsonR27.write(r));
        }
    }
    static final class Program {
        final PolicySpecR27 model;
        final Frame source;
        final String key;
        final double scale;
        Program(Frame f,PolicySpecR27 p,double t){
            model=PolicySpecR27.parse(p.fullJson());key=p.policyHash();scale=t;source=f;
            require(Double.isFinite(t)&&t>0&&key.equals(model.policyHash()));
        }
    }
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("R24_DEVELOPMENT_FORMULA_BOUNDARY");}
    static void consume(Program p,Frame f,Trace t,String kind,String parent,Trace reference,int serial) {
        require(t.temperature==p.scale&&t.position==p.model.position&&t.to==f.s.selectTo&&t.from<=f.s.selectFrom);
        require(f==p.source||p.source.last<f.start);
        StringBuilder tape=new StringBuilder(),proof=new StringBuilder();
        int action=0,hit=0,unavailable=0,miss=0,worst=0,with=0,swaps=0,win=0,loss=0;
        for(int i=f.s.selectFrom;i<t.to;i++){
            int mask=0;
            boolean ok=!t.skipped[i];
            if(ok){
                for(int k=0;k<3;k++){
                    int d=t.k3[3*i+k];
                    require(d>=0&&d<10);
                    mask|=1<<d;
                }
                require(f.d.causal.label(i)&&Integer.bitCount(mask)==3);
                int actual=f.d.draws[i][t.position-1]-1;
                require(t.hit[i]==((mask>>>actual)&1));
                if(t.act[i]){
                    action++;hit+=t.hit[i];if(t.hit[i]==0)worst=Math.max(worst,++miss);else miss=0;
                }
                if(reference!=null&&t.act[i]&&reference.act[i]&&!reference.skipped[i]){
                    with++;
                    if(t.signature(i)!=reference.signature(i))swaps++;
                    int change=t.hit[i]-reference.hit[i];if(change>0)win++;if(change<0)loss++;
                }
            }else unavailable++;
            // The code and score are retained privately. No issue or draw leaves the test.
            char c=!ok?'x':!t.act[i]?'-':t.hit[i]==1?'1':'0';
            tape.append(c);
            proof.append(f.d.ordinals[i]).append('/').append(mask).append('/').append(c).append(',');
        }
        Map<String,Object> a=new LinkedHashMap<>();
        a.put("part",kind);a.put("origin",p.source.index);a.put("frame",f.index);
        a.put("arm",serial);a.put("parent",parent);a.put("hash",p.key);
        a.put("position",t.position);a.put("ast",p.model.ast.toString());
        a.put("temperature",Double.toHexString(t.temperature));a.put("formula",p.model.canonical());
        a.put("actions",action);a.put("hits",hit);a.put("unscored",unavailable);a.put("longest",worst);
        a.put("coIssued",with);a.put("changed",swaps);a.put("gained",win);a.put("lost",loss);
        a.put("proof",StatsR27.sha256(proof.toString()));a.put("tape",tape.toString());
        System.out.println(JsonR27.write(a));
    }
    static void generate(Frame f,EvalContextR27 c,List<Program> issued){
        for(int target=1;target<=10;target++)for(int form=0;form<6;form++){
            int serial=form*10+target-1,arm=(form+target-1)%4;
            var parent=PermutationSearchR24.policy(arm,target,PermutationSearchR24.reference(target,serial),form,serial,0);
            if(ScoreCalendarR24.delayedTrain(c))parent=ScoreCalendarR24.register(parent);
            var evidence=new LinkedHashMap<String,Object>();
            var child=ResidualGrowthR24.propose(c,parent,0,6,new CreationBudgetR31(27,1L<<40,1L<<32),evidence);
            Map<String,Object> result=new LinkedHashMap<>();
            result.put("origin",f.index);result.put("serial",serial);result.put("study",evidence);
            System.err.println(JsonR27.write(result));
            if(child==null)continue;
            Trace pred=FormulaExecutionR24.evaluate(c,child).trace;
            Trace ref=FormulaExecutionR24.evaluate(c,parent).trace;
            Program p=new Program(f,child,pred.temperature);
            consume(p,f,pred,"DEVELOP",parent.policyHash(),ref,serial);
            issued.add(p);
        }
    }

    static List<Frame> frames()throws Exception{
        List<Frame> all=new ArrayList<>();
        var reader=new BufferedReader(new InputStreamReader(System.in,"UTF-8"));
        String[] codes={"0a0f","173","211","870c","89d1","9325","fabe","e31"};
        for(String src;(src=reader.readLine())!=null;){
            require(all.size()<codes.length&&codes[all.size()].equals(src));
            List<ReplayDatasetR27.Row> data=new ArrayList<>();
            for(int i=0;i<5000;i++){
                String[] a=reader.readLine().split(" ");
                long ord=(LocalDate.parse(a[0].substring(0,8),DateTimeFormatter.BASIC_ISO_DATE).toEpochDay()
                        -LocalDate.of(2020,1,1).toEpochDay())*1440+Integer.parseInt(a[0].substring(8));
                int[] v=new int[10];for(int j=0;j<10;j++)v[j]=Integer.parseInt(a[3+j]);
                data.add(new ReplayDatasetR27.Row(a[0],ord,v,Long.parseLong(a[1]),Long.parseLong(a[2]),
                        ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
            }
            var d=ReplayDatasetR27.of(data);
            require(d.size()==5000&&d.rejectedRows==0);
            all.add(new Frame(all.size(),d));
        }
        require(all.size()==codes.length);
        all.sort(Comparator.comparingLong((Frame f)->f.start).thenComparingInt(f->f.index));
        return all;
    }
    public static void main(String[] args)throws Exception{
        List<Frame> all=frames();
        long prior=Long.MIN_VALUE;
        var born=new ArrayList<Program>();
        for(Frame f:all){
            f.audit();
            if(f.known==0||f.observed==0)continue;
            boolean disjoint=prior<f.start;
            try(FeatureCacheR27 cache=new FeatureCacheR27(f.d);EvalContextR27 c=new EvalContextR27(cache,f.s,null)){
                if(disjoint){
                    for(var p:born)if(p.source.last<f.start)
                        consume(p,f,c.selectTrace(p.model,p.scale),"LATER_EXPOSED",null,null,-1);
                    prior=f.last;
                }
                generate(f,c,born);
            }
            System.err.println("frame "+f.index+" new or overlapping "+born.size()+" disjoint "+disjoint);
        }
    }
}
