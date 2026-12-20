package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoundHistoryR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/** Replay an already registered historical cohort. No optimization or
 * selection from the next interval. Output pairs of aggregate exposures
 * only. Raw numbers, draw results and issue IDs never leave this JVM. */
public final class DiversityReplayR24 {
    static void open(Frame f,List<Map<String,Object>> rows) {
        if(rows.isEmpty())return;
        check(f.s.selectTo<=f.s.holdoutFrom);
        var programs=new LinkedHashMap<String,int[]>();
        int n=f.s.selectSize();

        try(var cache=new FeatureCacheR27(f.d);var c=new EvalContextR27(cache,f.s,null)){
            for(var row:rows){
                var p=PolicySpecR27.parse((String)row.get("formula"));
                String id=p.policyHash();
                check(id.equals(row.get("hash"))&&!programs.containsKey(id));
                double tau=Double.valueOf((String)row.get("temperature"));
                var t=c.selectTrace(p,tau);
                check(t.temperature==tau&&t.position==p.position&&t.to==f.s.selectTo&&t.from<=f.s.selectFrom);
                int[] observed=new int[n];
                var proof=new StringBuilder();
                String tape=(String)row.get("tape");check(tape.length()==n);
                for(int i=f.s.selectFrom;i<t.to;i++){
                    int mask=0;
                    if(!t.skipped[i])for(int j=0;j<3;j++)mask|=1<<t.k3[3*i+j];
                    char v=t.skipped[i]?'x':!t.act[i]?'-':t.hit[i]==1?'1':'0';
                    check(tape.charAt(i-f.s.selectFrom)==v);
                    if(v=='0'||v=='1'){
                        check(Integer.bitCount(mask)==3);
                        observed[i-f.s.selectFrom]=mask;
                    }
                    proof.append(f.d.ordinals[i]).append('/').append(mask).append('/').append(v).append(',');
                }
                check(StatsR27.sha256(proof.toString()).equals(row.get("proof")));
                programs.put(id,observed);
                c.releaseRetiredR31(p);
            }
        }
        var ids=new ArrayList<>(programs.keySet());
        // Independent scalar implementation. Do not use the sampler,
        // its packed representation or any stored overlap measurements.
        var meta=new LinkedHashMap<String,Object>();
        var values=new ArrayList<Object>();
        for(int i=0;i<ids.size();i++)for(int j=0;j<i;j++){
            int[] first=programs.get(ids.get(i)),second=programs.get(ids.get(j));
            int[] pair=new int[10];
            for(int u=0;u<n;u++){
                int h=u<n/2?0:5;
                int x=first[u],y=second[u];
                if(x!=0)pair[h]++;
                if(y!=0)pair[h+1]++;
                if(x==0||y==0)continue;
                pair[h+2]++;
                pair[h+3]+=Integer.bitCount(x&y);
                if(x==y)pair[h+4]++;
            }
            values.add(Arrays.asList(i,j,pair));
        }
        meta.put("origin",rows.get(0).get("origin"));meta.put("frame",f.index);meta.put("ids",ids);
        meta.put("formal",false);meta.put("independent",false);
        meta.put("interval",n);meta.put("pairCounts",values);
        System.out.println(JsonR27.write(meta));
    }
    public static void main(String[] args)throws Exception{
        var set=new ArrayList<Map<String,Object>>();
        try(var file=new BufferedReader(new InputStreamReader(new FileInputStream(args[0]),StandardCharsets.UTF_8))){
            String line;
            while((line=file.readLine())!=null)set.add(row(JsonR27.parse(line)));
        }
        var frames=frames();
        int seen=0;
        for(Frame f:frames)for(Frame p:frames)if(p==f||p.last<f.start){
            var cohort=new ArrayList<Map<String,Object>>();
            for(var r:set)if(count(r,"frame",frames.size()-1)==f.index&&count(r,"origin",frames.size()-1)==p.index)
                cohort.add(r);
            open(f,cohort);seen+=cohort.size();
        }
        check(seen==set.size()&&seen>0);
    }
}
