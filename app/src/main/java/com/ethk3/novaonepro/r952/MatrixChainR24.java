package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** Immutable R952 source, independent of both CP12 checkpoints and SU2.
 * A prediction carries the payload, while feedback carries the composite key. */
public final class MatrixChainR24 {
    private MatrixChainR24(){}
    private static final java.util.regex.Pattern SHA=java.util.regex.Pattern.compile("[a-f0-9]{64}");
    private static void require(boolean ok,String reason){
        if(!ok)throw new IllegalStateException("R24_MATRIX_CHAIN_"+reason);
    }
    private static String digest(String value){
        require(value!=null&&SHA.matcher(value).matches(),"MISSING_HASH");return value;
    }
    static String snapshot(String target,String feature,String payload){
        require(TargetIssueResolver.isValid(target),"TARGET");
        return sha256("MATRIX1|"+target+'|'+digest(feature)+'|'+digest(payload));
    }
    private static final String SQL="SELECT p.target_issue,p.candidate_id,p.snapshot_hash,p.captured_at,"
            +"p.position,p.prediction_mask,p.input_hash,CASE WHEN length(p.frozen_features)<=65536 THEN p.frozen_features END,"
            +"p.settled,p.actual_number,p.hit,p.label_hash,p.settlement_hash,p.proof_error,"
            +"m.snapshot_hash,m.payload_hash,m.feature_hash,m.state,m.created_at,f.snapshot_hash,f.settlement_hash,"
            +"f.actual_numbers,f.label_hash,f.effective_from_issue,f.feedback_hash,f.frozen_at,f.completed_at,"
            +"s.settlement_hash,s.completed_at,s.status,d.open_time,d.dirty,d.first_seen_at,"
            +"d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10,"
            +"o.delivery_hash,o.label_hash,o.settlement_hash,o.model_input_hash,o.state,"
            +"s.draw_hash,d.draw_hash_v2,p.structure_hash,p.model_hash,r.world_output_hash,r.receipt_hash,r.created_at,"
            +"(SELECT COUNT(*) FROM r952_research_outbox x WHERE x.candidate_id=p.candidate_id AND x.target_issue=p.target_issue) "
            +"FROM r952_candidate_predraw p LEFT JOIN r952_matrix_snapshot m ON m.target_issue=p.target_issue "
            +"LEFT JOIN r952_matrix_feedback f ON f.target_issue=p.target_issue "
            +"LEFT JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" s ON s.target_issue=p.target_issue "
            +"LEFT JOIN "+DrawDependencyInputCP12.SOURCE+" d ON d.issue=p.target_issue "
            +"LEFT JOIN r974_computation_receipt r ON r.target_issue=p.target_issue AND r.candidate_id=p.candidate_id "
            +"AND r.ast_hash=p.structure_hash AND r.model_hash=p.model_hash AND r.predraw_input_hash=p.input_hash "
            +"AND r.features=p.frozen_features AND r.prediction_mask=p.prediction_mask "
            +"LEFT JOIN r952_research_outbox o ON o.target_issue=p.target_issue AND o.candidate_id=p.candidate_id "
            +"WHERE p.evidence_role=?";
    private static final class Row {
        final String target,candidate,matrix,payload;
        final long captured,created;
        final int position,mask;
        Row(Cursor c){
            target=c.getString(0);candidate=c.getString(1);captured=c.getLong(3);
            position=c.getInt(4);mask=c.getInt(5);created=c.getLong(18);
            payload=digest(c.getString(2));
            require(payload.equals(c.getString(15)),"CANDIDATE_PAYLOAD");
            matrix=snapshot(target,c.getString(16),payload);
            require(matrix.equals(c.getString(14))&&"PREDRAW_FROZEN".equals(c.getString(17)),"SNAPSHOT");
            require(candidate!=null&&!candidate.isEmpty()&&created>0&&captured>=created,"CAPTURE");
            require(position>0&&position<=10&&(mask&~1023)==0&&Integer.bitCount(mask)==3,"K3");
            require(!c.isNull(7)&&!"".equals(c.getString(7))
                    &&sha256("R958_INPUT|"+c.getString(7)+'|'+payload).equals(c.getString(6)),"FEATURES");
            require("".equals(c.getString(13)),"PROOF_ERROR");
            String proof=sha256("R974_COMPUTATION|"+target+'|'+candidate+'|'+digest(c.getString(50))+'|'
                    +digest(c.getString(51))+'|'+c.getString(6)+'|'+digest(c.getString(52))+'|'+mask);
            require(proof.equals(c.getString(53))&&c.getLong(54)>=captured,"COMPUTATION");
            if(!c.isNull(30))require(c.getLong(54)<c.getLong(30)&&c.getLong(31)==0&&c.getLong(54)<c.getLong(32),"PREDRAW");
            require(c.getLong(55)<=1,"DUPLICATE_DELIVERY");
        }
        String feedback(Cursor c){
            require(c.getInt(8)==1&&matrix.equals(c.getString(19))&&created==c.getLong(25),"FEEDBACK_ORIGIN");
            String terminal=digest(c.getString(12));
            require(terminal.equals(c.getString(20))&&terminal.equals(c.getString(27))&&"COMPLETED".equals(c.getString(29)),"TERMINAL");
            require(c.getLong(26)==c.getLong(28)&&c.getLong(26)>=c.getLong(30)&&c.getLong(26)>=c.getLong(32)
                    &&!c.isNull(30)&&!c.isNull(32)&&c.getLong(30)>captured,"CLOCK");
            Models.Draw draw=new Models.Draw();draw.issue=target;draw.openTime=c.getLong(30);
            StringBuilder numbers=new StringBuilder();int seen=0;
            for(int i=0;i<10;i++){
                int value=c.getInt(33+i);
                require(value>=1&&value<=10&&(seen&(1<<value))==0,"PERMUTATION");
                draw.numbers[i]=value;seen|=1<<value;if(i!=0)numbers.append(',');numbers.append(value);
            }
            require(DrawHashR36.matchesPersisted(c.getString(48),1,draw)
                    &&DrawHashR36.sha256V2(draw).equals(c.getString(49)),"SOURCE_HASH");
            int actual=c.getInt(32+position);
            require(actual==c.getInt(9)&&((mask>>(actual-1))&1)==c.getInt(10),"ACTUAL");
            String next=TargetIssueResolver.next(target).targetIssue;
            String label=sha256("R958_MATRIX_LABEL|"+target+'|'+numbers+'|'+terminal);
            String feedback=sha256("R958_MATRIX_FEEDBACK_V2|"+matrix+'|'+label+'|'+next);
            require(numbers.toString().equals(c.getString(21))&&label.equals(c.getString(22))
                    &&next.equals(c.getString(23))&&feedback.equals(c.getString(24)),"FEEDBACK");
            String candidateLabel=sha256("R958_LABEL|"+target+'|'+candidate+'|'+mask+'|'+position+'|'+actual+'|'+terminal+'|'+payload);
            require(candidateLabel.equals(c.getString(11)),"CANDIDATE_LABEL");
            return feedback;
        }
        String delivery(Cursor c){
            String id=RuntimeEventContractR952.deliveryHash(target,candidate,c.getString(12),c.getString(11));
            require(id.equals(c.getString(43))&&c.getString(11).equals(c.getString(44))
                    &&c.getString(12).equals(c.getString(45))&&c.getString(6).equals(c.getString(46)),"DELIVERY");
            return id;
        }
    }
    static void requireTraining(SQLiteDatabase db,String target,String id,String delivery){
        try(Cursor c=db.rawQuery(SQL+" AND p.target_issue=? AND p.candidate_id=? LIMIT 2",
                new String[]{ResearchEvaluationRunR967.ROLE,target,id})){
            require(c.moveToFirst(),"MISSING_PREDICTION");
            Row row=new Row(c);row.feedback(c);
            require(row.delivery(c).equals(delivery)&&!c.moveToNext(),"AMBIGUOUS_DELIVERY");
        }
    }
    public static Map<String,Object> report(SQLiteDatabase db){
        Map<String,Object> out=new LinkedHashMap<>();List<Object> samples=new ArrayList<>();
        Set<String> seen=new HashSet<>(),matrices=new HashSet<>(),candidates=new HashSet<>();
        int n=0,frozen=0,labels=0,linked=0,completed=0,waiting=0,rejected=0;
        boolean complete=true;
        try(Cursor c=db.rawQuery(SQL+" ORDER BY p.target_issue DESC,p.candidate_id DESC LIMIT 129",
                new String[]{ResearchEvaluationRunR967.ROLE})){
            while(c.moveToNext()){
                if(n>=128){complete=false;break;}
                n++;Map<String,Object> item=new LinkedHashMap<>();item.put("issue",c.getString(0));item.put("candidate",c.getString(1));
                try{
                    Row row=new Row(c);
                    require(seen.add(row.target+"|"+row.candidate),"DUPLICATE");
                    matrices.add(row.matrix);candidates.add(row.candidate);frozen++;
                    item.put("candidatePayloadHash",row.payload);item.put("snapshotHash",row.matrix);
                    if(c.getInt(8)==0){require(c.isNull(43),"UNSETTLED_DELIVERY");waiting++;item.put("status","WAITING_LABEL");}
                    else{
                        item.put("feedbackHash",row.feedback(c));labels++;
                        item.put("deliveryHash",row.delivery(c));linked++;
                        if("COMPLETED".equals(c.getString(47)))completed++;
                        item.put("status",c.getString(47));
                    }
                }catch(IllegalStateException invalid){rejected++;item.put("status",invalid.getMessage());}
                if(samples.size()<12)samples.add(item);
            }
        }
        out.put("scope","R952_TRAIN_STREAM_V2_ONLY");out.put("scanned",n);out.put("complete",complete);
        out.put("linkedPredrawRows",frozen);out.put("distinctSnapshots",matrices.size());out.put("distinctCandidates",candidates.size());
        out.put("settledFeedback",labels);out.put("linkedDeliveries",linked);out.put("completedDeliveries",completed);
        out.put("pending",waiting);out.put("unproven",rejected);out.put("examples",samples);
        out.put("independentFutureQuality",null);out.put("formalSettlement",null);
        return out;
    }
}
