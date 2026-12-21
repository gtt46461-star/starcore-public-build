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
    static final int CELLS=10;
    static final class Record {
        int paid,better,worse,backed;
        List<Integer> values(int i){return Arrays.asList(i,paid,better,worse,backed);}
    }
    static final class Log {
        final Record[] groups=new Record[CELLS];
        int skippedWins,saved;
        Log(){for(int i=0;i<CELLS;i++)groups[i]=new Record();}
        Map<String,Object> record(){
            var m=new LinkedHashMap<String,Object>();
            m.put("scope","PREDRAW_EXCHANGE");m.put("formal",false);m.put("independent",false);
            var v=new ArrayList<Object>();for(int i=0;i<CELLS;i++)v.add(groups[i].values(i));
            m.put("groups",v);m.put("missed",skippedWins);m.put("saved",saved);return m;
        }
    }
    static final class Trial {
        private final RankDuelR24 positive=new RankDuelR24(10000,true);
        private final RankDuelR24 negative=new RankDuelR24(10000,true);
        double up,down;
        Trial(){clear();}
        void clear(){positive.clear();negative.clear();up=down=Double.NEGATIVE_INFINITY;}
        void pay(int ref,int candidate,int label,boolean improved){
            positive.pay(ref,candidate,label,true);negative.pay(candidate,ref,label,true);
            // A loss cannot activate a dormant proposal simply by moving
            // an earlier loss out of a window. Apply this in both directions.
            double a=positive.score(true),b=negative.score(true);
            up=improved?a:Math.min(a,up);
            down=improved?Math.min(b,down):b;
        }
    }
    final Trial[] test=new Trial[CELLS];
    final Log audit;
    int ref,alternative,width,shape,backer;
    boolean pending;
    SetExchangeR24(Log log){
        audit=log;for(int i=0;i<CELLS;i++)test[i]=new Trial();
    }
    void clear(){for(Trial q:test)q.clear();pending=false;}
    void discard(){pending=false;}
    // Half the evidence mass on the pooled comparison, a quarter on
    // three edit sizes, a quarter on six size x confidence conditions.
    private static double penalty(int i){return StrictMath.log(i==0?2.:i<4?12.:24.);}
    boolean propose(int base,int proposed,boolean concentrated){
        ref=base;alternative=proposed;
        width=Integer.bitCount(base&~proposed);
        require(Integer.bitCount(base)==3&&Integer.bitCount(proposed)==3&&width>=1&&width<=3);
        shape=4+2*(width-1)+(concentrated?1:0);
        pending=true;backer=-1;
        double support=0.,risk=0.;
        for(int j=0;j<3;j++){
            int i=j==0?0:j==1?width:shape;
            double score=test[i].up-penalty(i);
            risk=Math.max(risk,test[i].down-penalty(i));
            if(score>support){support=score;backer=i;}
        }
        if(support<=risk)backer=-1;
        return backer>=0;
    }
    void settle(int y){
        if(!pending)return;
        pending=false;
        boolean old=(ref&1<<y)!=0,newer=(alternative&1<<y)!=0;
        for(int j=0;j<3;j++){
            int i=j==0?0:j==1?width:shape;
            var r=audit.groups[i];r.paid++;
            if(i==backer)r.backed++;
            if(newer==old)continue;
            if(newer)r.better++;else r.worse++;
            test[i].pay(ref,alternative,y,newer);
        }
        if(backer<0&&newer!=old){if(newer)audit.skippedWins++;else audit.saved++;}
    }
    static void describe(StringBuilder text,Map<String,Object> m,int paid,int changed,int added,int lost){
        check(m.size()==6&&"PREDRAW_EXCHANGE".equals(m.get("scope"))&&Boolean.FALSE.equals(m.get("formal"))
                &&Boolean.FALSE.equals(m.get("independent")));
        var v=list(m.get("groups"),CELLS);
        int[][] totals=new int[CELLS][4];int accepted=0;
        for(int i=0;i<CELLS;i++){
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
        for(int i=1;i<4;i++){
            var row=totals[i];if(row[0]==0)continue;
            text.append("\n拟换 ").append(i).append(" 个号码 · 对照 ").append(row[0])
                .append(" 次，新方案独中 ").append(row[1]).append("，原方案独中 ").append(row[2]);
        }
    }
}
