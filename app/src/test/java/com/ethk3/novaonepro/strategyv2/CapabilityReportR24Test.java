package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class CapabilityReportR24Test {
 @Test public void failureWinsAndAbsentIsUnknown(){
    Map<String,Object> row=new HashMap<>(),counts=new HashMap<>();
    row.put("heartbeat","RUNNING");
    assertEquals("MISSING_SOURCE",CapabilityReportR24.describe("F01",row,row,counts).get("state"));
    counts.put("progressedCandidateRows",1);
    assertEquals("EXECUTED",CapabilityReportR24.describe("F01",row,row,counts).get("state"));
    counts.put("blockedCandidateRows",1);
    assertEquals("BLOCKED",CapabilityReportR24.describe("F01",row,row,counts).get("state"));
 }
}
