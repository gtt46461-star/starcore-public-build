package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;

import com.ethk3.novaonepro.strategyv2.FormulaDescriptionR24;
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
    FormulaAccountsR24(SQLiteDatabase db,CancellationSignal cancel){this.db=db;this.cancel=cancel;}

    static final class Item {
        final String id,policy,status;
        final FormulaWindowR24 window;
        final FormulaDescriptionR24 formula;
        String note="",dataset="",earlier="";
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
        String label(){
            String prefix=formula==null?"":formula.origin;
            if(prefix==null||prefix.isEmpty())prefix=domainName(id);
            return prefix+" · "+id.substring(Math.max(0,id.length()-8));
        }
        private static String domainName(String id){
            if(id.startsWith(MainlineFreezeProofR31.PREFIX))return "R31";
            if(id.startsWith("SU1-"))return "SU1";
            if(id.startsWith("SU2-"))return "SU2";
            return "候选";
        }
    }
    static final class Page {
        final List<Item> items=new ArrayList<>();
        long ceiling;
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
        cancel.throwIfCanceled();
        Page page=new Page();
        String owner=domain==Domain.REAL?"r974_exact_real_receipt":
                domain==Domain.OBSERVE?"r27_live_shadow":"r27_policy";
        String[] required=domain==Domain.SELECT?new String[]{owner,"r27_replay_score"}:
                domain==Domain.OBSERVE?new String[]{owner,"r27_live_frozen","draws"}:
                new String[]{owner,"draws",DbHelper.TABLE_TRADES,DbHelper.TABLE_R35_SHADOW_OBSERVATION,
                        DbHelper.TABLE_R36_SETTLEMENT_TASK,ResearchMainlineContributionAuditR922.TABLE,
                        V51Repository.AUTH,"research_exact_probability_f05"};
        for(String name:required)if(!table(name)){
            page.status="等待来源表 "+name;return page;
        }
        long version=scalar("PRAGMA data_version");
        page.ceiling=ceiling<0?scalar("SELECT coalesce(max(rowid),0) FROM "+owner):ceiling;
        String key=domain==Domain.REAL?"candidate_id":"policy_hash";
        String query="SELECT DISTINCT "+key+" FROM "+owner+" WHERE rowid<=? AND "+key
                +(only.isEmpty()?">?":"=?")+" ORDER BY "+key+" LIMIT "+(PAGE+1);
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
            Item x=domain==Domain.SELECT?historical(id):domain==Domain.OBSERVE?observer(id,olderThan):
                    formal(id,page.ceiling,olderThan);
            page.items.add(x);
        }
        if(scalar("PRAGMA data_version")!=version)throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
        if(page.items.isEmpty())page.status=domain.empty;
        return page;
    }
    private static String spec(String alias){
        return "CASE WHEN length(CAST("+alias+"spec_json AS BLOB))<=65536 THEN "+alias+"spec_json END";
    }
    private Item historical(String id){
        try(Cursor c=read("SELECT "+spec("p.")+",p.state,p.dataset_hash,r.n_sched,r.n_act,r.hits,r.skipped_gap,"+
                "r.max_losing_streak,p.birth_generation,p.state_reason FROM r27_policy p LEFT JOIN r27_replay_score r "+
                "ON r.policy_hash=p.policy_hash AND r.dataset_hash=p.dataset_hash AND r.split='H_SELECT' WHERE p.policy_hash=?",id)){
            if(!c.moveToFirst())throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
            Item item=new Item(Domain.SELECT,id,id,c.getString(0),"第 "+c.getLong(8)+" 代 · "+c.getString(1));
            item.dataset=c.getString(2);
            if(item.formula==null||!sha(item.dataset))item.note="开发记录缺少同源公式或数据集标识";
            else if(c.isNull(3))item.note="等待同一数据集的开发评分 · "+c.getString(9);
            else try{
                item.window.history(item.dataset,c.getLong(3),c.getLong(4),c.getLong(5),c.getLong(6),c.getLong(7));
            }catch(IllegalArgumentException invalid){item.note="开发分母或命中数不一致";}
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
    private Item observer(String id,String earlier){
        Item item;
        try(Cursor c=read("SELECT coalesce(nullif(base_policy,''),policy_hash),"+spec("")+
                ",status FROM r27_live_shadow WHERE policy_hash=?",id)){
            if(!c.moveToFirst())throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
            item=new Item(Domain.OBSERVE,id,c.getString(0),c.getString(1),c.getString(2));
        }
        if(item.formula==null){item.note="等待核实逐期公式原件";return item;}
        long before=earlier.isEmpty()?Long.MAX_VALUE:TargetIssueResolver.sequenceOrdinalSU1(earlier);
        String pit=table("r30_pit_violation")?"EXISTS(SELECT 1 FROM r30_pit_violation v "+
                "WHERE v.policy_hash=f.policy_hash AND v.target_ordinal=f.target_ordinal)":"0";
        String sql="SELECT f.target_issue,f.target_ordinal,f.position,f.n1,f.n2,f.n3,f.act,f.status,f.frozen_at,f.deadline_at,"+
                "f.hit,f.settled_at,"+DRAW+","+pit+" FROM r27_live_frozen f LEFT JOIN draws d ON d.issue=f.target_issue AND d.dirty=0 "+
                "WHERE f.policy_hash=? AND f.target_ordinal<? ORDER BY f.target_ordinal DESC LIMIT "+(FormulaWindowR24.LIMIT+1);
        Deque<Observation> rows=new ArrayDeque<>();
        try(Cursor c=read(sql,id,Long.toString(before))){
            while(c.moveToNext())rows.addFirst(new Observation(c));
        }
        boolean more=rows.size()>FormulaWindowR24.LIMIT;
        recordBoundary(rows);
        for(Observation row:rows)row.apply(item);
        if(more)item.earlier=item.window.first;
        return item;
    }
    private static final class Observation {
        final String issue,status;
        final int pos,a,b,c,act,hit;
        final long target,frozen,deadline,settled,seen;
        final Models.Draw draw;
        final boolean barred;
        Observation(Cursor q){
            issue=q.getString(0);target=q.getLong(1);pos=q.getInt(2);
            a=q.getInt(3);b=q.getInt(4);c=q.getInt(5);act=q.getInt(6);
            status=q.getString(7);frozen=q.getLong(8);deadline=q.getLong(9);
            hit=q.getInt(10);settled=q.getLong(11);
            draw=draw(q,12,issue);seen=q.getLong(13);
            barred=q.getInt(24)!=0||q.isNull(10)||q.isNull(6);
        }
        void apply(Item item){
            FormulaWindowR24 w=item.window;
            if(!TargetIssueResolver.isValid(issue)||TargetIssueResolver.sequenceOrdinalSU1(issue)!=target
                    ||pos!=item.formula.position||barred){w.reject(issue);return;}
            if(!"FROZEN".equals(status)){
                if(("ABSTAIN_SET_SUPPORT".equals(status)||"SKIPPED_GAP".equals(status)||"DEADLINE_MISSED".equals(status))
                        &&act==0)w.abstain(issue);
                else w.reject(issue);
                return;
            }
            long margin=com.ethk3.novaonepro.strategyv2.LiveShadowsR27.FREEZE_MARGIN_MS;
            if((act!=0&&act!=1)||frozen<=0||deadline<=0||frozen>deadline-margin){w.reject(issue);return;}
            if(hit==-1&&settled==0){w.waitFor(issue);return;}
            if(draw==null||seen<=frozen||draw.openTime<=frozen||settled<seen
                    ||!FormulaWindowR24.event(draw.getNumberAtPosition(pos),a,b,c,hit)){w.reject(issue);return;}
            if(act==0){w.abstain(issue);return;}
            w.settle(issue,hit==1,null,detail(pos,a,b,c,draw,hit));
        }
    }
    private static String detail(int pos,int a,int b,int c,Models.Draw d,int hit){
        return "位 "+pos+" · "+a+" / "+b+" / "+c+" · 开 "+d.getNumberAtPosition(pos)+" · "+(hit==1?"中":"未中");
    }
    private Item formal(String id,long ceiling,String earlier){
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
            row.apply(item,sources.get(row.issue));
        }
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
                    &&sha(authorization)&&authorization.equals(s.get("authorizationHash"))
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
