package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BranchTrialR24Test.*;
import static com.ethk3.novaonepro.strategyv2.BranchScheduleR24.*;

@SuppressWarnings("unchecked")
public class BranchScheduleR24Test {
    private static final class Recorder extends R27BirthGateTest.Recorder {
        final List<Map<String,Object>> records = new ArrayList<>();
        final Map<String,Integer> lostRound = new LinkedHashMap<>();
        @Override public void policy(PolicySpecR27 s,String status,String reason,int gen,String dataset) {
            super.policy(s,status,reason,gen,dataset);
            if ("RETIRED".equals(status) && reason!=null && reason.matches("R[012]:.+"))
                assertNull(lostRound.put(s.policyHash()+"@"+gen,reason.charAt(1)-'0'));
        }
        @Override public void generation(Map<String,Object> record) { records.add(record); }
    }
    static EvolutionLoopR27.Config config() {
        EvolutionLoopR27.Config cfg = new EvolutionLoopR27.Config();
        cfg.births=56;
        return cfg;
    }
    static void addArchive(EvolutionLoopR27 loop, PolicySpecR27 a, PolicySpecR27 b) {
        loop.archive.put(1,new EliteArchiveR27.Elite(a,0,a.temperature));
        loop.archive.put(2,new EliteArchiveR27.Elite(b,0,b.temperature));
    }
    static Map<String,Object> read(EvolutionLoopR27 loop) {
        return (Map<String,Object>)JsonR27.parse(loop.snapshot());
    }
    static Map<String,Object> body(Map<String,Object> snapshot, String key) {
        Map<String,Object> seal = (Map<String,Object>)snapshot.get(key);
        assertNotNull(key,seal);
        return (Map<String,Object>)seal.get("record");
    }
    static EvolutionLoopR27 reopen(EvolutionLoopR27 original, EvolutionLoopR27.Config cfg,
                                    FeatureCacheR27 f, Recorder rec) {
        String encoded = original.snapshot();
        original.close();
        return EvolutionLoopR27.restore(encoded,cfg,f,rec,()->0L);
    }
    @Test public void actualBirthGateResumesAgainstTheSameProgramsAndNoSecondBudgetDebit() {
        checkRestart(true);
        checkRestart(false);
    }
    private void checkRestart(boolean forceAll) {
        EvolutionLoopR27.Config cfg = config();
        Recorder rec = new Recorder();
        try (FeatureCacheR27 f = new FeatureCacheR27(data(true))) {
            EvolutionLoopR27 loop = new EvolutionLoopR27(cfg,f,rec,()->0L);
            try {
                loop.generation = 1;
                PolicySpecR27 a=signalParent(1,.6), b=signalParent(2,.6);
                if (!forceAll) {
                    a=a.withSelector(1,PolicySpecR27.Rule.QUANTILE,0,.30,a.meta);
                    b=b.withSelector(1,PolicySpecR27.Rule.QUANTILE,0,.30,b.meta);
                }
                addArchive(loop,a,b);
                loop.step();
                loop.step();
                assertEquals(3,loop.step);
                Map<String,Object> checkpoint = read(loop);
                Map<String,Object> receipt = body(checkpoint,ONLINE);
                assertEquals("REVIEW_AT_BIRTH_GATE",receipt.get("state"));
                String child = (String)receipt.get("child");
                long spent = loop.creation.spentThisGeneration();
                // The new TRAIN induction and the existing branch replay
                // each reserve their own work in the shared generation.
                Map<String,Object> search=(Map<String,Object>)checkpoint.get(InductionLedgerR24.KEY);
                Map<String,Object> trial=(Map<String,Object>)search.get("trial");
                long induction=SymbolicInductionR24.units(loop.context(),4);
                assertEquals(induction,((Map<?,?>)trial.get("fit")).get("reservedCost"));
                long original=((Number)receipt.get("reservedNodeRows")).longValue();
                assertTrue(original>0);
                // All proposals consume the same budget before admission.
                // Check each term, including the new rank interaction. This
                // must still be identical across the original cold restart.
                var stats=(Map<?,?>)checkpoint.get("genStats");
                var rank=(Map<?,?>)stats.get(JointStudyR24.KEY);
                assertNotNull(rank);
                assertNotEquals("BUDGET_WAIT",rank.get("state"));
                long interaction=JointStudyR24.cost(loop.context());
                assertEquals(interaction,((Number)rank.get("units")).longValue());
                var boundary=(Map<?,?>)stats.get(BoundaryStudyR24.KEY);
                assertNotNull(boundary);
                assertNotEquals("BUDGET_WAIT",boundary.get("state"));
                long pairwise=BoundaryStudyR24.cost(loop.context());
                assertEquals(pairwise,((Number)boundary.get("units")).longValue());
                var motion=(Map<?,?>)stats.get(MotionLineageR24.PLAN);
                assertNotNull(motion);
                assertEquals(MotionWordR24.INNER,motion.get("law"));
                assertNotEquals("BUDGET_WAIT",motion.get("state"));
                // Independent price of the three TRAIN reconstructions,
                // cold execution and two 25-control reviews. Count each
                // operation exactly once across a restored gate.
                SplitR27 split=loop.context().split;
                int fit=split.trainTo,end=split.selectTo;
                int stop=fit-Math.min(512,split.trainSize()/4);
                long inner=114688L+8192,outer=311296L+8192;
                long dictionary=126L*(4096L*(stop-split.trainFrom)+524288L);
                long inductionCost=3*(dictionary+8192L*stop+2*inner*fit);
                long reviewCost=(25*inner+outer+8192)*end+ChronologyControlR24.units(end-fit);
                long motionCost=inductionCost+inner*end+2*reviewCost;
                assertEquals(motionCost,((Number)motion.get("cost")).longValue());
                long itemized=0;
                for(Object term:(List<?>)motion.get("operations")){
                    long cost=((Number)term).longValue();
                    assertTrue(cost>0&&cost<=cfg.creationSliceUnits);
                    itemized+=cost;
                }
                assertEquals(motionCost,itemized);
                var exchange=(Map<?,?>)stats.get(CircuitLineageR24.PLAN);
                assertNotNull(exchange);
                assertEquals(RelationCircuitR24.CYCLE,exchange.get("law"));
                assertNotEquals("BUDGET_WAIT",exchange.get("state"));
                // Two contraction banks, four resolvers, predicate
                // induction and each separate issue stream. A replay
                // must not charge any of these operations a second time.
                long selector=RuleInductionR24.WORK+RuleTensorR24.WORK+4L*(ChoiceGeometryR24.MAX_WORK+2048);
                long stream=423936L+16384;
                long formation=(16384L+2*393216L+4*65536L)*stop+selector*fit+stream*(stop+3*fit);
                long panel=stream*(4+32)*end+ChronologyControlR24.units(end-fit)+16384L*end;
                long expected=3*formation+stream*end+2*panel;
                long entered=0;
                for(Object term:(List<?>)exchange.get("operations")){
                    long charge=((Number)term).longValue();
                    assertTrue(charge>0&&charge<=cfg.creationSliceUnits);entered+=charge;
                }
                assertEquals(expected,entered);
                assertEquals(expected,((Number)exchange.get("cost")).longValue());
                // Compare independent totals to both receipts and every
                // operation. TRAIN discovery is paid even if a proposal
                // does not transfer. COLD reopening must add zero.
                long calendar=ChronologyControlR24.units(end-fit);
                long extra=0;
                for(int arm=0;arm<2;arm++){
                    boolean triple=arm==1;
                    var plan=(Map<?,?>)stats.get(triple?TripleLineageR24.PLAN:LagLineageR24.PLAN);
                    assertNotNull(plan);assertNotEquals("BUDGET_WAIT",plan.get("state"));
                    int controls=triple?28:15;
                    assertEquals(controls,triple?TripleStudyR24.ARMS.size():LagStudyR24.ARMS.size());
                    long work=(triple?131072L:81920L)+16384L;
                    long scan=triple?1048576L*(stop/3+1)+134217728L+65536L*stop:196608L*stop;
                    long train=scan+selector*fit+work*(stop+3L*fit);
                    long eval=work*end;
                    long total=3*train+eval+2*((7+controls)*eval+calendar+16384L*end);
                    long seenCost=0;
                    for(Object value:(List<?>)plan.get("operations")){
                        long charge=((Number)value).longValue();
                        assertTrue(charge>0&&charge<=cfg.creationSliceUnits);seenCost+=charge;
                    }
                    assertEquals(total,seenCost);
                    assertEquals(total,((Number)plan.get("cost")).longValue());
                    extra+=total;
                }
                var plans=(List<?>)stats.get(MatrixLineageR24.PLAN);
                assertNotNull(plans);assertFalse(plans.isEmpty());
                int depth=loop.gateMaxDepth,terms=Math.min(40,1<<(depth-1));
                int tries=7+Math.max(1,31-Integer.numberOfLeadingZeros(stop))-2+depth;
                long step=147456L+65536L+49152L+73728L+114688L+3*12288L+65536L+4096L+40*2048L+8192L;
                long price=3*(stop*(196608L+tries*(8192L+terms*2048L)+step)+fit*(selector+4*step+131072L))
                        +2*((terms+34)*end*step+calendar)+end*step;
                for(Object object:plans){
                    var item=(Map<?,?>)object;
                    assertNotEquals("BUDGET_WAIT",item.get("state"));
                    assertEquals(price,((Number)item.get("cost")).longValue());
                    int stopPages=(stop+4095)/4096,fitPages=(fit+4095)/4096,endPages=(end+4095)/4096;
                    assertEquals(3*(3+tries+stopPages+4*fitPages)+2*((terms+34)*endPages+1)+endPages,
                            ((Number)item.get("slices")).intValue());
                    assertTrue(((Number)item.get("peak")).longValue()<=cfg.creationSliceUnits);
                    extra+=price;
                }
                // Three-source induction reserves two event matrices,
                // two streams, a regime switch, slate feedback, fitting
                // and the independent source projection. Never charge the
                // same study again when resuming the birth gate.
                var sources=(List<?>)stats.get(CouplingGrowthR24.KEY);
                assertNotNull(sources);assertFalse(sources.isEmpty());
                var groups=(List<?>)stats.get(SubsetGrowthR24.KEY);
                assertNotNull(groups);assertFalse(groups.isEmpty());
                long projection=8192L*fit+4194304L;
                for(Object raw:groups){
                    Map<?,?> group=(Map<?,?>)raw;
                    assertEquals(1,((Number)group.get("generation")).intValue());
                    assertEquals("H_TRAIN",group.get("scope"));
                    assertEquals(projection,((Number)group.get("units")).longValue());
                    assertTrue(projection>0&&projection<=cfg.creationSliceUnits);
                    extra+=projection;
                }
                long axes=(2*4096L+2*16384L+4096L+12288L+16384L+32768L)*fit;
                for(Object raw:sources){
                    Map<?,?> source=(Map<?,?>)raw;
                    assertTrue(List.of("I01","I02").contains(source.get("family")));
                    assertEquals(1,((Number)source.get("generation")).intValue());
                    assertEquals("H_TRAIN",source.get("scope"));
                    long axesPrice=axes;
                    if(FieldAxesR24.ABI.equals(source.get("probe"))){
                        axesPrice=65536L*fit+4194304L;
                        assertEquals(1023L,source.get("positions"));assertEquals(0L,source.get("target"));
                        assertEquals(Boolean.FALSE,source.get("formal"));
                        assertEquals(Boolean.FALSE,source.get("independent"));
                        if(source.get(FieldDuelR24.KEY) instanceof Map){
                            var duel=(Map<?,?>)source.get(FieldDuelR24.KEY);
                            assertEquals(FieldDuelR24.ABI,duel.get("abi"));
                            assertEquals("H_TRAIN",duel.get("scope"));
                            assertNotEquals(duel.get("prior"),duel.get("proposal"));
                            if(duel.containsKey("units")){
                                // The endpoints can independently select either
                                // version. Derive the debit from their sealed ASTs.
                                long fee=0;int billed=0;
                                for(Object entry:(List<?>)stats.get(BoardGrowthR24.KEY)){
                                    var endpoint=(Map<?,?>)entry;
                                    if(!source.get("family").equals(endpoint.get("family"))||
                                            !endpoint.containsKey("pathRole"))continue;
                                    var node=PolicyAstR27.parse((String)endpoint.get("program"));
                                    assertTrue(node.ints[0]>=(1<<30));
                                    fee+=node.ints[1]>=(1<<30)?49152L:32768L;billed++;
                                }
                                assertEquals(2,billed);
                                long compare=(2L*(32768+1)+fee+64)*split.trainSize();
                                assertEquals(compare,duel.get("units"));extra+=compare;
                                var firstBlock=BoardActionPairR24.Window.read(duel.get("early"));
                                var secondBlock=BoardActionPairR24.Window.read(duel.get("late"));
                                boolean joint=FieldDuelR24.accept(firstBlock,secondBlock);
                                assertEquals(joint?"JOINT_BOTH_BLOCKS":"KEEP_PRIOR",duel.get("state"));
                                assertEquals(duel.get(joint?"proposal":"prior"),source.get("policy"));
                            }else assertEquals("WAIT_BUDGET",duel.get("state"));
                        }
                    }
                    assertEquals(axesPrice,((Number)source.get("units")).longValue());
                    assertTrue(axesPrice>0&&axesPrice<=cfg.creationSliceUnits);
                    extra+=axesPrice;
                }
                // Every admitted whole-board proposal and optional preference
                // pass has an independent price, including a rejected design.
                var boards=(List<?>)stats.get(BoardGrowthR24.KEY);
                assertNotNull(boards);
                int orderedSearches=0;
                Set<String> channels=new HashSet<>();
                for(var x:boards){
                    var grant=(Map<?,?>)x;
                    String family=(String)grant.get("family");
                    channels.add(family);
                    assertEquals("H_TRAIN",grant.get("scope"));
                    assertEquals(1L,grant.get("generation"));
                    assertEquals(1023L,grant.get("positions"));
                    assertEquals(Boolean.FALSE,grant.get("formal"));
                    assertEquals(Boolean.FALSE,grant.get("independent"));
                    boolean errors="field_innovation".equals(grant.get("domain"));
                    boolean shared=family.equals("I04")&&!errors;
                    assertEquals(shared,"GENERAL".equals(grant.get("domain")));
                    String domain=(String)grant.get("domain");
                    assertEquals(family,shared?"I04":BoardProgramR24.family(domain));
                    // I06 contains both a transition model and a paid
                    // branching search. I05 likewise has two separate costs.
                    // Check the published opcode; never infer cost from debit.
                    boolean local=errors||Set.of("field_local","field_monodromy","field_contraction",
                            "field_partition","field_composition","field_order","field_contrast","field_motif","field_cohort","field_atomnet",
                            "field_rectangle_odds","field_order_effect","field_first_passage","field_exchange_regret",
                            "field_latent_mode","field_common_component","field_triplet_overlap").contains(domain);
                    assertTrue(local||shared||Set.of("field_transfer","field_switch","field_fragment","field_motion_tree","field_interaction_tree",
                        "field_anchored_cycles","field_inversion_law","field_pair_epochs","field_k3_paired",
                            "field_compatible","field_exchange").contains(domain));
                    boolean renew=domain.equals("field_pair_epochs"),k3=domain.equals("field_k3_paired");
                    if(k3||renew)assertEquals("I06",family);
                    boolean jointTree=domain.equals("field_interaction_tree");
                boolean tree=jointTree||domain.equals("field_motion_tree");
                boolean spectrum=domain.equals("field_anchored_cycles")||domain.equals("field_inversion_law");
                if(spectrum)assertEquals(domain.equals("field_anchored_cycles")?"I02":"I05",family);
                    if(tree)assertEquals("I07",family);
                    // Four whole-field migration regressions in addition to the family operator.
                    String initial=(String)grant.get("trajectoryStart");
                    assertTrue(Set.of("CONTIGUOUS","ORDINAL").contains(initial));
                    boolean first="CONTIGUOUS".equals(initial);
                    long priorPrice=first?32768L:49152L;
                    int switches=0;
                    if(grant.containsKey("laws"))for(var law:(List<?>)grant.get("laws")){
                        var program=PolicyAstR27.parse((String)((List<?>)law).get(0));
                        assertTrue(program.ints[0]>=(1<<30));
                        if((program.ints[1]>=(1<<30))==first)switches++;
                    }
                    assertEquals(first&&"NEW_PATH".equals(grant.get("ordinalControlState"))?1:0,switches);
                    long unit=priorPrice+(k3?81920L:jointTree?73728L:(errors||renew||tree||spectrum)?65536L:32768L);
                    long design=2L*(shared?5L:3L)*unit*split.trainSize();
                    if(tree&&grant.containsKey("conditionalTransportAxes")){
                        assertEquals(6,((List<?>)grant.get("conditionalTransportAxes")).size());
                        design+=(jointTree?81920L:65536L)*split.trainSize();
                }
                if(spectrum&&grant.containsKey("spectrumDiscoveryR24")){
                    assertEquals(7,((List<?>)grant.get("spectrumDiscoveryR24")).size());
                    design+=65536L*split.trainSize();
                    }
                    assertEquals(design,grant.get("units"));
                    assertTrue(design>0&&design<=cfg.creationSliceUnits);
                    extra+=design;
                    if(grant.containsKey("orderedDiscoveryUnits")){
                        assertTrue(OrderedMovementR24.accepts(domain));
                        assertEquals(1,++orderedSearches);
                        // Derive the paid depth from the executable proposals,
                        // even if sparse support shortened the fitted path.
                        int reach=1;
                        for(var rawLaw:(List<?>)grant.get("laws")){
                            var node=PolicyAstR27.parse((String)((List<?>)rawLaw).get(0));
                            reach=Math.max(reach,BoardProgramR24.need(node));
                        }
                        assertTrue(reach>=3&&reach<=BoardProgramR24.MAX_LAG+1);
                        List<?> cut=(List<?>)grant.get("cuts");
                        long prefix=(long)cut.get(1)-(long)cut.get(0);
                        long width=2L*reach-1;
                        long work=600L*width*width+prefix*(32L*width*width+200L*width+1000L);
                        assertTrue(work>0&&work<=cfg.creationSliceUnits);
                        assertEquals(work,grant.get("orderedDiscoveryUnits"));
                        extra+=work;
                    }
                    if(grant.containsKey("wordReplayUnits")){
                        assertTrue(OrderedMovementR24.accepts(domain));
                        assertEquals(1,orderedSearches);
                        long work=2L*unit*split.trainSize();
                        assertEquals(work,grant.get("wordReplayUnits"));
                        assertTrue(work>0&&work<=cfg.creationSliceUnits);
                        extra+=work;
                    }
                    if(grant.containsKey("axisStudyUnits")){
                        assertTrue(BoardGeometryR24.supports(domain));
                        List<?> axis=(List<?>)grant.get("geometryPathsR24");
                        assertNotNull(axis);
                        assertEquals(domain,axis.get(1));
                        long height=(long)axis.get(3);
                        assertTrue(height>=3&&height<=32);
                        var boundaries=(List<?>)grant.get("cuts");
                        long rows=(long)boundaries.get(1)-(long)boundaries.get(0);
                        long cost=(8*(height-1)+8*8+12)*(98304L+256L*rows);
                        assertEquals(cost,grant.get("axisStudyUnits"));
                        assertTrue(cost>0&&cost<=cfg.creationSliceUnits);
                        extra+=cost;
                    }
                    if(grant.containsKey("axisReplayUnits")){
                        assertTrue(grant.containsKey("axisStudyUnits"));
                        long cost=2L*unit*split.trainSize();
                        assertEquals(cost,grant.get("axisReplayUnits"));
                        assertTrue(cost>0&&cost<=cfg.creationSliceUnits);
                        extra+=cost;
                    }
                    if(grant.containsKey("relationUnits")){
                        assertTrue(errors);
                        List<?> cut=(List<?>)grant.get("cuts"),lag=(List<?>)grant.get("paths");
                        long prefix=(long)cut.get(1)-(long)cut.get(0);
                        long reach=Math.max(Math.abs((long)lag.get(0)),Math.abs((long)lag.get(1)));
                        long work=(prefix*400L+480000L)*reach;
                        assertEquals(work,grant.get("relationUnits"));
                        assertTrue(work>0&&work<=cfg.creationSliceUnits);
                        extra+=work;
                    }
                    if(grant.containsKey("relationReplayUnits")){
                        assertTrue(grant.containsKey("relationUnits"));
                        long work=2L*unit*split.trainSize();
                        assertEquals(work,grant.get("relationReplayUnits"));
                        assertTrue(work>0&&work<=cfg.creationSliceUnits);
                        extra+=work;
                    }
                    if(grant.containsKey("spectrumControlUnits")){
                    assertTrue(spectrum);
                    var race=(Map<?,?>)grant.get(BoardRaceR24.KEY);
                    var selectedPath=PolicyAstR27.parse((String)race.get("selected"));
                    long travel=selectedPath.ints[1]>=(1<<30)?49152L:32768L;
                    long paid=2L*(32768L+travel)*split.trainSize();
                    assertEquals(paid,grant.get("spectrumControlUnits"));
                    assertTrue(paid>0&&paid<=cfg.creationSliceUnits);
                    extra+=paid;
                }
                if(grant.containsKey("ordinalControlUnits")){
                        assertTrue(first);
                        long charge=2L*(unit-32768L+49152L)*split.trainSize();
                        assertEquals(charge,grant.get("ordinalControlUnits"));
                        assertTrue(charge>0&&charge<=cfg.creationSliceUnits);extra+=charge;
                    }
                    if(grant.containsKey("readoutUnits")){
                        var reference=(Map<?,?>)grant.get(BoardRaceR24.KEY);
                        var selectedNode=PolicyAstR27.parse((String)reference.get("selected"));
                        assertTrue(selectedNode.ints[0]>=(1<<30));
                        long movement=selectedNode.ints[1]>=(1<<30)?49152L:32768L;
                        long selectedUnit=unit-priorPrice+movement;
                        long readout=(errors||renew||k3||tree||spectrum?selectedUnit:movement+(shared?7168L:local?32768L:24576L))*split.trainSize();
                        assertEquals(readout,grant.get("readoutUnits"));
                        assertTrue(readout>0&&readout<=cfg.creationSliceUnits);
                        assertTrue(grant.get("preferenceR24") instanceof Map);
                        extra+=readout;
                        if(grant.get(BoardActionPairR24.KEY) instanceof Map){
                            var pair=(Map<?,?>)grant.get(BoardActionPairR24.KEY);
                            if(pair.containsKey("units")){
                                long validation=(2L*(selectedUnit+1)+64)*split.trainSize();
                                assertEquals(validation,pair.get("units"));
                                assertEquals("H_TRAIN",pair.get("scope"));
                                assertNotEquals(pair.get("original"),pair.get("derived"));
                                extra+=validation;
                            }else assertEquals("WAIT_BUDGET",pair.get("state"));
                        }
                    }
                }
                assertEquals(Set.of("I01","I02","I03","I04","I05","I06","I07","I08","I09","I12","I14","I15","I16","I17","I18","I19","I20"),channels);
                assertEquals(1,orderedSearches);
                assertEquals(original+induction+interaction+pairwise+motionCost+expected+extra,spent);
                receipt.put("state","PARENT_SWAPPED");
                assertThrows(IllegalArgumentException.class, () ->
                        EvolutionLoopR27.restore(JsonR27.write(checkpoint),cfg,f,rec,()->0L));
                loop = reopen(loop,cfg,f,rec);
                assertEquals(JsonR27.write(boards),JsonR27.write(((Map<?,?>)read(loop).get("genStats")).get(BoardGrowthR24.KEY)));
                assertEquals(JsonR27.write(groups),JsonR27.write(((Map<?,?>)read(loop).get("genStats"))
                        .get(SubsetGrowthR24.KEY)));
                assertEquals(JsonR27.write(sources),JsonR27.write(((Map<?,?>)read(loop).get("genStats"))
                        .get(CouplingGrowthR24.KEY)));
                loop.step();
                assertEquals(spent,loop.creation.spentThisGeneration());
                Map<String,Object> after = body(read(loop),ONLINE);
                assertEquals(String.valueOf(after.get("gateReason")),"BORN",after.get("gate"));
                for (Object parent : (List<?>)after.get("parents"))
                    assertTrue(rec.events.contains("L|"+child+"|"+parent+"|FUSION_MEMBER"));
                loop.step();
                loop.step();
                Map<String,Object> selected=body(read(loop),ONLINE);
                if (forceAll) {
                    assertEquals("RETIRED",selected.get("selection"));
                    assertEquals("R0:ACT_RATE_GT_60PCT",selected.get("selectionReason"));
                    assertTrue(rec.events.contains("P|"+child+"|RETIRED"));
                    assertFalse(rec.events.stream().anyMatch(x->x.startsWith("S|"+child+"|")));
                } else {
                    // Whole-trajectory rivals now eliminate this fixed-seed
                    // fusion in the first comparison. It cannot acquire a
                    // completed SELECT tape from a partially evaluated row.
                    assertEquals("RETIRED",selected.get("selection"));
                    assertEquals("R0:BELOW_HALF_BY_PAIRED_U",selected.get("selectionReason"));
                    assertEquals(Integer.valueOf(0),rec.lostRound.get(child+"@1"));
                    assertFalse(rec.events.stream().anyMatch(x->x.startsWith("S|"+child+"|")));
                    assertTrue(rec.events.contains("P|"+child+"|RETIRED"));
                    // Include all final-round losses. Only a fully evaluated
                    // comparison is persisted, exactly once. No holdout credit.
                    // This calendar has under 1500 SELECT opportunities.
                    // No second proportional loss on the identical last
                    // round. RetiredScore35Test checks an actual R2 loss.
                    assertTrue(split.selectSize()<=1500);
                    assertFalse(rec.lostRound.containsValue(2));
                    rec.lostRound.forEach((key,round)->{
                        String hash=key.substring(0,key.indexOf('@'));
                        var scores=rec.events.stream().filter(e->e.startsWith("S|"+hash+"|")).toList();
                        assertEquals(round==2?List.of("S|"+hash+"|"+SplitR27.SELECT):List.of(),scores);
                    });
                    assertFalse(rec.events.contains("P|"+child+"|ACTIVE"));
                    var halving=(Map<?,?>)((Map<?,?>)read(loop).get("genStats")).get(StableSelectionR24.KEY);
                    var rounds=(List<?>)halving.get("rounds");
                    assertEquals(3,rounds.size());
                    assertEquals(SelectionExposureR35.PROTOCOL,halving.get("scope"));
                    var exposureLedger=new SelectionExposureR35.Reader(halving.get("exposure"),f.data.datasetHash,1);
                    int survivingCount=-1,stage=0;
                    for(Object raw:rounds){
                        var roundData=(List<?>)raw;
                        if(survivingCount>=0)assertEquals(survivingCount,((Number)roundData.get(0)).intValue());
                        int passed=((Number)roundData.get(1)).intValue();
                        survivingCount=((Number)roundData.get(2)).intValue();
                        int fresh=exposureLedger.advance(((Number)roundData.get(0)).intValue(),passed);
                        if(stage==0)assertTrue(fresh>0);
                        if(stage==2)assertEquals(0,fresh);
                        assertEquals(fresh>0?(passed+1)/2:passed,survivingCount);
                        assertEquals(((Number)roundData.get(0)).intValue()-survivingCount,
                                Collections.frequency(rec.lostRound.values(),stage++));
                    }
                    assertTrue(survivingCount>0);
                    assertFalse(((List<?>)halving.get("selected")).contains(child));
                }
                loop.step();
                loop.step();
                assertEquals(1,rec.records.size());
                assertEquals(JsonR27.write(body(read(loop),ONLINE)),JsonR27.write(body(rec.records.get(0),ONLINE)));
            } finally { loop.close(); }
        }
    }

