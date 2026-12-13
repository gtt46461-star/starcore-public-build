package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.GrantR24.*;
import static com.ethk3.novaonepro.strategyv2.ReportResearchConsumptionR343.num;

/** Replays an allocation from the original CPU rows. A well-formed action
 * receipt, an old CPU measure or a process-local plan alone is insufficient. */
final class BudgetAuditR24 {
    static void verifyAction(SQLiteDatabase db,Map<String,Object> row){
        GrantR24 g;
        try(Cursor c=db.rawQuery("SELECT "+COLUMNS+" FROM "+TABLE+" WHERE action=?",
                new String[]{(String)row.get("action_key")})){
            require(c.moveToFirst(),"MISSING_CHANGE");
            g=new GrantR24(c);require(!c.moveToNext(),"AMBIGUOUS_CHANGE");
        }
        require("BUDGET_APPLIED".equals(row.get("kind"))&&g.request!=g.before&&g.run.equals(row.get("run"))&&
                g.view.equals(row.get("view"))&&g.product.equals(row.get("product"))&&
                object(g.token).equals(row.get("object_key"))&&g.request==num(row,"budget")&&
                hash(state(g.before)).equals(row.get("before_hash"))&&state(g.request).equals(row.get("applied"))&&
                g.prepared<=num(row,"applied_at")&&num(row,"applied_at")<=System.currentTimeMillis(),"CHANGED_RECEIPT");
        original(db,g);
    }
    static ResearchActionPolicyR33.Source original(SQLiteDatabase db,GrantR24 g){
        ResearchPoolR27.ResourceBudget b=ResearchPoolR27.reopenResourceR24(db,g.session,g.run);
        ResearchActionPolicyR33.Source s=b.source;
        require(s!=null&&g.product.equals(s.productHash)&&g.view.equals(s.view)&&
                Integer.valueOf(g.request).equals(b.quantums.get(g.task))&&s.availableAt<=g.prepared,"INCORRECT_BUDGET");
        try(Cursor p=db.rawQuery("SELECT "+COLUMNS+" FROM "+TABLE+" WHERE session=? AND task=? AND id<? ORDER BY id DESC LIMIT 1",
                new String[]{g.session,g.task,Long.toString(g.id)})){
            GrantR24 prev=p.moveToFirst()?new GrantR24(p):null;
            require(g.before==(prev==null?DEFAULT:prev.request)&&g.previous.equals(prev==null?"":prev.token),"PREDECESSOR");
        }
        if(g.action!=null){
            String key=hash("R33_ACTION1|"+g.run+'|'+g.view+"|BUDGET_APPLIED|"+object(g.token)+'|'+hash(state(g.request)));
            require(g.action.equals(key),"ACTION_KEY");
            try(Cursor r=db.rawQuery("SELECT action_ordinal FROM r33_research_applied WHERE consume_key=? AND source_run=? AND "+
                    "view_id=? AND object_key=? AND action_kind='BUDGET_APPLIED' AND applied_json=? AND before_hash=? AND after_hash=? "+
                    "AND action_budget=? AND applied_at>=? AND product_hash=? AND input_hash=? AND dataset_hash=? AND source_revision=? "+
                    "AND source_commit=? AND source_abi=? AND role='SELECT' AND latest_label_ordinal=?",
                    new String[]{key,g.run,g.view,object(g.token),state(g.request),hash(state(g.before)),hash(state(g.request)),
                            state(g.request),Long.toString(g.prepared),g.product,s.inputHash,s.dataset,Long.toString(s.revision),
                            s.commit,s.abi,Long.toString(s.throughOrdinal)})){
                require(r.moveToFirst(),"RECEIPT_READBACK");
                s.requireAction(s.dataset,s.revision,s.abi,s.commit,r.getLong(0),g.prepared);
            }
        }
        return s;
    }
}
