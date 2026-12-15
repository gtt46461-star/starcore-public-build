package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DbStore;
import static org.junit.Assert.*;

/** Exercise the same production discovery bookmark before and after a stale claim. */
public final class TransferProposalR24 {
    private TransferProposalR24(){}
    public static String probe(SQLiteDatabase db,long now,boolean rollback){
        var p=RuleSearchR24.prepare(db,now);
        assertNotNull(p);
        assertNotNull(p.hint);
        assertEquals(p.hint.family,p.design.family);
        db.beginTransaction();
        try{
            assertEquals("OPERATOR_READY",RuleSearchR24.commit(db,p,now));
            assertEquals("STALE_SELECTION",RuleSearchR24.commit(db,p,now));
            if(!rollback)db.setTransactionSuccessful();
        } finally{db.endTransaction();}
        return p.program.id;
    }
    public static String afterClaim(DbStore store){
        var db=store.readable();
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R24_RULE_MIGRATION",w->{
            if(!RuleSearchR24.installed(w))RuleStreamR24.install(w);
            return 0;
        });
        var p=RuleSearchR24.prepare(db,System.currentTimeMillis());
        if(p==null||p.hint==null)return "PENDING_EXISTING_CLAIM";
        String result=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R24_PROPOSAL",w->
                RuleSearchR24.commit(w,p,System.currentTimeMillis()));
        return p.design.family+"|"+result+"|"+(p.design.mechanism.equals(p.withoutSignal)?"SAME":"CHANGED");
    }
}
