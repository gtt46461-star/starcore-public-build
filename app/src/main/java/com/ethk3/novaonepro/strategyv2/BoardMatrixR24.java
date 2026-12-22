package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** Each forecast has its own pre-label site. Domain zero is a program
 * declaration only. The site tape uses one hex character per calendar
 * opportunity, including unavailable rows (0) and passes (1..a). */
final class BoardMatrixR24 {
    private BoardMatrixR24(){}
    static final String ABI="ORIGINAL_SELECT_FIELD_ACT_V3";
    static final String EXEC="fieldProgramR24",TAPE="fieldSitesR24";
    // FailureProfileR30.legal applies only to fixed-site leaf edits.
    // Admission to these readers requires the full field contract.
    static boolean legal(PolicySpecR27 p){
        if(!BoardProgramR24.root(p))return FailureProfileR30.legal(p);
        try{return BoardProgramR24.contract(p)&&PolicyContractR30.violations(p).isEmpty();}
        catch(IllegalArgumentException|IndexOutOfBoundsException invalid){return false;}
    }
    static boolean accepts(String scope,PolicySpecR27 p){
        if(!BoardProgramR24.root(p))return ResearchStudyTaskR30R1.supported(p);
        return legal(p)&&("OBSERVATORY:R07".equals(scope)&&!BoardBlendR24.blend(p.ast)
                ||"OBSERVATORY:R13".equals(scope)
                ||"OBSERVATORY:R12".equals(scope)||"OBSERVATORY:R08".equals(scope)
                ||scope.startsWith("MATRICES:")&&MatrixResearchR30R1.STUDENT_KINDS_R31.contains(scope.substring(9)));
    }
    static void attach(Map<String,Object> m,PolicySpecR27 p,ReplayEvaluatorR27.Trace tr,int start,int end){
        if(p.position!=0)return;
        check(BoardProgramR24.contract(p)&&tr.position==0&&tr.from<=start&&tr.to>=end&&start<end,"BOARD_MATRIX_SOURCE");
        StringBuilder tape=new StringBuilder(end-start);
        for(int t=start;t<end;t++)tape.append(tr.skipped[t]?'0':Character.forDigit(tr.at(t),16));
        m.put(EXEC,p.canonical());m.put(TAPE,tape.toString());
    }
    static String require(Map<?,?> m,String owner,long count){
        check(m.get(EXEC) instanceof String&&m.get(TAPE) instanceof String&&count>0&&number(m.get("position"))==0,"BOARD_MATRIX_PROGRAM");
        String executable=(String)m.get(EXEC),tape=(String)m.get(TAPE);
        equal(owner,StatsR27.sha256(executable),"BOARD_MATRIX_HASH");
        var p=PolicySpecR27.parse(executable);
        check(BoardProgramR24.root(p)&&BoardProgramR24.contract(p)&&p.canonical().equals(executable),"BOARD_MATRIX_TARGET");
        check(tape.length()==count,"BOARD_MATRIX_LENGTH");
        for(int i=0;i<tape.length();i++)site(tape,i);
        return tape;
    }
    static int site(String tape,int row){
        char ch=tape.charAt(row);
        int value=Character.digit(ch,16);
        check(value>=0&&value<=10&&Character.forDigit(value,16)==ch,"BOARD_MATRIX_SITE");
        return value;
    }
    static void verify(Map<?,?> m,String hash,String kind,long count,long available){
        if(number(m.get("position"))!=0){
            check(!m.containsKey(EXEC)&&!m.containsKey(TAPE),"FIXED_MATRIX_SITE_TAPE");
            return;
        }
        String sites=require(m,hash,count);
        int got=0;
        for(int i=0;i<sites.length();i++)if(sites.charAt(i)!='0')got++;
        check(available==got,"BOARD_AVAILABLE");
        if(!"RESIDUAL_MECHANISM".equals(kind)){
            Map<?,?> ledger=map(m.get(ActLedgerR24.KEY));
            String raw=require(ledger,hash,number(ledger.get("calendarRows")));
            check(raw.endsWith(sites),"BOARD_MATRIX_HEAD");
        }
    }
    static boolean chart(Map<String,Object> frame){
        if(!(frame.get(ActLedgerR24.KEY) instanceof Map<?,?>))return false;
        Map<?,?> m=(Map<?,?>)frame.get(ActLedgerR24.KEY);
        try{
            if(!ABI.equals(m.get("version"))||number(frame.get("position"))!=0)return false;
            require(m,hash(frame.get("parentHash")),number(frame.get("calendarRows")));
            equal(frame.get("actEventHash"),m.get("actEventHash"),"BOARD_CHART_DIGEST");
            var data=new LinkedHashMap<Object,Object>(m);
            equal(data.remove("actEventHash"),StatsR27.sha256(JsonR27.write(data)),"BOARD_ACT_TAPE");
            return true;
        }catch(IllegalArgumentException|IllegalStateException malformed){return false;}
    }
}
