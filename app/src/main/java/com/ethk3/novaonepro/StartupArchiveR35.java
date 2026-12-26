package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.*;
import java.nio.channels.FileLock;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** The SHA in a frame reference always describes the original CRC-framed
 * bytes, including when its only surviving copy uses lossless compression. */
final class StartupArchiveR35 {
    private StartupArchiveR35(){}
    static final String TIER="lossless-r35";
    private static final String NAME="[a-z0-9_-]{1,32}-[a-f0-9]{64}[.]frames";
    private static final int LIMIT=StartupStageJournalR341.LIMIT;
    private static final long BUDGET=StartupStageJournalR341.ARCHIVE_BUDGET;
    private static void check(File f)throws IOException{
        if(!f.getCanonicalFile().equals(f.getAbsoluteFile()))throw new IOException("R35_JOURNAL_LINK");
    }
    private static File[] files(File dir)throws IOException{
        if(!dir.exists())return new File[0];
        check(dir);
        File[] list=dir.listFiles();
        if(list==null||list.length>4096)throw new IOException("R35_JOURNAL_DIRECTORY");
        return list;
    }
    static File[] segments(File archive,String owner)throws IOException{
        // List hot first. A mover publishes and fsyncs a verified packed
        // copy before unlinking its byte-identical uncompressed duplicate.
        Map<String,File> result=new TreeMap<>();
        for(File tier:new File[]{archive,new File(archive,TIER)})for(File file:files(tier)){
            if(file.getName().matches(owner+"-[a-f0-9]{64}[.]frames")){
                check(file);
                result.putIfAbsent(file.getName(),file);
            }
        }
        return result.values().toArray(new File[0]);
    }
    static File logical(File file){
        return TIER.equals(file.getParentFile().getName())?new File(file.getParentFile().getParentFile(),file.getName()):file;
    }
    static byte[] original(File file)throws IOException{
        check(file);
        if(!file.getName().matches(NAME))throw new IOException("R341_JOURNAL_ARCHIVE_IDENTITY");
        File path=logical(file);
        byte[] raw=null;
        if(path.equals(file)){
            try{
                if(path.isFile()){
                    if(path.length()>LIMIT)throw new IOException("R341_JOURNAL_ARCHIVE_IDENTITY");
                    raw=StorageBudgetR31.readBounded(path,LIMIT);
                }
            }catch(IOException moved){
                if(path.exists())throw moved;
            }
        }
        if(raw==null){
            File packed=new File(new File(path.getParentFile(),TIER),path.getName());
            check(packed);
            if(!packed.isFile()||packed.length()<=0||packed.length()>LIMIT)
                throw new IOException("R341_JOURNAL_ARCHIVE_IDENTITY");
            try(GZIPInputStream in=new GZIPInputStream(new BufferedInputStream(new FileInputStream(packed),16384))){
                ByteArrayOutputStream decoded=new ByteArrayOutputStream();
                byte[] chunk=new byte[8192];
                for(int n;(n=in.read(chunk))!=-1;){
                    if(n>LIMIT-decoded.size())throw new IOException("R35_JOURNAL_OVERSIZE");
                    decoded.write(chunk,0,n);
                }
                raw=decoded.toByteArray();
            }catch(IOException failure){throw new IOException("R341_JOURNAL_ARCHIVE_IDENTITY",failure);}
        }
        if(raw.length==0||!StartupStageJournalR341.archiveHash(file).equals(StatsR27.sha256(raw)))
            throw new IOException("R341_JOURNAL_ARCHIVE_IDENTITY");
        return raw;
    }
    private static long size(File dir,List<File> plain)throws IOException{
        File cold=new File(dir,TIER);
        long used=0;
        for(File tier:new File[]{dir,cold})for(File file:files(tier)){
            check(file);
            if(file.equals(cold)&&file.isDirectory())continue;
            if(!file.isFile())throw new IOException("R35_JOURNAL_UNKNOWN_ENTRY");
            used=Math.addExact(used,file.length());
            if(plain!=null&&tier==dir&&file.getName().matches(NAME))plain.add(file);
        }
        return used;
    }
    static Map<String,Object> capacity(File dir)throws IOException{
        long used=size(dir,null);
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("archiveFileBytes",used);out.put("maximumBytes",BUDGET);
        out.put("headroomBytes",BUDGET-used);
        out.put("state",used+LIMIT>BUDGET?"PROTECTED_NEAR_LIMIT":used>BUDGET*4/5?"ROTATION_DUE":"WITHIN_BUDGET");
        return out;
    }
    /** Serialized across owners. Originals which fail any closed-pair, CRC or
     * digest check remain untouched, including during process recovery. */
    static File publish(File part,File target)throws IOException{
        File dir=target.getParentFile(),cold=new File(dir,TIER);
        check(target);check(cold);
        File lease=new File(dir.getParentFile(),"archive-r35.lock");check(lease);
        try(RandomAccessFile owner=new RandomAccessFile(lease,"rw");FileLock held=owner.getChannel().lock()){
            if(target.exists())return target;
            File existing=new File(cold,target.getName());
            if(existing.exists()){original(existing);return existing;}
            List<File> hot=new ArrayList<>();
            long used=size(dir,hot);
            if(used+part.length()>BUDGET*4/5){
                hot.sort(Comparator.comparingLong(File::lastModified).thenComparing(File::getName));
                if(!cold.isDirectory()&&!cold.mkdir())throw new IOException("R35_JOURNAL_COLD_DIRECTORY");
                int inspected=0;
                for(File entry:hot){
                    if(++inspected>6||Thread.currentThread().isInterrupted())break;
                    try{used-=pack(entry,cold);}
                    catch(IOException unavailable){
                        if(used+part.length()>BUDGET)continue;
                        break;
                    }
                    if(used+part.length()<=BUDGET-LIMIT)break;
                }
                used=size(dir,null);
            }
            if(used+part.length()>BUDGET)throw new StartupStageJournalR341.ProtectedCapacity();
            if(!part.renameTo(target))throw new IOException("R341_JOURNAL_ARCHIVE_PUBLISH");
            StartupStageJournalR341.forceDirectory(dir);
            return target;
        }
    }
    private static long pack(File hot,File cold)throws IOException{
        byte[] source=original(hot);
        StartupStageJournalR341.decodeClosedR35(source);
        File packed=new File(cold,hot.getName());check(packed);
        boolean duplicate=packed.isFile();
        if(!duplicate){
            File part=File.createTempFile("gzip-r35-",".part",cold.getParentFile().getParentFile());
            try{
                try(FileOutputStream stream=new FileOutputStream(part);GZIPOutputStream out=new GZIPOutputStream(stream)){
                    out.write(source);out.finish();stream.getFD().sync();
                }
                if(part.length()>=source.length)return 0;
                if(!part.renameTo(packed))throw new IOException("R35_JOURNAL_PACKED_PUBLISH");
            }finally{if(part.isFile()&&!part.delete())throw new IOException("R35_JOURNAL_PART_RETAINED");}
        }
        StartupStageJournalR341.forceDirectory(cold);
        StartupStageJournalR341.forceDirectory(cold.getParentFile());
        if(!Arrays.equals(source,original(packed))||!Arrays.equals(source,original(hot)))
            throw new IOException("R35_JOURNAL_PACKED_READBACK");
        if(!hot.delete())throw new IOException("R35_JOURNAL_PRIVATE_COPY_RETAINED");
        StartupStageJournalR341.forceDirectory(hot.getParentFile());
        return source.length-(duplicate?0:packed.length());
    }
}