    // Positive control with the same frozen parents, draws, gate,
    // selector and promotion criteria. Isolate that existing fusion
    // slot so its survival does not depend on other generators' rosters.
    @Test public void theOriginalPaidBranchSurvivesWhenEvaluatedInItsOwnSlot(){
        var cfg=config();cfg.births=1;cfg.minPerFamily=0;cfg.fusionShare=1;
        cfg.expertShare=cfg.mutationShare=cfg.crossoverShare=0;
        Recorder rec=new Recorder();
        try(var f=new FeatureCacheR27(data(true))){
            var loop=new EvolutionLoopR27(cfg,f,rec,()->0L);
            try{
                loop.generation=1;
                var a=signalParent(1,.6);var b=signalParent(2,.6);
                a=a.withSelector(1,PolicySpecR27.Rule.QUANTILE,0,.30,a.meta);
                b=b.withSelector(1,PolicySpecR27.Rule.QUANTILE,0,.30,b.meta);
                addArchive(loop,a,b);
                loop.step();loop.step();
                var receipt=body(read(loop),ONLINE);
                String child=(String)receipt.get("child");
                assertEquals("REVIEW_AT_BIRTH_GATE",receipt.get("state"));assertNotNull(child);
                long spent=loop.creation.spentThisGeneration();assertTrue(spent>0);
                loop=reopen(loop,cfg,f,rec);
                loop.step();assertEquals(spent,loop.creation.spentThisGeneration());
                var gate=body(read(loop),ONLINE);assertEquals("BORN",gate.get("gate"));
                assertEquals(child,gate.get("child"));
                for(Object parent:(List<?>)gate.get("parents"))
                    assertTrue(rec.events.contains("L|"+child+"|"+parent+"|FUSION_MEMBER"));
                loop.step();loop.step();
                var selected=body(read(loop),ONLINE);
                assertEquals(selected.get("selectionReason")+" "+JsonR27.write(
                        ((Map<?,?>)read(loop).get("genStats")).get(StableSelectionR24.KEY)),
                        "SURVIVED",selected.get("selection"));
                assertTrue(rec.events.stream().anyMatch(x->x.startsWith("S|"+child+"|")));
                loop.step();loop.step();
                assertEquals(1,rec.records.size());
                assertEquals(JsonR27.write(body(read(loop),ONLINE)),JsonR27.write(body(rec.records.get(0),ONLINE)));
            }finally{loop.close();}
        }
    }

