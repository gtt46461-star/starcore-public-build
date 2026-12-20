package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/** Read-only provenance for the exact pre-veto column seen by the grammar.
 * Never consulted as a replacement for scores, predictions, or settlement. */
final class RegimeReadbackR24 {
    static final String KEY="transportFit";
    private static final String[] NAMES={"位置迁移","条件迁移","排列逆向组合","持续时间与去向","均匀参照"};
    private RegimeReadbackR24(){}
    static boolean expected(Map<String,Object> fit){
        return SymbolicInductionR24.VERSION.equals(fit.get("version"))&&fit.containsKey("primaryLag")
                &&count(fit,"maxDepth",BirthGateR27.MAX_DEPTH)>=3;
    }

    static Map<String,Object> snapshot(RegimeSwitchR24.Audit a,int target,int source,int end){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("scope","FIT_BEFORE_VETO");m.put("formal",false);
        m.put("target",target);m.put("anchor",source);m.put("end",end);
        m.put("issued",a.frozen);m.put("usable",a.usable);m.put("observed",a.settled);
        m.put("delayed",a.delayed);m.put("expired",a.expired);m.put("pending",a.pending);
        m.put("resets",a.resets);m.put("missing",a.skipped);
        m.put("movement",a.motion);
        m.put("scales",vector(a.mass));m.put("methods",vector(a.byMethod));
        m.put("halfLives",RegimeSwitchR24.horizons());m.put("peakScale",a.scale);m.put("peakMethod",a.method);
        m.put("digest",StatsR27.sha256(JsonR27.write(m)));
        return m;
    }
    private static void weights(Map<String,Object> m,String name,String top,int n){
        List<?> values=list(m.get(name),n);int highest=0;double v=-1,sum=0;
        for(int j=0;j<n;j++){
            double x=finite(values.get(j));
            check(x>=0&&x<=1+1.e-10);sum+=x;
            if(x>v){highest=j;v=x;}
        }
        check(Math.abs(sum-1)<1.e-10&&highest==count(m,top,n-1));
    }

    private static List<Double> vector(double[] x){
        List<Double> out=new ArrayList<>();
        for(double v:x)out.add(v);
        return out;
    }
    static void verify(Map<String,Object> fit){
        check(expected(fit)==fit.containsKey(KEY));
        if(!fit.containsKey(KEY))return;
        Map<String,Object> m=new LinkedHashMap<>(row(fit.get(KEY)));
        Object hash=m.remove("digest");
        check(StatsR27.sha256(JsonR27.write(m)).equals(hash)&&"FIT_BEFORE_VETO".equals(m.get("scope"))
                &&Boolean.FALSE.equals(m.get("formal")));
        same(m.get("target"),fit.get("target"));same(m.get("anchor"),fit.get("anchorSlot"));
        int end=count(m,"end",Integer.MAX_VALUE),issued=count(m,"issued",end);
        int settled=count(m,"observed",issued),expired=count(m,"expired",issued);
        check(issued>0&&count(m,"pending",RegimeSwitchR24.PENDING)==issued-settled-expired
                &&count(m,"missing",end)==end-issued&&finite(m.get("movement"))>=0);
        count(m,"usable",issued);count(m,"delayed",settled);count(m,"resets",end);
        same(m.get("halfLives"),RegimeSwitchR24.horizons());
        weights(m,"scales","peakScale",RegimeSwitchR24.horizons().size()+1);
        weights(m,"methods","peakMethod",NAMES.length);
        List<?> scales=(List<?>)m.get("scales"),methods=(List<?>)m.get("methods");
        check(close(finite(scales.get(scales.size()-1)),finite(methods.get(methods.size()-1))));
    }
    static void reproduce(EvalContextR27 c,Map<String,Object> fit){
        verify(fit);
        if(!fit.containsKey(KEY))return;
        int[] rows=SymbolicInductionR24.sample(c);
        int n=count(fit,"fitRows",SymbolicInductionR24.MAX_ROWS);
        check(n>0&&n==rows.length*2/3&&StatsR27.sha256(JsonR27.write(rows)).equals(fit.get("rowsDigest")));
        int target=count(fit,"target",10),source=count(fit,"anchorSlot",10);
        RegimeSwitchR24.Audit audit=new RegimeSwitchR24.Audit();
        try(var scores=PolicyAstR27.transportColumn(c,target,source,rows[n-1]+1,audit)){
            check(Double.isFinite(scores.at(rows[n-1]*10)));
            same(fit.get(KEY),snapshot(audit,target,source,rows[n-1]+1));
        }
    }
    static void append(StringBuilder text,Map<String,Object> fit){
        verify(fit);
        if(!fit.containsKey(KEY))return;
        Map<String,Object> m=row(fit.get(KEY));
        List<Integer> scales=RegimeSwitchR24.horizons();
        int s=count(m,"peakScale",scales.size()),k=count(m,"peakMethod",NAMES.length-1);
        long weight=Math.round(100*finite(((List<?>)m.get("scales")).get(s)));
        text.append("\n拟合末期 · 权重最高的记忆尺度 ")
                .append(s==scales.size()?"均匀参照":scales.get(s)+" 期半衰期")
                .append("（").append(weight).append("%） · 权重最高的机制 ").append(NAMES[k])
                .append("\n拟合前缀已接收 ").append(m.get("observed"))
                .append(" 期结果，含迟到 ").append(m.get("delayed"))
                .append(" 期，等待 ").append(m.get("pending")).append(" 期");
    }
}
