package com.ethk3.novaonepro.r952;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;
import static com.ethk3.novaonepro.r952.CrossTrialR24.*;
import static com.ethk3.novaonepro.r952.CrossTrialR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.StudyRulesR24.check;

/** The archived files, asset bank and original input decoder are mandatory.
 * Recompute the same two engineering transplants with four real training
 * originals. No ranking, event, independent sample, or certificate is written. */
public final class CrossReplayR24 {
    public static void main(String[] args)throws Exception{
        Set<String> expected=new HashSet<>();
        for(AtomSpecCP4 atom:registry())expected.add(atom.specHash);
        Path bank=Path.of(args[0]);
        check(AtomCatalogPinnedCP12.SHA256.equals(OptimizerR24.hash(Files.readAllBytes(bank))),"CATALOG_DIGEST");
        try(BufferedReader rows=Files.newBufferedReader(bank)){
            for(String line;(line=rows.readLine())!=null&&!expected.isEmpty();){
                if(!line.contains("\"window\":50"))continue;
                expected.remove(AtomSpecCP4.fromAssetLine(line).specHash);
            }
        }
        check(expected.isEmpty(),"BOTH_ATOMS_IN_BANK");
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(System.in,"UTF-8"))){
            for(String line;(line=reader.readLine())!=null;){
                String[] f=line.split("\t",-1);check(f.length==4,"ARCHIVE_WIRE");
                byte[] raw=Base64.getDecoder().decode(f[2]);
                Map<String,Object> declaration=StrictCanonicalJson.readContextObject(f[1]);
                DevelopmentInputCP9.Header header=new DevelopmentInputCP9.Header((String)declaration.get("header"));
                try(DevelopmentInputCP9.Input data=DevelopmentInputCP9.read(
                        new ByteArrayInputStream(raw),raw.length,f[0],header,new MemoryBudgetCP4(8L<<20))){
                    for(boolean matrix:new boolean[]{true,false}){
                        Plan plan=plan(matrix);
                        int end=data.split(plan.history()).trainEnd;
                        Page page=new Page(plan,ACTION,PROTOCOL,data.inputHash,end);
                        for(int i=0;i<N;i++)page.add(data,end);
                        Result result=new Result(plan,page.frames,page.key,page.ns);
                        Map<String,Object> out=new TreeMap<>();
                        out.put("input",data.inputHash);out.put("matrix",matrix);out.put("n",data.rowCount());
                        out.put("end",end);out.put("plan",page.key);out.put("receipt",result.json);
                        out.put("proof",result.digest);
                        List<String> frames=new ArrayList<>();for(Frame frame:page.frames)frames.add(frame.raw);
                        out.put("frames",frames);
                        System.out.println("R24_SPLICE "+StrictCanonicalJson.writeContext(out));
                    }
                }
            }
        }
    }
}
