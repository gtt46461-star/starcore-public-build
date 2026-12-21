package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BirthCohortR24.*;
import static com.ethk3.novaonepro.strategyv2.GenerationWindowR24.*;

/** P06. Re-open just one generation. Formula identity comes from the executable
 * section and is cross-checked with the original birth probe. Current state
 * is deliberately absent from this query. */
public final class CohortWindowR24 {
    private CohortWindowR24(){}
    static final class Group {
        final FormulaMechanismR24 mechanism;
        final int position;
        final Set<String> origins=new TreeSet<>();
        final StringBuilder ids=new StringBuilder();
        int births,selected,survived,developmentOnly;
        long units;
        Group(FormulaMechanismR24 m,int pos){mechanism=m;position=pos;}
        void observe(PolicySpecR27 p,String outcome,int rows,GenerationWindowR24.Row g,String source){
            String hash=p.policyHash();
            String idea=p.meta==null?"":p.meta.idea;
            origins.add(idea.isEmpty()?"未标生成器":idea);births++;
            boolean replay=!DEFER.equals(outcome);
            long cost=replay?CreationBudgetR31.costUnits(p,rows):0;
            units+=cost;
            if(replay)selected++;
            if(KEEP.equals(outcome))survived++;
            ids.append("\n").append(hash).append(" · ").append(idea).append(" · ")
                    .append(KEEP.equals(outcome)?"开发存活":DEFER.equals(outcome)?"预算延期":
                            STOP.equals(outcome)?"回放后提前淘汰":outcome)
                    .append(" · 成本 ").append(cost);
            if(KEEP.equals(outcome)&&g!=null&&hash.equals(g.champion)&&g.lower!=null&&g.task!=null
                    &&source.equals(g.task.sourceCommit)){
                ids.append("\n同构建同代冻结任务 ").append(g.task.key)
                        .append("\n配对收益 95% 下界 ").append(g.lower)
                        .append(g.verified?"（留出确认）":"（未通过）");
            }else developmentOnly++;
        }
        String line(){
            String label=mechanism.substantive?"思路 "+mechanism.idea+"\n策略族 "+mechanism.strategy
                    +"\n关系 "+mechanism.relation:"描述量、固定输入或对照，未计入新家族";
            return "\n\n"+label+" · 位置 "+position+" · 生成器 "+origins+
                    "\n出生 "+births+" · 已回放 "+selected+" · 开发存活 "+survived+
                    " · 存活率 "+(selected==0?"分母为零":String.format(Locale.ROOT,"%.2f%%",survived*100d/selected))+
                    " · 回放成本 "+units+" · 缺独立配对下界 "+developmentOnly+ids;
        }
    }
    static String render(SQLiteDatabase db,Map<?,?> record,long generation,String dataset,long kept,
                         GenerationWindowR24.Row row,CancellationSignal stop){
        List<?> results=reopen(record,generation,dataset,kept);
        List<?> ids=(List<?>)record.get("birthPolicyHashes"),probes=(List<?>)record.get("formulaBirthProbe");
        check(probes!=null&&probes.size()==ids.size());
        int rows=(int)whole(((Map<?,?>)record.get(KEY)).get("rows"));
        String source=(String)record.get("birthBuildR24");
        Map<String,Group> groups=new TreeMap<>();int unknown=0;
        for(int i=0;i<ids.size();i++){
            if(stop!=null)stop.throwIfCanceled();
            String id=(String)ids.get(i);
            try(Cursor c=db.rawQuery("SELECT spec_json,idea_family,birth_generation,dataset_hash FROM r27_policy "+
                    "WHERE policy_hash=? AND length(CAST(spec_json AS BLOB)) BETWEEN 2 AND 65536",new String[]{id},stop)){
                if(!c.moveToFirst()){unknown++;continue;}
                try{
                    PolicySpecR27 spec=PolicySpecR27.parse(c.getString(0));
                    String origin=spec.meta==null?"":spec.meta.idea;
                    check(id.equals(spec.policyHash())&&origin.equals(c.getString(1))
                            &&generation==c.getLong(2)&&!c.isNull(2)&&dataset.equals(c.getString(3))&&!c.moveToNext());
                    Map<?,?> probe=(Map<?,?>)probes.get(i);
                    FormulaMechanismR24 m=FormulaMechanismR24.replay(spec,probe.get("taxonomy"));
                    check(id.equals(probe.get("policy"))&&origin.equals(probe.get("generatorR24"))
                            &&m.idea.equals(probe.get("ideaKey"))&&m.strategy.equals(probe.get("strategyKey"))
                            &&m.relation.equals(probe.get("mechanism"))&&m.taxonomy.equals(probe.get("taxonomy")));
                    String key=m.idea+"/"+m.strategy+"/"+spec.position;
                    groups.computeIfAbsent(key,k->new Group(m,spec.position)).observe(spec,(String)results.get(i),rows,row,source);
                }catch(IllegalArgumentException|NullPointerException|ClassCastException invalid){unknown++;}
            }
        }
        StringBuilder body=new StringBuilder("\n构建 ").append(source).append("\n数据 ").append(dataset)
                .append("\n出生 ").append(ids.size()).append(" · 未能核对原件 ").append(unknown)
                .append(unknown>0?" · 以下仅含已核对部分":"")
                .append("\n存活分母为该组实际回放策略数。成本单位为公式节点数 × SELECT 行数，未含其他训练任务。")
                .append("\n配对下界仅属于对应策略的历史留出任务，不能代表整个家族或未来收益。");
        for(Group group:groups.values())body.append(group.line());
        return body.toString();
    }
    public static Page page(SQLiteDatabase db,boolean legacy,String filter,int index,String expected,CancellationSignal stop){
        String loop=legacy?"MAIN":RuntimeR27.LOOP,term=filter==null?"":filter.trim();
        if(index<0||term.length()>128)throw new IllegalArgumentException("INVALID_PAGE");
        String version=OriginalResearchR24.version(db),anchor=watermark(db,loop,term,stop);
        if(expected!=null&&!anchor.equals(expected))throw new IllegalStateException("SOURCE_CHANGED");
        String where="loop=?";List<String> args=new ArrayList<>();args.add(loop);
        if(term.matches("(?i)G[0-9]+")){
            where+=" AND CAST(generation AS TEXT)=?";args.add(term.substring(1));
        }else if(!term.isEmpty()){
            where+=" AND instr(detail_json,?)>0";args.add(term);
        }
        String[] keys=args.toArray(new String[0]);int count;
        try(Cursor c=db.rawQuery("SELECT count(*) FROM r27_generation WHERE "+where,keys,stop)){
            check(c.moveToFirst());count=c.getInt(0);
        }
        if(index>=Math.max(1,count))throw new IllegalStateException("SOURCE_CHANGED");
        StringBuilder details=new StringBuilder(loop+" · "+(count==0?"没有匹配代次":"第 "+(index+1)+" / "+count+" 页"));
        if(count>0)try(Cursor c=db.rawQuery("SELECT * FROM "+source(db)+" WHERE "+where+
                " ORDER BY generation DESC LIMIT 1 OFFSET "+index,keys,stop)){
            check(c.moveToFirst());
            GenerationWindowR24.Row g=new GenerationWindowR24.Row(c);
            details.append(" · G").append(g.generation);
            try{
                Map<?,?> record=(Map<?,?>)JsonR27.parse(c.getString(c.getColumnIndexOrThrow("detail_json")));
                details.append(render(db,record,g.generation,g.dataset,whole(g.m.get("survivors")),g,stop));
            }catch(IllegalArgumentException|NullPointerException|ClassCastException invalid){
                details.append("\n未找到可复核的出生、回放与筛选记录。原有历史数据保留，不按当前状态反推。");
            }
        }
        if(!version.equals(OriginalResearchR24.version(db))||!anchor.equals(watermark(db,loop,term,stop)))
            throw new IllegalStateException("SOURCE_CHANGED");
        return new Page(anchor,details.toString(),index,count);
    }
}
