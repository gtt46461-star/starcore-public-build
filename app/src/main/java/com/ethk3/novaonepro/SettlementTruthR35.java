package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.Collections;

/** Verify both physical sources. The CP12 union deliberately hides a retained
 * duplicate while the hot row exists and is insufficient evidence by itself. */
final class SettlementTruthR35 {
    static final String MISSING="R344_DRAW_SOURCE_MISSING",CONFLICT="R344_DRAW_SOURCE_HASH_CONFLICT";
    final Models.Draw draw;
    final String hash,input;
    final long first;
    private SettlementTruthR35(DrawDependencyInputCP12.OriginalR24 row){
        draw=row.draw();hash=DrawHashR36.sha256V2(draw);first=row.seen;input=row.hash;
    }
    private static SettlementTaskStoreR36.MissingSettlementInput fail(String reason){
        return new SettlementTaskStoreR36.MissingSettlementInput(reason);
    }
    static SettlementTruthR35 read(SQLiteDatabase db,String issue){
        var row=DrawDependencyInputCP12.originalsR24(db,Collections.singleton(issue)).get(issue);
        if(row==null){
            try(Cursor c=db.rawQuery("SELECT 1 FROM "+DrawDependencyInputCP12.SOURCE+" WHERE issue=? LIMIT 1",
                    new String[]{issue})){
                throw fail(c.moveToFirst()?CONFLICT:MISSING);
            }
        }
        SettlementTruthR35 truth=new SettlementTruthR35(row);
        try(Cursor c=db.rawQuery("SELECT status,canonical_draw_hash,conflict_count FROM main."
                +DbHelper.TABLE_R811_DRAW_CANONICAL+" WHERE target_issue=?",new String[]{issue})){
            if(!c.moveToFirst())throw fail(MISSING);
            if(!"CONFIRMED_CANONICAL_DRAW".equals(c.getString(0))
                    ||!DrawHashR36.matchesPersisted(c.getString(1),1,truth.draw)
                    ||c.getType(2)!=Cursor.FIELD_TYPE_INTEGER||c.getLong(2)!=0L||c.moveToNext())throw fail(CONFLICT);
        }
        return truth;
    }
    static SettlementTruthR35 require(SQLiteDatabase db,Models.Draw offered,String hash){
        if(offered==null||!offered.isValid())throw fail(CONFLICT);
        SettlementTruthR35 truth=read(db,offered.issue);
        if(!truth.hash.equals(hash)||offered.openTime!=truth.draw.openTime
                ||!java.util.Arrays.equals(offered.numbers,truth.draw.numbers))throw fail(CONFLICT);
        return truth;
    }
    String result(){
        StringBuilder s=new StringBuilder();
        for(int n:draw.numbers){if(s.length()>0)s.append('-');s.append(n);}
        return s.toString();
    }
}
