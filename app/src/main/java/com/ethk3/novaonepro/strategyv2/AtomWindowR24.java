package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.GenerationWindowR24.*;
import static com.ethk3.novaonepro.strategyv2.AtomSamplingR24.*;

/** P14. Legacy score rows, draws that actually changed and R06 paired
 * measurements are distinct sources. Never join them on a display label. */
public final class AtomWindowR24 {
    private AtomWindowR24(){}
    private static void check(boolean valid){if(!valid)throw new IllegalArgumentException("ATOM_PICK_SOURCE");}
    private static String show(Cursor c,int i){return c.isNull(i)?"未记录":c.getString(i);}
    @SuppressWarnings("unchecked")
    static String picks(SQLiteDatabase db,Map<?,?> stats,String dataset,long generation,CancellationSignal stop){
        Map<String,Object> m=new LinkedHashMap<>((Map<String,Object>)stats.get(KEY));
        Object seal=m.remove("digest");
        check(StatsR27.sha256(JsonR27.write(m)).equals(seal)&&generation==whole(m.get("generation"))
                &&generation==whole(stats.get("generation"))&&dataset.equals(stats.get("datasetHash"))
                &&dataset.equals(m.get("dataset"))&&m.get("build") instanceof String
                &&m.get("build").equals(stats.get("birthBuildR24"))&&((String)m.get("build")).matches("[a-f0-9]{40}"));
        Source s=stored(db,(String)m.get("run"),dataset);
        check(s!=null&&s.states.equals(m.get("states"))&&s.revision==whole(m.get("revision"))
                &&s.operator.equals(m.get("operator"))&&s.operator.equals(AtomPublicationStoreR31.OPERATOR));
        long sampled=whole(m.get("sampled")),changed=whole(m.get("changed"));
        List<?> examples=(List<?>)m.get("examples"),accepted=(List<?>)stats.get("birthPolicyHashes");
        check(changed<=sampled&&Math.min(LIMIT,changed)==examples.size());
        StringBuilder text=new StringBuilder("G").append(generation).append(" · 数据 ").append(dataset)
                .append("\n评分批次 ").append(s.run).append(" · 来源修订 ").append(s.revision)
                .append("\n分配给家族的生成调用中抽样 ").append(sampled).append(" 次，与同一随机数等权抽样选择不同 ")
                .append(changed).append(" 次。逐条保留前 ").append(examples.size()).append(" 次变化。")
                .append("\n评分组共同影响抽样。生成调用可能重试，最终程序不一定保留该叶节点。");
        long previous=0;
        for(Object x:examples){
            if(stop!=null)stop.throwIfCanceled();
            Map<?,?> e=(Map<?,?>)x;long draw=whole(e.get("draw"));
            check(draw>previous&&draw<=sampled);previous=draw;
            double u=Double.parseDouble((String)e.get("uniform"));
            String[] pool=((List<String>)e.get("pool")).toArray(new String[0]);
            check(pool.length>0&&pool.length<=512&&u>=0&&u<1);
            int weighted=select(pool,s.weights,u),neutral=select(pool,Collections.emptyMap(),u);
            check(neutral==whole(e.get("equal"))&&weighted==whole(e.get("selected"))&&!pool[neutral].equals(pool[weighted]));
            double total=0;for(String k:pool)total+=s.weights.getOrDefault(k,1d);
            text.append("\n\n").append(e.get("origin")).append(" · 调用槽位 ").append(whole(e.get("slot")))
                    .append(" · 第 ").append(draw).append(" 次\n等权 ").append(pool[neutral]).append(" → 实际 ").append(pool[weighted])
                    .append(" · 该槽概率 ").append(1d/pool.length).append(" → ").append(s.weights.getOrDefault(pool[weighted],1d)/total);
            if(e.get("submitted")==null){text.append("\n未提交候选");continue;}
            String hash=(String)e.get("submitted");check(hash.matches("[a-f0-9]{64}"));
            text.append("\n本次调用提交 ").append(hash);
            if(!accepted.contains(hash)){text.append("\n同期出生清单无此键");continue;}
            try(Cursor q=db.rawQuery("SELECT spec_json FROM r27_policy WHERE policy_hash=? AND dataset_hash=? "+
                    "AND birth_generation=? AND length(CAST(spec_json AS BLOB)) BETWEEN 2 AND 65536",
                    new String[]{hash,dataset,Long.toString(generation)},stop)){
                if(!q.moveToFirst()){text.append("\n出生原件缺失");continue;}
                PolicySpecR27 spec=PolicySpecR27.parse(q.getString(0));
                check(spec.policyHash().equals(hash)&&!q.moveToNext());
                text.append("\n同期已出生 · 母策略 ").append(spec.meta==null||spec.meta.parents.isEmpty()?"无登记父键":spec.meta.parents)
                        .append("\n").append(spec.ast);
            }
        }
        return text.toString();
    }
    private static String component(SQLiteDatabase db,Cursor c,CancellationSignal stop){
        ResearchGraphSpecsR30R1.Spec spec=null;
        for(ResearchGraphSpecsR30R1.Spec item:ResearchGraphSpecsR30R1.ALL)if("R06".equals(item.id))spec=item;
        check(spec!=null&&BuildConfig.SOURCE_COMMIT_R26.equals(c.getString(3))&&"SELECT".equals(c.getString(5)));
        String frame=c.getString(0),run=c.getString(2),dataset=c.getString(4),analysis=c.getString(6),body=c.getString(7);
        String current=VisualProofR24.componentFrame(db,VisualProofR24.student(db,stop),stop);
        ResearchOriginalR335 original=VisualProofR24.verify(db,spec,frame,body,c.getString(1),run,c.getString(3),
                dataset,c.getString(5),analysis,stop);
        Map<String,Object> proof=PruneLinkR24.decode(body);
        return (frame.equals(current)?"R06 当前展示源":"同构建留存配对实验")+" · SELECT 开发\n数据 "+dataset+
                "\n原件 "+original.originalHash+"\n配对期数 "+proof.get("evaluatedIssues")+" · 平均收益 "+value(proof.get("mean"))+
                " · 95% 区间 ["+value(proof.get("lower95"))+", "+value(proof.get("upper95"))+"]\n"+
                PruneLinkR24.details(db,run,analysis,dataset,proof);
    }
    private static String value(Object x){return x==null?"未知":String.valueOf(x);}

