package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** Immutable evidence used by R03. Row i contains the ten observed historical
 * numbers as zero based digits. Nothing after the SELECT cut is encoded.
 * Contiguous ordinal differences are checked again for every lag. */
public final class LagResearchR24 {
    private LagResearchR24(){}
    static final String MATRIX="MATRIX:CROSS_POSITION_FLOW";
    static final int[] LAGS={1,2,5,10};
    public static final String DATA="lagWindowR24", DIGEST="lagWindowHashR24";
    static String encode(ReplayDatasetR27 d,int from,int to,String tensor){
        Map<String,Object> out=new LinkedHashMap<>();
        int first=Math.max(0,from-10);
        out.put("dataset",d.datasetHash);out.put("tensor",tensor);
        out.put("start",from-first);out.put("version","DIRECTED_LAG_1");
        List<Long> keys=new ArrayList<>();
        StringBuilder text=new StringBuilder();
        for(int t=first;t<to;t++){
            keys.add(d.ordinals[t]);
            for(int v:d.draws[t])text.append((char)('0'+v-1));
        }
        out.put("digits",text.toString());out.put("ordinals",keys);
        return JsonR27.write(out);
    }

    public static final class Window {
        public final String tensor,dataset;
        final int start;
        private final String draws;
        private final long[] ord;
        private final int[] support=new int[4];
        private final int[][][] matches=new int[4][10][10],shuffled=new int[4][10][10];
        public Window(String json,String sha){
            check(json!=null&&json.length()<=16000&&StatsR27.sha256(json).equals(sha),"LAG_WINDOW_HASH");
            Map<?,?> f=map(JsonR27.parse(json));
            equal("DIRECTED_LAG_1",f.get("version"),"LAG_VERSION");
            tensor=hash(f.get("tensor"));dataset=hash(f.get("dataset"));
            start=Math.toIntExact(number(f.get("start")));
            draws=(String)f.get("digits");
            List<?> keys=list(f.get("ordinals"));
            check(start>=0&&start<=10&&keys.size()>start&&keys.size()<=start+256&&draws.length()==keys.size()*10,"LAG_SIZE");
            ord=new long[keys.size()];
            for(int i=0;i<ord.length;i++){
                ord[i]=number(keys.get(i));
                check(ord[i]>0&&(i==0||ord[i]>ord[i-1]),"LAG_ORDER");
                int mask=0;
                for(int p=1;p<=10;p++){
                    int digit=value(i,p);
                    check(digit>=1&&digit<=10,"LAG_DIGIT");
                    mask|=1<<(digit-1);
                }
                check(mask==1023,"LAG_ROW");
            }
            // A seeded circular shift on the nine peers, never the target
            // or the original peer. The permutation only uses the ordinal.
            int[] index=new int[11];
            for(int k=0;k<LAGS.length;k++)for(int t=start;t<ord.length;t++){
                if(!valid(t,LAGS[k]))continue;
                int past=t-LAGS[k];
                for(int s=1;s<=10;s++)index[value(past,s)]=s;
                support[k]++;
                int shift=shift(t,LAGS[k]);
                for(int p=1;p<=10;p++){
                    int src=index[value(t,p)];
                    matches[k][p-1][src-1]++;
                    if(src!=p)shuffled[k][p-1][rotate(src,p,9-shift)-1]++;
                }
            }
        }
        private int shift(int t,int lag){
            long key=ord[t]*0x9e3779b97f4a7c15L+lag*0x1f123bb5L;
            return 1+(int)((key^(key>>>33))&7L);
        }
        private static int rotate(int s,int p,int offset){
            int peer=(s>p?s-2:s-1);
            int rotated=(peer+offset)%9+1;
            return rotated>=p?rotated+1:rotated;
        }
        private int value(int t,int p){return draws.charAt(t*10+p-1)-'0'+1;}
        private boolean valid(int t,int lag){return t>=lag&&ord[t]-ord[t-lag]==lag;}
        public int size(){return ord.length-start;}
        public int count(int lag){return support[indexOf(lag)];}
        public long first(){return ord[start];}
        public long last(){return ord[ord.length-1];}
        public Edge edge(int source,int target,int lag){
            check(source>=1&&source<=10&&target>=1&&target<=10,"LAG_POS");
            int k=indexOf(lag);
            return new Edge(this,k,source,target);
        }
        public String sample(int source,int target,int lag,int row){
            edge(source,target,lag);
            check(row>=0&&row<size(),"LAG_SAMPLE");
            int t=row+start;
            if(!valid(t,lag))return ord[t]+"  缺少连续前序，排除";
            int past=t-lag,shuffledPosition=source==target?target:rotate(source,target,shift(t,lag));
            return ord[past]+" → "+ord[t]+"  源 "+value(past,source)+"  自身 "+value(past,target)+
                "  打乱 P"+shuffledPosition+"="+value(past,shuffledPosition)+"  揭晓 "+value(t,target);
        }
    }

