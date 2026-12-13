package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.util.*;
import static com.ethk3.novaonepro.r952.LegacyPrefixR24.*;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;

/**
 * PV05. Two explicitly declared, draw-only, lag-one research hypotheses.
 * NUMBER observes the single digit among three prior neighbours. GROUP
 * observes the hit of the whole prior cross-position triple, conditional
 * on the digit being offered. No old profile or predraw claim is invented.
 * Only the original evidence-only operators are called, never their gates.
 */
final class TeacherSurfaceR24 {
    static final String ABI="R24_PV05_LAG1_NEIGHBOURS_0_1_9_CROSS_1_3_5_V1";
    static final long HORIZON=6*3600000L;
    enum Source { NUMBER, GROUP }
    static final class Tally {
        int won,total;
        long through;
        final StringBuilder ids=new StringBuilder();
        void observe(boolean hit,int index,Original label) {
            if(hit)won++;
            total++;
            through=Math.max(through,label.available);
            ids.append(index).append(hit?'+':'-');
        }
    }
    static final class Cell {
        final int support,counter;
        final double risk,confidence,value;
        final long newest;
        final String operatorHash,inputHash,status;
        Cell(Source source,String target,int position,int number,int positive,int negative,int total,
             long newest,long cutoff,String inputHash) {
            need(source!=null&&position>0&&position<=10&&number>0&&number<=10&&
                    TargetIssueResolver.isValid(target)&&sha(inputHash),"CELL_BINDING");
            need(total>0&&total<WIDTH&&positive>=0&&negative>=0&&positive<=total&&negative==total-positive,
                    "CELL_COUNTS");
            need(newest>0&&newest<cutoff&&cutoff-newest<HORIZON,"CELL_TIME");
            this.newest=newest;
            this.inputHash=inputHash;
            support=positive;
            counter=negative;
            double pro,con;
            if(source==Source.NUMBER){
                TeacherNumberMatrixEngine.V57TeacherNumberEvidence r=TeacherNumberMatrixEngine.v57b08BuildEvidence(
                        target,position,number,positive,negative,total,newest,cutoff,cutoff,HORIZON);
                need(r.pitValid()&&TeacherNumberMatrixEngine.v57b08AuthorityInvariant()&&
                        r.targetIssue.equals(target)&&r.position==position&&r.number==number&&r.sample==total&&
                        r.newestSourceTime==newest&&r.decisionCutoffTime==cutoff,"NUMBER_OWNER");
                pro=r.support;con=r.counter;risk=r.risk;confidence=r.confidence;
                operatorHash=r.evidenceHash;status=r.lifecycle;
            }else {
                String key=ABI+'|'+target+'|'+position+'|'+number+'|'+inputHash;
                TeacherMatrixEngine.V57TeacherEvidenceRow r=TeacherMatrixEngine.v57b08EvidenceOnly(
                        key,positive,negative,total,newest,cutoff,cutoff,HORIZON);
                need(r.pitValid()&&!TeacherMatrixEngine.v57b08CanWriteProductionDecision()&&key.equals(r.key)&&
                        r.sample==total&&r.newestSourceTime==newest&&r.decisionCutoffTime==cutoff,"GROUP_OWNER");
                pro=r.support;con=r.counter;risk=r.risk;confidence=r.confidence;
                operatorHash=r.hash;status=r.status;
            }
            need(pro==positive/(double)total&&con==negative/(double)total&&risk>=0&&risk<=1&&
                    confidence>=0&&confidence<=1&&sha(operatorHash),"CELL_OUTPUT");
            need(!"NO_SAMPLE".equals(status)&&!"PIT_REJECT".equals(status),"CELL_INSUFFICIENT");
            double chance=source==Source.NUMBER?.1:.3;
            double raw=confidence*((1-chance)*pro-chance*con)*(1-.5*risk);
            // A frozen or stale signal cannot supply positive evidence.
            value="HARD_FREEZE".equals(status)?Math.min(0,raw):raw;
        }
        List<Object> record(){
            return Arrays.asList(inputHash,operatorHash,newest,support,counter,risk,confidence,value,status);
        }
    }

    final LegacyPrefixR24 prefix;
    final Cell[][][] cells=new Cell[2][10][10];
    final String surfaceHash;
    final int eligible;
    final List<Object> evidence=new ArrayList<>(200);

    TeacherSurfaceR24(LegacyPrefixR24 prefix) {
        this.prefix=prefix;
        List<Original> rows=prefix.rows;
        need(rows.size()==WIDTH,"CELL_SUFFIX");
        Tally[][][] tape=new Tally[2][10][10];
        for(Tally[][] plane:tape)for(Tally[] row:plane)for(int i=0;i<10;i++)row[i]=new Tally();
        int used=0;
        int[][] offsets={{0,1,9},{1,3,5}};
        for(int i=1;i<rows.size();i++){
            Original lag=rows.get(i-1),label=rows.get(i);
            // A late backfill is not a point-in-time lag. The new label
            // must itself have been visible by the current research freeze.
            if(lag.available>=label.opened-5000L)continue;
            need(label.available<prefix.cutoff,"LATE_CELL");
            used++;
            for(int p=0;p<10;p++){
                int actual=label.digits[p];
                for(int s=0;s<2;s++) {
                    boolean hit=false;
                    for(int k:offsets[s])if(lag.digits[(p+k)%10]==actual)hit=true;
                    for(int k:offsets[s]){
                        int n=lag.digits[(p+k)%10];
                        tape[s][p][n-1].observe(s==0?n==actual:hit,i,label);
                    }
                }
            }
        }
        eligible=used;
        need(eligible>0,"NO_PIT_LAGS");
        for(Source source:Source.values()){
            int s=source.ordinal();
            for(int p=0;p<10;p++)for(int n=0;n<10;n++) {
                Tally a=tape[s][p][n];
                // The index list commits every counted row, and prefix.source
                // commits every row's canonical content and revision.
                String input=sha256(ABI+"|"+prefix.source+"|"+source+"|"+p+"|"+n+"|"+a.ids);
                Cell c=new Cell(source,prefix.target,p+1,n+1,a.won,a.total-a.won,a.total,
                        a.through,prefix.cutoff,input);
                cells[s][p][n]=c;
                evidence.add(c.record());
            }
        }
        surfaceHash=sha256(JsonR27.write(evidence));
    }
}
