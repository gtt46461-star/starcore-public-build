package com.ethk3.novaonepro.strategyv2;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import android.content.Context;
import com.ethk3.novaonepro.r952.CandidateCompilerR952;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Offline inspection only. Input is an ephemeral projection of verified
 * historical training rows. It is not shipped or turned into future evidence. */
@RunWith(AndroidJUnit4.class)
public final class RecordedKernelR24AndroidTest {
    @Test public void independentlyRecomputeReopenedParent()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        assumeTrue(app.getPackageName().endsWith(".inspection"));
        File input=new File(app.getCacheDir(),"r24-replay-test");
        assumeTrue(input.isFile()&&input.length()<1048576);
        int rows=0;List<Integer> differing=new ArrayList<>();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(new FileInputStream(input),"UTF-8"))){
            for(String line;(line=in.readLine())!=null;){
                String[] f=line.split("\t",-1);assertEquals(4,f.length);
                CandidateCompilerR952.Model parent=rows==0?CandidateCompilerR952.Model.initial():CandidateCompilerR952.Model.parse(f[0]);
                assertEquals(rows,parent.updates);
                CandidateCompilerR952.Model derived=parent.update(CandidateCompilerR952.decode(f[1],true),Integer.parseInt(f[2]));
                rows++;if(!derived.hash().equals(f[3]))differing.add(rows);
            }
        }finally{assertTrue(input.delete());}
        assertEquals(44,rows);
        assertTrue("mismatched update indices "+differing,differing.isEmpty());
    }
}
