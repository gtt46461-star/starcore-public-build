package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/**
 * Frozen SELECT evidence shared by R13, STUDENT_ERROR and FEEDBACK. Each slot
 * stores the original calendar ordinal, sorted K3 with ACT/hit flags and
 * original probability. SKIP, voluntary PASS and ACT stay distinguishable.
 * Complete probability vectors and learned model identities feed a second
 * digest. Only ACT bins may propose a parameter change.
 */
final class ActLedgerR24 {
    static final String KEY="actCalibrationR24",ABI="ORIGINAL_SELECT_K3_ACT_BE18_V2";
    static final int WIDTH=18,MAX=5000;
    private ActLedgerR24(){}
    private static final class Bins {
        final long[] n=new long[10],hits=new long[10];
        final double[] sum=new double[10],sq=new double[10];
        final List<List<Long>> ordinals=new ArrayList<>(10);
        Bins(){for(int i=0;i<10;i++)ordinals.add(new ArrayList<>());}
        int skip,pass,act;
        void add(long target,int code,double p){
            if(code==0){skip++;return;}
            if((code/1000&1)==0){pass++;return;}
            int y=code/2000,i=Math.min(9,(int)(p*10));
            ordinals.get(i).add(target);
            n[i]++;hits[i]+=y;sum[i]+=p;sq[i]+=(p-y)*(p-y);act++;
        }
        Map<String,Object> losses(long first,long last){
            long opportunities=Math.addExact(last-first,1);
            check(opportunities>=act+pass+skip,"ACT_CALENDAR_SUPPORT");
            double absolute=0,loss=0,base=0;
            for(int i=0;i<10;i++){
                absolute+=Math.abs(sum[i]-hits[i]);loss+=sq[i];
                base+=hits[i]*.49+(n[i]-hits[i])*.09;
            }
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("opportunities",opportunities);m.put("calendarGaps",opportunities-act-pass-skip);
            m.put("missing",opportunities-act-pass);m.put("coverage",(double)act/opportunities);
            m.put("baseline",.30);
            m.put("ece",act==0?null:absolute/act);m.put("binaryBrier",act==0?null:loss/act);
            m.put("matchedBaselineBrier",act==0?null:base/act);m.put("bss",base>0?1-loss/base:null);
            return m;
        }
        List<Map<String,Object>> points(){
            List<Map<String,Object>> rows=new ArrayList<>();
            for(int i=0;i<10;i++){
                String label="["+i/10d+","+(i+1)/10d+(i==9?"]":")");
                Map<String,Object> row=ResearchObservatoryR30R1.point(label,n[i]==0?null:hits[i]/(double)n[i],n[i],
                        "SELECT 事前选三，按实际选择出手的期次校准。每箱至少 20 次，总支持至少 200 次。");
                row.put("expected",n[i]==0?null:sum[i]/n[i]);
                row.put("binaryBrier",n[i]==0?null:sq[i]/n[i]);
                row.put("supported",n[i]>=20);
                row.put("hitCount",hits[i]);
                row.put("originalActOrdinals",ordinals.get(i));
                row.put("matchedBaselineSum",hits[i]*.49+(n[i]-hits[i])*.09);
                row.put("probabilitySum",sum[i]);
                row.put("squaredErrorSum",sq[i]);
                rows.add(row);
            }
            return rows;
        }
    }
    static Map<String,Object> create(PolicySpecR27 owner,EvalContextR27 ctx,ReplayEvaluatorR27.Trace tr,long rev){
        int from=ctx.split.selectFrom,to=ctx.split.selectTo,n=to-from;
        check(ctx.labels==ctx.data.draws&&tr.from==ctx.split.trainFrom&&tr.to==to&&tr.position==owner.position
                &&tr.probabilityRows!=null&&n>0&&n<=MAX&&rev>=0,"ACT_DOMAIN");
        ByteBuffer rows=ByteBuffer.allocate(WIDTH*n);
        MessageDigest digest;
        try{digest=MessageDigest.getInstance("SHA-256");}catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
        ByteBuffer probs=ByteBuffer.allocate(80);
        digest.update(owner.policyHash().getBytes(StandardCharsets.US_ASCII));
        digest.update(Double.toHexString(tr.temperature).getBytes(StandardCharsets.US_ASCII));
        Bins bins=new Bins();
        for(int t=from;t<to;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            int code=0;
            double p=0;
            if(!tr.skipped[t]){
                int a=tr.k3[t*3],b=tr.k3[t*3+1],c=tr.k3[t*3+2];
                check(a>=0&&a<b&&b<c&&c<=9,"ACT_SET");
                double[] probabilities=tr.probabilityRows[t];
                check(probabilities!=null&&probabilities.length==10,"ACT_MISSING_PROBABILITY");
                p=tr.pHit[t];
                check(p>=0&&p<=1&&Math.abs(p-(probabilities[a]+probabilities[b]+probabilities[c]))<1e-10,"ACT_P_HIT");
                int y=ctx.data.draws[t][tr.at(t)-1]-1;
                int hit=y==a||y==b||y==c?1:0;
                check(hit==tr.hit[t],"ACT_OUTCOME");
                code=100*a+10*b+c+(tr.act[t]?1000:0)+2000*hit;
                double total=0;probs.clear();
                for(double x:probabilities){check(x>=0&&x<=1,"ACT_PROBABILITY");total+=x;probs.putDouble(x);}
                check(Math.abs(total-1)<1e-9,"ACT_SIMPLEX");
                digest.update(probs.array());
                if(owner.ast.modelPositions!=0)for(int i=1;i<=10;i++)if((owner.ast.modelPositions&(1<<(i-1)))!=0){
                    ModelSurfaceProviderR30.Surface s=ctx.cache.modelSurface(t,i);
                    check(s!=null&&s.targetOrdinal==ctx.data.ordinals[t],"ACT_MODEL");
                    digest.update(s.modelHash.getBytes(StandardCharsets.US_ASCII));
                    digest.update(s.probabilityHash.getBytes(StandardCharsets.US_ASCII));
                }
            }else check(!tr.act[t],"ACT_SKIP");
            bins.add(ctx.data.ordinals[t],code,p);
            rows.putLong(ctx.data.ordinals[t]).putShort((short)code).putDouble(p);
        }
        Map<String,Object> m=new LinkedHashMap<>();
        BoardMatrixR24.attach(m,owner,tr,from,to);
        m.put("version",owner.position==0?BoardMatrixR24.ABI:ABI);m.put("viewId","R13");m.put("role","SELECT");
        m.put("event","ORIGINAL_ACT_K3");m.put("parentHash",owner.policyHash());m.put("position",owner.position);
        m.put("modelTraceHash",RecoverySourceR24.hex(digest.digest()));m.put("fittedTemperature",tr.temperature);
        m.put("datasetHash",ctx.data.datasetHash);m.put("sourceRevision",rev);m.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
        m.put("fromOrdinal",ctx.data.ordinals[from]);m.put("throughOrdinal",ctx.data.ordinals[to-1]);
        m.put("calendarRows",n);m.put("missingCount",bins.skip);m.put("declaredPassCount",bins.pass);
        m.put("eligiblePredeclaredActs",bins.act);m.put("futureLabelsUsed",0);
        m.put("selectLosses",bins.losses(ctx.data.ordinals[from],ctx.data.ordinals[to-1]));
        m.put("fitStatus","ORIGINAL_FROZEN_RAW_EVENT");m.put("points",bins.points());
        m.put("orderedSlots",RecoverySourceR24.hex(rows.array()));
        m.put("actEventHash",StatsR27.sha256(JsonR27.write(m)));
        return m;
    }

