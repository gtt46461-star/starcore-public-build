package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.io.IOException;
import java.util.*;
import java.util.regex.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionPublicationStoreR31.CursorState;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.hash;

/** An independent display of in-progress SELECT receipts. Only a fully
 * decoded, digest-matched, fixed program from the same cursor is shown.
 * No score is written, relabelled as final, or offered to a decision. */
public final class TrainingReadR24 {
    private TrainingReadR24(){}
    private static final Pattern RANGE=Pattern.compile(
            "train=\\[(\\d+),(\\d+)\\) select=\\[(\\d+),(\\d+)\\) holdout=\\[(\\d+),(\\d+)\\) .*");
    public static final class Row {
        public final String policy,idea,operator;
        public final int position,fit,changed,scored,actions,hits,skips,train;
        public final String first,last;
        public final String algorithm,expression,selection,origin,stability;
        private final String actionsInOrder;
        public final BoardTimelineR24 sites;
        public String actionsInOrder(){return actionsInOrder;}
        static String rule(PolicySpecR27 spec){
            if(spec.program!=null)return spec.program.describe();
            switch(spec.rule){
                case ALWAYS:return "有有效预测时按固定规则参与评估";
                case MARGIN:return "前三概率之和减去 30% 至少为 "+spec.threshold;
                case SCORE_QUANTILE:return "按开奖前评分分位选择，目标比例 "+spec.rate;
                case QUANTILE:return "按历史前三概率分位选择，目标比例 "+spec.rate;
                case RANDOM:return "随机对照，参与比例 "+spec.rate;
                default:return spec.rule.name();
            }
        }
        private static String lineage(PolicySpecR27 spec){
            return lineage(spec,new FormulaMechanismR24(spec));
        }
        static String lineage(PolicySpecR27 spec,FormulaMechanismR24 family){
            var b=new StringBuilder(family.substantive?
                    "思路族 "+family.idea.substring(0,10)+" · 策略族 "+family.strategy.substring(0,10):
                    "基础特征或对照 · 不计为独立思路族");
            if(spec.meta!=null){
                b.append("\n登记来源 · 第 ").append(spec.meta.generation).append(" 代");
                if(spec.meta.operator!=null)b.append(" · ").append(spec.meta.operator);
                for(String parent:spec.meta.parents)if(parent!=null&&parent.matches("[0-9a-f]{64}"))
                    b.append("\n父公式 ").append(parent,0,12);
            }
            return b.toString();
        }
        Row(PolicySpecR27 spec,FormulaExecutionR24.Record r,FormulaCurveR24 series,boolean damaged){
            this(spec,r,series,damaged,null);
        }
        Row(PolicySpecR27 spec,FormulaExecutionR24.Record r,FormulaCurveR24 series,boolean damaged,BoardTimelineR24 sites){
            this.sites=sites;
            algorithm=FormulaDescriptionR24.training(spec);expression=spec.ast.toString();
            selection=rule(spec);origin=lineage(spec);
            if(series!=null&&series.complete()){
                demand(r.proof.equals(series.execution)&&r.acts==series.acts&&r.hits==series.hits);
                var path=new StringBuilder(60);
                for(int i=series.n-1;i>=0&&path.length()<60;i--){
                    int state=series.state(i);
                    if(state==FormulaCurveR24.HIT||state==FormulaCurveR24.MISS)
                        path.append(state==FormulaCurveR24.HIT?'1':'0');
                }
                demand(path.length()==Math.min(60,r.acts));
                actionsInOrder=path.reverse().toString();
                stability=series.stability;
            }else{
                actionsInOrder="";
                stability=damaged?"逐期明细校验不通过，仅展示原始训练汇总":"没有逐期明细，无法核对分窗表现";
            }
            position=spec.position;policy=r.policy;first=r.first;last=r.last;
            idea=spec.meta==null?"":spec.meta.idea;operator=spec.meta==null?"":spec.meta.operator;
            train=r.train;fit=r.fit;changed=r.changed;scored=r.scored;actions=r.acts;hits=r.hits;skips=-1;
        }
        Row(PolicySpecR27 spec,ReplayEvaluatorR27.Trace trace,int selectFrom){
            algorithm=FormulaDescriptionR24.training(spec);expression=spec.ast.toString();
            selection=rule(spec);origin=lineage(spec);
            first=last="";
            sites=BoardProgramR24.root(spec)?BoardTimelineR24.from(trace,selectFrom,trace.to):null;
            policy=spec.policyHash();
            idea=spec.meta==null?"":spec.meta.idea;operator=spec.meta==null?"":spec.meta.operator;
            position=spec.position;
            StringBuilder path=new StringBuilder();
            int count=0,acted=0,won=0;
            for(int i=selectFrom;i<trace.to;i++)if(!trace.skipped[i]){
                count++;
                if(trace.act[i]){
                    demand(trace.hit[i]==0||trace.hit[i]==1);
                    path.append(trace.hit[i]==1?'1':'0');acted++;won+=trace.hit[i];
                }
            }
            actionsInOrder=path.substring(Math.max(0,path.length()-60));
            var pane=new WinEnvelopeR24();
            for(int i=0;i<path.length();i++)pane.add(path.charAt(i)=='1');
            stability=pane.progress(acted,won);
            train=selectFrom-trace.from;fit=trace.fittedSamplesR24;changed=trace.changedTrainingStepsR24;
            scored=count;actions=acted;hits=won;skips=trace.to-selectFrom-count;
            demand(fit>=0&&changed>=0&&fit<=train&&changed<=train&&actions>=hits&&won>=0);
        }
    }
    private static void demand(boolean ok){if(!ok)throw new IllegalStateException("R24_UNVERIFIED_TRAINING_PAGE");}
    static int[] range(String value,int size){
        Matcher spans=RANGE.matcher(value==null?"":value);
        demand(spans.matches()&&size>0&&size<=EvolutionEvaluationR24.MAX_ROWS);
        int[] bounds=new int[6];
        for(int i=0;i<6;i++)bounds[i]=Integer.parseInt(spans.group(i+1));
        demand(bounds[0]<bounds[1]&&bounds[1]==bounds[2]&&bounds[2]<bounds[3]
                &&bounds[3]<=bounds[4]&&bounds[4]<=bounds[5]&&bounds[5]<=size);
        return bounds;
    }
    static Row decode(String scope,String key,String proof,byte[] raw,PolicySpecR27 spec,int[] b,int size){
        demand(spec.ast.modelPositions==0&&key.equals(hash(spec.policyHash(),SplitR27.SELECT,"FIXED"))
                &&raw!=null&&raw.length>0&&raw.length<=EvolutionEvaluationR24.MAX_BYTES
                &&hash(scope,key,HashingSU1.bytes(raw)).equals(proof));
        try{
            var replay=EvolutionEvaluationR24.decodeReplay(raw,size,b[0],b[3],spec.position);
            return new Row(spec,replay.trace,b[2]);
        }catch(IOException corrupt){throw new IllegalStateException("R24_TRAINING_PREVIEW",corrupt);}
    }
    /** Recent history in commit order, with no sorting on results. These
     * are the actual execution receipts, including eventual retirements. */
    public static List<Row> recent(SQLiteDatabase db,CancellationSignal stop){
        return recent(db,stop,false);
    }
    // Fast prefilter for the canonical JSON emitted by PolicySpecR27. It
    // cannot certify a board. Parsing, hash and root checks remain mandatory.
    private static final String JOINT="instr(p.spec_json,'\"position\":0,')>0";
    public static List<Row> recent(SQLiteDatabase db,CancellationSignal stop,boolean joint){
        List<Row> result=new ArrayList<>();
        boolean series;
        try(Cursor available=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN (?,?)",
                new String[]{FormulaCurveR24.SERIES,FormulaCurveR24.INTERVAL},stop)){
            series=available.moveToFirst()&&available.getInt(0)==2;
        }
        // Apply the position filter before the display limit. Other
        // families may have completed hundreds of evaluations since.
        String sql="SELECT e."+FormulaExecutionR24.COLUMNS.replace(",",",e.")+
                ",CASE WHEN length(CAST(p.spec_json AS BLOB))<=262144 THEN p.spec_json END "+
                 (joint?"FROM r24_formula_execution e ":
                    "FROM (SELECT rowid AS seq,* FROM r24_formula_execution ORDER BY rowid DESC LIMIT 8) e ")+
                "JOIN r27_policy p ON p.policy_hash=e.policy AND p.birth_generation=e.generation "+
                "AND p.dataset_hash=e.dataset AND p.state<>'REJECTED' "+
                (joint?"WHERE e.rowid>coalesce((SELECT max(rowid) FROM r24_formula_execution),0)-512 "+
                    "AND "+JOINT+" ORDER BY e.rowid DESC LIMIT 8":"ORDER BY e.seq DESC");
        try(Cursor c=db.rawQuery(sql,null,stop)){
            while(c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                var r=FormulaExecutionR24.Record.read(c);
                demand(!c.isNull(16));
                var s=PolicySpecR27.parse(c.getString(16));
                demand(r.policy.equals(s.policyHash())&&(!joint||BoardProgramR24.root(s)));
                FormulaCurveR24 curve=null;
                boolean damaged=false;
                BoardTimelineR24 sites=null;
                if(series)try{
                    curve=FormulaCurveR24.reopen(db,stop,r.policy,r.dataset,r.generation,true);
                    demand(curve!=null&&r.proof.equals(curve.execution));
                    if(BoardProgramR24.root(s))sites=BoardTimelineR24.read(db,stop,curve);
                }catch(IllegalArgumentException invalid){
                    // Keep the independently checked receipt, mark the
                    // separately stored time series explicitly unavailable.
                    damaged=true;curve=null;sites=null;
                }
                result.add(new Row(s,r,curve,damaged,sites));
            }
        }
        return Collections.unmodifiableList(result);
    }
    public static List<Row> read(SQLiteDatabase db,CancellationSignal stop,CursorState owner){
        return read(db,stop,owner,false);
    }
    public static List<Row> read(SQLiteDatabase db,CancellationSignal stop,CursorState owner,boolean joint){
        if(!owner.exists||owner.step!=4||!RuntimeR27.LOOP.equals(owner.loop))return Collections.emptyList();
        String dataset=owner.dataset;
        if(ResearchInputPinR30R1.invalid(db,dataset))return Collections.emptyList();
        String revision=Long.toString(ResearchInputPinR30R1.revision(db,dataset));
        int size;int[] b;
        try(Cursor c=db.rawQuery("SELECT rows,substr(split,1,512) FROM r27_replay_dataset WHERE dataset_hash=?",
                new String[]{dataset},stop)){
            if(!c.moveToFirst())return Collections.emptyList();
            size=c.getInt(0);b=range(c.getString(1),size);
        }
        Map<String,String> lookup=new HashMap<>();
        // Limit the display's scan, never the learner or the original ledger.
        try(Cursor c=db.rawQuery("SELECT policy_hash FROM r27_policy p WHERE p.rowid>coalesce((SELECT max(rowid) FROM r27_policy),0)-512 "+
                "AND dataset_hash=? AND birth_generation=? AND state='BORN' "+
                (joint?"AND "+JOINT+" ":"")+"ORDER BY p.rowid DESC",
                new String[]{dataset,Long.toString(owner.generation)},stop)){
            while(c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                String id=c.getString(0);
                if(id!=null&&id.length()==64)lookup.put(hash(id,SplitR27.SELECT,"FIXED"),id);
            }
        }
        if(lookup.isEmpty())return Collections.emptyList();
        List<Row> out=new ArrayList<>();
        Set<String> visited=new HashSet<>();
        try(Cursor c=db.rawQuery("SELECT rowid,scope,program,proof FROM r24_evolution_calculation "+
                "WHERE dataset=? AND phase=4 AND owner_cursor=? AND revision=? ORDER BY completed DESC,rowid DESC LIMIT 512",
                new String[]{dataset,owner.hash(),revision},stop)){
            while(out.size()<8&&c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                String key=c.getString(2),id=lookup.get(key);
                if(id==null||!visited.add(id))continue;
                try(Cursor q=db.rawQuery("SELECT e.value,p.spec_json FROM r24_evolution_calculation e JOIN r27_policy p "+
                        "ON p.policy_hash=? AND p.dataset_hash=e.dataset AND p.state='BORN' AND p.birth_generation=? "+
                        "WHERE e.rowid=? AND e.proof=? AND length(e.value)<=524288 AND length(CAST(p.spec_json AS BLOB))<=262144",
                        new String[]{id,Long.toString(owner.generation),c.getString(0),c.getString(3)},stop)){
                    demand(q.moveToFirst());
                    var spec=PolicySpecR27.parse(q.getString(1));
                    demand(!joint||BoardProgramR24.root(spec));
                    out.add(decode(c.getString(1),key,c.getString(3),q.getBlob(0),spec,b,size));
                }
            }
        }
        if(!owner.currentR24(db))return Collections.emptyList();
        return Collections.unmodifiableList(out);
    }
}
