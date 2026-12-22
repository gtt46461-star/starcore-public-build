package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * A deliberately conservative taxonomy, separate from policy identity.
 * A new program is not necessarily a new structure. A new structure has
 * no standing as an effective strategy until its own paired evaluation.
 * Source and window choices, coefficient changes and fitted thresholds
 * cannot mint families. Nor can a classification, lagged pick, recency,
 * or any recombination of just those features.
 */
final class FormulaMechanismR24 {
    static final String KEY="R24_RELATION_GRAPH_1";
    static final String BOUND="R24_RELATION_GRAPH_AT_TARGET_2";
    final String relation,idea,strategy,taxonomy;
    final boolean substantive;
    FormulaMechanismR24(PolicySpecR27 spec){this(spec,false);}
    static FormulaMechanismR24 replay(PolicySpecR27 spec,Object revision){
        var result=new FormulaMechanismR24(spec,KEY.equals(revision));
        if(!result.taxonomy.equals(revision))throw new IllegalArgumentException("R24_SOURCE_BINDING_MISMATCH");
        return result;
    }
    private FormulaMechanismR24(PolicySpecR27 spec,boolean previous){
        Node ast=previous?spec.ast:SourceBindingR24.project(spec.ast,spec.position,true);
        taxonomy=ast==spec.ast?KEY:BOUND;
        substantive=substantive(spec,ast);
        if(!substantive){relation="DESCRIPTOR_OR_CONTROL";idea=strategy="";return;}
        relation=describe(ast,true);
        idea=HashingSU1.fields(KEY,"IDEA",relation);
        strategy=HashingSU1.fields(KEY,"STRATEGY",idea,describe(ast,false));
    }
    static boolean structural(PolicySpecR27 spec){
        return substantive(spec,SourceBindingR24.project(spec.ast,spec.position,true));
    }
    static final String DESCRIPTOR_ONLY="DESCRIPTOR_ONLY_NO_STRUCTURAL_FORMULA";
    /** A descriptive baseline may be measured and plotted but cannot be
     * promoted into an action. Historical engines and a bound model still
     * require every one of their original, separate receipts. */
    static boolean applicationInput(PolicySpecR27 spec){
        if(spec==null||spec.ast==null||spec.rule==PolicySpecR27.Rule.RANDOM||
                PolicyContractR30.controlOnly(spec))return false;
        Node n=SourceBindingR24.project(spec.ast,spec.position,true);
        if(substantive(spec,n))return true;
        for(Node leaf:PolicyAstR27.nodes(n)){
            switch(leaf.op){
                case "family":case "model_surface":
                case "set_intersection":case "set_intersection_when_repeat":return true;
            }
        }
        return false;
    }
    private static boolean substantive(PolicySpecR27 spec,Node ast){
        return spec.rule!=PolicySpecR27.Rule.RANDOM&&hasRelation(ast);
    }
    static boolean hasRelation(Node node){
        if(OrthogonalPathR24.accepts(node.op))return OrthogonalPathR24.legal(node);
        if(MatrixProgramR24.head(node.op))return MatrixProgramR24.valid(node);
        if(BoardProgramR24.kind(node.op))return BoardProgramR24.valid(node);
        if(SubsetTransportR24.kind(node.op))return SubsetTransportR24.valid(node);
        switch(node.op){
            case "perm_route":case "renewal_odds":case "expert_share":case "route_mlp":
            case ReceiptStreamR24.ROUTE:case ReceiptStreamR24.NET:case ReceiptStreamR24.MATCH:case ReceiptStreamR24.PATH:
            case ReceiptMatrixR24.TRANSITION:case ReceiptMatrixR24.ORBIT:
            case OrbitSpectrumR24.MOMENTS:case OrbitSpectrumR24.MOVING:
            case OrbitSpectrumR24.KERNEL:case OrbitSpectrumR24.TRANSPORT:
            case LagWordR24.SYMMETRIC:case LagWordR24.ALTERNATING:
            case TripleRuleR24.SLOT:case TripleRuleR24.TURN:
            case RelationCircuitR24.SWAP:case RelationCircuitR24.CYCLE:
            case MotionWordR24.INNER:case MotionWordR24.OUTER:
            case "slot_word":case "slot_cycle":
            case "regime_transport":case "slot_match":case "path_lift":case "trans1":case "trans2":case "crosscond":
            case "knn":return true;
            // Fixed/opaque families remain operable. Their contents
            // cannot be attributed to a newly discovered expression.
            case "family":case "model_surface":return false;
            default:for(Node child:node.kids)if(hasRelation(child))return true;
        }
        return false;
    }
    private static String pathFamily(String group,Node n,boolean broad){
        return broad?group:group+"("+PermutationWordR24.shape(PermutationWordR24.PATH,n.kids[0].ints[1])+")";
    }
    static String describe(Node n,boolean broad){
        if(OrthogonalPathR24.accepts(n.op)){
            String relation=OrthogonalPathR24.family(n);
            return broad?relation.substring(0,relation.indexOf('(')):relation;
        }
        if(BoardProgramR24.kind(n.op))return BoardProgramR24.relation(n,broad);
        if(MatrixProgramR24.head(n.op))return MatrixProgramR24.topology(n,broad);
        if(SubsetTransportR24.kind(n.op)){
            String law=SubsetTransportR24.PAIR.equals(n.op)?"PAIR_RESIDUAL_ALLOCATION":"THIRD_ORDER_RESIDUAL_ALLOCATION";
            return broad?law:law+"("+SubsetTransportR24.shape(n)+")";
        }
        if(n.leaf()){
            switch(n.op){
                case "trans1":case "trans2":return "CONDITIONAL_TRANSITION";
                // Updating the receipt clock alone never creates a family.
                case ReceiptStreamR24.ROUTE:case ReceiptStreamR24.NET:case ReceiptStreamR24.MATCH:case ReceiptStreamR24.PATH:
                    return ReceiptStreamR24.underlying(n.op);
                case ReceiptMatrixR24.ORBIT:return "CYCLE_CONDITIONED_TRANSPORT";
                // Better receipt handling alone cannot mint a new family.
                case ReceiptMatrixR24.TRANSITION:
                case "crosscond":return broad?"CONDITIONAL_TRANSITION":"CROSS_CONDITION";
                case "freq":case "freqnb":case "fdecay":case "bigsmall":case "oddeven":
                case "sumbucket":case "regime":case "neighbor":return "DESCRIPTOR";
                case "gap":case "gaprank":case "meangap":return "AGE";
                case LagWordR24.SYMMETRIC:case LagWordR24.ALTERNATING:{
                    String action=LagWordR24.SYMMETRIC.equals(n.op)?"UNDIRECTED_PAIR_INCIDENCE":"EXTERIOR_CYCLE_ALIGNMENT";
                    return broad?action:action+"("+LagWordR24.topology(LagWordR24.word(n))+")";
                }
                case TripleRuleR24.SLOT:case TripleRuleR24.TURN:{
                    String action=TripleRuleR24.SLOT.equals(n.op)?"CONDITIONAL_SLOT_INTERACTION":"ORDERED_TRIANGLE_TRANSPORT";
                    return broad?action:action+"("+TripleRuleR24.topology(TripleRuleR24.rule(n))+")";
                }
                case RelationCircuitR24.SWAP:case RelationCircuitR24.CYCLE:{
                    String action=RelationCircuitR24.SWAP.equals(n.op)?"TWO_EDGE_CONDITIONAL_EXCHANGE":"THREE_EDGE_ORIENTED_ROTATION";
                    return broad?action:action+"("+RelationCircuitR24.form(RelationCircuitR24.word(n),true)+")";
                }
                case MotionWordR24.OUTER:case MotionWordR24.INNER:{
                    String action=MotionWordR24.OUTER.equals(n.op)?"MATCHED_TENSOR_CORRESPONDENCE":"PULLED_BACK_ASSIGNMENT";
                    return broad?action:action+"("+MotionWordR24.text(n.ints[0],n.ints[1],true)+")";
                }
                case OrbitSpectrumR24.MOMENTS:case OrbitSpectrumR24.MOVING:
                case OrbitSpectrumR24.KERNEL:case OrbitSpectrumR24.TRANSPORT:{
                    String law=OrbitSpectrumR24.KERNEL.equals(OrbitSpectrumR24.channel(n.op))?"ASSIGNMENT_RECURRENCE":"CONJUGATE_TRANSPORT";
                    return broad?law:law+(OrbitSpectrumR24.enriched(n.op)?"_CONDITIONAL_DENSITY":"")
                            +"("+OrbitSpectrumR24.shape(n.op,n.ints[1])+")";
                }
                case "cross":case "repeat":return "LAG_INDICATOR";
                case "family":case "model_surface":return "FIXED_INPUT";
                case "c":return "";
                default:return n.op;
            }
        }
        switch(n.op){
            case "neg":case "softmax":case "rank":case "zscore":case "sigmoid":
            case "tanh":case "log1p":case "sqrt":return describe(n.kids[0],broad);
            case "if":{
                String gate=describe(n.kids[0],broad);
                String x=describe(n.kids[2],broad),y=describe(n.kids[3],broad);
                // Sign and branch ordering do not change the hypothesis.
                return "SPLIT("+gate+","+(x.compareTo(y)<0?x+","+y:y+","+x)+")";
            }
            case TrajectoryTreeR24.OFFSET:return pathFamily("RELATIVE_MOVEMENT_TREE",n,broad);
            case TrajectoryTreeR24.ENCOUNTER:return pathFamily("ENCOUNTER_RETURN_TREE",n,broad);
            case DrawAlgebraR24.EVEN:return pathFamily("SYMMETRIC_PAIR_FIELD",n,broad);
            case DrawAlgebraR24.ODD:return pathFamily("ORIENTED_CIRCULATION_FIELD",n,broad);
            case HankelScreenR24.POINT:case HankelScreenR24.PATH:
                return (HankelScreenR24.POINT.equals(n.op)?"HANKEL_SYMMETRIC":"HANKEL_EXTERIOR")
                        +"("+describe(n.kids[0],broad)+","+describe(n.kids[1],broad)+")";
            case AllocationPolicyR24.PAIR:case AllocationPolicyR24.CYCLE:
                return (AllocationPolicyR24.PAIR.equals(n.op)?"CONDITIONAL_SWAP_PRODUCT":"CYCLIC_CONTRACTION")
                        +"("+describe(n.kids[0],broad)+","+describe(n.kids[1],broad)+")";
            case FactorLawR24.RANK:case FactorLawR24.PATH:case FactorLawR24.TRIPLE:
                return "LEARNED_CONDITIONAL_PARTITION("+describe(PolicyAstR27.op(FactorLawR24.source(n.op),n.kids),broad)+")";
            case RankSurfaceR24.TENSOR:
                return "CONDITIONAL_THIRD_ORDER("+describe(n.kids[0],broad)+","+describe(n.kids[1],broad)
                        +","+describe(n.kids[2],broad)+")";
            case RankSurfaceR24.JOINT:case RankSurfaceR24.AREA:
                return (RankSurfaceR24.AREA.equals(n.op)?"ORIENTED_RANK_PATH":"ORTHOGONAL_RANK_SURFACE")
                        +"("+describe(n.kids[0],broad)+","+describe(n.kids[1],broad)+")";
            case ArrivalPathR24.PATH:return "MARGINAL_TRANSITION("+describe(n.kids[0],broad)+")";
            case ArrivalPathR24.WINDOW:return describe(n.kids[0],broad);
            case ActionSetR24.COVER:case ActionSetR24.EXCHANGE:case ActionSetR24.INNOVATION:case ActionSetR24.ASSIGN:case ActionSetR24.PAIRED:case ActionSetR24.RELATION:case ActionSetR24.RESPONSE:case ActionSetR24.PARTITION:{
                String a=describe(n.kids[0],broad),v=describe(n.kids[1],broad);
                String pair=a.compareTo(v)<0?a+","+v:v+","+a;
                String target=ActionSetR24.COVER.equals(n.op)?"TOPSET_COVERAGE":ActionSetR24.ASSIGN.equals(n.op)?"BIRKHOFF_ASSIGNMENT":ActionSetR24.PAIRED.equals(n.op)?"CONDITIONAL_RANK_PROJECTION":ActionSetR24.RELATION.equals(n.op)?"CROSS_INTERVAL_KERNEL":ActionSetR24.RESPONSE.equals(n.op)?"RESIDUAL_REGRESSION":ActionSetR24.INNOVATION.equals(n.op)?"INNOVATION_TRANSPORT":ActionSetR24.PARTITION.equals(n.op)?"RECURSIVE_CONDITIONAL_ODDS":"BOUNDARY_EXCHANGE";
                return target+"("+pair+(broad?"":","+OrbitSpectrumR24.shape(OrbitSpectrumR24.TRANSPORT,ActionSetR24.address(n,3)))+")";
            }
            case FlowPolicyR24.TREE:return "POSITION_FLOW_CONDITIONAL_TREE("+describe(n.kids[0],broad)+")";
            case FlowPolicyR24.PROJECTION:return "POSITION_FLOW_FISHER_SYSTEM("+describe(n.kids[0],broad)+")";
            case RankTransportR24.TENSOR:case RankTransportR24.WALK:
                return (RankTransportR24.TENSOR.equals(n.op)?"RANK_TENSOR":"RANK_WALK")
                        +"(CLOCK="+describe(n.kids[0],broad)+",ORDER="+describe(n.kids[1],broad)+")";
            case RankResponseR24.TIME:case RankResponseR24.ORDER:
            case RankResponseR24.OP:return "CONDITIONAL_RANK_CALIBRATION("+describe(n.kids[0],broad)+")";
            case ClockExchangeR24.NAME:return "PAIRED_CALENDAR_EXCHANGE("+describe(n.kids[0],broad)+")";
            case RankDestinationR24.OP:return "RANK_DESTINATION_ASSIGNMENT("+describe(n.kids[0],broad)+")";
            case EpisodeRankR24.GUARDED:
            case EpisodeRankR24.OP:return "RANK_RENEWAL("+describe(n.kids[0],broad)+")";
            case OpportunityClockR24.OP:
            case PairedClockR24.OP:
            case BoundaryRankR24.OP:{
                String a=describe(n.kids[0],broad),b=describe(n.kids[1],broad);
                return "PAIRWISE_BOUNDARY("+ (a.compareTo(b)<0?a+","+b:b+","+a) +")";
            }
            case SwitchTreeR24.OP:{
                String a=describe(n.kids[0],broad),b=describe(n.kids[1],broad);
                return "SWITCH_CONTEXT("+ (a.compareTo(b)<0?a+","+b:b+","+a) +")";
            }
            case RankPartitionR24.OP:return "RANK_PARTITION("+describe(n.kids[0],broad)+","+
                    describe(n.kids[1],broad)+","+describe(n.kids[2],broad)+")";
            case SlateCreditR24.OP:return "SLATE_DISAGREEMENT("+describe(n.kids[0],broad)+","+
                    describe(n.kids[1],broad)+","+describe(n.kids[2],broad)+")";
            case RankTableR24.OP:{
                String a=describe(n.kids[0],broad),b=describe(n.kids[1],broad);
                return "CONDITIONAL_RANK("+ (a.compareTo(b)<0?a+","+b:b+","+a) +")";
            }
            case BranchUpdateR24.STATE:case "adapt":return "ONLINE("+describe(n.kids[0],broad)+")";
        }
        String op=operator(n);
        SortedSet<String> parts=new TreeSet<>();
        for(Node k:n.kids)collect(k,op,parts,broad);
        if(parts.isEmpty())return "";
        if(n.kids.length>1&&parts.size()==1)return parts.first();
        return op+"("+String.join(",",parts)+")";
    }
    private static String operator(Node n){
        switch(n.op){
            case "mix":case "sub":case "add":return "CONTRAST";
            case "min":case "max":return "ENVELOPE";
            case "mul":return "INTERACTION";
            default:return n.op;
        }
    }
    private static void collect(Node k,String op,SortedSet<String> into,boolean broad){
        if(k.kids.length==2&&operator(k).equals(op)&&!"div".equals(op)){
            for(Node child:k.kids)collect(child,op,into,broad);
        }else{
            String s=describe(k,broad);if(!s.isEmpty())into.add(s);
        }
    }
    void describe(Map<String,Object> m){
        m.put("taxonomy",taxonomy);m.put("mechanism",relation);m.put("hasRelation",substantive);
        m.put("ideaKey",idea);m.put("strategyKey",strategy);
    }
}
