package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.nio.ByteBuffer;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardChoiceR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.EpochFilterR24.N;

/** The direct comparison is a receipt, not a second prediction surface.
 * Identity, issue, pre-draw timestamp and the winning row are bound by
 * BoardOriginalR24. Never derive a missing receipt from later training.
 */
final class BoardChoiceProofR24 {
    static final String TABLE="r24_k3_contrast";
    static final int BYTES=8+2*K*N+16*N;
    static final String CREATE="CREATE TABLE IF NOT EXISTS "+TABLE+"("+
            "policy_hash TEXT NOT NULL,target_ordinal INTEGER NOT NULL,binding TEXT NOT NULL,"+
            "receipt BLOB NOT NULL CHECK(typeof(receipt)='blob' AND length(receipt)="+BYTES+"),seal TEXT NOT NULL,"+
            "PRIMARY KEY(policy_hash,target_ordinal),FOREIGN KEY(policy_hash,target_ordinal) REFERENCES "+
            BoardOriginalR24.TABLE+"(policy_hash,target_ordinal))";
    static final String GUARD="CREATE TRIGGER IF NOT EXISTS r24_k3_contrast_preopen BEFORE INSERT ON "+TABLE+
            " WHEN NOT EXISTS(SELECT 1 FROM "+BoardOriginalR24.TABLE+" b JOIN r27_live_frozen f USING(policy_hash,target_ordinal)"+
            " WHERE b.policy_hash=NEW.policy_hash AND b.target_ordinal=NEW.target_ordinal AND b.binding=NEW.binding"+
            " AND b.frozen_at=f.frozen_at AND f.status='FROZEN' AND f.hit=-1 AND f.settled_at=0)"+
            " OR EXISTS(SELECT 1 FROM "+FreezeReturnR24.STAMP+" s WHERE s.policy_hash=NEW.policy_hash AND s.target_ordinal=NEW.target_ordinal)"+
            " OR EXISTS(SELECT 1 FROM "+FreezeReturnR24.RESULT+" v WHERE v.policy_hash=NEW.policy_hash AND v.target_ordinal=NEW.target_ordinal)"+
            " BEGIN SELECT RAISE(ABORT,'R24_K3_ALREADY_OPEN'); END";
    final int trained,late;
    private final int[] masks;
    private final double[] source,gate;
    private BoardChoiceProofR24(int n,int r,int[] m,double[] s,double[] w){
        trained=n;late=r;masks=m;source=s;gate=w;
    }
    static BoardChoiceProofR24 capture(BoardFieldR24.Ticket q,BoardEpochR24 model){
        if(model==null||model.choice==null)return null;
        var c=model.choice;
        if(q.choice==null||q.choice.issued!=q.issued||c.ledger.received!=model.filter.received)
            throw new IllegalStateException("R24_K3_STALE");
        int id=BoardEpochR24.OFFSET;
        return new BoardChoiceProofR24(c.ledger.received,c.ledger.reordered,q.choice.masks.clone(),
                Arrays.copyOfRange(q.hidden,id,id+N),c.credit.clone());
    }
    int before(int row){return masks[OFF+row];}
    byte[] bytes(){
        var buf=ByteBuffer.allocate(BYTES);
        buf.putInt(trained);buf.putInt(late);
        for(int x:masks)buf.putShort((short)x);
        for(double x:source)buf.putDouble(x);
        for(double x:gate)buf.putDouble(x);
        return buf.array();
    }
    static BoardChoiceProofR24 decode(byte[] packed,BoardFieldR24.Frame f){
        if(packed==null||packed.length!=BYTES||f==null)return null;
        var b=ByteBuffer.wrap(packed);
        int count=b.getInt(),late=b.getInt();
        if(count<0||count>f.settled||late<0||late>count)return null;
        int[] masks=new int[N*K];double[] a=new double[N],w=new double[N];
        for(int j=0;j<masks.length;j++){
            int x=masks[j]=b.getShort()&65535;
            if(x>1023||Integer.bitCount(x)!=3)return null;
        }
        for(double[] v:new double[][]{a,w}){
            double sum=0.;
            for(int j=0;j<N;j++){
                double x=v[j]=b.getDouble();
                if(!(x>=0.&&x<=1.))return null;
                sum+=x;
            }
            if(Math.abs(sum-1.)>1.e-9)return null;
        }
        if(count==0&&w[REF]!=1.)return null;
        if(w[REF]==1.)for(int i=0;i<K;i++)if(masks[OFF+i]!=f.masks[i])return null;
        return new BoardChoiceProofR24(count,late,masks,a,w);
    }
    private static String hash(String binding,byte[] packed){
        return FreezeReturnR24.hash("R24_PAIRED_TRIPLES_1",ABI,binding,StatsR27.sha256(packed));
    }
    void append(ResearchWriteQueueR27.Batch q,BoardFieldR24.Frame f,String id,long target,String binding){
        var packed=bytes();
        if(decode(packed,f)==null)throw new IllegalArgumentException("R24_K3_BAD_FRAME");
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
    static BoardChoiceProofR24 read(Cursor c,BoardFieldR24.Frame f){
        if(c.getColumnCount()!=28||c.isNull(26)||c.isNull(27))return null;
        var packed=c.getBlob(26);
        if(packed==null||packed.length!=BYTES||!hash(c.getString(20),packed).equals(c.getString(27)))return null;
        return decode(packed,f);
    }
    static String members(int mask){
        StringBuilder line=new StringBuilder();
        for(int i=0;i<K;i++)if((mask&(1<<i))!=0){
            if(line.length()>0)line.append(' ');
            line.append(i+1);
        }
        return line.toString();
    }
    String selected(int row,int actual,int mask){
        String before=members(before(row)),after=members(mask);
        String result=(before(row)==mask?"三号码未改动 · "+after:"原组合 "+before+"  →  "+after);
        if(actual==0)return result;
        return result+"\n"+outcome(row,actual,mask);
    }
    private String outcome(int i,int actual,int mask){
        int delta=diff(mask,before(i),actual);
        return delta>0?"改后才中":delta<0?"改后失去命中":((mask>>>(actual-1))&1)==1?"均命中":"均未中";
    }
    private static String pct(double x){
        return x==0.?"0%":x<.0005?"<0.05%":String.format(Locale.ROOT,"%.1f%%",100.*x);
    }
    static final String[] NAMES={"10 期","100 期","1,000 期","4,096 期","跨期迁移","片段检索","均匀基准"};
    String detail(int site,int[] finalMasks,int[] result){
        var out=new StringBuilder("整期分配已学 ").append(trained)
                .append(" 期 · 越过待结期先到 ").append(late).append(" 次");
        out.append("\n第 ").append(site+1).append(" 位 · 各路候选与最终权重");
        for(int h=0;h<N;h++){
            double fraction=source[h]*gate[REF]+(h==REF?0.:gate[h]);
            out.append("\n").append(NAMES[h]).append("  ").append(pct(fraction));
            if(h!=REF)out.append("   ").append(members(masks[h*K+site]));
        }
        out.append("\n原分配保留 ").append(pct(gate[REF])).append(" · 其余由成组反馈重新分配");
        out.append("\n\n位置    原组合 → 最终组合");
        for(int i=0;i<K;i++){
            out.append("\n").append(i==site?"原选 ":"第 ").append(i+1).append(" 位    ")
                    .append(members(before(i)));
            if(before(i)!=finalMasks[i])out.append(" → ").append(members(finalMasks[i]));
            else out.append("  未变");
            if(result!=null)out.append(" · ").append(outcome(i,result[i],finalMasks[i]));
        }
        return out.append("\n仅比较同一位置的组合。未选位置和跳过期不计出手。").toString();
    }
}
