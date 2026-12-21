package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.require;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * Conditional regret on the actual rank boundary. A movement of log
 * probability among the other seven digits is not a win for a swap.
 * Both alternative triples exist before disclosure, even if the incumbent
 * is retained. Only an on-time disagreement can buy a later permission.
 * This learner has no access to any external authorization or account.
 */
final class SetExchangeR24 {
    static final int LEGACY=10,FAVOUR=10,AGAINST=11,CELLS=12;
    static final class Record {
        int paid,better,worse,backed;
        List<Integer> values(int i){return Arrays.asList(i,paid,better,worse,backed);}
    }
    static final class Log {
        final Record[] groups=new Record[CELLS];
        int skippedWins,saved,exposures,trained,paused,stopped,restored;
        double gain;
        Log(){for(int i=0;i<CELLS;i++)groups[i]=new Record();}
        Map<String,Object> record(){
            var m=new LinkedHashMap<String,Object>();
            m.put("scope","PREDRAW_EXCHANGE");m.put("formal",false);m.put("independent",false);
            var v=new ArrayList<Object>();for(int i=0;i<CELLS;i++)v.add(groups[i].values(i));
            m.put("groups",v);m.put("missed",skippedWins);m.put("saved",saved);
            m.put("local",Arrays.asList(exposures,trained,paused,stopped,restored,gain));return m;
        }
    }
    static final class Trial {
        private final RankDuelR24 positive=new RankDuelR24(10000,true);
        private final RankDuelR24 negative=new RankDuelR24(10000,true);
        double up,down;
        int restarts;
        boolean used,suspended;
        Trial(){clear();}
        private void reset(){
            positive.clear();negative.clear();up=down=Double.NEGATIVE_INFINITY;
        }
        void clear(){reset();restarts=0;used=suspended=false;}
        double charge(int group){
            // Budget the initial test and each later recovery, even when
            // a long preceding majority would still favour the same edit.
            return penalty(group)+StrictMath.log((restarts+1.)*(restarts+2.));
        }
        void pay(int ref,int candidate,int label,boolean improved,int group,boolean detect,Log log){
            positive.pay(ref,candidate,label,true);negative.pay(candidate,ref,label,true);
            double a=positive.score(true),b=negative.score(true);
            up=improved?a:Math.min(a,up);
            down=improved?Math.min(b,down):b;
            if(!detect)return;
            if(suspended){
                if(improved&&up>charge(group)&&up>down){
                    suspended=false;log.restored++;
                }
            }else if(used&&!improved&&negative.from>=negative.n&&negative.n>=2&&down>charge(group)){
                // A new losing suffix has paid for both halves and for
                // searching its start point. An older winning head cannot
                // buy immunity. Any return needs fresh paired outcomes.
                suspended=true;used=false;restarts++;log.stopped++;reset();
            }
        }
    }
    final Trial[] test=new Trial[CELLS];
    final Log audit;
    final ExchangeContextR24 direction;
    final boolean detect;
    int ref,alternative,width,shape,backer,condition;
    boolean pending,guarded;
    SetExchangeR24(Log log){this(log,MatrixPolicyR24.Cut.FULL);}
    SetExchangeR24(Log log,MatrixPolicyR24.Cut mode){
        detect=mode!=MatrixPolicyR24.Cut.NO_RECENT_DEFENSE;
        direction=mode==MatrixPolicyR24.Cut.NO_EXCHANGE_CONTEXT?null:new ExchangeContextR24();
        audit=log;for(int i=0;i<CELLS;i++)test[i]=new Trial();
    }
    void clear(){
        for(Trial q:test)q.clear();pending=false;
        if(direction!=null)direction.clear();
    }
    void discard(){pending=false;}
    // One quarter for pooled changes, one eighth for each conventional
    // partition, and one quarter for each sign predicted out of sample.
    private static double penalty(int i){return StrictMath.log(i==0||i>=FAVOUR?4.:i<4?24.:48.);}
    private int group(int j){return j==0?0:j==1?width:j==2?shape:condition;}
    boolean propose(int base,int proposed,boolean concentrated){
        return propose(base,proposed,concentrated,null,null,null);
    }
    boolean propose(int base,int proposed,boolean concentrated,double[] left,double[] right,MatrixScalesR24.Scale[] scales){
        ref=base;alternative=proposed;
        width=Integer.bitCount(base&~proposed);
        require(Integer.bitCount(base)==3&&Integer.bitCount(proposed)==3&&width>=1&&width<=3);
        shape=4+2*(width-1)+(concentrated?1:0);
        condition=direction==null?-1:direction.issue(ref,alternative,left,right,scales);
        pending=true;guarded=false;backer=-1;
        double support=0.,risk=0.;
        for(int j=0;j<4;j++){
            int i=group(j);if(i<0)break;
            var trial=test[i];guarded|=trial.suspended;
            double price=trial.charge(i),score=trial.up-price;
            risk=Math.max(risk,trial.down-price);
            // A predicted adverse condition can veto but never activate.
            if(i!=AGAINST&&score>support){support=score;backer=i;}
        }
        if(support<=risk||guarded)backer=-1;
        return backer>=0;
    }
    void settle(int y){
        if(!pending)return;
        pending=false;
        boolean old=(ref&1<<y)!=0,newer=(alternative&1<<y)!=0;
        if(guarded)audit.paused++;
        if(direction!=null)direction.pay(old==newer?0:newer?1:-1,audit);
        for(int j=0;j<4;j++){
            int i=group(j);if(i<0)break;
            var r=audit.groups[i];r.paid++;
            if(i==backer){r.backed++;test[i].used=true;}
            if(newer==old)continue;
            if(newer)r.better++;else r.worse++;
            test[i].pay(ref,alternative,y,newer,i,detect,audit);
        }
        if(backer<0&&newer!=old){if(newer)audit.skippedWins++;else audit.saved++;}
    }
    static void describe(StringBuilder text,Map<String,Object> m,int paid,int changed,int added,int lost){
        describe(text,m,paid,changed,added,lost,m.containsKey("local"));
    }
    static void describe(StringBuilder text,Map<String,Object> m,int paid,int changed,int added,int lost,boolean local){
        int cells=local?CELLS:LEGACY;
        check(m.containsKey("local")==local&&m.size()==(local?7:6)&&"PREDRAW_EXCHANGE".equals(m.get("scope"))&&Boolean.FALSE.equals(m.get("formal"))
                &&Boolean.FALSE.equals(m.get("independent")));
        var v=list(m.get("groups"),cells);
        int[][] totals=new int[cells][4];int accepted=0;
        for(int i=0;i<cells;i++){
            var a=list(v.get(i),5);
            check(MatrixReceiptR24.n(a,0)==i);
            int[] t=totals[i];
            for(int j=0;j<4;j++)t[j]=MatrixReceiptR24.n(a,j+1);
            check(t[0]<=paid&&t[1]+t[2]<=t[0]&&t[3]<=t[0]);accepted+=t[3];
        }
        for(int j=0;j<3;j++){
            check(totals[0][j]==totals[1][j]+totals[2][j]+totals[3][j]);
            for(int i=1;i<=3;i++)check(totals[i][j]==totals[2*i+2][j]+totals[2*i+3][j]);
        }
        int[] q=totals[0];
        int missed=count(m,"missed",paid),saved=count(m,"saved",paid);
        check(accepted==changed&&accepted<=q[0]&&added+missed==q[1]&&lost+saved==q[2]
                &&missed+saved<=q[0]-accepted);
        text.append("\n换号复核 · 不同方案 ").append(q[0]).append(" 次，采纳 ").append(changed)
                .append(" 次，保留原号码 ").append(q[0]-changed).append(" 次");
        text.append("\n采纳后新增命中 ").append(added).append("，损失 ").append(lost)
                .append(" · 保留原号码避免损失 ").append(saved).append("，错过命中 ").append(missed);
        if(local){
            var l=list(m.get("local"),6);
            int seen=MatrixReceiptR24.n(l,0),trained=MatrixReceiptR24.n(l,1),paused=MatrixReceiptR24.n(l,2);
            int stopped=MatrixReceiptR24.n(l,3),restored=MatrixReceiptR24.n(l,4);
            double gain=finite(l.get(5));
            int[] yes=totals[FAVOUR],no=totals[AGAINST];
            check(seen<=q[0]&&trained<=seen&&trained<=q[1]+q[2]&&paused<=q[0]-accepted
                    &&stopped<=accepted&&restored<=stopped&&(stopped>0||paused==0)
                    &&yes[0]+no[0]<=Math.max(0,seen-8)&&no[3]==0
                    &&yes[1]+no[1]<=q[1]&&yes[2]+no[2]<=q[2]
                    &&yes[1]+yes[2]+no[1]+no[2]<=Math.max(0,trained-8)
                    &&gain<=trained*StrictMath.log(2.)+1.e-8&&(trained>0||gain==0.));
            text.append("\n分窗口换号学习 · 可对照 ").append(seen).append(" 次，单方命中 ").append(trained)
                    .append(" 次，条件支持换号 ").append(yes[3]).append(" 次")
                    .append(String.format(Locale.ROOT,"，对数得分变化 %+.4f",gain));
            text.append("\n近期反转 · 暂停 ").append(stopped).append(" 次，暂停期间保留原号 ").append(paused)
                    .append(" 次，重新取得支持 ").append(restored).append(" 次");
        }
        for(int i=1;i<4;i++){
            var row=totals[i];if(row[0]==0)continue;
            text.append("\n拟换 ").append(i).append(" 个号码 · 对照 ").append(row[0])
                .append(" 次，新方案独中 ").append(row[1]).append("，原方案独中 ").append(row[2]);
        }
    }
}
