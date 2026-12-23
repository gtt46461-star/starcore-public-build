package com.ethk3.novaonepro;

import android.database.Cursor;
import com.ethk3.novaonepro.strategyv2.RankedResultR24;
import com.ethk3.novaonepro.strategyv2.BoardOriginalR24;
import com.ethk3.novaonepro.strategyv2.ForecastWindowR24;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;

import com.ethk3.novaonepro.strategyv2.FormulaDescriptionR24;
import com.ethk3.novaonepro.strategyv2.FormulaCurveR24;
import com.ethk3.novaonepro.strategyv2.MainlineFreezeProofR31;
import java.util.*;
import static com.ethk3.novaonepro.FormulaWindowR24.Domain;

/** Source readers for the statistical drill-down. Never reads a cached chart,
 * training utility, or a research proposal as a monetary settlement. */
public final class FormulaAccountsR24 {
    static final int PAGE=10;
    private static final String DRAW="d.open_time,d.first_seen_at,d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10";
    private static final String REAL_QUERY="SELECT e.target_issue,e.trade_id,e.proof_hash,e.certificate_hash,e.action_hash,e.model_hash,"+
                "e.authorization_hash,t.result,t.k3_mask,t.position,t.n1,t.n2,t.n3,f.trade_id,q.draw_hash,"+
                DRAW+",f.committed_at,e.candidate_id FROM r974_exact_real_receipt e "+
                "LEFT JOIN research_exact_probability_f05 f ON f.game_code=? AND f.trade_id=e.trade_id "+
                "AND f.target_issue=e.target_issue AND f.candidate_id=e.candidate_id AND f.model_hash=e.model_hash "+
                "AND f.certificate_hash=e.certificate_hash AND f.proof_hash=e.proof_hash AND f.action_hash=e.action_hash "+
                "AND f.authorization_hash=e.authorization_hash AND f.selected_hit_p>0 AND f.selected_hit_p<1 "+
                "AND f.captured_at>0 AND f.captured_at<=f.committed_at "+
                "LEFT JOIN "+DbHelper.TABLE_TRADES+" t ON t._id=e.trade_id AND t.target_issue=e.target_issue "+
                "AND t.final_p=f.selected_hit_p "+
                "LEFT JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" q ON q.target_issue=e.target_issue AND q.status='COMPLETED' "+
                "LEFT JOIN draws d ON d.issue=e.target_issue AND d.dirty=0 ";
    /** Same receipt contract as the REAL account, for an explicit set of issue keys only. */
    public static Map<String,Map<String,Object>> originalResults(SQLiteDatabase db,Set<String> targets){
        Map<String,Map<String,Object>> original=ResearchMainlineContributionAuditR922.exactAtTargetsR24(db,targets);
        Map<String,Map<String,Object>> result=new LinkedHashMap<>();
        if(original.isEmpty())return result;
        List<String> params=new ArrayList<>();params.add(V51Repository.GAME_CODE);params.addAll(targets);
        String sql=REAL_QUERY+"WHERE e.target_issue IN ("+String.join(",",Collections.nCopies(targets.size(),"?"))+")";
        Set<String> seen=new HashSet<>();
        try(Cursor rows=db.rawQuery(sql,params.toArray(new String[0]))){
            while(rows.moveToNext()){
                Receipt r=new Receipt(rows);
                if(!seen.add(r.issue))throw new IllegalStateException("FORMAL_RECEIPT_DUPLICATE");
                String id=rows.getString(28);
                Map<String,Object> source=original.get(r.issue);
                if(source==null||id==null||id.isEmpty())continue;
                Item probe=new Item(Domain.REAL,id,id,null,"");
                r.apply(probe,source);
                if(probe.window.acts==1||probe.window.pending==1)result.put(r.issue,source);
            }
        }
        return result;
    }
    private final SQLiteDatabase db;
    private final CancellationSignal cancel;
    private final long capturedAt;
    FormulaAccountsR24(SQLiteDatabase db,CancellationSignal cancel){this(db,cancel,System.currentTimeMillis());}
    FormulaAccountsR24(SQLiteDatabase db,CancellationSignal cancel,long capturedAt){
        this.db=db;this.cancel=cancel;this.capturedAt=capturedAt;
    }

