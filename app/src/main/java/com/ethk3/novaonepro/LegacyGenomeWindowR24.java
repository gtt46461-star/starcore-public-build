package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.GenerationWindowR24;
import java.util.*;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;

/** Diagnostic only. A clean replacement never inherits the earlier epoch's hit history. */
final class LegacyGenomeWindowR24 {
    static final String P=DbHelper.TABLE_R908_ALGORITHM_PREDRAW,G=DbHelper.TABLE_R908_ALGORITHM_GENOME;
    private static final String H=AlgorithmProofRecoveryR948.HEAD;
    static final int MIN_LEGACY=20;
    private static final int GROUPS=6;
    private static final String[] PROOF={H,AlgorithmProofRecoveryR948.QUARANTINE,
            ResearchCaptureLedgerR932.TABLE,CandidateExecutionAuditR932.TABLE};
    private static final String ROWS="SELECT p.genome_id,p.target_issue,p.position,p.n1,p.n2,p.n3,p.actual_number,"+
            "p.hit_label,p.record_hash,p.outcome_hash,p.frozen_at,p.settled_at,h.epoch_start_issue,g.display_name_zh,"+
            "g.status,g.structural_hash,g.generation,g.dev_n,g.dev_hit_rate,("+
            AlgorithmProofRecoveryR948.settlementEligibleR79("p.genome_id","p.target_issue","p.record_hash")+
            "),g.trained_until_issue,g.earliest_use_issue "+
            "FROM "+P+" p JOIN "+G+" g ON g.genome_id=p.genome_id LEFT JOIN "+H+
            " h ON h.genome_id=p.genome_id WHERE p.hit_label<>-1 ";
    private static boolean valid(Cursor c){
        for(int i=2;i<=7;i++)if(c.getType(i)!=Cursor.FIELD_TYPE_INTEGER||c.getLong(i)!=c.getInt(i))return false;
        String issue=c.getString(1),epoch=c.getString(12);
        if(!TargetIssueResolver.isValid(issue)||epoch==null||
                (!epoch.isEmpty()&&!TargetIssueResolver.isValid(epoch))||c.getInt(19)!=1||
                !Batch2ContractCoreR926.isSha256(c.getString(8))||!Batch2ContractCoreR926.isSha256(c.getString(15))
                ||c.getLong(10)<=0||c.getLong(11)<=c.getLong(10))return false;
        int pos=c.getInt(2),a=c.getInt(3),b=c.getInt(4),d=c.getInt(5),actual=c.getInt(6);
        if(pos<1||pos>10||actual<1||actual>10||!DecisionGateEngine.b12K3(a,b,d))return false;
        int hit=(actual==a||actual==b||actual==d)?1:0;
        return c.getInt(7)==hit&&V51ChecksumEngine.sha256("R908_ALG_OUTCOME|"+c.getString(8)+"|"+actual+"|"+hit)
                .equals(c.getString(9));
    }

    private static boolean old(Cursor c){return c.getString(1).compareTo(c.getString(12))<0;}
    static final class Group {
        final String id,title,role,structure,epoch,history,dev;
        final long generation;
        final boolean previous;
        String first,last;
        int n,wins;
        final ChartWindowR35 original=new ChartWindowR35("SELECTED_GENOME_ISSUES");
        Group(Cursor c) {
            id=c.getString(0);epoch=c.getString(12);previous=old(c);
            title=c.getString(13)==null||c.getString(13).isEmpty()?id:c.getString(13);
            role=c.getString(14);structure=c.getString(15);generation=c.getLong(16);
            history="训练截至 "+empty(c.getString(20))+" · 最早可用 "+empty(c.getString(21));
            dev=c.getLong(17)>0&&!c.isNull(18)&&c.getDouble(18)>=0&&c.getDouble(18)<=1
                    ?"开发回放 "+c.getLong(17)+" 次 · "+pct(c.getDouble(18)):"开发回放缺少有效记录";
        }
        void add(Cursor c){
            original.row(c,1,1,true);
            last=c.getString(1);
            if(n++==0)first=last;
            wins+=c.getInt(7);
        }
        double rate(){return wins/(double)n;}
        String scope(){
            return epoch.isEmpty()?"原版本":previous?"重置前 · 仅历史":"重置后 · 自 "+epoch;
        }
        String detail(){
            return title+" · G"+generation+" · "+role+" · "+scope()+"\n版本 "+id+"\n结构 "+structure+"\n"+
                    first+" — "+last+" · "+wins+"/"+n+" · "+pct(rate())+(n<MIN_LEGACY?" · 不足 20 次":"")+
                    "\n"+history+"\n"+dev+"，开发期不计入验证";
        }
        Point point(){
            double[] w=ChartsRepositoryR83.wilson(wins,n);
            return new Point(ChartsRepositoryR83.shortName(title)+" G"+generation+" "+scope(),rate(),w[0],w[1],n,detail());
        }
    }
    static String empty(String s){return s==null||s.isEmpty()?"未登记":s;}
    static String pct(double v){return String.format(Locale.ROOT,"%.2f%%",100*v);}
    private static final Comparator<Group> most=Comparator.comparingInt((Group x)->x.n).reversed()
            .thenComparing(x->x.id).thenComparing(x->x.previous);
    private static final Comparator<Group> high=Comparator.comparingDouble(Group::rate).reversed().thenComparing(most);

