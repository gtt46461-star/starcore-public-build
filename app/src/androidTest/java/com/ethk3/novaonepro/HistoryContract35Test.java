package com.ethk3.novaonepro;

import com.ethk3.novaonepro.research.slowstage.StageClock;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public final class HistoryContract35Test {
    static final String DB="fa4ad951-30b5-4e3b-9460-db549c5c3923",BASE="202612250527",TARGET="202612250528";
    static final long P=StageClock.due(BASE);
    static AnalysisSingleFlightR36.Request request(String target,long now,long end){
        return new AnalysisSingleFlightR36.Request(TargetIssueResolver.previous(target),target,1,now,end,
                "fixture",V51ChecksumEngine.sha256(target),"");
    }
    static List<Models.Draw> rows(String base,int length){
        ArrayList<Models.Draw> out=new ArrayList<>();
        String issue=base;
        for(int n=0;n<length;n++){
            Models.Draw row=new Models.Draw();
            row.issue=issue;row.openTime=StageClock.due(issue);row.fetchTime=row.openTime+100;row.id=length-n;
            for(int i=0;i<10;i++)row.numbers[i]=(i+n)%10+1;
            out.add(row);issue=TargetIssueResolver.previous(issue);
        }
        Collections.reverse(out);
        return out;
    }
    @Test public void fieldTailsCannotBindLiveInput(){
        List<Integer> wrong=new ArrayList<>();
        for(int count:new int[]{12,13,20,23}){
            String target=count==13?"202612250529":TARGET;
            var request=request(target,P+110,P+60000);
            var rows=rows(request.baseIssue,count);
            boolean waiting=PredrawTailRecoveryR32.reconstruct(rows.get(count-1),rows).requestHistory;
            String result;
            try{
                var frozen=AnalysisInputEnvelopeR341.create(rows,request,"owner",DB);
                result="BOUND-"+frozen.input.history.size();
            }catch(IllegalStateException expected){
                assertTrue(String.valueOf(expected),expected.getMessage().contains("HISTORY"));
                result="WAIT_HISTORY";
            }
            System.out.println("SYNTHETIC C66 "+target+" depth="+count+" wait="+waiting+" input="+result);
            if(!waiting||!result.equals("WAIT_HISTORY"))wrong.add(count);
        }
        assertEquals(Collections.emptyList(),wrong);
    }
    @Test public void previousFormatReadsBackExactlyButCannotBecomeCurrent()throws Exception{
        // Captured with the pre-Rev35 writer. A fixed UUID replaces the test host boot id.
        String encoded="AAAAAQAMMjAyNjEyMjUwNTI3AAwyMDI2MTIyNTA1MjgAQDFkOGQ3YzcxOTc0YzY5NmYxOTE3OTQ5YTUxOTExMDcxYTg0MDFiNjA5NWFmOTk1MjNhY2MzOGFiNGFmMDgzNzIAQDRiNDkxOTc1ZjI1MjhlZDIzYTA3NjU0OTc3YTAwYzNhMmE1ZDFkYmFiODE2NThmM2JiOTg5YTdmZGMzNjg2OTgAJGZhNGFkOTUxLTMwYjUtNGUzYi05NDYwLWRiNTQ5YzVjMzkyMwAFb3duZXIAMEtFUk5FTF9CT09UOjAwMDAwMDAwLTAwMDAtNDAwMC04MDAwLTAwMDAwMDAwMDAwMQAAAAAAAAABAAABoqxh6uAAAAAAAFtBrgAAAAwADDIwMjYxMjI1MDUxNgAAAaKsV8U4AAABoqxXxZwAAAAAAAAAAQIDBAUGBwgJCgEADDIwMjYxMjI1MDUxNwAAAaKsWK+YAAABoqxYr/wAAAAAAAAAAgECAwQFBgcICQoADDIwMjYxMjI1MDUxOAAAAaKsWZn4AAABoqxZmlwAAAAAAAAAAwoBAgMEBQYHCAkADDIwMjYxMjI1MDUxOQAAAaKsWoRYAAABoqxahLwAAAAAAAAABAkKAQIDBAUGBwgADDIwMjYxMjI1MDUyMAAAAaKsW264AAABoqxbbxwAAAAAAAAABQgJCgECAwQFBgcADDIwMjYxMjI1MDUyMQAAAaKsXFkYAAABoqxcWXwAAAAAAAAABgcICQoBAgMEBQYADDIwMjYxMjI1MDUyMgAAAaKsXUN4AAABoqxdQ9wAAAAAAAAABwYHCAkKAQIDBAUADDIwMjYxMjI1MDUyMwAAAaKsXi3YAAABoqxeLjwAAAAAAAAACAUGBwgJCgECAwQADDIwMjYxMjI1MDUyNAAAAaKsXxg4AAABoqxfGJwAAAAAAAAACQQFBgcICQoBAgMADDIwMjYxMjI1MDUyNQAAAaKsYAKYAAABoqxgAvwAAAAAAAAACgMEBQYHCAkKAQIADDIwMjYxMjI1MDUyNgAAAaKsYOz4AAABoqxg7VwAAAAAAAAACwIDBAUGBwgJCgEADDIwMjYxMjI1MDUyNwAAAaKsYddYAAABoqxh17wAAAAAAAAADAECAwQFBgcICQo=";
        byte[] bytes=java.util.Base64.getDecoder().decode(encoded);
        var request=request(TARGET,P+110,P+5000);
        var previous=AnalysisInputEnvelopeR341.decode(bytes,request,DB);
        assertEquals(12,previous.input.history.size());
        assertArrayEquals(bytes,previous.encode());
        assertThrows(IllegalStateException.class,previous::requireLiveDepth);
        assertThrows(IllegalStateException.class,()->AnalysisInputEnvelopeR341.decode(bytes,request,DB.replace("fa4a","bbbb")));
        bytes[bytes.length-1]=42;
        assertThrows(IllegalStateException.class,()->AnalysisInputEnvelopeR341.decode(bytes,request,DB));
        System.out.println("SYNTHETIC restored old 202612250528 hash="+previous.input.historyHash+" admission=REFUSED");
    }
    @Test public void exactBoundaryAndCrossDayContract(){
        for(int depth:new int[]{0,1,11,12,13,20,23,24,25,47,48,63,64,100,240,241,3400,5000,5001}){
            String base="202612260006",target="202612260007";
            var history=rows(base,depth);
            var request=request(target,StageClock.due(base)+201,StageClock.due(base)+60000);
            assertEquals(depth,R36AnalysisHistoryPolicyR364.contiguousSuffixCount(history,base));
            assertEquals(depth>=12&&depth<=5000,R36AnalysisHistoryPolicyR364.shadow(depth));
            assertEquals(depth>=24,R36AnalysisHistoryPolicyR364.usable(depth));
            if(depth<24){
                assertThrows(IllegalStateException.class,()->V51RuntimeInputR36.freeze(history,request));
                continue;
            }
            var input=V51RuntimeInputR36.freeze(history,request);
            assertEquals(Math.min(depth,240),input.history.size());
            assertEquals(base,input.history.get(input.history.size()-1).issue);
            assertTrue(new CycleRhythmEngine().buildB05Evidence(input.frozenFramesR36()).valid);
            history.add(rows(target,1).get(0));
            assertEquals(input.historyHash,V51RuntimeInputR36.freeze(history,request).historyHash);
            history.get(history.size()-1).numbers[0]=222;
            assertEquals(input.historyHash,V51RuntimeInputR36.freeze(history,request).historyHash);
            System.out.println("SYNTHETIC C66 "+target+" input="+depth+" frozen="+input.history.size()+" historyHash="+input.historyHash);
        }
        var v=new R36AnalysisHistoryPolicyR364.Contract("fit",24,48,64);
        assertFalse(v.allows(63));assertTrue(v.allows(64));
        assertThrows(IllegalArgumentException.class,()->new R36AnalysisHistoryPolicyR364.Contract("wrong",241,48,64));
    }
    @Test public void nearestGapsResumeOnTheCommittedTailAndPreserveTransportIdentity(){
        List<Models.Draw> all=rows(BASE,30),durable=new ArrayList<>(all.subList(29,30));
        for(int expected:new int[]{12,13,23,24}){
            List<Models.Draw> page=new ArrayList<>(all.subList(30-expected,30));
            Collections.shuffle(page,new Random(41));
            page.add(page.get(1).copy());
            int prior=durable.size();
            var patch=R36AnalysisHistoryPolicyR364.patch(durable,page,BASE,24);
            assertEquals(expected,patch.available);
            assertEquals(expected-prior,patch.absent.size());
            String issue=TargetIssueResolver.previous(all.get(30-prior).issue);
            for(var row:patch.absent){
                assertEquals(issue,row.issue);assertTrue(page.contains(row));
                issue=TargetIssueResolver.previous(issue);
            }
            durable.addAll(patch.absent);
            int n=R36AnalysisHistoryPolicyR364.contiguousSuffixCount(durable,BASE);
            assertEquals(expected,n);assertEquals(n<24,PredrawTailRecoveryR32.reconstruct(all.get(29),durable).requestHistory);
            assertTrue(R36AnalysisHistoryPolicyR364.patch(durable,page,BASE,24).absent.isEmpty());
        }
        var current=all.get(29);
        var dirty=all.get(15).copy();dirty.dirty=1;
        assertEquals(14,R36AnalysisHistoryPolicyR364.patch(List.of(current),allWith(all,dirty),BASE,24).available);
        List<Models.Draw> broken=new ArrayList<>(all);broken.remove(15);broken.add(current);
        assertEquals(14,R36AnalysisHistoryPolicyR364.patch(List.of(current),broken,BASE,24).available);
        var conflict=all.get(22).copy();
        conflict.sourceLine="BACKUP";int t=conflict.numbers[0];conflict.numbers[0]=conflict.numbers[1];conflict.numbers[1]=t;
        assertThrows(IllegalStateException.class,()->R36AnalysisHistoryPolicyR364.patch(durable,List.of(conflict),BASE,24));
    }
    static List<Models.Draw> allWith(List<Models.Draw> all,Models.Draw extra){
        var out=new ArrayList<>(all);out.add(extra);return out;
    }
    @Test public void neverUseResponseOrDisplayTimeAsPeriodStart(){
        var latest=rows(BASE,1).get(0);
        LiveWindowR35 w=LiveWindowR35.verified(latest,TARGET);
        assertNotNull(w);
        assertTrue(w.collecting(P+3999,0));assertFalse(w.collecting(P+4000,0));assertFalse(w.collecting(P+4001,0));
        assertFalse(w.collecting(P-1,0));assertFalse(w.collecting(P+1000,251));
        assertTrue(w.canFreeze(P+3999,P+4000,0));assertFalse(w.canFreeze(P+4000,P+4000,0));
        assertTrue(w.onTime(P+5000,0));assertFalse(w.onTime(P+5001,0));
        latest.openTime=P-500;assertEquals(P+4500,LiveWindowR35.verified(latest,TARGET).deadline);
        latest.openTime=P+500;assertEquals(P+5000,LiveWindowR35.verified(latest,TARGET).deadline);
        latest.openTime=P+8*3600000;assertNull(LiveWindowR35.verified(latest,TARGET));
    }
}
