package com.ethk3.novaonepro.r952;

import java.util.HashSet;
import org.junit.Test;
import static org.junit.Assert.*;

public final class HeatGridR24Test {
    @Test public void everyParentHasExactlyOneIndexAndNoBlankSpaceChoosesAnAdjacentOutcome() {
        for(float d:new float[]{1,1.5f,2.625f,3.5f})for(int w:new int[]{296,320,360,412,640,800})
            for(int[] sample:new int[][]{{28,28},{28,112},{10,100},{10,57},{1,4}}) {
                int columns=sample[0],n=sample[1],page=0;
                HashSet<Integer> seen=new HashSet<>();
                for(;;){
                    HeatGridR24 g=new HeatGridR24(Math.round(w*d),Math.round(400*d),d,columns,n,page);
                    assertTrue(g.side>0); assertEquals(page,g.page);
                    assertEquals(-1,g.hit(g.left-0.01f,g.top));
                    assertEquals(-1,g.hit(g.left,g.top-0.01f));
                    for(int i=0;i<n;i++){
                        if(i%columns<g.start||i%columns>=g.end)continue;
                        int x=g.x(i),y=g.y(i);
                        assertEquals(i,g.hit(x,y));assertTrue(seen.add(i));
                        assertEquals(i,g.hit(x+g.side-.01f,y+g.side-.01f));
                        assertEquals(-1,g.hit(x+g.side,y));
                        assertEquals(-1,g.hit(x,y+g.side));
                    }
                    assertEquals(-1,g.hit(g.left+(g.end-g.start)*g.pitch,g.top));
                    assertEquals(-1,g.hit(g.left,g.top+g.rows*g.pitch));
                    if(++page>=g.pages)break;
                }
                assertEquals(n,seen.size());assertTrue(seen.contains(n-1));
            }
    }
    @Test public void invalidSizesAndNonFiniteTapsMustNotSelectFirst() {
        for(int w:new int[]{0,80,310})for(int h:new int[]{-4,49,270}){
            HeatGridR24 g=new HeatGridR24(w,h,1,10,100,0);
            assertEquals(-1,g.hit(64,38));
            assertEquals(-1,g.hit(Float.NaN,42));
            assertEquals(-1,g.hit(68,Float.POSITIVE_INFINITY));
        }
    }
}
