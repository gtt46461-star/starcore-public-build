package com.ethk3.novaonepro.strategyv2;
import java.util.*;
/** Additive namespaces keep old APK cursors and parsers usable. No certificate authority is created. */
public final class RepairCompatibilityR30R1 {
 private RepairCompatibilityR30R1(){}public static final String ACTIVE="ACTIVE_REPAIR1",OBSERVE="OBSERVE_REPAIR1",OBSERVE_RETIRED="OBSERVE_REPAIR1_RETIRED";
 public static boolean active(String status){return "ACTIVE".equals(status)||ACTIVE.equals(status);}
 // A previous parser can read only its original instruction vocabulary
 // and four selectors. Explicitly opting old instructions in also protects
 // new composite operators with entirely old leaves from legacy loaders.
 private static final Set<String> ORIGINAL=Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
    "c","freq","fdecay","freqnb","gap","gaprank","meangap","trans1","trans2","cross","crosscond",
    "repeat","neighbor","oddeven","bigsmall","sumbucket","regime","knn","family","model_surface","randu",
    "neg","abs","log1p","sqrt","sigmoid","tanh","rank","zscore","lagdiff","add","sub","mul",
    "div","max","min","softmax","ema","mix","if")));
 public static boolean requiresNewParser(PolicySpecR27 p){
    switch(p.rule){
      case MARGIN:case ALWAYS:case RANDOM:case QUANTILE:break;
      default:return true;
    }
    for(PolicyAstR27.Node n:PolicyAstR27.nodes(p.ast))if(!ORIGINAL.contains(n.op))return true;
    return false;
 }
 public static String activeStatus(PolicySpecR27 p){return requiresNewParser(p)?ACTIVE:"ACTIVE";}
 public static String observerStatus(PolicySpecR27 p){return requiresNewParser(p)?OBSERVE:"OBSERVE";}
 /** Preserve the original JSON separately at the caller before using this explicit development-boundary recovery. */
 @SuppressWarnings("unchecked") public static EvolutionLoopR27 restoreBoundary(String original,EvolutionLoopR27.Config cfg,FeatureCacheR27 cache,EvolutionLoopR27.Sink sink,EvolutionLoopR27.Clock clock){Map<String,Object> s=(Map<String,Object>)JsonR27.parse(original);if(cache.data.datasetHash.equals(s.get("datasetHash")))throw new IllegalArgumentException("BOUNDARY_RECOVERY_REQUIRES_CHANGED_INPUT");s.put("step",1L);s.put("generation",((Number)s.get("generation")).longValue()+1);s.put("pending",Collections.emptyList());s.remove("frozenConfirmation");s.put("confirmationDispatched",false);return EvolutionLoopR27.restore(JsonR27.write(s),cfg,cache,sink,clock);}
}
