package com.ethk3.novaonepro.strategyv2;

/**
 * A runtime-local seek table, usable only after the reader has authenticated
 * the whole archive again. There are no feature bytes, sample values, labels
 * or predictions here. Eviction only changes the cost of the next validation.
 */
final class AtomSampleIndexR24 {
    private static final int SETS=512, WAYS=4, KEY=8;
    private static final int WIDTH=KEY+AtomNetSampleArchiveR324.MAX_ROWS;
    private static final int WORDS=SETS+SETS*WAYS*WIDTH;
    private static final long RESERVE=128L+4L*WORDS;
    private final MemoryBudgetR31 budget;
    private int[] table;
    AtomSampleIndexR24(){this(MemoryBudgetR31.processBudget());}
    AtomSampleIndexR24(MemoryBudgetR31 budget){this.budget=budget;}

    // Return a defensive copy. Slots are replaced under the same lock and
    // no caller ever receives a reference to the admitted backing array.
    synchronized int[] find(String hash,int count){
        if(table==null||count<1||count>AtomNetSampleArchiveR324.MAX_ROWS)return null;
        int[] key=words(hash);
        if(key==null)return null;
        int set=key[0]&(SETS-1);
        for(int w=0;w<WAYS;w++){
            int at=SETS+(set*WAYS+w)*WIDTH;
            if(!matches(at,key))continue;
            int[] result=new int[count];
            System.arraycopy(table,at+KEY,result,0,count);
            return result;
        }
        return null;
    }
    private boolean matches(int at,int[] key){
        if(table[at+KEY]==0)return false;
        for(int i=0;i<KEY;i++)if(table[at+i]!=key[i])return false;
        return true;
    }
    private static int[] words(String hash){
        if(hash==null||hash.length()!=64)return null;
        int[] key=new int[KEY];
        for(int i=0;i<64;i++){
            char c=hash.charAt(i);
            int n=c>='0'&&c<='9'?c-'0':c>='a'&&c<='f'?10+c-'a':-1;
            if(n<0)return null;
            key[i/8]=(key[i/8]<<4)|n;
        }
        return key;
    }
    synchronized void remember(String hash,int[] starts){
        int[] key=words(hash);
        if(key==null||starts.length!=AtomNetSampleArchiveR324.MAX_ROWS||starts[0]<=0)return;
        if(table==null){
            if(!budget.researchRoomR24(2*RESERVE+(8L<<20)))return;
            MemoryBudgetR31.Admission a=budget.tryAcquire("atom-sample-offsets-r24",
                    MemoryBudgetR31.Kind.MODEL,RESERVE,()->Thread.currentThread().isInterrupted());
            if(!a.acquired())return;
            boolean owned=false;
            try{
                int[] data=new int[WORDS];
                a.lease.allocatedPrimitiveArrayR31(data);
                a.lease.closeWhenPrivateBackingCollectedR31(data);
                owned=true;table=data;
            }finally{if(!owned)a.lease.close();}
        }
        int set=key[0]&(SETS-1);
        for(int w=0;w<WAYS;w++)if(matches(SETS+(set*WAYS+w)*WIDTH,key))return;
        int at=SETS+(set*WAYS+table[set])*WIDTH;
        table[set]=(table[set]+1)%WAYS;
        System.arraycopy(key,0,table,at,KEY);
        System.arraycopy(starts,0,table,at+KEY,starts.length);
    }
    synchronized void clear(){table=null;}
}