    public static final class Edge {
        public final int source,target,lag,n,match;
        public final double effect,lower,upper,baseline,self,cross,shuffled;
        public final boolean compilable,supported,eligible;
        public final String id;
        private Edge(Window w,int k,int source,int target){
            this.source=source;this.target=target;this.lag=LAGS[k];n=w.support[k];
            match=w.matches[k][target-1][source-1];
            id="P"+source+"@"+lag+"→P"+target;
            compilable=lag<=3; supported=source!=target&&n>=200;
            double p=n>0?match/(double)n:Double.NaN;
            effect=p-.1;
            eligible=supported&&compilable&&effect>0;
            // Pointwise Wilson interval, descriptive only. Calendar dependence
            // and selection across many cells preclude a discovery claim.
            double z=1.959963984540054,q=z*z/n;
            double centre=(p+q*.5)/(1+q),margin=z*Math.sqrt((p*(1-p)+q*.25)/n)/(1+q);
            lower=centre-margin-.1;upper=centre+margin-.1;
            baseline=n==0?Double.NaN:.45;
            self=loss(w.matches[k][target-1][target-1],n);
            cross=loss(match,n);
            shuffled=source==target?Double.NaN:loss(w.shuffled[k][target-1][source-1],n);
        }
        // Same ten-class half Brier and one input lookup in all arms. A
        // Laplace prior and one indicator put 2/11 on the selected digit
        // and 1/11 on each peer. The null arm masks the lookup to uniform.
        private static double loss(int hits,int n){
            if(n==0)return Double.NaN;
            return .5*(1+13.0/121-2*(1+hits/(double)n)/11);
        }
        public String status(){
            if(n==0)return "无连续样本";
            if(source==target)return "自回归对照";
            if(!supported)return "支持不足，方向未知";
            if(!compilable)return "仅观察，超出可执行滞后范围";
            return effect>0?"正向研究候选":effect<0?"负向观察":"无方向";
        }
        public String label(){
            return id+" · "+status()+" · n="+n+(n==0?"":String.format(Locale.ROOT," · %+.4f [%+.4f, %+.4f]",effect,lower,upper));
        }
    }

    private static int indexOf(int lag){
        for(int i=0;i<LAGS.length;i++)if(LAGS[i]==lag)return i;
        throw invalid("LAG_AXIS");
    }

    static void attach(Map<String,Object> f,EvalContextR27 c,String tensor){
        int to=c.split.selectTo,from=Math.max(c.split.selectFrom,to-256);
        String json=encode(c.data,from,to,tensor),sha=StatsR27.sha256(json);
        Window w=new Window(json,sha);
        f.put(DATA,json);f.put(DIGEST,sha);
        f.put("lagEstimatorR24","DESCRIPTIVE_WILSON_95_OVER_UNIFORM_POINTWISE");
        f.put("lagControlsR24","HALF_BRIER_ONE_LAPLACE_OBSERVATION_UNIFORM_SELF_FIXED_PERMUTED");
        f.put("lagWindowFromR24",w.first());
        f.put("lagWindowToR24",w.last());
        List<Object> legacy=new ArrayList<>();
        for(int p=1;p<=10;p++)for(int s=1;s<=10;s++){
            int n=0,match=0;
            for(int t=c.split.selectFrom;t<to;t++)if(c.data.consecutive(t,1)){
                n++;
                if(c.data.draws[t][p-1]==c.data.draws[t-1][s-1])match++;
            }
            legacy.add(Arrays.asList(p,s,1,n,n==0?null:match/(double)n-.1));
        }
        f.put("fullSelectLagOneR24",legacy);
        Map<String,Object> counts=new LinkedHashMap<>();
        int eligible=0,signed=0;
        for(int lag:LAGS){
            counts.put(Integer.toString(lag),w.count(lag));
            for(int p=1;p<=10;p++)for(int s=1;s<=10;s++){
                Edge edge=w.edge(s,p,lag);
                if(edge.eligible)eligible++;
                if(edge.supported&&edge.effect!=0)signed++;
            }
        }
        f.put("supportByLagR24",counts);f.put("eligibleCrossR24",eligible);f.put("signedEdgesR24",signed);
        if(eligible==0)f.put("reason",signed==0?"CROSS_NEEDS_SUPPORTED_DISTINCT_PEERS":"NO_EXECUTABLE_POSITIVE_CROSS");
        // Default cache page. The other lags use the same pinned data in the UI.
        Map<String,Integer> degree=new LinkedHashMap<>();
        List<Object> edges=new ArrayList<>();
        for(int s=1;s<=10;s++)for(int p=1;p<=10;p++){
            Edge e=w.edge(s,p,1);
            if(!e.supported||e.effect==0)continue;
            String a="源"+s,b="目标"+p;
            degree.merge(a,1,Integer::sum);degree.merge(b,1,Integer::sum);
            Map<String,Object> link=new LinkedHashMap<>();
            link.put("from",a);link.put("to",b);link.put("label",e.label());
            link.put("tensor",tensor);link.put("sampleHash",sha);
            edges.add(link);
        }
        f.put("edges",edges);
        for(Map.Entry<String,Integer> e:degree.entrySet())ResearchObservatoryR30R1.points(f).add(
            ResearchObservatoryR30R1.point(e.getKey(),e.getValue(),w.count(1),"有支持的有向边数，按滞后和目标逐页查看"));
    }

