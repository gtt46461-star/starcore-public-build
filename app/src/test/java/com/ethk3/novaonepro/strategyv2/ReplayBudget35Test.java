package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import org.junit.Test;

/** The second pass of a replay is preemptible, including the last partial block. */
public final class ReplayBudget35Test {
    private static final int START=800,END=1007;
    private static final String RULE="ADD(EXPERT(2),XT(3))";
    private static int[][] draws(){
        Random random=new Random(1229);
        int[][] data=new int[END][10];
        for(int[] row:data){
            for(int n=0;n<10;n++){
                int other=random.nextInt(n+1);
                row[n]=row[other];row[other]=n+1;
            }
        }
        return data;
    }
    private static byte[] wire(ReplayCursorSU1 cursor)throws IOException{
        var data=new ByteArrayOutputStream();
        cursor.write(new DataOutputStream(data));return data.toByteArray();
    }
    private static ReplayCursorSU1 open(byte[] wire,int[][] data)throws IOException{
        var in=new DataInputStream(new ByteArrayInputStream(wire));
        var c=ReplayCursorSU1.read(in,data);
        assertEquals(-1,in.read());return c;
    }
    private static int position(byte[] bytes)throws IOException{
        var in=new DataInputStream(new ByteArrayInputStream(bytes));
        in.readUTF();in.readDouble();in.readBoolean();in.readInt();in.readInt();in.readInt();
        return bytes.length-in.available();
    }
    private static byte[] scored(int[][] data,double rate,boolean margin)throws IOException{
        try(var c=new ReplayCursorSU1(data,RULE,rate,margin,START,END)){
            assertThrows(BudgetTokenSU1.Yield.class,()->c.advance(new BudgetTokenSU1(60000,100000000,()->c.cursor==END)));
            assertEquals(END,c.cursor);assertEquals(0,c.replay.actions(START,END));
            byte[] b=wire(c);
            assertEquals("legacy scoring cursor",END,ByteBuffer.wrap(b).getInt(position(b)));
            return b;
        }
    }
    private static void compare(double rate,boolean margin)throws Exception{
        var data=draws();
        byte[] bytes=scored(data,rate,margin);
        try(var expected=new ReplayCursorSU1(data,RULE,rate,margin,START,END)){
            assertTrue(expected.advance(new BudgetTokenSU1(60000,100000000,null)));
            var original=HistoricalReplayEngineSU1.run(data,RULE,rate,margin,START,END,
                    new BudgetTokenSU1(60000,100000000,null));
            for(int t=START;t<END;t++){
                assertEquals(original.act[t],expected.replay.act[t]);
                assertEquals(original.position[t],expected.replay.position[t]);
                assertEquals(original.mask[t],expected.replay.mask[t]);
                assertEquals(original.hit[t],expected.replay.hit[t]);
                assertEquals(original.gate[t],expected.replay.gate[t],0);
            }
            boolean done=false;
            for(int from=START;from<END;from+=50){
                try(var c=open(bytes,data)){
                    assertArrayEquals(bytes,wire(c));
                    assertThrows(BudgetTokenSU1.Yield.class,()->c.advance(new BudgetTokenSU1(60000,1,()->true)));
                    assertArrayEquals("preempted slice",bytes,wire(c));
                    try{done=c.advance(new BudgetTokenSU1(60000,1,null));}
                    catch(BudgetTokenSU1.Yield stop){assertEquals("SU1_BUDGET_EXHAUSTED",stop.getMessage());}
                    byte[] next=wire(c);
                    System.out.println("R35_REPLAY_BLOCK rate="+rate+" from="+from+" done="+done+
                            " changed="+!Arrays.equals(bytes,next)+" actions="+c.replay.actions(START,END));
                    assertFalse("a full slice repeated an earlier block",Arrays.equals(bytes,next));
                    assertEquals(from+50>=END,done);
                    for(int t=START;t<END;t++)
                        assertEquals("gate "+t,t<from+50&&expected.replay.act[t],c.replay.act[t]);
                    assertArrayEquals(expected.replay.gate,c.replay.gate,0);
                    assertArrayEquals(expected.replay.hit,c.replay.hit);
                    assertArrayEquals(expected.replay.mask,c.replay.mask);
                    assertArrayEquals(expected.replay.position,c.replay.position);
                    assertArrayEquals(expected.replay.probeScores,c.replay.probeScores);
                    bytes=next;
                }
            }
            assertTrue(done);assertArrayEquals(wire(expected),bytes);
            try(var restored=open(bytes,data)){
                assertTrue(restored.advance(new BudgetTokenSU1(60000,1,()->true)));
                assertArrayEquals(bytes,wire(restored));
            }
        }
    }
    @Test public void quantilesAndLastSevenRowsSurviveEveryRestart()throws Exception{compare(.25,false);}
    @Test public void aFullCoverageAuditCanAlsoFinishOneBlockAtATime()throws Exception{compare(1,true);}
    @Test public void incompleteScoringCannotClaimCompletion()throws Exception{
        var data=draws();
        try(var c=new ReplayCursorSU1(data,RULE,.25,false,START,END)){
            var b=wire(c);int offset=position(b);
            b[offset+4]=1;
            assertThrows(IOException.class,()->{try(var ignored=open(b,data)){fail("accepted empty replay");}});
        }
    }
    @Test public void aTruncatedRowOrHalfBlockCannotSkipAPageOnRestart()throws Exception{
        var data=draws();var bytes=scored(data,.25,false);
        int offset=position(bytes);
        byte[] partial;
        try(var first=open(bytes,data)){
            assertThrows(BudgetTokenSU1.Yield.class,()->first.advance(new BudgetTokenSU1(60000,1,null)));
            partial=wire(first);
        }
        int encoded=ByteBuffer.wrap(partial).getInt(offset);
        assertTrue(encoded>END);
        for(int bad:new int[]{encoded-50,encoded+1,encoded+200,-1,END+1}){
            byte[] b=partial.clone();ByteBuffer.wrap(b).putInt(offset,bad);
            assertThrows(IOException.class,()->{try(var wrong=open(b,data)){fail("invalid offset "+bad);}});
        }
        for(int length:new int[]{offset,offset+5,partial.length-1}){
            assertThrows(IOException.class,()->{try(var wrong=open(Arrays.copyOf(partial,length),data)){fail();}});
        }
        // Byte offset after cursor, completion, double gate, one-based position.
        byte[] badMask=partial.clone();
        ByteBuffer.wrap(badMask).putShort(offset+14,(short)3);
        assertThrows(IOException.class,()->{try(var wrong=open(badMask,data)){fail();}});
        byte[] badLabel=partial.clone();badLabel[offset+16]^=1;
        assertThrows(IOException.class,()->{try(var wrong=open(badLabel,data)){fail();}});
        byte[] badDone=partial.clone();badDone[offset+4]=1;
        assertThrows(IOException.class,()->{try(var wrong=open(badDone,data)){fail();}});
        // Simulate a pre-upgrade block pause with scores but no block cursor.
        ByteBuffer.wrap(partial).putInt(offset,END);
        try(var old=open(partial,data);var all=open(bytes,data)){
            assertTrue(old.advance(new BudgetTokenSU1(60000,5,null)));
            assertTrue(all.advance(new BudgetTokenSU1(60000,5,null)));
            assertArrayEquals(wire(all),wire(old));
        }
    }
}
