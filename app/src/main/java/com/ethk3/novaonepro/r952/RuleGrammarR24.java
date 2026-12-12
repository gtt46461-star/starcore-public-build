package com.ethk3.novaonepro.r952;

import java.util.*;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.fields;
import static com.ethk3.novaonepro.r952.RuleDirectorR24.hash;
import com.ethk3.novaonepro.r952.TypedOperationsCP4.Value;

/** Typed construction using the existing CP4 operators. A template defines
 * an intervention, not an assertion of gain. Only executable graphs can be
 * trialled. Two slots bind to the verified, causal seed prefix at selection. */
final class RuleGrammarR24 {
    private RuleGrammarR24(){}
    static final String VERSION="CP12_SLOT_GRAMMAR_1";
    static final String CONTROL="BOTH_SOURCES_SEPARATELY_AND_SAME_TARGET_FREQUENCY";
    static final String FAIL="REJECT_MISSING_OR_CONSTANT_INPUT_NO_DISTINCT_ACTIONS_OR_NO_PAIRED_GAIN";
    static final String OBJECTIVE="SELECT_TEN_WAY_LOG_LOSS_AND_SINGLE_POSITION_K3";
    static final class Design {
        final String family,question,skeleton,hypothesis,description,mechanism;
        Design(String family,String treatment,String skeleton,String hypothesis){
            this.family=family;this.skeleton=skeleton;this.hypothesis=hypothesis;
            question=hash(StrictCanonicalJson.write(fields("version",VERSION,"intervention",treatment,
                    "baseline",CONTROL,"objective",OBJECTIVE,"falsifier",FAIL)));
            description=StrictCanonicalJson.write(fields("version",VERSION,"formula",new RuleProgramR24(skeleton).form("A","B"),
                    "slots","TWO_VERIFIED_PREVIOUS_SCALARS","type","DOUBLE","visibility","STRICT_PAST",
                    "missing","CP4_OPERATOR_MASK","head","SOFTMAX_LINEAR","normalization","TRAIN_ONLY_ZSCORE_V1",
                    "update","DEVELOPMENT_AND_ROLLING_REFIT","readout","SINGLE_POSITION_K3"));
            mechanism=hash(description);
        }
    }
    // The first four expressions remain the original ABI. Additional designs
    // implement distinct arithmetic functions, including two piecewise readouts.
    static final Design[] DESIGNS={
        new Design("CONTRAST","REMOVE_CONTRAST","L R SUBTRACT","Directional disagreement adds information beyond the two marginals."),
        new Design("COACTIVATION","REMOVE_INTERACTION","L R MULTIPLY","Joint activation improves the additive control."),
        new Design("POOL","REMOVE_POOL","L R ADD","Pooled evidence reduces the error of either source alone."),
        new Design("HURDLE","REMOVE_ONE_SIDED_RESPONSE","L R MAXIMUM L ABS_DIFFERENCE","Only right excess over left responds."),
        new Design("BOTTLENECK","REMOVE_CONJUNCTION","L R MINIMUM","Agreement is limited by the smaller response."),
        new Design("ENVELOPE","REMOVE_DISJUNCTION","L R MAXIMUM","Either source can indicate an extreme."),
        new Design("MAGNITUDE","REMOVE_DISAGREEMENT","L R ABS_DIFFERENCE","Absolute disagreement matters independently of direction."),
        new Design("RATIO","REMOVE_SCALE","L R SAFE_DIVIDE","Relative strength is more informative than a level. Zero denominator is unavailable."),
        new Design("AMPLIFIER","REMOVE_SIGN","L R SIGNED_PRODUCT","The signed first source is amplified by magnitude of the second."),
        new Design("SATURATING_SUM","REMOVE_SATURATION","L R ADD SIGMOID","Extreme sums should saturate before linear fitting."),
        new Design("LOG_CONTRAST","REMOVE_LOG_SCALE","L LOG1P_ABS R LOG1P_ABS SUBTRACT","A log magnitude ratio discounts large outliers."),
        new Design("GATED_EXPERT","REMOVE_EXPERT_GATE","L R SUBTRACT SIGMOID L MULTIPLY","First-source reliability depends on its margin over the second."),
        new Design("NORMALIZED_MARGIN","REMOVE_SCALE","L R SUBTRACT L R ADD SAFE_DIVIDE","The signed margin is informative relative to combined support."),
        new Design("SWITCH","REMOVE_CONDITION","L R L R MULTIPLY L R ADD IF_GT","Switch from pooling to interaction when the first source dominates."),
        new Design("DECAY","REMOVE_RELIABILITY","L R ABS_DIFFERENCE SIGMOID R MULTIPLY","A large discrepancy changes the weight of the right source."),
        new Design("HARMONIC","REMOVE_CONJUNCTION","L R MULTIPLY L R ADD SAFE_DIVIDE","Harmonic support penalizes unilateral spikes."),
        new Design("COMPETITION","REMOVE_CONDITION","L R L R SUBTRACT R IF_GT","Excess and fallback levels follow separate regimes."),
        new Design("CROSS_CONFIDENCE","REMOVE_INTERACTION","L SIGMOID R SIGMOID MULTIPLY","Both supports saturate before their joint response."),
        new Design("LOG_MAGNITUDE","REMOVE_LOG_SCALE","L R MULTIPLY LOG1P_ABS","The log joint magnitude attenuates outliers."),
        new Design("DISAGREEMENT_GATE","REMOVE_EXPERT_GATE","L R ABS_DIFFERENCE L R ADD MULTIPLY","The joint level scales absolute disagreement.")
    };
    static final String[] OPS={"ADD","MULTIPLY","SUBTRACT","MAXIMUM","MINIMUM","ABS_DIFFERENCE","SAFE_DIVIDE","SIGNED_PRODUCT"};
    /** Breadth first expansion of a slot, retaining both causal inputs. A
     * subexpression can itself receive either input or a unary transform.
     * Length follows the original 23-token program boundary, not a slot count. */
    static String branch(long index,String left,String right){
        if(index<0)throw new IllegalArgumentException("GRAMMAR_INDEX");
        if(index==0)return left;
        String primary=left;StringBuilder suffix=new StringBuilder();
        while(index>0){
            long x=index-1;
            int choice=(int)(x%(OPS.length+2));
            suffix.insert(0,choice==OPS.length?" SIGMOID":choice==OPS.length+1?" LOG1P_ABS":" "+right+" "+OPS[choice]);
            index=x/(OPS.length+2);
            String swap=left;left=right;right=swap;
        }
        // Alternate operands at deeper levels. The first operation must combine different inputs.
        String first=primary;
        String[] tokens=suffix.toString().trim().split(" ");
        for(String token:tokens)if("L".equals(token)||"R".equals(token)){first="L".equals(token)?"R":"L";break;}
        return first+suffix;
    }
    static RuleProgramR24 expand(Design d,long variant) {
        if(variant<0)throw new IllegalArgumentException("GRAMMAR_VARIANT");
        if(variant==0)return new RuleProgramR24(d.skeleton);
        int[] pair=RuleProgramR24.pair(variant-1);
        String l=branch(pair[0]-1,"L","R"),r=branch(pair[1]-1,"R","L");
        StringJoiner output=new StringJoiner(" ");
        for(String token:d.skeleton.split(" "))output.add(token.equals("L")?l:token.equals("R")?r:token);
        return new RuleProgramR24(output.toString());
    }
    private static boolean separated(double a,double b){
        return Double.isFinite(a)&&Double.isFinite(b)
                &&Math.abs(a-b)>1e-11*Math.max(1,Math.max(Math.abs(a),Math.abs(b)));
    }
    static Value scalar(double x,boolean valid){return new Value(new double[]{x},new boolean[]{valid});}
    /** A deterministic operator sanity check, never the label-dependent
     * behavior digest. Constant, single-input and masked-only constructions fail. */
    static String witness(RuleProgramR24 program){
        double[] x={-1.75,-.3125,0,.125,.875,2.125};
        double[][] observed=new double[x.length][x.length];
        boolean l=false,r=false;StringBuilder trace=new StringBuilder("SCALAR_COORDINATES_1");
        for(int i=0;i<x.length;i++)for(int j=0;j<x.length;j++){
            Value v=program.evaluate(scalar(x[i],true),scalar(x[j],true));
            if(v.present[0]&&!Double.isFinite(v.x[0]))throw new IllegalArgumentException("GRAMMAR_NONFINITE");
            String key=v.present[0]?Double.toHexString(v.x[0]==0?0:v.x[0]):"?";
            trace.append('|').append(key);
            double y=v.present[0]?v.x[0]:Double.NaN;observed[i][j]=y;
            // Vary one coordinate at a time. A division mask and the last
            // few floating-point bits are not evidence of an active input.
            for(int k=0;k<i&&!l;k++)l=separated(observed[k][j],y);
            for(int k=0;k<j&&!r;k++)r=separated(observed[i][k],y);
        }
        if(!l||!r)throw new IllegalArgumentException("GRAMMAR_INACTIVE_INPUT");
        return hash(trace.toString());
    }
}
