package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.*;

/** New executable identifiers. Old stored surfaces retain their
 * original transition, calibration, issue and settlement semantics. */
final class FactorLawR24 {
    static final String RANK="split_surface",PATH="split_path",TRIPLE="split_tensor";
    static final List<String> PROGRAMS=Collections.unmodifiableList(Arrays.asList(RANK,PATH,TRIPLE));
    static final List<String> CATALOG=Collections.unmodifiableList(Arrays.asList(JOINT,AREA,TENSOR,RANK,PATH,TRIPLE,AllocationPolicyR24.PAIR,AllocationPolicyR24.CYCLE));
    // Preserve old trial charges. ALL includes separately costed families.
    static final List<String> ALL;
    static {
        var laws=new ArrayList<>(CATALOG);
        laws.addAll(HankelScreenR24.LAWS);
        ALL=Collections.unmodifiableList(laws);
    }
    static boolean program(String name){return RANK.equals(name)||PATH.equals(name)||TRIPLE.equals(name);}
    static String source(String name){
        if(RANK.equals(name))return JOINT;
        if(PATH.equals(name))return AREA;
        if(TRIPLE.equals(name))return TENSOR;
        return name;
    }
    static boolean tensor(String name){return TENSOR.equals(source(name));}
    static String operator(String name){
        if(RANK.equals(name))return "R24_SPLIT_SURFACE";
        if(PATH.equals(name))return "R24_SPLIT_PATH";
        if(TRIPLE.equals(name))return "R24_SPLIT_TENSOR";
        throw new IllegalArgumentException("R24_FACTOR_LAW");
    }
    static int bytes(String name){
        if(HankelScreenR24.kind(name))return HankelReviewR24.BYTES;
        if(AllocationPolicyR24.kind(name))return AllocationPolicyR24.BYTES;
        return BYTES+(tensor(name)?TENSOR_BYTES:0)+(program(name)?FactorRulesR24.BYTES:0);
    }
    static int work(String name){
        if(HankelScreenR24.kind(name))return HankelReviewR24.WORK;
        if(AllocationPolicyR24.kind(name))return AllocationPolicyR24.WORK;
        return WORK+(tensor(name)?TENSOR_WORK:0)+(program(name)?FactorRulesR24.WORK:0);
    }
    static boolean shared(Cut cut,boolean program){
        return RankTapeR24.MODES.contains(cut)&&(!program||cut!=Cut.NO_SWAP&&cut!=Cut.NO_TIME);
    }
    static FactorRulesR24.Variant mode(String name,Cut cut){
        if(!program(name))return null;
        switch(cut){
            case FROZEN:case NO_RULES:case MAIN_ONLY:case LAG_ONLY:
            case JOINT_ONLY:case DENSE_ONLY:case DENSE_UNSPLIT:case RAW_RESPONSE:return null;
            case ONE_SPLIT:return FactorRulesR24.Variant.STUMP;
            case NO_AXES:return FactorRulesR24.Variant.RAW;
            case NO_RESTART:return FactorRulesR24.Variant.STATIONARY;
            default:return FactorRulesR24.Variant.TREE;
        }
    }
    static List<Cut> tests(String name){
        var ordered=new ArrayList<Cut>();
        ordered.add(Cut.NO_LEFT);ordered.add(Cut.NO_RIGHT);
        if(tensor(name)){ordered.add(Cut.NO_THIRD);ordered.add(Cut.PAIR_ONLY);}
        ordered.addAll(Arrays.asList(Cut.MAIN_ONLY,Cut.JOINT_ONLY,Cut.LAG_ONLY,
                Cut.NO_LINK,Cut.NO_SWAP,Cut.NO_TIME,Cut.NO_RULES,
                Cut.ONE_SPLIT,Cut.NO_AXES,Cut.NO_RESTART,
                Cut.DENSE_ONLY,Cut.RAW_RESPONSE,Cut.OTHER,Cut.UNSPLIT,Cut.ON_TIME,Cut.UNCALIBRATED,Cut.FROZEN));
        return Collections.unmodifiableList(ordered);
    }
    // These are separate, whole replays with distinct hypotheses.
    // Grouping and accounting share this one exhaustive mapping.
    static int group(Cut cut){
        switch(cut){
            case NO_LEFT:case NO_RIGHT:case NO_THIRD:case PAIR_ONLY:
            case MAIN_ONLY:case JOINT_ONLY:case LAG_ONLY:return 0;
            case NO_LINK:case NO_SWAP:case NO_TIME:case NO_RULES:return 1;
            case ONE_SPLIT:case NO_AXES:case NO_RESTART:return 2;
            case DENSE_ONLY:case RAW_RESPONSE:case OTHER:case UNSPLIT:
            case ON_TIME:case UNCALIBRATED:case FROZEN:return 3;
            default:throw new IllegalArgumentException("R24_FACTOR_CONTROL");
        }
    }
    private FactorLawR24(){}
}
