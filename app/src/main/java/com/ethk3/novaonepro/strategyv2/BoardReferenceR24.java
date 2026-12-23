package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

/** Optional research evidence, sealed in the same transaction as the
 * actionable board. Never consulted by the decision or settlement path.
 * Do not reconstruct the losing choice after an opening or retrofit it
 * onto old records. Its omission cannot create, cancel or move an action.
 */
final class BoardReferenceR24 {
    static final int ROLE=1,SIGNAL=2,ORDER=3,READOUT=4;
    static final String TABLE="r24_board_reference";
    static final String CREATE="CREATE TABLE IF NOT EXISTS "+TABLE+"("+
            "policy_hash TEXT NOT NULL,target_ordinal INTEGER NOT NULL,binding TEXT NOT NULL,"+
            "kind INTEGER NOT NULL CHECK(kind BETWEEN 1 AND 4),prior INTEGER NOT NULL CHECK(prior BETWEEN 1 AND 10),"+
            "admissible INTEGER NOT NULL CHECK(admissible BETWEEN 0 AND 1023),"+
            "baseline INTEGER NOT NULL CHECK(baseline IN (0,1)),seal TEXT NOT NULL,"+
            "PRIMARY KEY(policy_hash,target_ordinal),FOREIGN KEY(policy_hash,target_ordinal) REFERENCES "+
            BoardOriginalR24.TABLE+"(policy_hash,target_ordinal))";
    static final String GUARD="CREATE TRIGGER IF NOT EXISTS r24_board_reference_preopen BEFORE INSERT ON "+TABLE+
            " WHEN NOT EXISTS(SELECT 1 FROM "+BoardOriginalR24.TABLE+" b JOIN r27_live_frozen f USING(policy_hash,target_ordinal)"+
            " WHERE b.policy_hash=NEW.policy_hash AND b.target_ordinal=NEW.target_ordinal AND b.binding=NEW.binding"+
            " AND b.frozen_at=f.frozen_at AND f.status='FROZEN' AND f.hit=-1 AND f.settled_at=0)"+
            " BEGIN SELECT RAISE(ABORT,'R24_REFERENCE_ALREADY_OPEN'); END";
    final int kind,prior,admissible,baseline;
    BoardReferenceR24(int type,int site,int set,int origin){
        kind=type;prior=site;admissible=set;baseline=origin;
    }
    static BoardReferenceR24 capture(BoardFieldR24.Ticket q){
        if(q.signal!=null){
            var s=q.signal;
            return new BoardReferenceR24(SIGNAL,1+s.anchor,s.eligible,s.reference?1:0);
        }
        int site=-1,law=0;
        if(q.ballot!=null){site=q.ballot.pick[BoardRoutingR24.ANCHOR];law=ROLE;}
        else if(q.duel!=null){site=q.duel.nativePick;law=READOUT;}
        else if(q.order!=null){site=q.order.before;law=ORDER;}
        return site>=0?new BoardReferenceR24(law,site+1,0,0):null;
    }
    boolean valid(int chosen){
        if(kind<ROLE||kind>READOUT||prior<1||prior>10||chosen<1||chosen>10||
                admissible<0||admissible>1023||baseline<0||baseline>1)return false;
        if(kind!=SIGNAL)return admissible==0&&baseline==0;
        if(admissible==0)return prior==chosen;
        return baseline==1&&((admissible>>>(prior-1))&1)==1&&((admissible>>>(chosen-1))&1)==1;
    }
    String seal(String owner){
        return FreezeReturnR24.hash("R24_PREOPEN_REFERENCE_1",owner,kind,prior,admissible,baseline);
    }
    void append(ResearchWriteQueueR27.Batch q,String id,long t,String binding,int chosen){
        if(!valid(chosen))throw new IllegalArgumentException("R24_BOARD_REFERENCE");
        q.add("INSERT INTO "+TABLE+" SELECT policy_hash,target_ordinal,binding,?,?,?,?,? FROM "+
                BoardOriginalR24.TABLE+" WHERE changes()=1 AND policy_hash=? AND target_ordinal=? AND binding=?",
                kind,prior,admissible,baseline,seal(binding),id,t,binding);
    }
    static String withReference(SQLiteDatabase db,String select){
        if(!RankedResultR24.has(db,TABLE))return select;
        return select.replace("b.binding FROM ","b.binding,r.kind,r.prior,r.admissible,r.baseline,r.seal FROM ")
                .replace("WHERE f.policy_hash=?","LEFT JOIN "+TABLE+" r ON r.policy_hash=b.policy_hash AND "+
                        "r.target_ordinal=b.target_ordinal AND r.binding=b.binding WHERE f.policy_hash=?");
    }
    static BoardReferenceR24 read(Cursor c,int chosen){
        if((c.getColumnCount()!=26&&c.getColumnCount()!=28)||!RankedResultR24.exact(c,21,24)||c.isNull(25))return null;
        for(int k=21;k<=24;k++)if(c.getLong(k)!=c.getInt(k))return null;
        var r=new BoardReferenceR24(c.getInt(21),c.getInt(22),c.getInt(23),c.getInt(24));
        return r.valid(chosen)&&r.seal(c.getString(20)).equals(c.getString(25))?r:null;
    }
}