    static final class Item {
        final String id,policy,status;
        final FormulaWindowR24 window;
        final FormulaDescriptionR24 formula;
        FormulaCurveR24 training;
        com.ethk3.novaonepro.strategyv2.BoardTimelineR24 sites;
        final List<com.ethk3.novaonepro.strategyv2.BoardReceiptR24> boards=new ArrayList<>();
        boolean executionOrder,hasObservationBoard;
        String jointSource="";
        String learningLine(){
            if(!structured()||!formula.board)return "";
            if(window.domain==Domain.SELECT){
                if(training==null)return "缺少本次训练回执";
                return "训练段 "+training.train+" 期 · 实际更新 "+training.changed+" 步"+
                        (sites==null?" · 无选位原件":"\n筛选信号覆盖 "+sites.distinct+"/10 位 · 换位 "+sites.changes+" 次");
            }
            return jointSource.isEmpty()?"本页暂无可核对的十位原件":"本页最近原件 "+jointSource;
        }
        boolean jointPlot(){
            return structured()&&formula.board&&(
                    window.domain==Domain.SELECT&&sites!=null&&hasCurve()||
                    window.domain==Domain.OBSERVE&&hasObservationBoard);
        }
        final Map<String,FrozenFormulaR24.Origin> origins=new HashMap<>();
        boolean hasCurve(){return training!=null&&training.complete();}
        String note="",dataset="",earlier="",rawReason="";
        Item(Domain domain,String id,String policy,String source,String status){
            this.id=id;this.policy=policy;this.status=status;
            window=new FormulaWindowR24(domain,id);
            FormulaDescriptionR24 parsed=null;
            if(source!=null){
                try{parsed=FormulaDescriptionR24.read(policy,source);}
                catch(RuntimeException bad){note="公式原件与身份无法核对";}
            }
            formula=parsed;
        }
        boolean control(){
            return window.domain==Domain.OBSERVE&&status!=null&&status.startsWith("CONTROL_");
        }
        boolean reference(){
            return (window.domain==Domain.OBSERVE||window.domain==Domain.SELECT)
                    &&!control()&&formula!=null&&!formula.substantive;
        }
        boolean structured(){
            return (window.domain==Domain.OBSERVE||window.domain==Domain.SELECT)
                    &&!control()&&formula!=null&&formula.substantive;
        }
        String mark(int i){
            return (control()?"对":reference()?"基":"")+(i+1);
        }
        String label(){
            String prefix=formula==null?"":formula.origin;
            if(prefix==null||prefix.isEmpty())prefix=domainName(id);
            return prefix+" · "+id.substring(Math.max(0,id.length()-8));
        }
        private static String domainName(String id){
            if(id.startsWith(MainlineFreezeProofR31.PREFIX))return "R31";
            if(id.startsWith(FrozenCandidateAdapterR958.PREFIX))return "R958";
            if(id.startsWith("SU1-"))return "SU1";
            if(id.startsWith("SU2-"))return "SU2";
            return "候选";
        }
    }
    static final class Page {
        final List<Item> items=new ArrayList<>();
        long ceiling;
        ExposureReportR24 exposure;
        com.ethk3.novaonepro.strategyv2.NetworkBoardR24.Page network;
        InputReadinessR24 input;
        com.ethk3.novaonepro.strategyv2.ObservationTrailR24 trail;
        boolean historicalOnly,hasExecutions,recent;
        String next="",status="";
    }
    private Cursor read(String sql,String...params){
        cancel.throwIfCanceled();
        return db.rawQuery(sql,params,cancel);
    }
    private long scalar(String sql){
        try(Cursor c=read(sql)){if(!c.moveToFirst())throw new IllegalStateException("ACCOUNT_NO_VALUE");return c.getLong(0);}
    }
    private boolean table(String name){
        try(Cursor c=read("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",name)){return c.moveToFirst();}
    }

