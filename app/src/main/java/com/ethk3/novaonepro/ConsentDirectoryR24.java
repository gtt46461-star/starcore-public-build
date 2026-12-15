package com.ethk3.novaonepro;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.*;
import com.ethk3.novaonepro.RealConsentR24.Route;
import java.util.*;

/** Each page belongs to one source, without depending on another system's schema. */
public final class ConsentDirectoryR24 {
    private ConsentDirectoryR24(){}
    public static final int SIZE=32;
    public static final class Entry {
        public final Route route;
        public final String key,candidate,certificate,expires,reason;
        final String target,bundle,structure,seal;
        private Entry(Route r,String key,String candidate,String certificate,String expires,String target,
                      String bundle,String structure,String reason){
            route=r;this.key=key;this.candidate=candidate;this.certificate=certificate;this.expires=expires;
            this.target=target;this.bundle=bundle;this.structure=structure;this.reason=reason;
            seal=HashingSU1.fields("R24_USER_REVIEW",r.name(),key,candidate,certificate,expires,target,bundle,structure,reason);
        }
        public boolean valid(){return reason.isEmpty()&&route==RealConsentR24.route(candidate)&&!certificate.isEmpty();}
        public String display(){
            return route.name()+"  "+candidate+"\n证书  "+(certificate.isEmpty()?"无":certificate)+
                    "\n有效至  "+expires+"\n"+(valid()?"当前证书通过核验，仍须逐期审查":reason);
        }
    }
    public static final class Page {
        public final List<Entry> entries;
        public final String next,reason;
        private final String expected;
        Page(List<Entry> values,String next,String reason,String expected){
            this.entries=Collections.unmodifiableList(values);this.next=next;this.reason=reason;this.expected=expected;
        }
    }
    private static String query(Route lane,boolean single){
        String select,table,key,condition="1";
        switch(lane){
            case R31_R27:
                select="policy_hash,evidence_digest,expires_at,status";
                table="r27_certificate";key="policy_hash";break;
            case SU1:
                select="certificate_id,strategy_id,expires_at,issued_at";
                table="su1_certificate";key="certificate_id";break;
            case SU2:
                select="genome_key,state,0,''";table="su2_model_genome";key="genome_key";
                condition="state='LEAGUE'";break;
            case R958:
                select="certificate_hash,candidate_id,valid_until_issue,bundle_hash,structural_hash";
                table=ResearchPlatformStoreR929.TABLE_CERTIFICATE;key="certificate_hash";
                condition="consumer='INVENTED_ALGORITHM' AND candidate_id LIKE 'R958-F-%'";break;
            default:throw new IllegalArgumentException("R24_SOURCE_REQUIRED");
        }
        return "SELECT "+select+" FROM "+table+" WHERE "+condition+" AND "+key+(single?"=?":">?")+
                " ORDER BY "+key+" ASC LIMIT "+(single?1:SIZE+1);
    }
    static String target(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT issue FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1",null)){
            if(c.moveToFirst()){
                String base=c.getString(0);
                String next=TargetIssueResolver.fromSequenceOrdinalSU1(TargetIssueResolver.sequenceOrdinalSU1(base)+1);
                if(TargetIssueResolver.exact(base,next).valid)return next;
            }
        }catch(RuntimeException unavailable){return "";}
        return "";
    }
    static String time(long expires){
        if(expires<=0)return "未核验";
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss z",Locale.CHINA).format(new Date(expires));
    }
    private static String str(Cursor c,int i){return c.isNull(i)?"":c.getString(i);}
    private static Entry resolve(SQLiteDatabase db,DbStore store,Route route,Cursor c,long now,String target){
        String key=str(c,0),id=key,cert="",end="未核验",reason="源证书尚不可用",bundle="",structure="";
        try{
            switch(route){
                case R31_R27:
                    id=MainlineFreezeProofR31.PREFIX+key;cert=str(c,1);end=time(c.getLong(2));
                    if(!"ACTIVE".equals(str(c,3)))reason="此策略尚无有效证书";
                    else if(now>=c.getLong(2))reason="证书已过期";
                    else if(!TargetIssueResolver.isValid(target))reason="当前开奖头待核验";
                    else if(MainlineFreezeProofR31.usableCertificateR24(db,key,cert,
                            TargetIssueResolver.sequenceOrdinalSU1(target),now))reason="";
                    else reason="注册、模型、配对、校准或已结日历未通过";
                    break;
                case SU1:
                    id=CertificateSU1.PREFIX+str(c,1);cert=key;end=time(c.getLong(2));
                    if(now>=c.getLong(2))reason="证书已过期";
                    else{
                        CertificateSU1.Authority a=CertificateSU1.read(db,key,now,true);
                        if(a!=null&&a.certificate.equals(key)&&a.candidate().equals(id))reason="";
                        else reason="未启用持证策略、非在役版本或原证据无效";
                    }
                    break;
                case SU2:
                    id=CertificateSU2.PREFIX+key;
                    CertificateSU2.Authority a=CertificateSU2.read(db,key,now);
                    if(a!=null&&a.candidate().equals(id)){end=time(a.expires);cert=a.certificate;reason="";}
                    else reason="无有效在役证书或原程序已改变";
                    break;
                case R958:
                    cert=key;id=str(c,1);end=str(c,2)+" 期";bundle=str(c,3);structure=str(c,4);
                    reason=modern(store,id,cert,bundle,structure,target,now);
                    break;
            }
        }catch(RuntimeException unreadable){reason="原始凭证未就绪或核验失败";}
        return new Entry(route,key,id,cert,end,target,bundle,structure,reason);
    }

    static String modern(DbStore store,String id,String certificate,String bundle,String structure,String target,long now){
        if(store==null||!TargetIssueResolver.isValid(target)||!id.startsWith(FrozenCandidateAdapterR958.PREFIX))
            return "当前期或执行域未就绪";
        if(!store.readable().inTransaction()){
            try(var scope=ModelBundleRuntimeR932.forEvidence(bundle,target,now)){
                return modernCurrent(store,id,certificate,structure,target,true);
            }
        }
        // The active bundle was opened on the consent worker before acquiring the writer.
        if(!bundle.equals(ModelBundleRuntimeR932.current().hash)||!target.equals(ModelBundleRuntimeR932.currentTarget()))
            return "模型包或目标已变化";
        return modernCurrent(store,id,certificate,structure,target,false);
    }
    static String modernCurrent(DbStore store,String id,String certificate,String structure,String target,boolean load){
        var a=ResearchPlatformStoreR929.authorizeCurrent(store,CertificateBundleServiceR929.Consumer.INVENTED_ALGORITHM,
                id,structure,target,.30);
        if(!a.authorized||!certificate.equals(a.certificateHash))return "证书已撤销、过期或依赖已变化";
        if(!CertifiedPredictionR974.certificatePreflightReasonF05(store,certificate,id,structure,target).isEmpty())
            return "仅受控影响或缺少精确动作校准";
        if(!ResearchEvaluationRunR967.consumerCompatible(store.readable(),id,target))return "当前目标超出评估域";
        if(load){
            var f=FrozenCandidateAdapterR958.load(store.readable(),id);
            if(f==null||!structure.equals(f.structure))return "冻结模型与证书不匹配";
        }
        return "";
    }

    public static Page page(Context app,Route route,String after){
        var owner=DatabaseCoordinator.peek();
        if(owner==null||!owner.isCriticalSchemaReady())
            return new Page(List.of(),"","等待主库就绪","");
        try{
            var store=route==Route.R958?DbStore.certificateReaderR24(app,owner):null;
            return page(owner.readable(),store,route,after,System.currentTimeMillis());
        }catch(RuntimeException unavailable){return new Page(List.of(),"","此来源暂不可读","");}
    }
    static Page page(SQLiteDatabase db,DbStore store,Route route,String after,long now){
        var values=new ArrayList<Entry>(SIZE);
        String marker=after==null?"":after,next="";
        var before=RealConsentR24.capture(db);
        String target=route==Route.R958||route==Route.R31_R27?target(db):"";
        try(Cursor c=db.rawQuery(query(route,false),new String[]{marker})){
            while(c.moveToNext()){
                if(values.size()==SIZE){next=values.get(SIZE-1).key;break;}
                values.add(resolve(db,store,route,c,now,target));
            }
        }catch(RuntimeException pending){return new Page(List.of(),"","此来源的原始表尚未就绪",before.id);}
        return new Page(values,next,values.isEmpty()?"此来源尚无候选":"",before.id);
    }
    static RealConsentR24.State commit(SQLiteDatabase db,DbStore store,Page reviewed,Entry selected,long now){
        if(!db.inTransaction()||selected==null||!selected.valid()||!reviewed.entries.contains(selected))
            throw new IllegalStateException("R24_USER_REVIEW_REQUIRED");
        String head=selected.route==Route.R958||selected.route==Route.R31_R27?target(db):"";
        Entry current;
        try(Cursor c=db.rawQuery(query(selected.route,true),new String[]{selected.key})){
            if(!c.moveToFirst())throw new IllegalStateException("R24_CERTIFICATE_REMOVED");
            current=resolve(db,store,selected.route,c,now,head);
        }
        if(!current.valid()||!selected.seal.equals(current.seal))throw new IllegalStateException("R24_CERTIFICATE_CHANGED");
        return RealConsentR24.change(db,current,reviewed.expected,now);
    }

    /** Only the explicit positive button on the source-specific review invokes this. */
    public static String confirm(Context context,Page page,Entry selected){
        try{
            var owner=DatabaseCoordinator.peek();
            if(owner==null||!owner.isCriticalSchemaReady()||RevocationR24.pending())return "当前无法确认，授权未增加";
            var store=selected.route==Route.R958?DbStore.certificateReaderR24(context,owner):null;
            try(var scope=store==null?null:ModelBundleRuntimeR932.forEvidence(selected.bundle,selected.target,System.currentTimeMillis())){
                var granted=owner.runAtomicWriteOrThrowF01(RealConsentR24.USER_OPERATION,
                        db->commit(db,store,page,selected,System.currentTimeMillis()));
                var current=RealConsentR24.capture(owner.readable());
                if(granted.id.equals(current.id)&&current.problem(selected.route).isEmpty())
                    return "已确认 "+selected.route.name()+" 来源，当前动作仍须通过全部正式校验";
            }
        }catch(RuntimeException failed){return "授权核验或提交未完成，请刷新查看持久状态";}
        return "记录已变化，以最新授权状态为准";
    }
}
