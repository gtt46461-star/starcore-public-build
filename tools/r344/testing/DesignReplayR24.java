package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoundHistoryR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/** Independently reproduce the historical parent triples and their two
 * interval design matrices. Does not call the production pair scorer. */
public final class DesignReplayR24 {
    static int[] replay(Frame f,EvalContextR27 c,Map<String,Object> v,Map<String,Object> e,int gen){
        var p=PolicySpecR27.parse((String)v.get("formula"));
        check(p.policyHash().equals(v.get("id"))&&e!=null&&v.get("id").equals(e.get("hash")));
        check(e.get("part").equals("DEVELOP")&&count(e,"arm",Integer.MAX_VALUE)==gen);
        double tau=Double.valueOf((String)e.get("temperature"));
        var t=c.selectTrace(p,tau);
        check(t.to==f.s.selectTo&&t.to<=f.s.holdoutFrom&&t.temperature==tau);
        int[] observed=new int[t.to];var proof=new StringBuilder();
        String tape=(String)e.get("tape");
        for(int j=f.s.selectFrom;j<t.to;j++){
            int bits=0;
            if(!t.skipped[j]){
                for(int k=0;k<3;k++)bits|=1<<t.k3[3*j+k];
                check(Integer.bitCount(bits)==3);
                observed[j]=bits;
            }
            char value=t.skipped[j]?'x':!t.act[j]?'-':t.hit[j]==1?'1':'0';
            check(value==tape.charAt(j-f.s.selectFrom));
            proof.append(f.d.ordinals[j]).append('/').append(bits).append('/').append(value).append(',');
        }
        check(e.get("proof").equals(StatsR27.sha256(proof.toString())));
        c.releaseRetiredR31(p);return observed;
    }
    static int[] interval(Frame f,int[] x,int[] y,int from,int until){
        int[] count=new int[8];int[] previous=new int[10];
        for(int t=from;t<until;t++){
            if(x[t]==0||y[t]==0)continue;
            int same=0;
            boolean paired=t>from&&x[t-1]!=0&&y[t-1]!=0&&f.d.consecutive(t,1);
            for(int k=0;k<10;k++){
                int a=(x[t]>>k)&1,b=(y[t]>>k)&1;
                same+=a*b;
                if(paired){
                    count[4]+=(a-b)*(a-b);count[5]+=previous[k]*previous[k];count[6]+=(a-b)*previous[k];
                }
                previous[k]=a-b;
            }
            count[same]++;if(paired)count[7]++;
        }
        return count;
    }
    static List<Map<String,Object>> load(String path,String key,String expected)throws Exception{
        var values=new ArrayList<Map<String,Object>>();
        try(var lines=new BufferedReader(new InputStreamReader(new FileInputStream(path),StandardCharsets.UTF_8))){
            String line;
            while((line=lines.readLine())!=null){
                var r=row(JsonR27.parse(line));
                if(expected.equals(r.get(key)))values.add(r);
            }
        }
        return values;
    }
    public static void main(String[] args)throws Exception{
        var all=frames();
        var tickets=load(args[0],"kind","generation");
        var index=new HashMap<String,Map<String,Object>>();
        for(var e:load(args[1],"part","DEVELOP")){
            String key=e.get("frame")+"-"+e.get("hash");check(index.put(key,e)==null);
        }
        int visited=0;
        for(Frame f:all)try(var cache=new FeatureCacheR27(f.d);var c=new EvalContextR27(cache,f.s,null)){
            var known=new HashMap<String,int[]>();
            for(var step:tickets){
                if(count(step,"frame",all.size()-1)!=f.index)continue;
                int g=count(step,"generation",100000);
                check(count(step,"holdoutAccesses",0)==0);
                if(!step.containsKey("setSearchR24"))continue;
                visited++;
                var note=row(step.get("setSearchR24"));
                check(f.d.datasetHash.equals(note.get("dataset"))&&Boolean.FALSE.equals(note.get("formal")));
                var byRole=new TreeMap<>(row(note.get("roleDesignsR24")));
                check(byRole.put("set_cover",note)==null);
                for(var entry:byRole.entrySet()){
                    String arm=entry.getKey();
                    var m=row(entry.getValue());var design=row(m.get("pairedDesignR24"));
                    check(arm.equals(design.get("role")));
                    int[][] rows=new int[2][];int j=0;
                    for(String side:Arrays.asList("left","right")){
                        var source=row(m.get(side));String h=(String)source.get("id");
                        if(!known.containsKey(h))known.put(h,replay(f,c,source,index.get(f.index+"-"+h),g));
                        rows[j++]=known.get(h);
                    }
                    int mid=f.s.selectFrom+f.s.selectSize()/2;
                    var early=interval(f,rows[0],rows[1],f.s.selectFrom,mid);
                    var late=interval(f,rows[0],rows[1],mid,f.s.selectTo);
                    same(early,design.get("first"));same(late,design.get("second"));
                    var out=new LinkedHashMap<String,Object>();
                    out.put("frame",f.index);out.put("generation",g);out.put("role",arm);
                    out.put("first",early);out.put("second",late);
                    out.put("left",row(m.get("left")).get("id"));out.put("right",row(m.get("right")).get("id"));
                    out.put("formal",false);out.put("independent",false);
                    System.out.println(JsonR27.write(out));
                }
            }
        }
        check(visited>0);
    }
}
