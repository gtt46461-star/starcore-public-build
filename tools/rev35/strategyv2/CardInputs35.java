package com.ethk3.novaonepro.strategyv2;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.Assert.*;

/** Private controlled runs only. Commit, nonce, raw input and four
 * preassigned reset challenges are frozen before the first dispatch. */
final class CardInputs35 {
    static final Path DIR=Paths.get(System.getenv("CARD35_PRIVATE"));
    static final String COMMIT=System.getenv("CARD35_COMMIT");
    static void write(String name,Object row)throws Exception{
        Files.writeString(DIR.resolve(name),JsonR27.write(row),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
    }
    static ReplayDatasetR27 load(String file)throws Exception{
        return ReplayDatasetR27.originalBytesR31(Files.readAllBytes(DIR.resolve(file)));
    }
    static String pin(ReplayDatasetR27 d,String file)throws Exception{
        var bytes=d.originalBytesR31();
        Files.write(DIR.resolve(file),bytes,StandardOpenOption.CREATE_NEW);
        return StatsR27.sha256(bytes);
    }
    static void place(int[] y,int d){
        for(int p=0;p<10;p++)if(y[p]==d){y[p]=y[0];y[0]=d;return;}
        throw new AssertionError();
    }
    private static ReplayDatasetR27 challenge(int k){
        var raw=CardChain35Test.data(false);var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int t=0;t<=152;t++){
            var r=raw.rowR31(t);int[] y=r.numbers;
            if(k==0&&t%3!=0)place(y,1);
            if(k==1&&t>=1)place(y,rows.get(t-1).numbers[6]);
            if(k==2){
                for(int j=0;j<10;j++)y[j]=raw.draws[152-t][j];
            }
            if(k==3&&t>=2)
                place(y,(rows.get(t-1).numbers[1]<=5)^(rows.get(t-2).numbers[9]<=5)?2:9);
            rows.add(r);
        }
        return ReplayDatasetR27.of(rows);
    }
    static void create()throws Exception{
        assertTrue(COMMIT.matches("[0-9a-f]{40}"));
        var d=CardChain35Test.data(true);
        var manifest=new LinkedHashMap<String,Object>();
        manifest.put("source",pin(d,"history.bin"));manifest.put("commit",COMMIT);
        manifest.put("nonce",UUID.randomUUID().toString());
        List<String> digests=new ArrayList<>();
        for(int i=0;i<4;i++)digests.add(pin(challenge(i),"challenge-"+i+".bin"));
        manifest.put("segments",digests);
        manifest.put("challenge",CardTreeR35.hash("MARGINAL/FLOW/REVERSE/XOR:24..151->152:SITE0:LR1000000",digests));
        manifest.put("probe",CardWindowR35.first(d,SplitR27.of(d,null)).probe);
        write("manifest.json",manifest);
    }
    static Map<String,Object> base(String role)throws Exception{
        String text=Files.readString(DIR.resolve("manifest.json"));
        Map<?,?> pins=(Map<?,?>)JsonR27.parse(text);
        assertEquals(COMMIT,pins.get("commit"));
        assertEquals(pins.get("source"),StatsR27.sha256(Files.readAllBytes(DIR.resolve("history.bin"))));
        for(int i=0;i<4;i++)assertEquals(((List<?>)pins.get("segments")).get(i),
                StatsR27.sha256(Files.readAllBytes(DIR.resolve("challenge-"+i+".bin"))));
        var result=new LinkedHashMap<String,Object>();
        result.put("run",StatsR27.sha256(text));
        for(String k:Arrays.asList("commit","probe","challenge"))result.put(k,pins.get(k));
        result.put(role,System.getenv("CARD35_PATH"));
        return result;
    }
}
