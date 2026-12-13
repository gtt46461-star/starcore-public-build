package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.DatabaseCoordinator;
import org.junit.Test;
import static org.junit.Assert.*;

public final class PublicationBudgetR24Test {
    @Test public void strictIdentifiers(){
        assertFalse(DatabaseCoordinator.schemaNameR24(null));
        for(String key:new String[]{"","7b","1","a b","_","éa","a\n","test%","A9_","a2","a_b","a-b","2é","a;","t\""})
            assertEquals(key,key.matches("[a-zA-Z_][a-zA-Z_0-9]*"),DatabaseCoordinator.schemaNameR24(key));
    }
    @Test public void originalHashAndDdlAreStableForLargeBatch(){
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        byte[] data=new byte[4096];
        new java.util.Random(35).nextBytes(data);
        for(int i=0;i<300;i++)b.add("INSERT INTO t VALUES(?,?,?,?,?)",i,i*.01,null,"演化"+i,data);
        for(boolean ddl:new boolean[]{false,true}){
            if(ddl)b.add(" \n aLTeR TABLE q ADD COLUMN d INTEGER");
            ResearchWriteQueueR27.ImmutableBatch old=b.prepareR31("TEST","key","task","owner",3,"cursor",7,"v1");
            ResearchWriteQueueR27.ImmutableBatch split=b.prepareEvolutionR24("TEST","key","task","owner",3,"cursor",7,"v1");
            assertEquals(old.payloadHash,split.payloadHash);
            assertEquals(ddl,split.containsDdl);
            assertEquals(old.bindBytes,split.bindBytes);
            data[872]^=1;
            b.add("INSERT INTO t VALUES(?)",data);
            assertNotEquals(old.payloadHash,b.prepareEvolutionR24("TEST","key","task","owner",3,"cursor",7,"v1").payloadHash);
        }
    }
}