    static void attach(Map<String,Object> f,Map<String,Object> m){
        for(String key:new String[]{"position","parentHash","modelTraceHash","event","eligiblePredeclaredActs","futureLabelsUsed",
                "fitStatus","selectLosses","points","actEventHash","missingCount","declaredPassCount","calendarRows"})f.put(key,m.get(key));
        f.put(KEY,m);
    }
    static void requireChart(Map<?,?> chart,EvalContextR27 ctx,long rev,String commit){
        Map<?,?> m=map(chart.get(KEY));
        require(m,ctx.data.datasetHash,hash(chart.get("parentHash")),rev,commit,ctx);
        for(String key:new String[]{"viewId","role","datasetHash","fromOrdinal","throughOrdinal","position","parentHash","modelTraceHash",
                "event","eligiblePredeclaredActs","futureLabelsUsed","fitStatus","selectLosses","points","actEventHash",
                "declaredPassCount","missingCount","calendarRows"})equal(m.get(key),chart.get(key),"ACT_CHART_"+key);
    }
    static void require(Map<?,?> m,String dataset,String parent,long revision,String source,EvalContextR27 ctx){
        boolean field=BoardMatrixR24.ABI.equals(m.get("version"));
        if(!field){
            equal(ABI,m.get("version"),"ACT_VERSION");
            check(!m.containsKey(BoardMatrixR24.EXEC)&&!m.containsKey(BoardMatrixR24.TAPE),"FIXED_ACT_BOARD");
        }
        equal(parent,hash(m.get("parentHash")),"ACT_PARENT");
        equal(dataset,hash(m.get("datasetHash")),"ACT_DATASET");
        equal(source,m.get("sourceCommit"),"ACT_SOURCE");
        check(number(m.get("sourceRevision"))==revision,"ACT_REVISION");
        equal("SELECT",m.get("role"),"ACT_ROLE");equal("R13",m.get("viewId"),"ACT_R13");
        equal("ORIGINAL_ACT_K3",m.get("event"),"ACT_EVENT");
        int pos=(int)number(m.get("position"));
        double tau=real(m.get("fittedTemperature"));
        check((field?pos==0:pos>=1&&pos<=10)&&number(m.get("position"))==pos&&tau>0&&number(m.get("futureLabelsUsed"))==0,"ACT_METADATA");
        hash(m.get("modelTraceHash"));
        long count=number(m.get("calendarRows"));
        check(count>=1&&count<=MAX&&m.get("orderedSlots") instanceof String,"ACT_LENGTH");
        if(ctx!=null)check(count==ctx.split.selectTo-ctx.split.selectFrom&&dataset.equals(ctx.data.datasetHash)
                &&ctx.labels==ctx.data.draws,"ACT_WINDOW");
        String sites=field?BoardMatrixR24.require(m,parent,count):null;
        String raw=(String)m.get("orderedSlots");
        check(raw.length()==count*WIDTH*2,"ACT_WIRE");
        Map<Object,Object> original=new LinkedHashMap<>(m);
        String expected=hash(original.remove("actEventHash"));
        equal(expected,StatsR27.sha256(JsonR27.write(original)),"ACT_DIGEST");
        byte[] data=new byte[raw.length()/2];
        for(int i=0;i<data.length;i++){
            if((i&2047)==0)CooperativeContinuationR26.poll();
            int a=Character.digit(raw.charAt(i*2),16),b=Character.digit(raw.charAt(i*2+1),16);
            check(a>=0&&b>=0,"ACT_HEX");data[i]=(byte)(a*16+b);
        }
        ByteBuffer slots=ByteBuffer.wrap(data);
        Bins bins=new Bins();long prior=-1;
        for(int i=0;i<count;i++){
            if((i&63)==0)CooperativeContinuationR26.poll();
            long ordinal=slots.getLong();
            int code=slots.getShort();
            double p=slots.getDouble();
            check(ordinal>prior&&(i>0||ordinal==number(m.get("fromOrdinal"))),"ACT_ORDER");
            prior=ordinal;
            int row=ctx==null?0:ctx.split.selectFrom+i;
            if(ctx!=null)check(ordinal==ctx.data.ordinals[row],"ACT_CALENDAR");
            int physical=field?BoardMatrixR24.site(sites,i):pos;
            if(field)check((physical==0)==(code==0),"BOARD_SITE_MATCH");
            if(code==0)check(p==0,"ACT_SKIP_MASS");
            else{
                int a=code/100%10,b=code/10%10,c=code%10;
                check(code>0&&code<4000&&a<b&&b<c&&p>=0&&p<=1,"ACT_SLOT");
                if(ctx!=null){
                    int actual=ctx.data.draws[row][physical-1]-1;
                    check(code/2000==(actual==a||actual==b||actual==c?1:0),"ACT_LABEL");
                }
            }
            bins.add(ordinal,code,p);
        }
        check(prior==number(m.get("throughOrdinal"))&&bins.act==number(m.get("eligiblePredeclaredActs"))
                &&bins.pass==number(m.get("declaredPassCount"))&&bins.skip==number(m.get("missingCount")),"ACT_N");
        equal(JsonR27.write(bins.points()),JsonR27.write(m.get("points")),"ACT_BINS");
        equal(JsonR27.write(bins.losses(number(m.get("fromOrdinal")),prior)),JsonR27.write(m.get("selectLosses")),"ACT_LOSSES");
    }

