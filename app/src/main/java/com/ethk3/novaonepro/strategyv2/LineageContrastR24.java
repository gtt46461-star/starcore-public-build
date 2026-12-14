package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * A prospectively specified contrast. One fixed 720-period endpoint. A
 * block is six consecutive registered opportunities, including abstentions.
 * No independence of the observations inside a block is assumed.
 *
 * The estimands are averages of conditional block expectations given the
 * information at each block start. For observations in [l,h], the one-sided
 * Hoeffding-Azuma radius is (h-l)*sqrt(log(1/a)/(2*blocks)). For the common
 * ACT rate difference use a lower numerator and an upper frequency bound
 * when that numerator is positive. Never divide by a selected winning subset.
 * Three bounds per role share a fixed error budget. A pooled retrospective
 * estimate is not a guarantee of the following block.
 */
final class LineageContrastR24 {
    static final String METHOD="R24_ORIGINAL_720_BLOCK6_AZUMA_V1";
    static final int WINDOW=720,WIDTH=6,BLOCKS=WINDOW/WIDTH,LOOKS=1,BOUNDS=3;
    static final int HOLD=-1,MISS=0,HIT=1,MIN_DISCORDANT_BLOCKS=6;
    static final double MIN_GAIN=SequentialQualificationR27.deltaMin(.15);
    static double alpha(long index,int contrasts){
        if(index<1||contrasts<1)throw new IllegalArgumentException("LINEAGE_BUDGET");
        return SequentialQualificationR27.alpha(index)/(contrasts*(double)LOOKS*BOUNDS);
    }
    static Map<String,Object> contract(){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("method",METHOD);m.put("opportunities",WINDOW);m.put("blocks",BLOCKS);
        m.put("width",WIDTH);m.put("looks",LOOKS);m.put("adjustedBoundsPerRole",BOUNDS);
        m.put("errorFamily","PERMANENT_LINEAGE_INDEX_R27_SUMMABLE_SPENDING_THEN_BONFERRONI");
        m.put("primary","MEAN_PER_DUE_ACT_TIMES_HIT_MINUS_0.30");
        m.put("paired","JOINT_ACT_ONLY_WINS_MINUS_LOSSES_OVER_JOINT_ACTS");
        m.put("minimumAdjustedUtilityGain",MIN_GAIN);
        m.put("minimumDiscordantBlocks",MIN_DISCORDANT_BLOCKS);
        m.put("minimumChildActs",CertificateGateR27.MIN_ACTS);
        m.put("minimumChildCoverage",.15);m.put("minimumChildHit",CertificateGateR27.MIN_HR);
        m.put("blockFloor",CertificateGateR27.MIN_WORST_BLOCK);
        m.put("maximumLosingStreak",CertificateGateR27.MAX_LOSS_STREAK);
        m.put("cost","MEASURED_CALLER_CPU_NS_CHILD_TOTAL_LE_EACH_REQUIRED_COMPARATOR");
        m.put("independence","FIXED_CALENDAR_CONDITIONAL_BLOCK_MEANS_NO_IID_ASSUMPTION");
        m.put("updates","PROGRAM_AND_PUBLICATION_IMMUTABLE_HISTORY_EXTENDS_CAUSALLY");
        m.put("missing","INCOMPLETE_NO_REPLACEMENT_NO_RESTART");
        return m;
    }
    static final class Arm {
        final int outcome;
        final long cpu;
        final double probability;
        Arm(int outcome,long cpu,double probability){
            if(outcome<HOLD||outcome>HIT||cpu<=0||!Double.isFinite(probability)
                    ||probability<0||probability>1||outcome==HOLD&&probability!=0)
                throw new IllegalArgumentException("R24_LINEAGE_UNUSABLE_ARM");
            this.outcome=outcome;this.cpu=cpu;this.probability=probability;
        }
        boolean act(){return outcome!=HOLD;}
        int tenths(){return outcome==HOLD?0:outcome==HIT?7:-3;}
    }
    static final class Side {
        long cost;
        int acts,hits,losing,longest;
        double brier,constant;
        void add(Arm arm){
            cost=Math.addExact(cost,arm.cpu);
            if(!arm.act())return;
            acts++;hits+=arm.outcome;
            losing=arm.outcome==HIT?0:losing+1;longest=Math.max(longest,losing);
            double error=arm.probability-arm.outcome,ref=StatsR27.BASE-arm.outcome;
            brier+=error*error;constant+=ref*ref;
        }
        Map<String,Object> report(int due){
            var m=new LinkedHashMap<String,Object>();
            m.put("acts",acts);m.put("hits",hits);m.put("hitRate",ratio(hits,acts));m.put("coverage",ratio(acts,due));
            m.put("utility",ratio(10*hits-3*acts,10*due));m.put("costNs",cost);m.put("longest",longest);
            m.put("brier",acts>0?brier/acts:null);m.put("referenceBrier",acts>0?constant/acts:null);
            return m;
        }
    }
    final Side child=new Side(),other=new Side();
    int n,bothHit,onlyChild,onlyOther,bothMiss,childAlone,otherAlone,noAct,discordantBlocks;
    private int utilityTenths,blockTenths,blockWins,totalWins;
    private boolean discordant;
    final List<Integer> utilityBlocks=new ArrayList<>(),commonBlocks=new ArrayList<>();
    private static Double ratio(int a,int b){return b>0?a/(double)b:null;}
    void add(Arm a,Arm b){
        if(n>=WINDOW)throw new IllegalStateException("R24_LINEAGE_ENDPOINT");
        if(a==null||b==null)throw new IllegalArgumentException("R24_LINEAGE_GAP");
        child.add(a);other.add(b);
        if(a.act()&&b.act()){
            if(a.outcome!=b.outcome){
                if(a.outcome==HIT){onlyChild++;blockWins++;}
                else{onlyOther++;blockWins--;}
                discordant=true;
            }else if(a.outcome==HIT)bothHit++;else bothMiss++;
        }else if(a.act())childAlone++;
        else if(b.act())otherAlone++;
        else noAct++;
        blockTenths+=a.tenths()-b.tenths();
        if(++n%WIDTH==0){
            utilityBlocks.add(blockTenths);commonBlocks.add(blockWins);
            utilityTenths+=blockTenths;totalWins+=blockWins;
            if(discordant)discordantBlocks++;
            blockTenths=blockWins=0;discordant=false;
        }
    }
    static double independentEqualWinTail(int wins,int losses){
        if(wins<0||wins>WINDOW||losses<0||losses>WINDOW-wins)throw new IllegalArgumentException();
        int total=wins+losses;
        double term=Math.scalb(1.0,-total),tail=0;
        for(int i=0;i<=total;i++){
            if(i>=wins)tail+=term;
            term*=((double)total-i)/(i+1);
        }
        return Math.min(1,tail);
    }
    Map<String,Object> evaluate(long index,int tests){
        var m=new LinkedHashMap<String,Object>();
        var reasons=new ArrayList<String>();
        m.put("method",METHOD);m.put("reviewed",n);m.put("expected",WINDOW);
        int common=bothHit+onlyChild+onlyOther+bothMiss;
        m.put("bothHit",bothHit);m.put("onlyChildHit",onlyChild);m.put("onlyComparatorHit",onlyOther);
        m.put("bothMiss",bothMiss);m.put("jointActs",common);m.put("onlyChildActs",childAlone);
        m.put("onlyComparatorActs",otherAlone);m.put("neitherActs",noAct);m.put("discordantBlocks",discordantBlocks);
        if(n!=WINDOW||utilityBlocks.size()!=BLOCKS||commonBlocks.size()!=BLOCKS){
            m.put("state","INCOMPLETE");return m;
        }
        if(common+childAlone+otherAlone+noAct!=n||totalWins!=onlyChild-onlyOther
                ||utilityTenths!=10*(child.hits-other.hits)-3*(child.acts-other.acts))
            throw new IllegalStateException("R24_LINEAGE_TALLY");
        double a=alpha(index,tests);
        double u=utilityTenths/(10.0*WINDOW),r=Math.sqrt(-Math.log(a)/(2*BLOCKS));
        double lower=Math.max(-1,u-2*r);
        double jointNumerator=totalWins/(double)n-2*r;
        double jointUpper=Math.min(1,common/(double)n+r);
        double conditional=jointNumerator>0?jointNumerator/jointUpper:-1;
        m.put("ledgerIndex",index);m.put("comparisons",tests);m.put("looks",LOOKS);m.put("alphaPerBound",a);
        m.put("jointNet",ratio(totalWins,common));m.put("jointLower",conditional);
        m.put("childJointHitRate",ratio(onlyChild+bothHit,common));m.put("comparatorJointHitRate",ratio(onlyOther+bothHit,common));
        m.put("allOpportunityDelta",u);m.put("adjustedLower",lower);m.put("minimumGain",MIN_GAIN);
        m.put("child",child.report(n));m.put("comparator",other.report(n));
        m.put("blockDigest",FreezeReturnR24.hash(utilityBlocks,commonBlocks));
        if(discordantBlocks<MIN_DISCORDANT_BLOCKS)reasons.add("SPARSE_BLOCKS");
        if(common<=0||conditional<=0)reasons.add("NO_ADJUSTED_JOINT_ADVANTAGE");
        if(!(lower>0&&lower>=MIN_GAIN))reasons.add("NO_ADJUSTED_UTILITY_GAIN");
        if(child.acts<CertificateGateR27.MIN_ACTS||child.acts*100<15*n)reasons.add("CHILD_SUPPORT");
        if(child.hits*100<34*child.acts||child.hits/(double)Math.max(1,child.acts)<CertificateGateR27.MIN_WORST_BLOCK
                ||child.longest>CertificateGateR27.MAX_LOSS_STREAK)reasons.add("CHILD_RISK");
        if(child.cost<=0||other.cost<=0||child.cost>other.cost)reasons.add("COST");
        m.put("veto",reasons);m.put("state",reasons.isEmpty()?"PAIRED_ADVANTAGE":"NO_UPGRADE");
        return m;
    }
}
