package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.ModelKind;
import static com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.*;
import static com.ethk3.novaonepro.r952.OptimizerR24Test.*;
import static org.junit.Assert.*;

public final class DatasetAssemblyR24Test {
    private static Dataset.Assembly open(Dataset d){
        return new Dataset.Assembly(d.shape,d.protocolHash,d.inputHash,d.featureIds,d.missingPolicies,d.trainN);
    }
    // Reproduce the original SCDEV1 stream independently from the staging API.
    @Test public void segmentedWireMatchesWholeAndRestart()throws Exception {
        for(int count:new int[]{300,1200}){
            Dataset d=sample(ModelKind.SOFTMAX_LINEAR,count,3);
            Dataset.Assembly a=open(d);
            ByteArrayOutputStream original=new ByteArrayOutputStream();
            DataOutputStream bytes=new DataOutputStream(original);
            String issue="202410010001";
            int[] pages={1,31,27,8,32,17};
            int i=0;
            for(int p=0;i<count+120;p++){
                int stop=Math.min(count+120,i+pages[p%pages.length]);
                for(;i<stop;i++){
                    if(i==count)issue=TargetIssueResolver.next(issue).targetIssue;
                    int actual=i<count?1:2+i%9;
                    bytes.writeUTF(issue);bytes.writeUTF(H);bytes.writeByte(actual);
                    double[] values=new double[3];boolean[] mask={true,true,true};
                    for(int k=0;k<3;k++){
                        values[k]=.2*((k+i)%10);
                        bytes.writeDouble(values[k]);bytes.writeBoolean(true);
                    }
                    a.accept(new Row(issue,H,values,mask,actual));
                    values[0]=-1;mask[0]=false;
                    issue=TargetIssueResolver.next(issue).targetIssue;
                }
                assertEquals(stop,a.size());
                if(stop<count+120)assertThrows(IllegalArgumentException.class,a::finish);
            }
            Dataset segmented=a.finish();
            assertEquals(TrainingCasCP12.hex(MessageDigest.getInstance("SHA-256").digest(original.toByteArray())),segmented.rowsHash);
            assertEquals(d.rowsHash,segmented.rowsHash);
            assertArrayEquals(checkpoint(d,finished(d,false)),checkpoint(segmented,finished(segmented,true)));
            assertThrows(IllegalArgumentException.class,a::finish);
            assertThrows(IllegalArgumentException.class,()->a.accept(null));
        }
    }
    @Test public void rejectedRowsNeverChangeCheckedPrefix(){
        Dataset d=sample(ModelKind.SOFTMAX_LINEAR,300,1);
        Dataset.Assembly a=open(d);
        String issue="202410010001";
        for(int i=0;i<=300;i++){
            Row row=new Row(issue,H,new double[]{1},new boolean[]{true},1);
            if(i==300){
                assertEquals("TRAIN_EMBARGO",assertThrows(IllegalArgumentException.class,()->a.accept(row)).getMessage());
                assertEquals(300,a.size());
                issue=TargetIssueResolver.next(issue).targetIssue;
                a.accept(new Row(issue,H,new double[]{1},new boolean[]{true},1));
            }else a.accept(row);
            if(i==16){
                assertThrows(IllegalArgumentException.class,()->a.accept(row));
                String gap=TargetIssueResolver.next(TargetIssueResolver.next(issue).targetIssue).targetIssue;
                assertThrows(IllegalArgumentException.class,()->a.accept(new Row(gap,H,new double[]{1},new boolean[]{true},1)));
                assertEquals(17,a.size());
            }
            issue=TargetIssueResolver.next(issue).targetIssue;
        }
        assertEquals(301,a.size());
        assertThrows(IllegalArgumentException.class,a::finish);
    }
}
