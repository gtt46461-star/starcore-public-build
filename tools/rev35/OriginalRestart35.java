package com.ethk3.novaonepro;

import java.lang.reflect.Array;
import java.lang.reflect.Modifier;
import java.util.*;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;
import static org.junit.Assert.*;

/** The 414 class is compiled from its pinned Git tree by test-restart-codec.sh. */
public final class OriginalRestart35 {
    private static void changes(Object a,Object b,String path,Set<String> result)throws Exception{
        if(a==b)return;
        if(a==null||b==null||a.getClass()!=b.getClass()){result.add(path);return;}
        if(a.getClass().isArray()){
            int n=Array.getLength(a);
            if(n!=Array.getLength(b)){result.add(path);return;}
            for(int i=0;i<n;i++)changes(Array.get(a,i),Array.get(b,i),path+"[]",result);
        }else if(!a.getClass().isEnum()&&a.getClass().getName().startsWith("com.ethk3.novaonepro.")){
            for(var f:a.getClass().getDeclaredFields()){
                if(Modifier.isStatic(f.getModifiers()))continue;
                f.setAccessible(true);
                changes(f.get(a),f.get(b),path+"."+f.getName(),result);
            }
        }else if(!a.equals(b))result.add(path);
    }
    @Test public void compareSameGraphAndCrossDecodeUsingBothImplementations()throws Exception{
        Path root=Path.of(Objects.requireNonNull(System.getenv("R35_CROSS_DIR")));
        String phase=Objects.requireNonNull(System.getenv("R35_CROSS_PHASE"));
        for(boolean uniform:new boolean[]{false,true}){
            String key=uniform?"flat":"full";
            var result=SurfaceReplay35Test.runNumerical(uniform);
            byte[] now=PreparedCanonicalCodecR335.encode(result);
            Path first=root.resolve(key+".new"),second=root.resolve(key+".414");
            if(phase.equals("new")){
                Files.write(first,now);
                var again=SurfaceReplay35Test.runNumerical(uniform);
                Set<String> diff=new TreeSet<>();
                changes(result,again,"runtime",diff);
                System.out.println("R35_REPEAT_RESTART uniform="+uniform+" distinctRun="+
                        !Arrays.equals(now,PreparedCanonicalCodecR335.encode(again))+" distinctFields="+diff);
            }else{
                assertTrue(phase.equals("414")||phase.equals("reopen"));
                boolean legacy=phase.equals("414");
                byte[] other=Files.readAllBytes(legacy?first:second);
                var graph=PreparedCanonicalCodecR335.decode(other);
                assertEquals(1200,graph.actions.length);
                byte[] written=PreparedCanonicalCodecR335.encode(graph);
                assertArrayEquals(other,written);
                if(legacy)Files.write(second,now);
                System.out.println("R35_CROSS_RESTART reader="+phase+" uniform="+uniform+
                        " length="+other.length+" firstMismatch="+Arrays.mismatch(other,written));
            }
        }
    }
}
