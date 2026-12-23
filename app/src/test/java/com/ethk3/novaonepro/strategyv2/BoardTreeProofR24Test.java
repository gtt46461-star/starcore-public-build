package com.ethk3.novaonepro.strategyv2;

import java.nio.ByteBuffer;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardTreeProofR24.*;

public final class BoardTreeProofR24Test {
    @Test public void receiptSurvivesTicketReuseAndExplainsEveryOriginalCellWithoutOpening(){
        var d=BoardMotionTreeR24Test.changing(1754);
        var p=BoardMotionTreeR24Test.tree();
        var desc=FormulaDescriptionR24.read(p.policyHash(),p.fullJson());
        assertTrue(desc.motion);assertFalse(desc.choice);
        var s=new BoardFieldR24.Stream(p.ast,d);
        var tape=new BoardFieldR24.Tape(d.size());var scores=new double[d.size()*10];
        int root=0,used=0,changed=0;
        BoardFieldR24.Frame saved=null;byte[] original=null;
        for(int t=0;t<d.size();t++){
            s.emit(tape,d.draws,t,scores,true,true);
            var f=tape.last;
            if(f==null||f.index!=t)continue;
            assertNotNull(f.tree);assertNull(f.comparison);
            var raw=f.tree.bytes();
            assertEquals(1696,raw.length);
            var proof=decode(raw,f);assertNotNull("clock="+t,proof);
            assertArrayEquals(raw,proof.bytes());
            assertTrue(proof.path().contains("4096 期内"));
            assertTrue(proof.headline(f.selected,f.masks).contains("条件树"));
            if(proof.passed==0){root++;continue;}
            used++;
            boolean any=false;
            for(int i=0;i<10;i++)any|=!proof.row(i,f.masks[i]).isEmpty();
            if(any){
                changed++;
                if(saved==null){saved=f;original=raw;}
            }
        }
        assertTrue(root>0&&used>0&&changed>0);
        assertNotNull(saved);
        assertArrayEquals(original,saved.tree.bytes());
        assertNull(decode(Arrays.copyOf(original,original.length-1),saved));
        for(int i=0;i<12;i++){
            byte[] data=original.clone();ByteBuffer.wrap(data).putInt(4*i,Integer.MIN_VALUE);
            assertNull(decode(data,saved));
        }
        for(int i=48;i<original.length;i+=8){
            byte[] data=original.clone();ByteBuffer.wrap(data).putDouble(i,Double.NaN);
            assertNull(decode(data,saved));
        }
        saved.values[99]+=.000001;
        assertNull(decode(original,saved));
    }
}