    static final class Decision {
        final String[] sources;
        final String eventHash;
        final double fitted,factor,next;
        Decision(Map<?,?> m,int sign,boolean matrices){
            sources=matrices?new String[]{"MATRIX:FEEDBACK","MATRIX:STUDENT_ERROR"}:new String[]{"R13"};
            eventHash=hash(m.get("actEventHash"));fitted=real(m.get("fittedTemperature"));
            // The replay engine multiplies z by beta. Its numeric parameter
            // is inverse temperature. T' = T * factor implies beta' = beta/factor.
            factor=sign>0?1.5:2.0/3;
            next=Math.max(.05,Math.min(20,fitted/factor));
        }
        String description(){
            return "Original SELECT ACT-K3 parameter iteration. T factor="+factor+
                    ", beta="+fitted+" -> "+next+", event="+eventHash+". Independent evaluation required";
        }
    }
    private static Map<?,?> ledger(Map<String,Object> f,PolicySpecR27 p,boolean chart){
        if(f==null||!p.policyHash().equals(f.get(chart?"parentHash":"policyHash")))return null;
        Object raw=(chart?f:map(f.get("details"))).get(KEY);
        if(!(raw instanceof Map))return null;
        Map<?,?> m=(Map<?,?>)raw;
        return p.policyHash().equals(m.get("parentHash"))&&number(m.get("position"))==p.position?m:null;
    }
    @SuppressWarnings("unchecked")
    static Decision choose(PolicySpecR27 base,Map<String,Object> chart,Map<String,Object> feedback,Map<String,Object> error){
        // A moving site is calibrated inside its own online, paired
        // readout. The legacy scalar temperature edit has a fixed target.
        if(base==null||base.position==0||SetIntersectionPolicyR30.exact(base))return null;
        Map<?,?> r=ledger(chart,base,true),a=ledger(feedback,base,false),b=ledger(error,base,false);
        // All three were checked against the same active calendar on load.
        // A conflicting same-parent result is quarantined, not cherry picked.
        Map<?,?> one=null;
        for(Map<?,?> source:Arrays.asList(r,a,b))if(source!=null){
            if(one!=null&&!one.get("actEventHash").equals(source.get("actEventHash")))return null;
            one=source;
        }
        boolean matrices=a!=null&&b!=null;
        Map<?,?> selected=matrices?a:r;
        if(selected==null)return null;
        ResearchObservatoryR30R1.CalibrationR19 score=ResearchObservatoryR30R1.calibrationR19((Map<String,Object>)selected);
        if(score==null||!score.actionable())return null;
        Decision decision=new Decision(selected,score.weighted.signum(),matrices);
        return decision.next==decision.fitted?null:decision;
    }
}
