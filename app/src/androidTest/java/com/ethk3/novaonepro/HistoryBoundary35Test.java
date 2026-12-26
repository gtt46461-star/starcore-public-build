package com.ethk3.novaonepro;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
public final class HistoryBoundary35Test {
    @Test public void neverBindAnInteriorLateRowOrConflictingOpenTime(){
        var request=request(TARGET,P+503,P+60000);
        List<String> accepted=new ArrayList<>();
        for(String defect:new String[]{"EXACT_CUTOFF","PAST_CUTOFF","CLOCK","ZERO_FETCH","SOURCE","DUPLICATE_CLOCK","DIRTY_DUPLICATE"}){
            var history=rows(BASE,24);
            Models.Draw row=history.get(3);
            switch(defect){
                case "EXACT_CUTOFF":row.fetchTime=P+4000;break;
                case "PAST_CUTOFF":row.fetchTime=P+4001;break;
                case "CLOCK":row.openTime+=3600000L;break;
                case "ZERO_FETCH":row.fetchTime=0;break;
                case "SOURCE":row.sourceLine="UNKNOWN_PROVIDER";break;
                case "DUPLICATE_CLOCK":row=row.copy();row.openTime++;history.add(4,row);break;
                case "DIRTY_DUPLICATE":row=row.copy();row.dirty=1;history.add(4,row);break;
            }
            try{
                var input=V51RuntimeInputR36.freeze(history,request);
                accepted.add(defect);
                System.out.println("SYNTHETIC accepted "+defect+" "+input.historyHash);
            }catch(IllegalStateException invalid){
                System.out.println("SYNTHETIC rejected "+defect+" "+invalid.getMessage());
            }
        }
        assertEquals(Collections.emptyList(),accepted);
        var legal=rows(BASE,24);legal.get(3).fetchTime=P+3999;
        assertEquals(24,V51RuntimeInputR36.freeze(legal,request).history.size());
    }
}