    @Test public void exhaustedBudgetDoesNotBuyACandidateOrRegisterASurvivor() {
        ReplayDatasetR27 source = data(true);
        try (FeatureCacheR27 cache = new FeatureCacheR27(source);
             EvalContextR27 ctx = new EvalContextR27(cache,SplitR27.of(source,null),null)) {
            CreationBudgetR31 budget = new CreationBudgetR31(1,2,1);
            BranchScheduleR24 r = attempt(true, Arrays.asList(signalParent(1,.6), signalParent(2,.6)),
                    Collections.emptySet(),ctx,1,2,null,budget);
            assertEquals("DEFERRED_COMPARISON_BUDGET",r.record.get("state"));
            assertEquals(0,budget.spentThisGeneration());
            assertNull(proposed(r));
            assertFalse(r.record.containsKey("comparison"));
        }
    }

    @Test public void threeOrdinaryGenerationsReadFailuresAndKeepTheOriginalIncumbent() {
        EvolutionLoopR27.Config cfg = config();
        // Isolate one pre-existing fusion slot. Original admission, halving, negative
        // controls and confirmation rules are unchanged.
        cfg.births=1; cfg.minPerFamily=0; cfg.fusionShare=1;
        cfg.expertShare=cfg.mutationShare=cfg.crossoverShare=0;
        Recorder rec = new Recorder();
        PolicySpecR27 a=signalParent(1), b=signalParent(2);
        a=a.withSelector(1,PolicySpecR27.Rule.QUANTILE,0,.30,a.meta);
        b=b.withSelector(1,PolicySpecR27.Rule.QUANTILE,0,.30,b.meta);
        try (FeatureCacheR27 f = new FeatureCacheR27(data(true))) {
            EvolutionLoopR27 loop = new EvolutionLoopR27(cfg,f,rec,()->0L);
            try {
                loop.generation=1;
                loop.champion=a;
                EvolutionLoopR27.Member existing = new EvolutionLoopR27.Member();
                existing.spec=a;
                existing.tau=a.temperature;
                existing.island=a.meta.idea;
                loop.population.add(existing);
                addArchive(loop,a,b);
                loop=reopen(loop,cfg,f,rec);
                Set<String> previousChildren=new HashSet<>();
                String prior=null, failure=null, op=null;
                for (int g=1;g<=3;g++) {
                    loop.runGeneration();
                    assertEquals(1,loop.step);
                    assertEquals(g,rec.records.size());
                    Map<String,Object> sealed = (Map<String,Object>)rec.records.get(g-1).get(ONLINE);
                    Map<String,Object> entry = body(rec.records.get(g-1),ONLINE);
                    String operation = String.valueOf(entry.get("operation"))+"-"+entry.get("direction");
                    String state=(String)entry.get("state");
                    String child=(String)entry.get("child");
                    System.out.println("R24_SYNTHETIC_ROUND "+g+" "+operation+" "+state+" "+child+
                            " previous="+entry.get("previousTrial")+" retained="+loop.champion.policyHash());
                    assertEquals(prior,entry.get("previousTrial"));
                    assertEquals(failure,entry.get("previousState"));
                    assertNotEquals(op,operation);
                    assertNotEquals("REVIEW_AT_BIRTH_GATE",state);
                    assertNotNull(entry.get("comparison"));
                    assertTrue(previousChildren.add(child));
                    assertFalse(rec.events.contains("P|"+child+"|BORN"));
                    assertEquals(a.policyHash(),loop.champion.policyHash());
                    assertEquals(false,entry.get("qualification"));
                    assertFalse(rec.events.stream().anyMatch(e->e.startsWith("PROMOTE|")));
                    prior=(String)sealed.get("sha256");
                    failure=state;
                    op=operation;
                    loop=reopen(loop,cfg,f,rec);
                    GenerationProbeR24.round(g,sealed,loop);
                }
            } finally { loop.close(); }
        }
    }
}