    /** Stable keyset and a fixed birth boundary. A new refresh deliberately
     * captures new formulas. olderThan selects another disjoint issue window. */
    Page load(Domain domain,long ceiling,String after,String only,String olderThan){
        return load(domain,ceiling,after,only,olderThan,false);
    }
    Page load(Domain domain,long ceiling,String after,String only,String olderThan,boolean byExecution){
        return load(domain,ceiling,after,only,olderThan,byExecution,false);
    }
    // Apply the catalogue selector BEFORE the keyset limit. Only the canonical
    // ten-position selector has this marker. Parsing and proof checks still run
    // on every returned row. A matching marker never supplies a hit or a site.
    private static String fieldFilter(String alias,boolean enabled){
        return enabled?" AND instr("+spec(alias)+",'\"position\":0,')>0 ":"";
    }
    Page load(Domain domain,long ceiling,String after,String only,String olderThan,boolean byExecution,boolean field){
        if(field&&domain!=Domain.SELECT&&domain!=Domain.OBSERVE)
            throw new IllegalArgumentException("ACCOUNT_SELECTOR_SCOPE");
        if(byExecution&&domain!=Domain.SELECT)throw new IllegalArgumentException("ACCOUNT_TRAINING_DOMAIN");
        cancel.throwIfCanceled();
        Page page=new Page();
        if(domain==Domain.OBSERVE&&only.isEmpty()){
            page.input=InputReadinessR24.read(db,cancel);
            if(after.isEmpty()&&!field&&table("r29_opportunity_member_r24"))
                page.trail=com.ethk3.novaonepro.strategyv2.ObservationTrailR24.read(db,cancel);
        }
        if(domain==Domain.FROZEN){
            Page selected=FrozenAccountR24.load(db,cancel,ceiling,after,only,olderThan);
            if(after.isEmpty()&&only.isEmpty()&&olderThan.isEmpty())
                selected.network=com.ethk3.novaonepro.strategyv2.NetworkBoardR24.read(db,cancel);
            return selected;
        }
        String owner=domain==Domain.REAL?"r974_exact_real_receipt":
                domain==Domain.OBSERVE?"r27_live_shadow":"r27_policy";
        String[] required=domain==Domain.SELECT?new String[]{owner,"r27_replay_score"}:
                domain==Domain.OBSERVE?new String[]{owner,"r27_live_frozen","draws","r27_chart_cache"}:
                new String[]{owner,"draws",DbHelper.TABLE_TRADES,DbHelper.TABLE_R35_SHADOW_OBSERVATION,
                        DbHelper.TABLE_R36_SETTLEMENT_TASK,ResearchMainlineContributionAuditR922.TABLE,
                        V51Repository.AUTH,"research_exact_probability_f05"};
        for(String name:required)if(!table(name)){
            page.status="等待来源表 "+name;return page;
        }
        long version=scalar("PRAGMA data_version");
        if(domain==Domain.REAL){
            page.historicalOnly=!table(ExactOriginR24.TABLE)&&!table(CertificateOriginR24.TABLE);
            if(!page.historicalOnly)page.exposure=ExposureReportR24.view(db,capturedAt,cancel);
        }
        boolean executions=domain==Domain.SELECT&&table(FormulaCurveR24.OWNER);
        boolean curves=executions&&table(FormulaCurveR24.SERIES);
        boolean intervals=executions&&table(FormulaCurveR24.INTERVAL);
        if(curves!=intervals)throw new IllegalStateException("ACCOUNT_PARTIAL_CURVE_SCHEMA");
        long through=executions?scalar("SELECT coalesce(max(rowid),0) FROM "+FormulaCurveR24.OWNER):0;
        page.hasExecutions=through>0;
        if(byExecution&&page.hasExecutions){
            page.recent=true;
            page.ceiling=ceiling<0?through:ceiling;
            executionPage(page,after,only,olderThan,curves,field);
            if(scalar("PRAGMA data_version")!=version)throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
            if(page.items.isEmpty())page.status=field?domain.empty:"已执行公式与当前版本无法对应，可查看全部公式";
            return page;
        }
        if(byExecution&&ceiling>=0)throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
        page.ceiling=ceiling<0?scalar("SELECT coalesce(max(rowid),0) FROM "+owner):ceiling;
        String key=domain==Domain.REAL?"candidate_id":"policy_hash";
        String query="SELECT DISTINCT "+key+" FROM "+owner+" WHERE rowid<=? AND "+key
                +(only.isEmpty()?">?":"=?")+fieldFilter("",field)+" ORDER BY "+key+" LIMIT "+(PAGE+1);
        List<String> ids=new ArrayList<>();
        try(Cursor c=read(query,Long.toString(page.ceiling),only.isEmpty()?after:only)){
            while(c.moveToNext()){
                String value=c.getString(0);
                if(value==null||value.isEmpty()||value.length()>512)throw new IllegalStateException("ACCOUNT_ID");
                if(ids.size()==PAGE){page.next=ids.get(PAGE-1);break;}
                ids.add(value);
            }
        }
        for(String id:ids){
            Item x=domain==Domain.SELECT?historical(id,executions,curves,!only.isEmpty(),olderThan):
                    domain==Domain.OBSERVE?observer(id,olderThan,!only.isEmpty()):
                    formal(id,page.ceiling,olderThan,page.exposure);
            page.items.add(x);
        }
        if(scalar("PRAGMA data_version")!=version)throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
        if(page.items.isEmpty())page.status=domain.empty;
        return page;
    }
    // Use the immutable execution sequence, never hits or an alphabetical
    // policy id, for the training list. The joined owner must still name
    // exactly this dataset and generation. Unscored births, old imports
    // and rejected records remain accessible in the original catalogue.
    private void executionPage(Page page,String after,String only,String earlier,boolean curves,boolean field){
        boolean detail=!only.isEmpty();
        long bound=page.ceiling;
        if(!after.isEmpty()&&!detail){
            if(!after.matches("e[1-9][0-9]{0,18}"))throw new IllegalArgumentException("ACCOUNT_EXECUTION_CURSOR");
            long before=Long.parseLong(after.substring(1));
            if(before>bound)throw new IllegalArgumentException("ACCOUNT_EXECUTION_RANGE");
            bound=before-1;
        }
        String sql="SELECT e.rowid,e.policy FROM "+FormulaCurveR24.OWNER+" e CROSS JOIN r27_policy p "+
                "ON p.policy_hash=e.policy AND p.dataset_hash=e.dataset AND p.birth_generation=e.generation "+
                "WHERE e.rowid<=? AND p.state<>'REJECTED' "+fieldFilter("p.",field)+(detail?"AND e.policy=? ":"")+
                "ORDER BY e.rowid DESC LIMIT "+(detail?2:PAGE+1);
        String max=Long.toString(bound);
        var ids=new ArrayList<String>();
        long last=0;
        try(var c=read(sql,detail?new String[]{max,only}:new String[]{max})){
            while(c.moveToNext()){
                long seq=c.getLong(0);
                String id=c.getString(1);
                if(seq<=0||seq>bound||last!=0&&seq>=last||!sha(id)||ids.contains(id))
                    throw new IllegalStateException("ACCOUNT_EXECUTION_ID");
                if(ids.size()==PAGE){page.next="e"+last;break;}
                ids.add(id);last=seq;
            }
        }
        if(detail&&ids.size()!=1)throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
        for(String id:ids){
            Item item=historical(id,true,curves,detail,earlier);
            item.executionOrder=true;
            page.items.add(item);
        }
    }

