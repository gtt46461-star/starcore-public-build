package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.*;
import com.ethk3.novaonepro.strategyv2.OriginalResearchR24;
import java.util.*;

/** Side-by-side readout for R09. A written prescription, a proved
 * program and a measured parent/child effect are independent events. */
final class ExpertProgressR24 {
    private ExpertProgressR24(){}
    static String load(SQLiteDatabase db,CancellationSignal stop,Handler ui){
        try{
            return ChartPageReadR34.read(stop,ui,2400,item->{
                try{return FormulaReadR24.snapshot(db,item,()->original(db,item));}
                catch(OriginalResearchR24.Changed changed){
                    item.throwIfCanceled();return FormulaReadR24.snapshot(db,item,()->original(db,item));
                }
            });
        }catch(OperationCanceledException e){
            stop.throwIfCanceled();
            return "原始处方读取超时，请点本组重读。";
        }catch(OriginalResearchR24.Changed changed){
            return "处方正在更新，请点本组重读。";
        }catch(RuntimeException e){
            return "原始处方暂不可核对 · "+e.getClass().getSimpleName();
        }
    }
    static String original(SQLiteDatabase db,CancellationSignal stop){
        if(stop!=null)stop.throwIfCanceled();
        var page=new OriginalResearchR24.Reader(db,"R09","",8).read(0);
        if(stop!=null)stop.throwIfCanceled();
        Object raw=page.get("sourceRecords");
        if(!(raw instanceof List))throw new IllegalStateException("R24_PRESCRIPTIONS");
        var records=(List<?>)raw;
        int pair=0,scored=0,waiting=0,historic=0,noCode=0,board=0;
        int pending=0,declined=0,multi=0,starts=0;
        String first="";
        for(Object v:records){
            Map<?,?> record=(Map<?,?>)v;
            String state=(String)record.get("audit");
            if("ORIGINAL_PAIR".equals(state)){
                pair++;if(record.get("jointLossR24")!=null)board++;
            }
            else if("HISTORICAL_PAIR_WITHOUT_GATE_PROOF".equals(state))historic++;
            else if("NO_PROGRAM".equals(state))noCode++;
            else if("VERIFIED_DRAFT_WITHOUT_PAIR".equals(state)&&record.get("jointSeedR24") instanceof Map){
                starts++;
                if(first.isEmpty()){
                    Map<?,?> proof=(Map<?,?>)record.get("jointSeedR24");
                    var a=(List<?>)proof.get("early");var b=(List<?>)proof.get("late");
                    first="\n"+record.get("expert")+" 初创 · 基础路径训练，前段 "+a.get(0)+" 期，后段 "+b.get(0)+
                            " 期\n信号 "+a.get(1)+" / "+b.get(1)+" 次 · 信号覆盖 "+
                            Integer.bitCount(((Number)a.get(4)).intValue())+" / "+
                            Integer.bitCount(((Number)b.get(4)).intValue())+" 位。无父项增益。";
                }
            }
            else{
                waiting++;
                if("NOT_BORN".equals(state)||"REJECTED".equals(state))declined++;
                if("PENDING_OR_MISSING_GATE".equals(state)||"WAITING_LINEAGE".equals(state))pending++;
                if("VERIFIED_FUSION_REQUIRES_JOINT_STUDY".equals(state))multi++;
            }
            if("DEVELOPMENT_SCORE_RECORDED".equals(record.get("training")))scored++;
        }
        if(records.isEmpty())return "原始处方表已读取，尚无提案。等待创造与进化任务提交。";
        return "原始处方共 "+page.get("totalRows")+" 份 · 最近 "+records.size()+" 份\n"+
                "可核对配对 "+pair+" · 旧配对缺证 "+historic+" · 无程序 "+noCode+" · 其余 "+waiting+
                (starts>0?"\n十位初创 "+starts+" 份"+first:"")+
                (board>0?"\n其中整盘配对 "+board+" 份 · 每期同位置十行对照，合计按一期计":"")+
                (pending+declined+multi>0?"\n其余含待核对 "+pending+" · 未通过 "+declined+" · 多父项 "+multi:"")+
                "\n其中有历史筛选评分 "+scored+" 份。独立读取原表，不计作已证实的增益。";
    }
}