    public static Page page(SQLiteDatabase db,boolean component,boolean scores,String filter,int index,String expected,CancellationSignal stop){
        check(index>=0&&filter!=null&&filter.length()<=160);
        String version=OriginalResearchR24.version(db);
        String fields,where,order,stamp;String[] args;int limit=1;
        if(component){
            fields="c.frame_id,c.payload_hash,r.run_id,r.source_commit,r.dataset_hash,r.role,r.contract_hash,"+
                    "CASE WHEN length(CAST(c.payload_json AS BLOB))<=262144 THEN c.payload_json END";
            where=" FROM r30r1_chart_cache c JOIN r30r1_analysis_run r ON r.run_id=c.run_id "+
                    "WHERE c.view_id='R06' AND r.status='COMMITTED' AND r.source_commit=? AND r.role='SELECT' "+
                    "AND (instr(r.policy_hash,?)>0 OR instr(r.run_id,?)>0 OR instr(c.payload_json,?)>0)";
            args=new String[]{BuildConfig.SOURCE_COMMIT_R26,filter,filter,filter};
            order="r.source_revision DESC,r.through_ordinal DESC,r.recorded_at DESC,r.run_id,c.frame_id";
            stamp="max(c.updated_at),max(c.rowid)";
        }else if(scores){
            fields="atom_id,atom_index,dataset_hash,n_select,gain_select,lcb_select,ucb_select,state,missing_rate,derived,substr(definition,1,2048)";
            where=" FROM r31_atom_score_visible WHERE instr(atom_id,?)>0 OR instr(state,?)>0 OR instr(dataset_hash,?)>0";
            args=new String[]{filter,filter,filter};order="dataset_hash,atom_index,atom_id";limit=8;
            stamp="max(computed_at),max(dataset_hash)";
        }else{
            fields="generation,dataset_hash,detail_json";
            where=" FROM r27_generation WHERE loop=? AND instr(detail_json,?)>0 AND instr(detail_json,?)>0";
            args=new String[]{RuntimeR27.LOOP,"\""+KEY+"\"",filter};
            order="generation DESC";stamp="max(rowid),max(finished_at)";
        }
        long count;String anchor;
        try(Cursor c=db.rawQuery("SELECT count(*),"+stamp+where,args,stop)){
            check(c.moveToFirst());count=c.getLong(0);check(count>=0&&count<Integer.MAX_VALUE);
            anchor=StatsR27.sha256(fields+"|"+filter+"|"+count+"|"+c.getString(1)+"|"+c.getString(2));
        }
        int pages=(int)((count+limit-1)/limit);
        if(index>=Math.max(1,pages)||expected!=null&&!anchor.equals(expected))throw new IllegalStateException("SOURCE_CHANGED");
        StringBuilder text=new StringBuilder(count==0?"暂无匹配原件。":"共 "+count+" 项 · 第 "+(index+1)+" / "+pages+" 页");
        if(scores)text.append("\n旧评分及其输入映射，用于引导生成。母策略与配对差异另查 R06。");
        if(!component&&!scores&&count==0)text.append("尚无评分参与生成的可复算记录，请切换到历史评分。");
        try(Cursor c=db.rawQuery("SELECT "+fields+where+" ORDER BY "+order+" LIMIT "+limit+" OFFSET "+(index*limit),args,stop)){
            while(c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                text.append("\n\n");
                if(scores){
                    int group=c.getInt(1)/20;
                    String[] pool=!c.isNull(1)&&c.getInt(1)>=0&&group<AtomScoreR27.GROUP_LEAVES.length&&c.getInt(9)==0
                            ?AtomScoreR27.GROUP_LEAVES[group]:new String[0];
                    text.append(show(c,0)).append(" · ").append(show(c,7)).append("\n数据 ").append(show(c,2))
                            .append("\n开发样本 ").append(show(c,3)).append(" · 增益 ").append(show(c,4))
                            .append(" · 区间 [").append(show(c,5)).append(", ").append(show(c,6))
                            .append("] · 缺失率 ").append(show(c,8)).append("\n映射 ").append(Arrays.toString(pool));
                    if(c.getInt(9)!=0)text.append("\n派生定义 ").append(show(c,10));
                }else try{
                    text.append(component?component(db,c,stop):
                            picks(db,PruneLinkR24.decode(c.getString(2)),c.getString(1),c.getLong(0),stop));
                }catch(android.os.OperationCanceledException|java.util.concurrent.CancellationException cancelled){throw cancelled;}
                catch(RuntimeException invalid){
                    text.append("原件未通过核对 · ").append(show(c,0)).append(" · ").append(ChartFactsR24.failure(invalid));
                }
            }
        }
        if(!version.equals(OriginalResearchR24.version(db)))throw new IllegalStateException("SOURCE_CHANGED");
        return new Page(anchor,text.toString(),index,pages);
    }
}