    final List<Group> top=new ArrayList<>(),matches=new ArrayList<>();
    int seen,rejected,versions,small,filtered;
    Group best;
    String absent="",anchor="";
    private void accept(Group g, boolean tooFew,String term,int page){
        if(g==null)return;
        versions++;
        if(g.n<MIN_LEGACY)small++;
        else{
            if(best==null||high.compare(g,best)<0)best=g;
            if(top.size()<60||most.compare(g,top.get(59))<0){
                top.add(g);top.sort(most);
                if(top.size()>60)top.remove(60);
            }
        }
        if(term!=null&&tooFew==(g.n<MIN_LEGACY)&&g.detail().contains(term)){
            if(filtered++/GROUPS==page)matches.add(g);
        }
    }
    LegacyGenomeWindowR24(SQLiteDatabase db,CancellationSignal stop){this(db,stop,null);}
    LegacyGenomeWindowR24(SQLiteDatabase db,CancellationSignal stop,ChartWindowR35 read){this(db,stop,false,null,0,read);}
    private LegacyGenomeWindowR24(SQLiteDatabase db,CancellationSignal stop,boolean few,String key,int page,ChartWindowR35 read){
        // A valid empty pair of historical tables stays empty; a broken schema is a source error.
        try(Cursor c=db.rawQuery("SELECT g.genome_id,g.display_name_zh,g.status,g.dev_n,g.dev_hit_rate,p.target_issue"+
                " FROM "+G+" g JOIN "+P+" p ON g.genome_id=p.genome_id WHERE p.hit_label<>-1 LIMIT 1",null,stop)){
            if(!c.moveToFirst())return;
        }
        for(String table:PROOF){
            try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE name=? AND type='table'",new String[]{table},stop)){
                if(!c.moveToFirst())absent+=(absent.isEmpty()?"":" · ")+table;
            }
        }
        if(!absent.isEmpty())return;
        Group current=null;
        String stamp="R24_LEGACY_R908|"+few+"|"+key;
        // The archived writer owns a (genome_id,target_issue) primary key.
        try(Cursor c=db.rawQuery(ROWS+" ORDER BY p.genome_id,p.target_issue",null,stop)){
            String previousId="",previousIssue="";
            while(c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                seen++;
                String id=c.getString(0),issue=c.getString(1);
                if(previousId.equals(id)&&previousIssue.equals(issue))throw new IllegalStateException("R908_DUPLICATE_PERIOD");
                previousId=id;previousIssue=issue;
                boolean accepted=valid(c);
                if(read!=null)read.row(c,1,1,accepted);
                if(!accepted){rejected++;continue;}
                if(current==null||!current.id.equals(id)||current.previous!=old(c)){
                    accept(current,few,key,page);current=new Group(c);
                    if(key!=null)stamp=V51ChecksumEngine.sha256(stamp+"|"+current.id+"|"+current.epoch+"|"+current.structure);
                }
                current.add(c);
                if(key!=null)stamp=V51ChecksumEngine.sha256(stamp+"|"+issue+"|"+c.getString(9));
            }
        }
        accept(current,few,key,page);
        top.sort(high);anchor=V51ChecksumEngine.sha256(stamp+"|"+summary()+"|"+filtered);
    }

    String summary(){
        return "核对 "+seen+"，无效或缺证 "+rejected+"，版本和窗口共 "+versions+" 组，少于 20 次的有 "+small+" 组";
    }
    private Panel missing(String title){
        return new Panel(ChartsRepositoryR83.PAGE,title,"STATUS",absent,"","缺少旧预测证明表，无法确认历史窗口。",
                "SOURCE_NOT_PRESENT",null,null);
    }
    Panel rank(){
        String title="R908 冻结观察 · 按版本分窗";
        if(!absent.isEmpty())return missing(title);
        List<Point> points=new ArrayList<>();
        for(Group g:top)points.add(g.point());
        return new Panel(ChartsRepositoryR83.PAGE,title,"BAR",P,summary()+"，展示 "+points.size()+" 组",
                "只统计通过原冻结证据与结算核对的期次。按有效次数取前 60 组，再按命中率排序。各自的 95% 区间未校正筛选偏差。"
                        +"样本不足的记录可单独查阅。",state(),points,null);
    }
    private String state(){
        if(rejected>0)return "PARTIAL_SHADOW_PAIRING";
        return best!=null?"READY":seen>0?"EMPTY_NEEDS_20_SETTLED":"EMPTY";
    }
    Panel curve(SQLiteDatabase db,CancellationSignal stop){
        if(!absent.isEmpty())return missing("R908 事后最优");
        if(best!=null)return history(db,best,stop,true);
        return new Panel(ChartsRepositoryR83.PAGE,"R908 事后最优","LINE",P,summary(),
                "尚无核对满 20 次的版本，按版本查询可查看小样本。",state(),null,null);
    }
    private Panel history(SQLiteDatabase db,Group selected,CancellationSignal stop,boolean chosen){
        int stride=1+(selected.n-1)/MAX_POINTS;
        int n=0,wins=0;
        ChartWindowR35 reread=new ChartWindowR35("SELECTED_GENOME_ISSUES");
        List<Point> list=new ArrayList<>();
        try(Cursor c=db.rawQuery(ROWS+" AND p.genome_id=? ORDER BY p.target_issue",new String[]{selected.id},stop)){
            while(c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                if(!valid(c)||old(c)!=selected.previous)continue;
                if(!selected.epoch.equals(c.getString(12))||!selected.structure.equals(c.getString(15)))
                    throw new IllegalStateException("SOURCE_CHANGED");
                reread.row(c,1,1,true);
                n++;wins+=c.getInt(7);
                if(n%stride!=0&&n!=selected.n)continue;
                double[] w=ChartsRepositoryR83.wilson(wins,n);
                list.add(new Point(c.getString(1),wins/(double)n,w[0],w[1],n,
                        selected.title+" · "+selected.scope()+" · 截至 "+c.getString(1)+" 累计 "+wins+"/"+n+
                        "\n原预测 "+c.getString(8)+"\n结算 "+c.getString(9)));
            }
        }
        if(n!=selected.n||wins!=selected.wins||!reread.sha().equals(selected.original.sha()))throw new IllegalStateException("SOURCE_CHANGED");
        return new Panel(ChartsRepositoryR83.PAGE,(chosen?"R908 事后最优 · ":"R908 版本查询 · ")+selected.title+
                " · "+selected.scope(),"LINE",P,summary()+"。本组 "+n+" 次",
                "选拔和画线使用同一段数据，只描述历史。没有事前指定冠军的原件时，不回填为事前成绩。正式持证记录请另查。",stateFor(selected),list,null);
    }
    private String stateFor(Group g){return g.n<MIN_LEGACY||rejected>0?"PARTIAL_SHADOW_PAIRING":"READY";}

    static GenerationWindowR24.Page page(SQLiteDatabase db,boolean few,String key,int index,String anchor,CancellationSignal stop){
        LegacyGenomeWindowR24 view=new LegacyGenomeWindowR24(db,stop,few,key,index,null);
        int pages=Math.max(1,(view.filtered+GROUPS-1)/GROUPS);
        if(index<0||index>=pages||anchor!=null&&!anchor.equals(view.anchor))throw new IllegalStateException("SOURCE_CHANGED");
        StringBuilder body=new StringBuilder(view.absent.isEmpty()?view.summary():"缺少证明表 "+view.absent);
        body.append("\n").append(few?"小样本":"至少 20 次").append(" · 匹配 ").append(view.filtered)
                .append(" 组 · 第 ").append(index+1).append(" / ").append(pages).append(" 页");
        List<Panel> charts=new ArrayList<>();
        for(Group g:view.matches){
            body.append("\n\n").append(g.detail());
            charts.add(view.history(db,g,stop,false));
        }
        return new GenerationWindowR24.Page(view.anchor,body.toString(),index,pages,charts);
    }
}