    static void validate(Map<?,?> frame,EvalContextR27 c,long revision){
        int to=c.split.selectTo,from=Math.max(c.split.selectFrom,to-256);
        for(int i=0;i<2;i++){
            String kind=i==0?"NUMBER_POSITION_COMPATIBILITY":"CROSS_POSITION_FLOW";
            String field=i==0?"numberPosition":"directedLag";
            String payload=JsonR27.write(frame.get(field));
            String hash=hash(list(frame.get("sourceHashes")).get(i));
            equal(hash,StatsR27.sha256(payload),"R03_TENSOR_HASH");
            MatrixTensorR30R1.Tensor actual=MatrixResearchR30R1.build(kind,c,null,revision);
            equal(actual.payload,payload,"R03_TENSOR_DATA");
            if(i==1)equal(encode(c.data,from,to,actual.hash),frame.get(DATA),"R03_WINDOW_DATA");
        }
        equal(StatsR27.sha256((String)frame.get(DATA)),frame.get(DIGEST),"R03_REPLAY");
    }

    // Read the declared lag, never infer a lag from the column offset.
    static List<int[]> choices(Map<?,?> tensor,int target){
        List<int[]> candidates=new ArrayList<>();
        if(tensor==null||target<1||target>10)return candidates;
        List<?> columns=list(tensor.get("columns")),rows=list(tensor.get("rows"));
        check(columns.size()==40&&rows.size()==10,"LAG_AXES");
        int row=rows.indexOf("targetPosition"+target);
        check(row>=0&&new HashSet<>(rows).size()==10,"LAG_ROW_LABEL");
        List<?> n=list(list(tensor.get("support")).get(row)),
            v=list(list(tensor.get("values")).get(row)),mask=list(list(tensor.get("present")).get(row));
        check(n.size()==40&&v.size()==40&&mask.size()==40,"LAG_COLUMNS");
        Set<String> expected=new HashSet<>();
        for(int source=1;source<=10;source++)for(int lag:LAGS)expected.add("sourcePosition"+source+"@lag"+lag);
        for(int col=0;col<columns.size();col++){
            Object key=columns.get(col);
            check(expected.remove(key),"LAG_COLUMN_LABEL");
            String label=(String)key;
            int at=label.indexOf('@');
            int source=Integer.parseInt(label.substring("sourcePosition".length(),at));
            int lag=Integer.parseInt(label.substring(at+4));
            long count=number(n.get(col));
            check(count>=0&&count<=256&&Boolean.valueOf(count>0).equals(mask.get(col))
                    &&(count>0)==(v.get(col)!=null),"LAG_MASK");
            if(count==0)continue;
            double delta=real(v.get(col));
            check(delta>=-.1&&delta<=.9,"LAG_RANGE");
            if(source!=target&&lag<=3&&count>=200&&delta>0)candidates.add(new int[]{source,lag,col});
        }
        return candidates;
    }

    static Object verifySelected(PolicySpecR27 child,String view,String run,Map<?,?> plan,String original){
        Map<?,?> frame=map(map(JsonR27.parse(original)).get("frame"));
        Map<String,Object> actual=selected(child,view,run,frame);
        Object declared=plan.get("crossSelectionR24");
        equal(JsonR27.write(actual),JsonR27.write(declared),"LAG_SUBSTITUTION");
        return actual;
    }
    static Map<String,Object> selected(PolicySpecR27 child,String view,String run,Map<?,?> frame){
        Map<?,?> tensor=MATRIX.equals(view)?frame:map(frame.get("directedLag"));
        int[] args;
        if(DirectedFlowR35.OP.equals(child.meta.operator))args=DirectedFlowR35.check(child,tensor);
        else{
            check("RESEARCH_CROSS".equals(child.meta.operator)&&"I04".equals(child.meta.idea)
                    &&child.meta.parents.isEmpty()&&"zscore".equals(child.ast.op)
                    &&child.ast.kids.length==1&&"cross".equals(child.ast.kids[0].op),"LAG_PROGRAM");
            args=child.ast.kids[0].ints;
        }
        String hash=StatsR27.sha256(JsonR27.write(tensor));
        if("R03".equals(view))equal(hash,list(frame.get("sourceHashes")).get(1),"LAG_TENSOR");
        for(int[] choice:choices(tensor,child.position))if(choice[0]==args[0]&&choice[1]==args[1]){
            Map<String,Object> result=new LinkedHashMap<>();
            result.put("sourceView",view);result.put("run",run);result.put("tensorHash",hash);
            result.put("target",child.position);result.put("source",choice[0]);result.put("lag",choice[1]);
            result.put("column",list(tensor.get("columns")).get(choice[2]));
            int at=list(tensor.get("rows")).indexOf("targetPosition"+child.position);
            for(String label:new String[]{"support","values","present"})
                result.put(label,list(list(tensor.get(label)).get(at)).get(choice[2]));
            result.put("policyHash",child.policyHash());result.put("authority","SELECT_HYPOTHESIS");
            return result;
        }
        throw invalid("LAG_WRONG_EDGE");
    }
}