    // A comparison never reuses a summary: verify the visible page against
    // the current raw source first. A source change retires the whole read.
    FormulaStabilityR24 stability(Item anchor,long ceiling,String earlier){
        if(anchor==null||ceiling<0||anchor.window.scheduled==0)
            throw new IllegalArgumentException("ACCOUNT_STABILITY_SCOPE");
        long version=scalar("PRAGMA data_version");
        Domain d=anchor.window.domain;
        Page start=load(d,ceiling,"",anchor.id,earlier,anchor.executionOrder);
        if(start.ceiling!=ceiling||start.items.size()!=1)throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
        Item head=start.items.get(0);
        samePage(anchor,head);
        FormulaStabilityR24 result;
        if(d==Domain.SELECT){
            result=FormulaStabilityR24.history(head.window,head.training,earlier);
        }else{
            result=new FormulaStabilityR24(d,head.id);
            Item page=head;
            while(true){
                cancel.throwIfCanceled();
                if(!head.policy.equals(page.policy)||!head.id.equals(page.id)||page.window.domain!=d)
                    throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
                result.accept(page.window);
                if(page.earlier.isEmpty()||result.full())break;
                if(!page.earlier.equals(page.window.first)||page.window.scheduled!=FormulaWindowR24.LIMIT)
                    throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
                String key=page.earlier;
                if(d==Domain.OBSERVE)page=observer(head.id,key,false);
                else if(d==Domain.REAL)page=formal(head.id,ceiling,key,start.exposure);
                else{
                    Page old=FrozenAccountR24.load(db,cancel,ceiling,"",head.id,key);
                    if(old.items.size()!=1||old.ceiling!=ceiling)throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
                    page=old.items.get(0);
                }
            }
        }
        cancel.throwIfCanceled();
        if(version!=scalar("PRAGMA data_version"))throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
        return result;
    }
    private static void samePage(Item a,Item b){
        FormulaWindowR24 x=a.window,y=b.window;
        if(!a.id.equals(b.id)||!a.policy.equals(b.policy)||!a.dataset.equals(b.dataset)
                ||x.domain!=y.domain||x.scheduled!=y.scheduled||x.acts!=y.acts||x.hits!=y.hits
                ||x.cents!=y.cents||x.scheduled>FormulaWindowR24.LIMIT||!a.earlier.equals(b.earlier)
                ||x.domain==Domain.SELECT&&(!a.hasCurve()||!b.hasCurve()
                    ||!a.training.execution.equals(b.training.execution)))
            throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
        for(int i=0;i<x.scheduled;i++)if(!Objects.equals(x.issueAt(i),y.issueAt(i))||x.codeAt(i)!=y.codeAt(i))
            throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
        for(int i=0;i<x.series.size();i++)if(!Objects.equals(x.series.get(i).detail,y.series.get(i).detail))
            throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
    }
    private static String spec(String alias){
        return "CASE WHEN length(CAST("+alias+"spec_json AS BLOB))<=65536 THEN "+alias+"spec_json END";
    }
    private static long exact(Cursor c,int column){
        if(c.getType(column)!=Cursor.FIELD_TYPE_INTEGER||c.getLong(column)!=c.getInt(column)||c.getInt(column)<0)
            throw new IllegalArgumentException("ACCOUNT_INVALID_COUNT");
        return c.getLong(column);
    }
    private Item historical(String id,boolean executions,boolean curves,boolean detail,String earlier){
        try(Cursor c=read("SELECT "+spec("p.")+",p.state,p.dataset_hash,r.n_sched,r.n_act,r.hits,r.skipped_gap,"+
                "r.max_losing_streak,p.birth_generation,p.state_reason FROM r27_policy p LEFT JOIN r27_replay_score r "+
                "ON r.policy_hash=p.policy_hash AND r.dataset_hash=p.dataset_hash AND r.split='H_SELECT' WHERE p.policy_hash=?",id)){
            if(!c.moveToFirst())throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
            Item item=new Item(Domain.SELECT,id,id,c.getString(0),"第 "+c.getLong(8)+" 代 · "+c.getString(1));
            item.dataset=c.getString(2);
            if("REJECTED".equals(c.getString(1))){
                boolean conflict=!c.isNull(3);
                if(!conflict&&executions){
                    try(Cursor found=read("SELECT 1 FROM "+FormulaCurveR24.OWNER
                            +" WHERE policy=? AND dataset=? LIMIT 1",id,item.dataset)){
                        conflict=found.moveToFirst();
                    }
                }
                item.note=com.ethk3.novaonepro.strategyv2.RejectedInputR24.note(item.dataset,c.getString(9),conflict);
                return item;
            }
            if(item.formula==null||!sha(item.dataset))item.note="开发记录缺少同源公式或数据集标识";
            else try{
                long generation=exact(c,8);
                FormulaCurveR24 r=executions?FormulaCurveR24.reopen(db,cancel,id,item.dataset,generation,curves):null;
                boolean score=!c.isNull(3);
                long n=0,acts=0,hits=0,gaps=0,streak=0;
                if(score){
                    n=exact(c,3);acts=exact(c,4);hits=exact(c,5);gaps=exact(c,6);streak=exact(c,7);
                    if(r!=null&&!r.matches(n,gaps,acts,hits,streak))throw new IllegalArgumentException("ACCOUNT_SCORE_DRIFT");
                }
                if(r!=null&&r.complete()){
                    if(item.formula.board)item.sites=com.ethk3.novaonepro.strategyv2.BoardTimelineR24.read(db,cancel,r);
                    if(detail)item.earlier=item.window.replay(r,earlier,item.sites);
                    else item.window.history(item.dataset,r.n,r.acts,r.hits,r.n-r.scored,r.worst);
                    item.training=r;
                    if(!score)item.note="已执行历史筛选 · 无最终轮评分";
                    if(item.formula.board&&item.sites==null)
                        item.note+=(item.note.isEmpty()?"":"\n")+"原始曲线没有选位明细，仅显示已核对的历史信号";
                }else if(item.formula.learnedPermutation){
                    item.note="缺少同代逐期回执，暂不计入";
                }else if(detail){
                    item.note="此版本没有逐期明细";
                }else if(score){
                    item.window.history(item.dataset,n,acts,hits,gaps,streak);
                    item.training=r;
                    item.note=r==null?"旧版汇总 · 无训练执行证明":"已核对执行汇总 · 无逐期原件";
                }else{
                    item.training=r;
                    item.note="等待同一数据集的开发评分";
                    if(!c.isNull(9))item.rawReason=c.getString(9);
                }
            }catch(IllegalArgumentException invalid){item.note="公式、筛选评分或执行回执无法核对，暂不计入";}
            return item;
        }
    }
    private static boolean sha(String raw){return raw!=null&&raw.matches("[0-9a-f]{64}");}
    private static Models.Draw draw(Cursor c,int offset,String issue){
        if(c.isNull(offset)||c.isNull(offset+1))return null;
        Models.Draw d=new Models.Draw();
        d.issue=issue;d.openTime=c.getLong(offset);d.numbers=new int[10];
        for(int i=0;i<10;i++)d.numbers[i]=c.getInt(offset+2+i);
        return d.isValid()?d:null;
    }
    private static void recordBoundary(Deque<?> rows){
        if(rows.size()>FormulaWindowR24.LIMIT)rows.removeFirst();
    }
    private Item observer(String id,String earlier,boolean detail){
        Item item;
        try(Cursor c=read("SELECT coalesce(nullif(base_policy,''),policy_hash),"+spec("")+
                ",status FROM r27_live_shadow WHERE policy_hash=?",id)){
            if(!c.moveToFirst())throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
            item=new Item(Domain.OBSERVE,id,c.getString(0),c.getString(1),c.getString(2));
        }
        if(item.formula==null){item.note="等待核实逐期公式原件";return item;}
        long before=earlier.isEmpty()?Long.MAX_VALUE:TargetIssueResolver.sequenceOrdinalSU1(earlier);
        Deque<RankedResultR24.Observation> rows=RankedResultR24.observations(db,id,before,
                FormulaWindowR24.LIMIT+1,cancel);
        boolean more=rows.size()>FormulaWindowR24.LIMIT;
        recordBoundary(rows);
        FormulaWindowR24 w=item.window;
        BoardOriginalR24.Page choices=item.formula.board?BoardOriginalR24.page(db,cancel,id,item.formula,rows,before,
                detail?item.boards:null):null;
        for(RankedResultR24.Observation r:rows){
            if(choices!=null?!choices.accepts(r):r.position!=item.formula.position){w.reject(r.issue);continue;}
            if(choices!=null&&("VERIFIED".equals(r.status)||"PENDING".equals(r.status)))
                item.hasObservationBoard=true;
            if("PENDING".equals(r.status)){
                // The pre-draw board has already irrevocably skipped this
                // opportunity. It is waiting for a label, never a result.
                if(choices!=null&&!r.acted)w.abstain(r.issue);
                else w.waitFor(r.issue);
                continue;
            }
            if("ABSTAIN".equals(r.status)){w.abstain(r.issue);continue;}
            if(!"VERIFIED".equals(r.status)){w.reject(r.issue);continue;}
            if(!r.acted){w.abstain(r.issue);continue;}
            w.settle(r.issue,r.hit==1,null,"位 "+r.position+" · "+r.n1+" / "+r.n2+" / "+r.n3
                    +" · 开 "+r.actual+" · "+(r.hit==1?"中":"未中")+" · 结算凭据 "+r.rankReceipt);
        }
        if(choices!=null)item.jointSource=choices.head();
        if(choices!=null)item.note=!detail||item.boards.isEmpty()?choices.detail():
                "本页可核对 "+item.boards.size()+" 期十位原件，只有当期所选位置参与观察记账。";
        else if(!rows.isEmpty()&&item.formula.pathWindow){
            RankedResultR24.Observation r=rows.peekLast();
            if(r.position==item.formula.position&&("PENDING".equals(r.status)||"VERIFIED".equals(r.status)))
                item.note=ForecastWindowR24.note(db,cancel,id,item.formula,r.issue);
        }
        if(more)item.earlier=w.first;
        return item;
    }
    private static String detail(int pos,int a,int b,int c,Models.Draw d,int hit){
        return "位 "+pos+" · "+a+" / "+b+" / "+c+" · 开 "+d.getNumberAtPosition(pos)+" · "+(hit==1?"中":"未中");
    }
    private Item formal(String id,long ceiling,String earlier,ExposureReportR24 exposure){
        String policy=id,json=null;
        if(MainlineFreezeProofR31.candidate(id)&&table("r27_live_shadow")){
            String runtime=id.substring(MainlineFreezeProofR31.PREFIX.length());
            try(Cursor c=read("SELECT coalesce(nullif(base_policy,''),policy_hash),"+spec("")+
                    " FROM r27_live_shadow WHERE policy_hash=?",runtime)){
                if(c.moveToFirst()){policy=c.getString(0);json=c.getString(1);}
            }
        }
        Item item=new Item(Domain.REAL,id,policy,json,"授权出手 · 原始候选");
        String sql=REAL_QUERY+
                "WHERE e.candidate_id=? AND e.rowid<=? AND e.target_issue<? ORDER BY e.target_issue DESC LIMIT "+
                (FormulaWindowR24.LIMIT+1);
        Deque<Receipt> rows=new ArrayDeque<>();
        try(Cursor c=read(sql,V51Repository.GAME_CODE,id,Long.toString(ceiling),earlier.isEmpty()?"~":earlier)){
            while(c.moveToNext())rows.addFirst(new Receipt(c));
        }
        boolean more=rows.size()>FormulaWindowR24.LIMIT;
        recordBoundary(rows);
        Set<String> targets=new LinkedHashSet<>();
        for(Receipt row:rows)if(TargetIssueResolver.isValid(row.issue))targets.add(row.issue);
        cancel.throwIfCanceled();
        Map<String,Map<String,Object>> sources=ResearchMainlineContributionAuditR922.exactAtTargetsR24(db,targets);
        for(Receipt row:rows){
            cancel.throwIfCanceled();
            if(exposure!=null&&!exposure.bound(row.issue,row.proof))item.window.reject(row.issue);
            else row.apply(item,sources.get(row.issue));
        }
        if(item.formula!=null&&item.formula.pathWindow&&MainlineFreezeProofR31.candidate(id)
                &&!item.window.series.isEmpty()&&table("r27_chart_cache"))
            item.note=ForecastWindowR24.note(db,cancel,id.substring(MainlineFreezeProofR31.PREFIX.length()),
                    item.formula,item.window.series.get(item.window.series.size()-1).key);
        if(more)item.earlier=item.window.first;
        return item;
    }
    private static final class Receipt {
        final String issue,proof,certificate,action,model,authorization,result,drawHash;
        final long trade,placed;
        final int pos,a,b,c,mask;
        final boolean anchored;
        final Models.Draw draw;
        Receipt(Cursor r){
            issue=r.getString(0);trade=r.getLong(1);proof=r.getString(2);certificate=r.getString(3);
            action=r.getString(4);model=r.getString(5);authorization=r.getString(6);result=r.getString(7);
            mask=r.getInt(8);pos=r.getInt(9);a=r.getInt(10);b=r.getInt(11);c=r.getInt(12);
            anchored=!r.isNull(13)&&trade>0&&r.getLong(13)==trade;
            drawHash=r.getString(14);draw=draw(r,15,issue);placed=r.getLong(27);
        }
        boolean binds(Item item,Map<String,Object> s){
            return anchored&&s!=null&&Long.valueOf(placed).equals(s.get("frozenCommitWallMs"))
                    &&(!item.id.startsWith(MainlineFreezeProofR31.PREFIX)||MainlineFreezeProofR31.candidate(item.id))
                    &&item.id.equals(s.get("policy"))&&Long.valueOf(trade).equals(s.get("tradeId"))
                    &&sha(proof)&&proof.equals(s.get("predictionProof"))&&sha(certificate)&&certificate.equals(s.get("certificateHash"))
                    &&sha(action)&&action.equals(s.get("actionHash"))&&sha(model)&&model.equals(s.get("modelHash"))
                    // Some historical rows store a digest. Current F05 and R974 store the full envelope.
                    // This structural comparison is not the independent owner verification.
                    &&(V51AuthorizationCore.isBetEnvelope(authorization)||sha(authorization))
                    &&authorization.equals(s.get("authorizationHash"))
                    &&AppConfig.isValidPosition(pos)&&Integer.valueOf(pos).equals(s.get("position"))
                    &&Arrays.asList(a,b,c).equals(s.get("numbers"))&&DecisionGateEngine.b12K3(a,b,c)
                    &&mask==AppConfig.buildK3Mask(a,b,c);
        }
        void apply(Item item,Map<String,Object> source){
            FormulaWindowR24 w=item.window;
            if(!binds(item,source)){w.reject(issue);return;}
            if("BET_AWAITING_SETTLEMENT".equals(source.get("state"))){w.waitFor(issue);return;}
            if(!"SETTLED_EXACT".equals(source.get("state"))||draw==null||!DrawHashR36.sha256V2(draw).equals(drawHash)
                    ||!(source.get("actualNumber") instanceof Number)||!(source.get("hit") instanceof Number)
                    ||!(source.get("pnl") instanceof Number)){w.reject(issue);return;}
            int hit=((Number)source.get("hit")).intValue(),actual=((Number)source.get("actualNumber")).intValue();
            if(draw.getNumberAtPosition(pos)!=actual||!FormulaWindowR24.event(actual,a,b,c,hit)
                    ||!(hit==1?AppConfig.RESULT_WIN:AppConfig.RESULT_MISS).equals(result)){
                w.reject(issue);return;
            }
            w.settle(issue,hit==1,((Number)source.get("pnl")).doubleValue(),
                    detail(pos,a,b,c,draw,hit)+" · 凭证 "+proof.substring(0,10)+" · 结算 "+source.get("settlementHash"));
        }
    }
}
