package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.DiscoveryTurnR24.*;

@SuppressWarnings("unchecked")
public class DiscoveryTurnR24Test {
    static final String DATA="pinned",BUILD="b1";
    static Map<String,Object> all(Integer first){
        var m=new LinkedHashMap<String,Object>();
        if(first!=null)m.put(PREVIOUS,first);
        for(String key:Arrays.asList(SurfaceDesignR24.PREVIOUS,FlowStudyR24.PREVIOUS,
                ActionStudyR24.PREVIOUS,OrderDiscoveryR24.PREVIOUS))m.put(key,true);
        return m;
    }
    static Map<String,Object> restore(Map<String,Object> stats){
        return (Map<String,Object>)JsonR27.parse(JsonR27.write(stats));
    }
    @Test public void previousTurnCarriesTheNamedRoleAfterAddingNewActions(){
        assertNotEquals(dictionary,previousDictionary);
        for(int first=0;first<previousTasks.size();first++){
            var m=all(first);m.put(KEY,Map.of("dictionary",previousDictionary));
            var t=new Turn(m,null,1,DATA,BUILD,true,1);
            for(int i=0;i<t.queue.size();i++){
                var role=t.queue.get(i);
                int grant=grant(role,t.free,t.queue.size()-1-i);
                t.note(role,grant,grant,0,0);
            }
            m.put(KEY,t.record());
            var restored=restore(m);
            int next=carry(restored,DATA,BUILD,2);
            assertEquals(previousTasks.get(t.next()).title(),tasks.get(next).title());
            ((Map<String,Object>)restored.get(KEY)).put("dictionary",dictionary);
            assertThrows(RuntimeException.class,()->carry(restored,DATA,BUILD,2));
        }
    }
    @Test public void regressionTurnCarriesTheNamedRoleAfterAddingNewActions(){
        assertNotEquals(dictionary,regressionDictionary);
        for(int first=0;first<regressionTasks.size();first++){
            var m=all(first);m.put(KEY,Map.of("dictionary",regressionDictionary));
            var t=new Turn(m,null,1,DATA,BUILD,true,1);
            for(int i=0;i<t.queue.size();i++){
                var role=t.queue.get(i);
                int grant=grant(role,t.free,t.queue.size()-1-i);
                t.note(role,grant,grant,0,0);
            }
            m.put(KEY,t.record());
            var restored=restore(m);
            int next=carry(restored,DATA,BUILD,2);
            assertEquals(regressionTasks.get(t.next()).title(),tasks.get(next).title());
            ((Map<String,Object>)restored.get(KEY)).put("dictionary",dictionary);
            assertThrows(RuntimeException.class,()->carry(restored,DATA,BUILD,2));
        }
    }
    @Test public void assignmentTurnCarriesTheNamedRoleAfterAddingNewActions(){
        assertNotEquals(dictionary,assignmentDictionary);
        for(int first=0;first<assignmentTasks.size();first++){
            var m=all(first);m.put(KEY,Map.of("dictionary",assignmentDictionary));
            var t=new Turn(m,null,1,DATA,BUILD,true,1);
            for(int i=0;i<t.queue.size();i++){
                var role=t.queue.get(i);
                int grant=grant(role,t.free,t.queue.size()-1-i);
                t.note(role,grant,grant,0,0);
            }
            m.put(KEY,t.record());
            var restored=restore(m);
            int next=carry(restored,DATA,BUILD,2);
            assertEquals(assignmentTasks.get(t.next()).title(),tasks.get(next).title());
            ((Map<String,Object>)restored.get(KEY)).put("dictionary",dictionary);
            assertThrows(RuntimeException.class,()->carry(restored,DATA,BUILD,2));
        }
    }
    @Test public void kernelTurnCarriesTheNamedRoleAfterAddingNewActions(){
        assertNotEquals(dictionary,kernelDictionary);
        for(int first=0;first<kernelTasks.size();first++){
            var m=all(first);m.put(KEY,Map.of("dictionary",kernelDictionary));
            var t=new Turn(m,null,1,DATA,BUILD,true,1);
            for(int i=0;i<t.queue.size();i++){
                var role=t.queue.get(i);
                int grant=grant(role,t.free,t.queue.size()-1-i);
                t.note(role,grant,grant,0,0);
            }
            m.put(KEY,t.record());
            var restored=restore(m);
            int next=carry(restored,DATA,BUILD,2);
            assertEquals(kernelTasks.get(t.next()).title(),tasks.get(next).title());
            ((Map<String,Object>)restored.get(KEY)).put("dictionary",dictionary);
            assertThrows(RuntimeException.class,()->carry(restored,DATA,BUILD,2));
        }
    }
    @Test public void oneFreePlaceEvenEveryThirdGenerationStillGetsToEachRole(){
        var seen=new LinkedHashSet<String>();
        assertTrue(tasks.size()>12);
        var budget=new CreationBudgetR31(11,1024,1024);
        Integer first=null;
        int turns=tasks.size()*3;
        for(int g=0;g<turns;g++){
            budget.beginGeneration();
            var m=all(first);int capacity=g%3==0?1:0;
            var t=new Turn(m,budget,g,DATA,BUILD,true,capacity);
            t.run((task,limit)->{
                assertTrue(seen.add(task.title()));
                assertEquals(1,limit);assertTrue(budget.reserveComparisonR24(task.title(),50));
                return 1;
            });
            assertEquals(0,t.free);assertEquals(capacity*50,t.cost);
            assertEquals(t.cost,budget.spentThisGeneration());assertEquals(0,t.waits);
            first=carry(restore(m),DATA,BUILD,g+1);
            assertNotNull(first);assertEquals(t.next(),first.intValue());
        }
        assertEquals(tasks.size(),seen.size());
        assertTrue(seen.stream().anyMatch(s->s.startsWith("MATRIX/")));
        System.out.println("R24_DISCOVERY_TURNS openings="+(turns/3)+" roles="+seen.size());
    }
    @Test public void deniedBudgetDoesNotConsumeAPlaceOrHoldFirstForever(){
        int count=tasks.size();
        var heads=new HashSet<Integer>();Integer first=null;
        for(int g=0;g<count;g++){
            var m=all(first);
            var budget=new CreationBudgetR31(99,3,2);
            var t=new Turn(m,budget,g,DATA,BUILD,true,1);
            t.run((task,n)->{
                assertFalse(budget.reserveComparisonR24("I05",3));return 0;
            });
            assertTrue(heads.add(t.first));assertEquals(1,t.free);
            assertEquals(0,t.cost);assertEquals(count,t.waits);
            first=carry(restore(m),DATA,BUILD,g+1);
        }
        assertEquals(count,heads.size());
        var budget=new CreationBudgetR31(13,3,2);
        var m=all(null);
        var t=new Turn(m,budget,0,DATA,BUILD,true,1);
        t.run((task,n)->budget.reserveComparisonR24("I05",task.id==0?3:1)?1:0);
        assertEquals(1,t.cost);assertEquals(1,t.waits);assertEquals(0,t.free);
        assertEquals(1,t.next());
    }
    @Test public void matrixBatchBorrowsOnlySurplusAndDoesNotDisplaceExistingAllocations(){
        var m=all(tasks.size()-1);
        var b=new CreationBudgetR31(24,2048,128);
        assertTrue(b.admit("fixed",11));
        var t=new Turn(m,b,7,DATA,BUILD,true,tasks.size()+5);
        var calls=new LinkedHashMap<Integer,Integer>();
        t.run((task,n)->{
            calls.put(task.id,n);assertTrue(b.reserveComparisonR24("I05",1));return n;
        });
        assertEquals(tasks.size(),calls.size());assertEquals(6,(int)calls.get(tasks.size()-1));
        assertEquals(0,t.free);assertEquals(tasks.size(),t.cost);
        assertEquals(11+tasks.size(),b.spentThisGeneration());
        assertEquals(0,reopen(restore(m),DATA,BUILD,7));
        assertNull(carry(m,DATA,"b0",8));assertNull(carry(m,"else",BUILD,8));assertNull(carry(m,DATA,BUILD,7));
        assertNull(carry(Collections.emptyMap(),DATA,BUILD,8));
    }
    @Test public void replayRejectsResealedPhantomDebitOverdrawAndWrongOrder(){
        var m=all(3);
        var budget=new CreationBudgetR31(51,3,1);
        var t=new Turn(m,budget,10,DATA,BUILD,true,2);
        t.run((task,n)->budget.admit("I05",1)?1:0);
        assertEquals(t.next(),reopen(restore(m),DATA,BUILD,10));
        for(int i=0;i<9;i++){
            var change=restore(m);
            var p=(Map<String,Object>)change.get(KEY);
            var q=(List<List<Object>>)p.get("queue");
            if(i<7)q.get(i==5||i==6?q.size()-1:0).set(i,i==1?"FORGED":100);
            else if(i==7)p.put("next",0);else Collections.swap(q,0,1);
            p.remove("digest");p.put("digest",MotionLineageR24.digest(p));
            assertThrows(RuntimeException.class,()->carry(change,DATA,BUILD,11));
        }
    }
    @Test public void emptyProposalDoesNotTakeTheNextSlotOrLeakPartialTrace(){
        var m=new LinkedHashMap<String,Object>();
        var b=new CreationBudgetR31(36,40,20);
        var t=new Turn(m,b,0,DATA,BUILD,false,1);
        List<Stream> order=new ArrayList<>();
        t.run((task,n)->{
            order.add(task.stream);return task.stream==Stream.MATRIX?1:0;
        });
        assertEquals(Arrays.asList(Stream.MOTION,Stream.CIRCUIT,Stream.LAG,Stream.TRIPLE,Stream.MATRIX),order);
        assertEquals(0,t.free);assertEquals(0,t.next());
        assertEquals(Arrays.asList(1,0),m.get(Stream.LAG.key));
        var failed=new LinkedHashMap<String,Object>();
        var retry=new Turn(failed,b,1,DATA,BUILD,false,1);
        assertThrows(IllegalStateException.class,()->retry.run((task,n)->{throw new IllegalStateException();}));
        assertFalse(failed.containsKey(KEY));assertTrue(failed.isEmpty());
        var closed=new Turn(failed,b,1,DATA,BUILD,false,1);
        assertThrows(RuntimeException.class,()->closed.run((task,n)->2));
        assertFalse(failed.containsKey(KEY));
    }
    @Test public void sparseMatrixSearchCountsActualWorkAndKeepsConcurrentLawsDistinct(){
        var memory=new HashMap<String,Object>();
        var count=new LinkedHashMap<String,Integer>();
        int laws=MatrixProgramR24.LAWS.size();
        for(int k=0;k<30;k++){
            int generation=k*laws;
            String lane=MatrixLineageR24.scheduled(memory,0,generation);
            Set<String> unique=new HashSet<>();
            for(int i=0;i<laws*2;i++)assertTrue(unique.add(MatrixLineageR24.scheduled(memory,i,generation)));
            count.merge(lane,1,Integer::sum);
            memory.put(lane,Collections.singletonMap("round",count.get(lane)));
        }
        assertEquals(laws,count.size());
        for(int n:count.values())assertEquals(10,n);
        assertThrows(RuntimeException.class,()->MatrixLineageR24.scheduled(memory,0,1));
        assertThrows(RuntimeException.class,()->MatrixLineageR24.scheduled(memory,-1,1));
    }
    @Test public void proposalReplayCannotBeSpentOnAnotherSearchOrDebitedTwice(){
        int rows=1229;
        var a=MatrixWarmR24Test.formula(MatrixProgramR24.ASSIGN,5);
        var b=MatrixWarmR24Test.formula(MatrixProgramR24.DEEP,8);
        long ca=CreationBudgetR31.costUnits(a,rows),cb=CreationBudgetR31.costUnits(b,rows);
        long ceiling=Math.max(ca,cb);
        var paid=new CreationBudgetR31(38,2*ceiling+ca+cb,ceiling);
        var previous=Collections.singletonList(a);
        try(var hold=paid.protectReplayR24(rows,previous)){
            assertEquals(ca,hold.held);
            assertEquals(0,paid.spentThisGeneration());
            assertTrue(paid.quoteR24(ceiling,ceiling,false));
            assertTrue(paid.reserveComparisonR24("I05",ceiling));
            paid.protectCandidateR24(b);
            assertEquals(ca+cb,hold.held);assertEquals(0,paid.availableComparisonR24());
            assertFalse(paid.quoteR24(1,1,false));
            assertFalse(paid.reserveComparisonR24("I05",1));
            assertEquals(2,paid.blockedComparisonsR24());
            assertTrue(paid.quoteR24(ceiling,ceiling,true));
            assertEquals(ceiling,paid.spentThisGeneration());
            assertThrows(IllegalStateException.class,()->paid.protectReplayR24(rows,previous));
        }
        assertEquals(ceiling,paid.spentThisGeneration());
        assertEquals(1,paid.deferredTotal());
        var again=CreationBudgetR31.restore(restore(paid.json()));
        assertTrue(again.admit("I05",ca));assertTrue(again.admit("I05",cb));
        assertEquals(ceiling+ca+cb,again.spentThisGeneration());
        assertEquals(ceiling,again.availableComparisonR24());
        assertFalse(again.admit("I05",ceiling+1));
        assertEquals(ceiling+ca+cb,again.spentThisGeneration());
    }
    @Test public void actualMatrixQuoteIsAtomicAndTheNextGenerationStartsClean(){
        int rows=1229,stop=2438,fit=2950,end=4179;
        long slice=1L<<32;
        var p=MatrixWarmR24Test.formula(MatrixProgramR24.MEMORY,3);
        long replay=CreationBudgetR31.costUnits(p,rows);
        var bill=new LinkedHashMap<String,Object>();
        var cost=new CreationBudgetR31(42,1L<<40,slice);
        assertTrue(MatrixStudyR24.reserve(cost,stop,fit,end,6,bill,false));
        long value=(long)bill.get("cost");
        for(int balance:new int[]{-1,0}){
            var b=new CreationBudgetR31(42,value+replay+slice+balance,slice);
            try(var guard=b.protectReplayR24(rows,Collections.singletonList(p))){
                var next=new LinkedHashMap<String,Object>();
                assertEquals(balance==0,MatrixStudyR24.reserve(b,stop,fit,end,6,next,false));
                assertEquals(bill,next);
                assertEquals(balance==0?value:0,b.spentThisGeneration());
                assertEquals(balance==0?0:1,guard.blocked);
            }
            assertTrue(b.admit("I05",replay));b.beginGeneration();
            assertEquals(b.generationCostUnits,b.availableComparisonR24());
        }
    }
    @Test public void journalShowsCapacityAndDeferralsWithoutReadingParentRows(){
        var m=new LinkedHashMap<String,Object>();var source=StatsR27.sha256("scope");
        m.put("parentUnprojected","往".repeat(DiscoverySummaryR24.BYTE_CAP/3+1));
        m.put("datasetHash",source);m.put("generation",3);
        var b=new CreationBudgetR31(99,20,10);
        var t=new Turn(m,b,3,source,BUILD,true,2);
        t.run((task,n)->b.admit("I05",task.id==0?11:1)?1:0);
        ResearchSheetR24.seal(m);
        String full=ResearchSheetR24.read(restore(m),3,source);
        assertTrue(full.contains("预算不足")&&full.contains("多窗口矩阵 · 等待名额")
                &&full.contains("未计入正式结算")&&full.contains("提交候选 2 个"));
        byte[] data=JsonR27.write(m).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(data.length>DiscoverySummaryR24.BYTE_CAP&&data.length<=DiscoveryPagesR24.LIMIT);
        var projected=DiscoveryPagesR24.project(data.length,at->Arrays.copyOfRange(data,at,
                Math.min(data.length,at+DiscoveryPagesR24.PAGE)));
        assertFalse(projected.contains("parentUnprojected"));
        var p=(Map<String,Object>)JsonR27.parse(projected);
        assertEquals(full,ResearchSheetR24.read(p,3,source));
        assertThrows(RuntimeException.class,()->ResearchSheetR24.read(p,3,source+"x"));
        ((Map<String,Object>)p.get(KEY)).put("formal",true);
        ResearchSheetR24.seal(p);
        assertThrows(RuntimeException.class,()->ResearchSheetR24.read(p,3,source));
    }
}
