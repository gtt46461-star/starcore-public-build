package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class CreationProgressR24Test {
    @Test public void successAndEmptySlotsAreNotCommittedBirths(){
        var v=new CreationProgressR24();
        assertNull(v.start("D",0,0,8,10));
        try(var s=v.start("D",0,11,2950,10)){
            var drafts=new ArrayList<PolicySpecR27>();
            drafts.add(null);drafts.add(BoardMotionTreeR24Test.tree());
            String before=drafts.get(1).fullJson();
            s.record("I07",drafts,11);
            s.record("I08",drafts,12);
            String detail=v.describe("D",0,11,13);
            assertTrue(detail,detail.contains("I08")&&detail.contains("2950 期")&&detail.contains("已处理 2 项"));
            assertTrue(detail.contains("候选草稿 1 条，其中十位联选 1 条")&&detail.contains("尚未入库"));
            assertEquals(before,drafts.get(1).fullJson());
            assertFalse(detail.contains(drafts.get(1).policyHash()));
            assertEquals("",v.describe("other",0,11,13));
            assertEquals("",v.describe("D",1,11,13));
            assertEquals("",v.describe("D",0,22,13));
            assertEquals("",v.describe("D",0,11,11));
            assertEquals("",v.describe("D",0,11,45_000_000_013L));
        }
        assertEquals("",v.describe("D",0,11,15));
    }
    @Test public void lateTaskCannotOverwriteOrCloseRetry(){
        var v=new CreationProgressR24();
        var a=v.start("D",2,17,31,91);
        try(var b=v.start("D",2,17,31,92)){
            b.record("重试",List.of(BoardMotionTreeR24Test.tree()),95);
            a.record("旧任务",List.of(),100);a.close();
            assertTrue(v.describe("D",2,17,101).contains("重试"));
            b.record("清空",List.of(),102);
            assertEquals("",v.describe("D",2,17,103));
        }
    }
}
