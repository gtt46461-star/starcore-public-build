package com.ethk3.novaonepro;

import org.junit.Test;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.Assert.*;

public class LegacyFlowR24Test {
    private static Path repo(){return Files.isDirectory(Paths.get("app/src"))?Paths.get(""):Paths.get("..");}
    @Test public void twoOriginalSnapshotsKeepSeparateDenominators() throws Exception{
        String base=new String(Files.readAllBytes(repo().resolve("app/src/main/assets/research/r967_history/R908_125_algorithms.tsv")),StandardCharsets.UTF_8);
        String later=new String(Files.readAllBytes(repo().resolve("docs/5.4.2/10_ORIGINAL_SNAPSHOT/STARCORE_R926_CLOSURE_PLAN_20260907/05_基线证据/用户原始5.4.0检测报告.txt")),StandardCharsets.UTF_8);
        assertEquals("3697570b8db5ad0b14285685e7c2c12712dd02433d7efa6019e123838100ef80",V51ChecksumEngine.sha256(base));
        assertEquals(RetiredProgramsR24.SOURCE,V51ChecksumEngine.sha256(later));
        String table=later.substring(later.indexOf("[TABLE v57_algorithm_genome_r908]\n")).split("\n",2)[1];
        table=table.substring(0,table.indexOf("[END_TABLE rows=153 status=OK]"));
        Set<String> old=measure(base,125,89,58,6,26,25,2629,32,124);
        Set<String> next=measure(table,153,113,79,15,36,29,2989,36,152);
        old.retainAll(next);assertEquals(125,old.size());
    }
    private static Set<String> measure(String data,int count,int missing,int low,int undefined,int constant,int minimum,
            int dead,int split,int stateSplit){
        String[] lines=data.split("\n");assertEquals(count+1,lines.length);
        Set<String> seen=new HashSet<>();
        int noPath=0,noDefinition=0,tooFew=0,noVar=0,candidates=0,redundant=0,splitScore=0,splitState=0,eligible=0;
        for(int i=1;i<lines.length;i++){
            String[] row=lines[i].split("\t",-1);
            AlgorithmGenomeR908 g=AlgorithmGenomeR908.parse(row[2]);
            assertTrue(seen.add(g.structuralHash));assertTrue(g.algorithmGrade());
            AlgorithmGenomeVmR908.State left=AlgorithmGenomeVmR908.State.decodeStrict(row[17]);
            AlgorithmGenomeVmR908.State right=AlgorithmGenomeVmR908.State.decodeStrict(row[17]);
            LegacyFlowR24 f=LegacyFlowR24.inspect(g,left);
            if(f.feedbackSlots==0)noPath++;
            if(f.lastDefinition==0)noDefinition++;
            if(f.variableInputs<2)tooFew++;
            if(f.reachableInputs==0)noVar++;
            if(f.feedbackSlots!=0&&f.variableInputs>=2)candidates++;
            redundant+=g.scoreProgram.size()-Long.bitCount(f.liveInstructions);
            if(LegacyFlowR24.unavailable(row[19])&&count==153)assertFalse(f.researchable());
            if(f.researchable()&&!LegacyFlowR24.unavailable(row[19]))eligible++;
            boolean scoreChanged=false,stateChanged=false;
            for(int k=0;k<64;k++){
                int pos=k%10+1;
                double[] x=new double[14];
                for(int j=0;j<9;j++)x[j]=((k*13+j*37+k*j*3)%101)/100.0;
                for(int j=1;j<=10;j++)if(Math.abs(AlgorithmGenomeVmR908.score(g,left,j,x)
                        -AlgorithmGenomeVmR908.score(g,right,j,x))>1e-12)scoreChanged=true;
                for(int side=0;side<=1;side++){
                    AlgorithmGenomeVmR908.State state=side==0?left:right;
                    double[] frozen=x.clone();
                    frozen[11]=AlgorithmGenomeVmR908.score(g,state,pos,frozen);
                    frozen[10]=frozen[11]-.02;frozen[9]=side;frozen[12]=1-side;frozen[13]=side-frozen[11];
                    AlgorithmGenomeVmR908.update(g,state,pos,frozen);
                }
                if(!stateChanged&&!left.encode().equals(right.encode()))stateChanged=true;
            }
            if(scoreChanged){splitScore++;assertNotEquals(0,f.feedbackSlots);}
            if(stateChanged)splitState++;
        }
        System.out.println("R24_ORIGINAL_SLICE rows="+count+" missingPath="+noPath+" dead="+redundant+
                " splitScore="+splitScore+" splitState="+splitState+" researchOnly="+eligible+" probes=SYNTHETIC_NO_FUTURE");
        assertEquals(missing,noPath);assertEquals(low,tooFew);assertEquals(undefined,noDefinition);
        assertEquals(constant,noVar);assertEquals(minimum,candidates);assertEquals(dead,redundant);
        assertEquals(split,splitScore);assertEquals(stateSplit,splitState);
        return seen;
    }
    @Test public void statusAndGradeRemainIndependent(){
        for(String s:new String[]{"PRUNED_EVIDENCE_R912","RETIRED","QUARANTINED","ARCHIVED"})assertTrue(LegacyFlowR24.unavailable(s));
        assertFalse(LegacyFlowR24.unavailable("OBSERVING_FUTURE_OOS"));
    }
}
