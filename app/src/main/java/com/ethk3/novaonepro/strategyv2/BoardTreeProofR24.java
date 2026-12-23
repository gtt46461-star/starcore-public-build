package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.nio.ByteBuffer;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardMotionTreeR24.*;

/**
 * Optional pre-draw explanation for a direct motion policy. Bind the
 * unmodified 10 by 10 surface and the effective correction to the original
 * frozen action. A missing or inconsistent explanation cannot manufacture
 * an action, a settlement, a reference result or a model update.
 */
final class BoardTreeProofR24 {
    static final String TABLE="r24_tree_origin";
    static final int BYTES=12*4+6*8+16*CELL;
    static final String CREATE="CREATE TABLE IF NOT EXISTS "+TABLE+"("+
            "policy_hash TEXT NOT NULL,target_ordinal INTEGER NOT NULL,binding TEXT NOT NULL,"+
            "receipt BLOB NOT NULL CHECK(typeof(receipt)='blob' AND length(receipt)="+BYTES+"),seal TEXT NOT NULL,"+
            "PRIMARY KEY(policy_hash,target_ordinal),FOREIGN KEY(policy_hash,target_ordinal) REFERENCES "+
            BoardOriginalR24.TABLE+"(policy_hash,target_ordinal))";
    static final String GUARD="CREATE TRIGGER IF NOT EXISTS r24_tree_origin_preopen BEFORE INSERT ON "+TABLE+
            " WHEN NOT EXISTS(SELECT 1 FROM "+BoardOriginalR24.TABLE+" b JOIN r27_live_frozen f USING(policy_hash,target_ordinal)"+
            " WHERE b.policy_hash=NEW.policy_hash AND b.target_ordinal=NEW.target_ordinal AND b.binding=NEW.binding"+
            " AND b.frozen_at=f.frozen_at AND f.status='FROZEN' AND f.hit=-1 AND f.settled_at=0)"+
            " OR EXISTS(SELECT 1 FROM "+FreezeReturnR24.STAMP+" s WHERE s.policy_hash=NEW.policy_hash AND s.target_ordinal=NEW.target_ordinal)"+
            " OR EXISTS(SELECT 1 FROM "+FreezeReturnR24.RESULT+" v WHERE v.policy_hash=NEW.policy_hash AND v.target_ordinal=NEW.target_ordinal)"+
            " BEGIN SELECT RAISE(ABORT,'R24_TREE_ALREADY_OPEN'); END";
    final int issued,settled,judged,passed,node,depth,feature,side;
    private final int[] support;
    private final double[] weights,prior,correction;
    final double threshold,observed;
    private BoardTreeProofR24(int sent,int graded,int tested,int accepted,int route,int level,int selected,int direction,
                              int[] sizes,double cut,double value,double[] mix,double[] base,double[] adjustment){
        issued=sent;settled=graded;judged=tested;passed=accepted;node=route;depth=level;feature=selected;side=direction;
        support=sizes;threshold=cut;observed=value;weights=mix;prior=base;correction=adjustment;
    }
    static BoardTreeProofR24 capture(Ticket q,Stream s){
        var a=s.motion;var v=q.tree;
        if(a==null||v==null||q.issued!=v.issued||v.node<0)return null;
        int leaf=0,parent=-1,side=-1;
        while(a.nodes.get(leaf).first>=0){
            parent=leaf;
            var p=a.nodes.get(leaf);
            side=BoardInteractionR24.branch(v.x,p.feature,p.cut,p.secondCut);
            if(side<0)return null;
            leaf=p.first+side;
        }
        if(leaf!=v.node)throw new IllegalStateException("R24_TREE_SEAL_PATH");
        var test=parent<0?null:a.nodes.get(parent);
        int[] support=new int[4];
        for(int h=0;h<4;h++)support[h]=s.journey.history.windows[h].count-1;
        var weights=v.forecast?v.used.clone():new double[4];
        double[] prior=new double[CELL],add=new double[CELL];
        for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            int k=i*K+j,r=address(q,i,j);
            prior[k]=v.forecast?v.base[r]:s.p[k];
            if(v.forecast)for(int h=0;h<4;h++)add[k]+=weights[h]*v.candidate[h*CELL+r];
        }
        // The legacy receipt has two doubles. Scalar rules preserve their
        // byte layout. Pair rules bind both signed margins at issuance.
        int feature=test==null?-1:test.feature;
        double left=0.,right=0.;
        if(feature>=FEATURES){
            left=v.x[BoardInteractionR24.first(feature)]-test.cut;
            right=v.x[BoardInteractionR24.second(feature)]-test.secondCut;
        }else if(test!=null){left=test.cut;right=v.x[feature];}
        return new BoardTreeProofR24(a.issued,a.settled,a.judged,a.passed,leaf,a.nodes.get(leaf).depth,
                feature,side,support,left,right,
                weights,prior,add);
    }
    byte[] bytes(){
        var b=ByteBuffer.allocate(BYTES);
        b.putInt(issued).putInt(settled).putInt(judged).putInt(passed);
        b.putInt(node).putInt(depth).putInt(feature).putInt(side);
        for(int n:support)b.putInt(n);
        b.putDouble(threshold).putDouble(observed);
        for(var x:new double[][]{weights,prior,correction})for(double v:x)b.putDouble(v);
        if(b.hasRemaining())throw new IllegalStateException("R24_TREE_SIZE");
        return b.array();
    }
    static BoardTreeProofR24 decode(byte[] data,Frame f){
        if(data==null||data.length!=BYTES||f==null)return null;
        var b=ByteBuffer.wrap(data);
        int issued=b.getInt(),settled=b.getInt(),judged=b.getInt(),passed=b.getInt();
        int node=b.getInt(),depth=b.getInt(),feature=b.getInt(),side=b.getInt();
        if(issued<1||issued>f.index+1||settled<0||settled>f.settled||settled>=issued||
                judged<0||judged>settled/MIN||passed<0||passed>judged||
                depth<0||depth>passed||node<depth||node>2*passed||
                (node==0)!=(passed==0)||(depth==0)!=(passed==0))return null;
        int[] sizes=new int[4];double[] w=new double[4];
        for(int h=0;h<4;h++){
            int n=sizes[h]=b.getInt();
            if(n<0||n>=SPANS[h]||h>0&&n<sizes[h-1]||n>=f.index)return null;
        }
        double cut=b.getDouble(),value=b.getDouble();
        if(!Double.isFinite(cut)||!Double.isFinite(value))return null;
        if(depth==0){
            if(feature!=-1||side!=-1||cut!=0.||value!=0.)return null;
        }else{
            if(feature<0||feature>=BoardInteractionR24.LIMIT||side!=((node-1)&1))return null;
            if(feature>=FEATURES){
                int i=BoardInteractionR24.first(feature),j=BoardInteractionR24.second(feature);
                if(side!=BoardInteractionR24.group(BoardInteractionR24.quadrant(cut,value))
                        ||i>=8&&sizes[(i-8)/4]==0||j>=8&&sizes[(j-8)/4]==0)return null;
            }else if(side!=(value<=cut?0:1)||feature>=8&&sizes[(feature-8)/4]==0)return null;
        }
        double total=0.;
        for(int h=0;h<4;h++){
            double v=w[h]=b.getDouble();
            if(!(v>=0.&&v<=f.mixture[h]+1.e-12))return null;
            total+=v;
        }
        if(total>1.+1.e-12||passed==0&&total!=0.)return null;
        double[] base=new double[CELL],adjustment=new double[CELL];
        for(int i=0;i<CELL;i++)base[i]=b.getDouble();
        for(int i=0;i<CELL;i++)adjustment[i]=b.getDouble();
        for(int i=0;i<K;i++){
            double p=0.,q=0.,column=0.;
            for(int j=0;j<K;j++){
                int k=i*K+j;
                double a=base[k],c=adjustment[k];
                if(!(a>=0.&&a<=1.&&c>=0.&&c<=total+1.e-12&&
                        Math.abs((1.-Math.min(total,1.))*a+c-f.values[k])<1.e-12))return null;
                p+=a;q+=c;column+=adjustment[j*K+i];
            }
            if(Math.abs(p-1.)>1.e-9||Math.abs(q-total)>1.e-9||Math.abs(column-total)>1.e-9)return null;
        }
        return new BoardTreeProofR24(issued,settled,judged,passed,node,depth,feature,side,sizes,cut,value,w,base,adjustment);
    }
    private static String hash(String binding,byte[] packed){
        String abi=ByteBuffer.wrap(packed).getInt(6*Integer.BYTES)>=FEATURES?BoardInteractionR24.ABI:ABI;
        return FreezeReturnR24.hash("R24_TREE_EXPLAIN_1",abi,binding,StatsR27.sha256(packed));
    }
    void append(ResearchWriteQueueR27.Batch q,BoardFieldR24.Frame f,String id,long target,String binding){
        var packed=bytes();
        if(decode(packed,f)==null)throw new IllegalArgumentException("R24_TREE_BAD_FRAME");
        q.add("INSERT INTO "+TABLE+" SELECT policy_hash,target_ordinal,binding,?,? FROM "+
                BoardOriginalR24.TABLE+" WHERE changes()=1 AND policy_hash=? AND target_ordinal=? AND binding=?",
                packed,hash(binding,packed),id,target,binding);
    }
    // Extend the bounded page, never a query per position or per draw.
    static String join(SQLiteDatabase db,String base,boolean needed){
        if(!needed||!RankedResultR24.has(db,TABLE))return base;
        String fields=",CASE WHEN typeof(k.receipt)='blob' AND length(k.receipt)="+BYTES+
                " THEN k.receipt END,CASE WHEN length(k.seal)=64 THEN k.seal END FROM ";
        return base.replace("b.binding FROM ","b.binding,NULL,NULL,NULL,NULL,NULL"+fields)
                .replace("r.seal FROM ","r.seal"+fields)
                .replace("WHERE f.policy_hash=?","LEFT JOIN "+TABLE+" k ON k.policy_hash=b.policy_hash AND "+
                        "k.target_ordinal=b.target_ordinal AND k.binding=b.binding WHERE f.policy_hash=?");
    }
    static BoardTreeProofR24 read(Cursor c,BoardFieldR24.Frame f){
        if(c.getColumnCount()!=28||c.isNull(26)||c.isNull(27))return null;
        var packed=c.getBlob(26);
        if(packed==null||packed.length!=BYTES||!hash(c.getString(20),packed).equals(c.getString(27)))return null;
        return decode(packed,f);
    }
    String headline(int pos,int[] masks){
        int changes=0;
        for(int i=0;i<K;i++)if(top(prior,i*K)!=masks[i])changes++;
        double total=0.;for(double w:weights)total+=w;
        String text=String.format(Locale.ROOT,"条件树 · 已结 %d 期 · 通过 %d/%d 个条件 · 参与 %.1f%%",
                settled,passed,judged,100.*total);
        if(depth==0)return text+"\n尚未确认分支，沿用整盘基础预测。";
        if(total==0.)return text+"\n本期进入第 "+depth+" 层，暂未采用该分支修正。";
        int old=top(prior,(pos-1)*K);
        String selected=old==masks[pos-1]?"本位三码不变":"本位修正前 "+BoardChoiceProofR24.members(old);
        return text+"\n共 "+changes+" 个位置改变三码 · "+selected;
    }
    String path(){
        StringBuilder text=new StringBuilder();
        if(depth>0&&feature>=FEATURES)
            text.append(String.format(Locale.ROOT,"第 %d 层 · %s\n两项相对分界值 %+.4f、%+.4f · %s\n",
                    depth,cue(feature),threshold,observed,side==0?"在同一侧":"分列两侧"));
        else if(depth>0)text.append(String.format(Locale.ROOT,"第 %d 层 · %s  %.3f %s %.3f\n",depth,cue(feature),
                observed,side==0?"≤":">",threshold));
        text.append("整盘迁移 · 以三期开奖为一组，扣除本次查询组");
        for(int h=0;h<4;h++)text.append(String.format(Locale.ROOT,
                "\n%d 期内 %d 组 · 分支权重 %.2f%%",SPANS[h],support[h],100.*weights[h]));
        return text.toString();
    }
    String row(int index,int mask){
        int before=top(prior,index*K);
        return before==mask?"":"\n分支修正前  "+BoardChoiceProofR24.members(before);
    }
}
