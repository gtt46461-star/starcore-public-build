package com.ethk3.novaonepro.strategyv2;

import java.nio.ByteBuffer;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class BoardChoiceProofR24Test {
    static BoardFieldR24.Frame capture(String op){
        var node=PolicyAstR27.leaf(op,1,2);
        var p=BoardProgramR24.policy(node,IdeaFamilyR27.meta("I06","GENERATE",1,77,"test"));
        var desc=FormulaDescriptionR24.read(p.policyHash(),p.fullJson());
        assertEquals(BoardChoiceR24.OP.equals(op),desc.choice);
        assertTrue(desc.renewal);
        var d=ReplayDatasetR27.synthetic(831,8202L,null);
        var s=new BoardFieldR24.Stream(node,d);
        var tape=new BoardFieldR24.Tape(d.size());var scores=new double[d.size()*10];
        for(int t=0;t<d.size();t++)s.emit(tape,d.draws,t,scores,t+1<d.size(),t+1==d.size());
        assertNotNull(tape.last);return tape.last;
    }
    @Test public void theReceiptCanBeReadWithoutModelStateAndOnlyWhenComplete(){
        var f=capture(BoardChoiceR24.OP);
        var x=f.comparison;assertNotNull(x);assertTrue(x.trained>600);assertEquals(0,x.late);
        var bytes=x.bytes();
        assertEquals(260,bytes.length);
        var restored=BoardChoiceProofR24.decode(bytes,f);assertNotNull(restored);
        assertArrayEquals(bytes,restored.bytes());
        String prompt=restored.detail(f.selected-1,f.masks,null);
        assertTrue(prompt.contains("十")||prompt.contains("10 位"));
        assertTrue(prompt.contains("跨期迁移"));assertTrue(prompt.contains("均匀基准"));
        assertFalse(prompt.contains("均命中"));assertFalse(prompt.contains("均未中"));
        for(int i=0;i<10;i++){
            int mask=restored.before(i);
            assertEquals(3,Integer.bitCount(mask));
            assertEquals(-1,restored.selected(i,0,f.masks[i]).indexOf('\n'));
            for(int a=1;a<=10;a++){
                int bit=1<<(a-1);
                String label=(mask&bit)!=0?((f.masks[i]&bit)!=0?"均命中":"改后失去命中"):
                        ((f.masks[i]&bit)!=0?"改后才中":"均未中");
                assertTrue(restored.selected(i,a,f.masks[i]).endsWith(label));
            }
        }
        assertNull(BoardChoiceProofR24.decode(null,f));
        assertNull(BoardChoiceProofR24.decode(Arrays.copyOf(bytes,259),f));
        for(int i=0;i<70;i++){
            var changed=bytes.clone();ByteBuffer.wrap(changed).putShort(8+2*i,(short)1024);
            assertNull(BoardChoiceProofR24.decode(changed,f));
        }
        for(int i=0;i<14;i++){
            var changed=bytes.clone();ByteBuffer.wrap(changed).putDouble(148+8*i,Double.NaN);
            assertNull(BoardChoiceProofR24.decode(changed,f));
        }
        var changed=bytes.clone();ByteBuffer.wrap(changed).putInt(0,f.settled+1);
        assertNull(BoardChoiceProofR24.decode(changed,f));
        assertNull(capture(BoardEpochR24.OP).comparison);
    }
    @Test public void aNewForecastCannotChangeTheOriginalAfterTicketsAreReused(){
        var d=ReplayDatasetR27.synthetic(609,9368L,null);
        var s=new BoardFieldR24.Stream(PolicyAstR27.leaf(BoardChoiceR24.OP,1,2),d);
        var tape=new BoardFieldR24.Tape(d.size());var scores=new double[d.size()*10];
        for(int t=0;t<330;t++)s.emit(tape,d.draws,t,scores,true,true);
        var f=tape.last;
        assertNotNull(f);var b=f.comparison.bytes();
        for(int t=330;t<d.size();t++)s.emit(tape,d.draws,t,scores,true,true);
        assertTrue(tape.last.index>f.index);
        assertArrayEquals(b,f.comparison.bytes());
        assertFalse(Arrays.equals(b,tape.last.comparison.bytes()));
        assertTrue(tape.last.comparison.trained>f.comparison.trained);
    }
}
