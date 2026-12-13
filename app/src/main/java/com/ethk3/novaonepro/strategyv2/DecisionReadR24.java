package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.V51Repository;
import java.util.*;

/** The authorization ledger and the result ledger are read independently of the historical weight. */
final class DecisionReadR24 {
    private static final String JOIN=" FROM "+V51Repository.SELECTED+" s JOIN "+V51Repository.AUTH+
            " a ON a.decision_id=s.decision_id AND a.target_issue=s.target_issue AND s.game_code=a.game_code "+
            "AND s.authorization_hash=a.authorization_hash AND s.bundle_hash=a.bundle_hash AND s.contract_hash=a.contract_hash "+
            "WHERE s.game_code=? AND length(a.authorization_hash)=64 ";
    private static final String COLUMNS="SELECT s.target_issue,s.decision_id,s.authorization_hash,s.decision_action,s.reject_code";
    private DecisionReadR24(){}
    static String annotate(SQLiteDatabase db,Set<String> keys,List<Object> points){
        String latest="授权记录为空，当前出手权限未知。";
        Map<String,String> choices=new HashMap<>();
        String authError=null,settleError=null;
        ArrayList<String> issues=new ArrayList<>(keys);
        try(Cursor recent=db.rawQuery(COLUMNS+JOIN+" ORDER BY s.target_issue DESC,a.created_at DESC LIMIT 1",
                new String[]{V51Repository.GAME_CODE})){
            if(recent.moveToFirst()){
                latest="最近已登记授权与决策 "+describe(recent)+"。后续期次仍须单独授权。";
            }
            if(!keys.isEmpty()){
                List<String> args=new ArrayList<>(issues);args.add(0,V51Repository.GAME_CODE);
                try(Cursor selected=db.rawQuery(COLUMNS+JOIN+" AND s.target_issue IN("+
                        String.join(",",Collections.nCopies(keys.size(),"?"))+")",args.toArray(new String[0]))){
                    while(selected.moveToNext()){
                        String key=selected.getString(0);
                        if(choices.put(key,describe(selected))!=null)choices.put(key,"同一期多个授权，身份未核实");
                    }
                }
            }
        }catch(RuntimeException e){
            authError=ChartFactsR24.failure(e);latest="授权、正式决策未核实 · "+authError;choices.clear();
        }
        Map<String,Map<String,Object>> outcomes=new HashMap<>();
        try{
            for(int i=0;i<issues.size();i+=60){
                Set<String> slice=new LinkedHashSet<>(issues.subList(i,Math.min(issues.size(),i+60)));
                outcomes.putAll(com.ethk3.novaonepro.FormulaAccountsR24.originalResults(db,slice));
            }
        }catch(RuntimeException e){settleError=ChartFactsR24.failure(e);outcomes.clear();}
        int settled=0,awaiting=0;
        for(Object raw:points){
            @SuppressWarnings("unchecked") Map<String,Object> p=(Map<String,Object>)raw;
            String key=(String)p.get("label");
            String auth=choices.getOrDefault(key,authError==null?"无同键授权":authError);
            Map<String,Object> receipt=outcomes.get(key);
            String result=settleError!=null?settleError:"未查到同键正式出手回执";
            if(receipt!=null&&Objects.equals(p.get("policyKey"),receipt.get("policy"))){
                String state=String.valueOf(receipt.get("state"));
                result=state+" · 交易 "+receipt.get("tradeId")+"\n证书 "+receipt.get("certificateHash")
                        +"\n冻结 "+receipt.get("predictionProof")+"\n原始动作 "+receipt.get("actionHash");
                if("SETTLED_EXACT".equals(state)){
                    settled++;
                    result+="\n结算 "+receipt.get("settlementHash")+" · 命中 "+receipt.get("hit")+
                            " · 盈亏 "+(receipt.get("pnl")==null?"待核实":receipt.get("pnl"));
                }else if("BET_AWAITING_SETTLEMENT".equals(state))awaiting++;
            }
            p.put("details",p.get("details")+"\n授权与决策 "+auth+"\n正式结算 "+result);
        }
        return latest+"\n同键正式结算 "+(settleError!=null||keys.isEmpty()?"未核实":
                "已核 "+settled+" 条，待结 "+awaiting+" 条")+"。只显示原件对应关系。";
    }
    private static String describe(Cursor row){
        return row.getString(0)+"  "+row.getString(3)+"  "+row.getString(4)+
                "\n决策号 "+row.getString(1)+"\n授权摘要 "+row.getString(2);
    }
}
