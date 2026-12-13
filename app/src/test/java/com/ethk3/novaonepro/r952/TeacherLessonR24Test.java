package com.ethk3.novaonepro.r952;

import java.util.*;
import static org.junit.Assert.*;
import org.junit.Test;
import static com.ethk3.novaonepro.r952.LegacyPrefixR24.*;
import static com.ethk3.novaonepro.r952.LegacyPrefixR24Test.*;
import static com.ethk3.novaonepro.r952.TeacherLessonR24.*;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;

public final class TeacherLessonR24Test {
    static List<Original> mixed() {
        Random r=new Random(23);
        List<Original> result=new ArrayList<>();
        for(int block=0;block<12;block++){
            List<Original> b=new ArrayList<>();
            for(int i=0;i<10;i++)b.add(row(block*10+i,i,0));
            Collections.shuffle(b,r);
            for(int i=0;i<10;i++)result.add(row(block*10+i,b.get(i).digits[0]-1,0));
        }
        result.add(row(120,1,0));
        result.add(row(121,2,0));
        return result;
    }
    static LegacyPrefixR24 current(List<Original> input) {
        return new LegacyPrefixR24("PK10",ROLE,TARGET,"202612060402",HEAD+108000L,
                input.subList(1,WIDTH+1),WIDTH);
    }
    @Test public void masksRelearnOnTheSameResolvedLabelAndPersistExactly(){
        List<Original> history=mixed();
        TeacherLessonR24 fit=new TeacherLessonR24(read(history,WIDTH),current(history));
        assertEquals(5,fit.experiments.size());
        assertEquals(10,fit.main.predictions.length);
        for(int j=0;j<3;j++)assertNotEquals(0d,fit.main.weights[j],0d);
        for(Fit ct:fit.experiments)for(int j=0;j<3;j++)if((ct.mask&(1<<j))==0)assertEquals(0d,ct.weights[j],0d);
        int different=0,rank=0;
        for(int p=0;p<10;p++){
            assertEquals(1,Arrays.stream(fit.main.predictions[p]).sum(),1e-12);
            assertTrue(fit.responds(p));
            assertTrue(delta(fit.main,fit.experiments.get(4),p)>0);
            for(Fit control:fit.experiments)if(control!=fit.main){
                if(delta(fit.main,control,p)>0)different++;
                if(control.selected[p]!=fit.main.selected[p])rank++;
            }
        }
        assertEquals(40,different);
        assertTrue(rank>0);
        byte[] tape=TeacherTapeR24.pack(fit);
        String seal=sha256(tape);
        TeacherLessonR24 replay=TeacherTapeR24.unpack(tape,seal);
        assertEquals(fit.proof,replay.proof);
        assertEquals(fit.body,replay.body);
        assertArrayEquals(fit.main.weights,replay.main.weights,0);
        tape[tape.length-1]^=2;
        rejects(()->TeacherTapeR24.unpack(tape,seal),"ARCHIVE_BYTES");
        System.out.println("R24_PV05_EXPOSED changed="+different+" rank="+rank+" tape="+tape.length+" proof="+fit.proof);
    }
    @Test public void laterRevisionCannotChangePreviousFrozenInputs() {
        List<Original> source=mixed();
        LegacyPrefixR24 past=read(source,WIDTH);
        source.set(108,row(108,5,1000));
        rejects(()->new TeacherLessonR24(past,current(source)),"REVISION_DRIFT");
        source.clear();source.addAll(mixed());
        List<Original> extended=new ArrayList<>(source);
        extended.add(row(122,8,0));
        assertEquals(read(source,WIDTH).source,read(extended,WIDTH).source);
        LegacyPrefixR24 next=current(source);
        rejects(()->new TeacherLessonR24(next,past),"MIXED_TARGET");
    }
}
