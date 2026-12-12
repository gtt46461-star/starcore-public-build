package com.ethk3.novaonepro.strategyv2;
import java.io.*;
import java.util.*;
import com.ethk3.novaonepro.r952.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** Only the original role is read. Do not publish the input stream. */
public final class RecordedArtifactsR24 {
    static void need(boolean condition){if(!condition)throw new IllegalStateException("ARTIFACT_DRIFT");}
    @SuppressWarnings("unchecked") public static void main(String[] args)throws Exception{
        BufferedReader in=new BufferedReader(new InputStreamReader(System.in,"UTF-8"));
        for(String scope;(scope=in.readLine())!=null;){
            String[] header=scope.split(" ");
            ArtifactLineageR24.Chain chain=new ArtifactLineageR24.Chain();
            Map<String,CandidateCompilerR952.Model> known=new HashMap<>();
            int numeric=0,unmatched=0,initials=0;List<Long> failed=new ArrayList<>();double peak=0;
            for(int i=0;i<Integer.parseInt(header[1]);i++) {
                List<?> raw=(List<?>)JsonR27.parse(in.readLine());
                Map<String,String> o=(Map<String,String>)raw.get(0),a=(Map<String,String>)raw.get(1),p=(Map<String,String>)raw.get(2);
                String id=o.get("candidate_id"),k=o.get("target_issue"),delivery=o.get("delivery_hash");
                chain.accept(id,k,o.get("settlement_hash"),o.get("label_hash"),delivery,
                    o.get("state"),o.get("last_error"),a.get("parent_hash"),a.get("model_payload"),a.get("payload_hash"),
                    a.get("artifact_hash"),Long.parseLong(a.getOrDefault("numeric_updates","0")),a.get("training_kind"),a.get("development_receipt_hash"));
                String frozen=p.get("frozen_features");
                need(sha256("R958_INPUT|"+frozen+"|"+p.get("snapshot_hash")).equals(o.get("model_input_hash")));
                need(sha256("R958_LABEL|"+k+"|"+id+"|"+p.get("prediction_mask")+"|"+p.get("position")+"|"+p.get("actual_number")
                    +"|"+p.get("settlement_hash")+"|"+p.get("snapshot_hash")).equals(o.get("label_hash")));
                if(a.isEmpty())continue;
                need(k.equals(a.get("target_issue"))&&id.equals(a.get("candidate_id"))&&delivery.equals(a.get("delivery_hash")));
                CandidateCompilerR952.Model next=CandidateCompilerR952.Model.parse(a.get("model_payload"));
                CandidateCompilerR952.Model parent=known.getOrDefault(id,CandidateCompilerR952.Model.initial());
                Map<String,String> run=(Map<String,String>)raw.get(3);
                if(!known.containsKey(id)&&!run.isEmpty()&&run.get("initial_payload")!=null){
                    CandidateCompilerR952.Model exact=CandidateCompilerR952.Model.parse(run.get("initial_payload"));
                    if(exact.hash().equals(p.get("model_hash"))&&exact.updates==0){parent=exact;initials++;}
                }
                need(next.hash().equals(a.get("payload_hash"))&&next.updates==Long.parseLong(a.get("numeric_updates")));
                CandidateCompilerR952.Model computed=parent.update(CandidateCompilerR952.decode(frozen,true),Integer.parseInt(p.get("actual_number")));
                if(computed.hash().equals(next.hash()))
                    numeric++;
                else {
                    failed.add(next.updates);unmatched++;
                    double[] original=next.parameters(),pr=computed.parameters();
                    for(int j=0;j<original.length;j++)peak=Math.max(peak,Math.abs(pr[j]-original[j]));
                }
                known.put(id,next);
            }
            for(int i=0;i<Integer.parseInt(header[4]);i++){
                Map<String,String> c=(Map<String,String>)JsonR27.parse(in.readLine());
                need(c.get("consumer_id").startsWith("R952:"));
                chain.cursor(c.get("consumer_id").substring(5),c.get("artifact_hash"),c.get("last_delivery_hash"),c.get("trained_until_issue"));
            }
            Map<String,Object> m=chain.report(Integer.parseInt(header[2]),true);
            m.put("numericReproductionMatches",numeric);m.put("numericReproductionDifferences",unmatched);
            m.put("maxAbsError",peak);m.put("mismatchedUpdateIndices",failed);m.put("exactInitials",initials);
            m.put("predrawRows",Integer.parseInt(header[3]));
            System.out.println(header[0]+" "+JsonR27.write(m));
        }
    }
}
