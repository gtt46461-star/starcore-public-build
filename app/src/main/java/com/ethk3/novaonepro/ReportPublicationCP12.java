package com.ethk3.novaonepro;
import java.io.*;import java.nio.channels.*;import java.util.*;import org.json.*;
/** Immutable published archives plus delivery pieces. No database, BET, settlement or model write authority. */
public final class ReportPublicationCP12 {
 private static final long MiB=1024L*1024L;private static final Map<String,Shared> OPEN=new HashMap<>();
 private ReportPublicationCP12(){}
 /** Includes snapshot, raw workspace, partials and cleanup records, unlike delivery size. */
 public static long jobPhysicalBytes(File job)throws IOException{return StorageBudgetR31.scopeBytes(job.getAbsoluteFile());}
 public static long allPhysicalBytes(File root)throws IOException{return StorageBudgetR31.scopeBytes(root.getAbsoluteFile());}
 /** Read bounded workspace custody metadata without authorizing cleanup or hashing old payloads. */
 static JSONObject snapshotCustodyR344(File root,ReportNativeCP4.Control control)throws IOException,JSONException{
  final int maximum=64;
  JSONArray rows=new JSONArray();
  JSONObject result=new JSONObject().put("scope","CURRENT_REPORT_WORKSPACE_METADATA_NOT_FROZEN_SQL_OR_CLEANUP_AUTHORITY")
      .put("sampledWallMs",System.currentTimeMillis()).put("jobs",rows);
  boolean complete=true;
  String problem="";
  try(DirectoryCursorR31 dirs=DirectoryCursorR31.open(ReportArchiveVerifierCP12.inside(root,"jobs"))){
   File dir;
   int visited=0;
   while((dir=dirs.next())!=null){
    if(!control.shouldContinue())throw new InterruptedIOException("REPORT_WORKSPACE_INVENTORY_CANCELLED");
    if(++visited>maximum){complete=false;problem="JOB_DIRECTORY_LIMIT";break;}
    if(!dir.getName().matches("[0-9a-f]{64}"))continue;
    JSONObject row=new JSONObject().put("jobId",dir.getName());
    try {
     File snapshot=ReportArchiveVerifierCP12.inside(dir,"snapshot.db");
     if(!snapshot.isFile())continue;
     row.put("workspaceFileBytes",snapshot.length());
     ReportJobJournalCP12.Job job=ReportJobJournalCP12.Job.parse(readCustodyMetadata(dir,"job.json",65536));
     if(!dir.getName().equals(job.jobId))throw new IOException("REPORT_WORKSPACE_JOB_IDENTITY");
     row.put("stage",job.stage).put("snapshotSha256Declared",job.snapshotSha).put("snapshotBytesDeclared",job.snapshotBytes)
         .put("failureOrWaitReason",job.lastReason).put("publicationManifestSha256Declared",job.manifestSha);
     File request=ReportArchiveVerifierCP12.inside(root,"requests/"+job.requestId+".json");
     String profile="UNKNOWN";
     if(request.isFile())try {
      JSONObject requestRow=new JSONObject(readCustodyMetadata(request.getParentFile(),request.getName(),65536));
      if(job.requestId.equals(requestRow.optString("requestId"))&&job.mode.equals(requestRow.optString("mode"))
          &&job.releaseHash.equals(requestRow.optString("releaseHash")))
       profile="FULL_REPORT".equals(job.mode)?(requestRow.optBoolean("includeRawEvidence")?"FULL_RAW":"DIAGNOSTIC"):job.mode;
     }catch(IOException|JSONException unavailable){row.put("requestReadError",unavailable.getClass().getSimpleName());}
     row.put("profile",profile);
     File retry=ReportArchiveVerifierCP12.inside(dir,"custody-retry-r344.json");
     if(retry.isFile())try{
      JSONObject last=new JSONObject(readCustodyMetadata(dir,retry.getName(),4096));
      if(job.jobId.equals(last.optString("jobId")))row.put("lastRecoveryReason",last.optString("reason"));
     }catch(IOException|JSONException unavailable){row.put("recoveryReadError",unavailable.getClass().getSimpleName());}
     row.put("publishedRecordPresent",ReportArchiveVerifierCP12.inside(dir,"published.json").isFile());
     row.put("deliveryIndexPresent",ReportArchiveVerifierCP12.inside(dir,"delivery/index.json").isFile());
     File cleanup=ReportArchiveVerifierCP12.inside(dir,"cleanup-r31.json");
     if(cleanup.isFile())try {
      JSONObject recorded=new JSONObject(readCustodyMetadata(dir,cleanup.getName(),16384));
      if(job.jobId.equals(recorded.optString("jobId")))
       row.put("cleanupState",recorded.optString("state")).put("cleanupReason",recorded.optString("reason"));
     }catch(IOException|JSONException unavailable){row.put("cleanupReadError",unavailable.getClass().getSimpleName());}
     String key=ReportArchiveVerifierCP12.inside(dir,"share.lock").getPath();
     synchronized(OPEN){row.put("readerLeaseInThisProcess",OPEN.containsKey(key));}
     row.put("crossProcessReaderLease","UNOBSERVED_BY_INVENTORY");
     row.put("protection", "FAILED".equals(job.stage)?"KEEP_ORIGINAL_UNTIL_SAME_SNAPSHOT_RECOVERY_OR_VERIFIED_REPLACEMENT":"EXISTING_OWNER_AND_LEASES");
    }catch(InterruptedIOException cancelled){throw cancelled;}
    catch(Exception unreadable){
     row.put("readError",unreadable.getClass().getSimpleName()).put("protection","KEEP_WORKSPACE_WITH_UNCERTAIN_METADATA");
    }
    rows.put(row);
   }
  }catch(InterruptedIOException cancelled){throw cancelled;}
  catch(IOException unavailable){complete=false;problem=unavailable.getClass().getSimpleName();}
  return result.put("enumerationComplete",complete).put("inventoryReason",problem);
 }

 private static String readCustodyMetadata(File directory,String name,int maximum)throws IOException{
  File file=ReportArchiveVerifierCP12.inside(directory,name);
  try(InputStream in=new FileInputStream(file);ByteArrayOutputStream bytes=new ByteArrayOutputStream(4096)){
   byte[] buffer=new byte[4096];
   for(int n;(n=in.read(buffer))!=-1;){
    if(n>maximum-bytes.size())throw new IOException("REPORT_WORKSPACE_METADATA_LIMIT");
    bytes.write(buffer,0,n);
   }
   return bytes.toString(java.nio.charset.StandardCharsets.UTF_8.name());
  }
 }
 private static final class Shared{final RandomAccessFile io;final FileLock lock;int refs;Shared(RandomAccessFile io,FileLock lock){this.io=io;this.lock=lock;refs=1;}}
 /** A live reader/cleanup lease conflict is retryable; corrupt publications and
  * permanent I/O failures keep their original, terminal error. */
 public static final class ShareBusyR31 extends IOException {
  private static final long serialVersionUID=1L;
  ShareBusyR31(){super("REPORT_SHARE_BUSY");}
  ShareBusyR31(Throwable cause){super("REPORT_SHARE_BUSY",cause);}
 }
 static boolean retryDelivery(Exception error) {
  if(error instanceof ShareBusyR31 || error instanceof ReportControlBudgetR31.Busy)return true;
  if(!(error instanceof StorageBudgetR31.Rejected))return false;
  String reason=((StorageBudgetR31.Rejected)error).reason;
  return "CENSUS_STALE".equals(reason)||"COORDINATOR_BUSY".equals(reason)||"SCOPE_ALREADY_OWNED".equals(reason);
 }
 public static final class Lease implements Closeable{final String key;boolean closed;Lease(String key){this.key=key;}public void close()throws IOException{synchronized(OPEN){if(closed)return;closed=true;Shared state=OPEN.get(key);if(--state.refs==0){OPEN.remove(key);try{state.lock.release();}finally{state.io.close();}}}}}
 public static Lease shared(File job)throws IOException{String key=ReportArchiveVerifierCP12.inside(job,"share.lock").getPath();synchronized(OPEN){Shared state=OPEN.get(key);if(state!=null){state.refs++;return new Lease(key);}if(OPEN.size()>=8)throw new IOException("REPORT_SHARE_LEASE_LIMIT");RandomAccessFile io=new RandomAccessFile(key,"rw");try{FileLock lock=io.getChannel().tryLock(0,Long.MAX_VALUE,true);if(lock==null)throw new ShareBusyR31();OPEN.put(key,new Shared(io,lock));return new Lease(key);}catch(Exception bad){try{io.close();}catch(IOException close){bad.addSuppressed(close);}if(bad instanceof IOException)throw(IOException)bad;if(bad instanceof OverlappingFileLockException)throw new ShareBusyR31(bad);throw new IOException("REPORT_SHARE_IO",bad);}}}
 public static JSONObject delivery(File job)throws Exception{return deliveryIndexR24(job,false);}
 /** The caller holds the shared pin. Viewing a completed report never extends its grant. */
 static JSONObject readyDeliveryR35(File job)throws Exception{return deliveryIndexR24(job,true);}

 /** One shared pin from validation through the durable grant. Cleanup contention
  * goes back to the existing delivery poll, never to a tight reader retry. */
 static JSONObject grantedDeliveryR24(File job,long now)throws Exception{
  try(Lease pin=shared(job)){
   JSONObject index=deliveryIndexR24(job,true);
   grant(job,now);
   return index;
  }
 }

 private static JSONObject deliveryIndexR24(File job,boolean granting)throws Exception{
  File file=ReportArchiveVerifierCP12.inside(job,"delivery/index.json");
  JSONObject index=new JSONObject(ReportJobJournalCP12.readAtomic(file,65536));
  ReportJobJournalCP12.Job state=ReportJobJournalCP12.Job.parse(
          ReportJobJournalCP12.readAtomic(new File(job,"job.json"),65536));
  if(granting&&(!"READY_TO_SHARE".equals(state.stage)||!state.jobId.equals(job.getName())))
   throw new IOException("REPORT_SHARE_NOT_READY");
  if(state.stage.equals("READY_TO_SHARE")){
   JSONObject pointer=new JSONObject(ReportJobJournalCP12.readAtomic(new File(job,"published.json"),4096));
   if(!state.jobId.equals(index.getString("jobId"))
        ||!state.manifestSha.equals(index.getString("manifestSha256"))
        ||state.evidenceComplete!=index.getBoolean("evidenceComplete")
        ||state.checksComplete!=index.getBoolean("checksComplete")
        ||state.allChecksPassed!=index.getBoolean("allChecksPassed")
        ||!pointer.getString("deliveryIndexSha256").equals(ReportArchiveCP4.hash(file,()->true)))
    throw new IOException("REPORT_DELIVERY_INDEX_INTEGRITY");
  }
  return index;
 }
 public static File job(File files,String id)throws Exception{if(id==null||!id.matches("[0-9a-f]{64}"))throw new IOException("REPORT_PUBLISHED_ID");File directory=ReportArchiveVerifierCP12.inside(ReportDirectoriesCP12.root(files),"jobs/"+id);ReportJobJournalCP12.Job state=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(new File(directory,"job.json"),65536));if(!state.stage.equals("READY_TO_SHARE")||!state.jobId.equals(id))throw new IOException("REPORT_NOT_PUBLISHED");return directory;}
 /** Every exported item, including a large manifest segment, is <=8MiB. Full manifest stays native-verifiable in archive/. */
 public static long prepare(File job,File archive,String id,String manifestHash,boolean complete,boolean checks,boolean passed,ReportNativeCP4.Control control)throws Exception{
  File delivery=new File(job,"delivery");if(!delivery.isDirectory()&&!delivery.mkdir())throw new IOException("REPORT_DELIVERY_DIRECTORY");JSONObject index=new JSONObject();index.put("format","SCREPORT_DELIVERY_CP12_1");index.put("jobId",id);index.put("manifestSha256",manifestHash);index.put("evidenceComplete",complete);index.put("checksComplete",checks);index.put("allChecksPassed",passed);JSONArray files=new JSONArray();long total=0;
  File manifest=new File(archive,"manifest.jsonl");if(!manifestHash.equals(ReportArchiveCP4.hash(manifest,control)))throw new IOException("REPORT_DELIVERY_MANIFEST_CHANGED");
  try(InputStream in=new FileInputStream(manifest)){byte[] buffer=new byte[32768];int number=0;while(true){int first=in.read(buffer);if(first<0)break;File segment=new File(delivery,String.format(Locale.ROOT,"M%06d.manifest",++number));try(FileOutputStream fd=new FileOutputStream(segment);OutputStream out=ReportIoR31.protect(segment,fd,control)){out.write(buffer,0,first);long bytes=first;while(bytes<ReportArchiveCP4.PART_BYTES){if(!control.shouldContinue())throw new InterruptedIOException("REPORT_DELIVERY_CANCELLED");int n=in.read(buffer,0,(int)Math.min(buffer.length,ReportArchiveCP4.PART_BYTES-bytes));if(n<0)break;out.write(buffer,0,n);bytes+=n;}out.flush();fd.getFD().sync();}total=Math.addExact(total,segment.length());item(files,segment.getName(),"delivery/"+segment.getName(),segment,control,"MANIFEST_SEGMENT");}}
  int part=0;while(true){File file=new File(archive,String.format(Locale.ROOT,"P%06d.bin",++part));if(!file.exists())break;item(files,file.getName(),archive.getName()+"/"+file.getName(),file,control,"PART");total=Math.addExact(total,file.length());}
  if(files.length()==0||files.length()>128)throw new IOException("REPORT_DELIVERY_FILES_LIMIT");index.put("files",files);index.put("manifestBytes",manifest.length());index.put("totalVolumeBytes",total);ReportJobJournalCP12.writeAtomic(new File(delivery,"index.json"),index.toString());return Math.addExact(total,new File(delivery,"index.json").length());
 }
 private static void item(JSONArray rows,String name,String path,File file,ReportNativeCP4.Control control,String kind)throws Exception{if(file.length()<1||file.length()>ReportArchiveCP4.PART_BYTES)throw new IOException("REPORT_DELIVERY_VOLUME_SIZE");JSONObject row=new JSONObject();row.put("name",name);row.put("path",path);row.put("bytes",file.length());row.put("sha256",ReportArchiveCP4.hash(file,control));row.put("kind",kind);rows.put(row);}
 /** Current delivery is one standard ZIP. The complete size is limited only by available storage. */
 public static long prepareSingleZip(File job,File archive,String id,String manifestHash,boolean complete,boolean checks,boolean passed,ReportNativeCP4.Control control)throws Exception{
  if(!manifestHash.equals(ReportArchiveCP4.hash(new File(archive,"manifest.jsonl"),control)))throw new IOException("REPORT_DELIVERY_MANIFEST_CHANGED");
  File delivery=new File(job,"delivery");if(!delivery.isDirectory()&&!delivery.mkdir())throw new IOException("REPORT_DELIVERY_DIRECTORY");
  if(new File(job,"published.json").exists())throw new IOException("REPORT_PUBLISHED_IMMUTABLE");
  ReportJobJournalCP12.Job frozen=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(new File(job,"job.json"),65536));
  if(!id.equals(frozen.jobId))throw new IOException("REPORT_DELIVERY_JOB_CHANGED");
  File zip=new File(delivery,"STARCORE_FULL_REPORT.zip");ReportArchiveVerifierCP12.writeZip(archive,zip,ReportArchiveVerifierCP12.nativeDecoder(4*MiB),control);
  JSONObject index=new JSONObject();index.put("format","SCREPORT_SINGLE_ZIP_R992");index.put("jobId",id);index.put("manifestSha256",manifestHash);index.put("evidenceComplete",complete);index.put("checksComplete",checks);index.put("allChecksPassed",passed);
  JSONObject row=new JSONObject();row.put("name",zip.getName());row.put("path","delivery/"+zip.getName());row.put("bytes",zip.length());row.put("sha256",ReportArchiveCP4.hash(zip,control));row.put("kind","SINGLE_ZIP");JSONArray files=new JSONArray();files.put(row);index.put("files",files);index.put("totalVolumeBytes",zip.length());
  index.put("exportR24",new JSONObject()
      .put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26).put("sourceTree",BuildConfig.SOURCE_TREE_R31)
      .put("versionCode",BuildConfig.VERSION_CODE).put("release",frozen.releaseHash)
      .put("snapshotSha256",frozen.snapshotSha).put("snapshotWallMs",frozen.snapshotWallMs)
      .put("requestedAt",frozen.createdWallMs).put("zipVerifiedWallMs",System.currentTimeMillis())
      .put("zipVerifiedMonoMs",android.os.SystemClock.elapsedRealtime())
      .put("exportProcess",ProcessBootIdentityR906.id()).put("scope","EXPORTER_ONLY_NOT_FETCH_SERVICE"));
  writeZipIndexR35(job,new File(delivery,"index.json"),index,control);return zip.length();
 }
 /** R30 default: one ordinary ZIP up to 20MiB, otherwise ordered byte parts of that verified ZIP.
  * Parts are not independent ZIPs. The last-written index specifies reconstruction order and whole-ZIP SHA. */
 public static final long ZIP_LIMIT_R30=20L*1024L*1024L;
 // Keep the delivery manifest bounded while allowing a compressed report of any supported file size.
 static long zipPartBytes(long size)throws IOException{
  if(size<1)throw new IOException("REPORT_ZIP_SOURCE_EMPTY");
  return Math.max(ZIP_LIMIT_R30,1+(size-1)/128);
 }
 public static final String ZIP_PART_FORMAT_R30="SCREPORT_ZIP_PARTS_R30_1";
 public static long prepareBoundedZipR30(File job,File archive,String id,String manifestHash,boolean complete,boolean checks,boolean passed,ReportNativeCP4.Control control)throws Exception{
  checkR30(control);prepareSingleZip(job,archive,id,manifestHash,complete,checks,passed,control);
  return boundZipR30(job,control);
 }
 static void checkR30(ReportNativeCP4.Control control)throws IOException{
  if(Thread.currentThread().isInterrupted()||!control.shouldContinue())throw new InterruptedIOException("REPORT_USER_CANCEL");
 }
 private static void writeZipIndexR35(File job,File index,JSONObject document,ReportNativeCP4.Control control)throws Exception{
  String next=document.toString();
  if(new File(job,"published.json").exists())throw new IOException("REPORT_PUBLISHED_IMMUTABLE");
  checkR30(control);
  // After the atomic switch the new set is authoritative. Cancellation must not
  // leave a mixed index or remove a member of that set.
  ReportJobJournalCP12.writeAtomic(index,next);
 }
 private static String readPartR35(File part,byte[] buffer,java.security.MessageDigest all,
                                   ReportNativeCP4.Control control)throws Exception{
  var digest=java.security.MessageDigest.getInstance("SHA-256");
  try(InputStream read=new FileInputStream(part)){
   for(;;){
    checkR30(control);
    int n=read.read(buffer);
    if(n<0)break;
    checkR30(control);
    digest.update(buffer,0,n);
    all.update(buffer,0,n);
    control.onHashedBytes(n);
   }
  }
  checkR30(control);
  return ReportArchiveCP4.hex(digest.digest());
 }
 static long boundZipR30(File job,ReportNativeCP4.Control control)throws Exception{
  checkR30(control);
  if(new File(job,"published.json").exists())throw new IOException("REPORT_PUBLISHED_IMMUTABLE");
  File delivery=ReportArchiveVerifierCP12.inside(job,"delivery");File indexFile=new File(delivery,"index.json");
  JSONObject index=new JSONObject(ReportJobJournalCP12.readAtomic(indexFile,65536));
  if(!"SCREPORT_SINGLE_ZIP_R992".equals(index.getString("format")))throw new IOException("R30_ZIP_SOURCE_FORMAT");
  JSONArray existing=index.getJSONArray("files");if(existing.length()!=1)throw new IOException("R30_ZIP_SOURCE_COUNT");
  JSONObject source=existing.getJSONObject(0);File zip=ReportArchiveVerifierCP12.inside(job,source.getString("path"));
  if(!"delivery/STARCORE_FULL_REPORT.zip".equals(source.getString("path"))||!zip.isFile()||zip.length()!=source.getLong("bytes"))throw new IOException("R30_ZIP_SOURCE_IDENTITY");
  long size=zip.length(),partBytes=zipPartBytes(size),parts=1+(size-1)/partBytes;
  if(parts>128)throw new IOException("R30_ZIP_DELIVERY_INDEX_LIMIT");
  File[] previous=DirectoryCursorR31.children(delivery,256);
  for(File file:previous)if(file.getName().matches("STARCORE_FULL_REPORT\\.zip\\.part[0-9]{2,3}(\\.partial)?")){
   checkR30(control);if(!file.getAbsoluteFile().equals(file.getCanonicalFile())||!file.isFile()||!file.delete())throw new IOException("R30_OLD_ZIP_PART_CLEANUP");
  }
  index.put("defaultZipLimitBytes",ZIP_LIMIT_R30).put("partBytes",partBytes);
  File semanticsFile=new File(job,ReportSemanticVerifierR31.RECEIPT);
  if(semanticsFile.isFile()){
   JSONObject semantics=new JSONObject(ReportJobJournalCP12.readAtomic(semanticsFile,128*1024));
   JSONObject coverage=semantics.optJSONObject("rawPayloadCoverageR341");
   if(coverage!=null)index.put("rawPayloadCoverageR341",coverage);
   if(semantics.has(VersionWindowR35.KEY))
    VersionReportR35.publish(index,semantics,index.getString("jobId"),control);
   JSONObject assessment=semantics.optJSONObject("checkAssessmentR342");
   if (assessment!=null && assessment.optJSONObject("execution")!=null)
    index.put("performedChecksR344",new JSONObject()
            .put("executed",assessment.getJSONObject("execution").optInt("EXECUTED",0))
            .put("registered",assessment.getInt("registeredCheckDenominator")));
  }
  if(size<=ZIP_LIMIT_R30){
   index.put("expectedVolumes",1).put("exportedVolumes",1).put("omittedVolumes",0);
   writeZipIndexR35(job,indexFile,index,control);
   return size+indexFile.length();
  }
  JSONArray rows=new JSONArray();java.security.MessageDigest all=java.security.MessageDigest.getInstance("SHA-256");long copied=0;
  try(InputStream input=new BufferedInputStream(new FileInputStream(zip),32768)){
   byte[] buffer=new byte[32768];for(int number=1;copied<size;number++){
    checkR30(control);String name=String.format(Locale.ROOT,"STARCORE_FULL_REPORT.zip.part%02d",number);
    File target=ReportArchiveVerifierCP12.inside(delivery,name),partial=new File(target.getPath()+".partial");
    long start=copied,bytes=0;java.security.MessageDigest hash=java.security.MessageDigest.getInstance("SHA-256");
    try(FileOutputStream outputFile=new FileOutputStream(partial);OutputStream output=ReportIoR31.protect(partial,outputFile,control)){
     while(bytes<partBytes&&copied<size){
      checkR30(control);
      int n=input.read(buffer,0,(int)Math.min(buffer.length,Math.min(partBytes-bytes,size-copied)));
      if(n<0)throw new EOFException("R30_ZIP_SOURCE_TRUNCATED");
      checkR30(control);
      output.write(buffer,0,n);
      checkR30(control);
      hash.update(buffer,0,n);
      bytes+=n;copied+=n;
     }
     checkR30(control);output.flush();
     checkR30(control);outputFile.getFD().sync();
    }
    // Each part is hashed against its source bytes. Compute the complete ZIP
    // digest from the durable readback; streamParts verifies both again after rename.
    checkR30(control);
    String sha=ReportArchiveCP4.hex(hash.digest());
    if(partial.length()!=bytes||!sha.equals(readPartR35(partial,buffer,all,control)))
     throw new IOException("R30_ZIP_PART_READBACK");
    checkR30(control);
    if(target.exists()||!partial.renameTo(target))throw new IOException("R30_ZIP_PART_PUBLISH");
    rows.put(new JSONObject().put("name",name).put("path","delivery/"+name).put("kind","ZIP_PART").put("partNumber",number).put("offset",start).put("bytes",bytes).put("sha256",sha));
   }
   if(input.read()!=-1)throw new IOException("R30_ZIP_SOURCE_GREW");
  }
  if(copied!=size||rows.length()!=parts||!source.getString("sha256").equals(ReportArchiveCP4.hex(all.digest())))throw new IOException("R30_ZIP_SOURCE_CHANGED");
  index.put("format",ZIP_PART_FORMAT_R30).put("files",rows).put("zipBytes",size).put("zipSha256",source.getString("sha256"));
  index.put("expectedVolumes",parts).put("exportedVolumes",rows.length()).put("omittedVolumes",0);
  index.put("reassembly","按 files 数组顺序逐字节合并全部 part01..N 为 STARCORE_FULL_REPORT.zip；长度应为 zipBytes，SHA-256 应为 zipSha256。分卷不能单独作为ZIP打开。index.json 必须与全部分卷一起保留。");
  verifyPartsR30(job,index,control);writeZipIndexR35(job,indexFile,index,control);
  if(!zip.delete())throw new IOException("R30_ZIP_REDUNDANT_SOURCE_CLEANUP");return size+indexFile.length();
 }
 static boolean verifyPartsR30(File job,JSONObject index,ReportNativeCP4.Control control)throws Exception{
  return streamParts(job,index,control,null);
 }
 static ReportSafCopyCP12.Receipt saveJoinedZipR34(File job,JSONObject index,ReportSafCopyCP12.Destination destination,ReportNativeCP4.Control control)throws Exception{
  if(!ZIP_PART_FORMAT_R30.equals(index.getString("format")))throw new IOException("R30_ZIP_SOURCE_FORMAT");
  verifyPartsR30(job,index,control);
  try(OutputStream output=destination.openOutputTruncating()){
   if(output==null)throw new IOException("REPORT_SAF_OUTPUT_UNAVAILABLE");
   streamParts(job,index,control,output);
   output.flush();
  }
  return ReportSafCopyCP12.verifyReadback(index.getString("zipSha256"),index.getLong("zipBytes"),destination,control);
 }
 private static boolean streamParts(File job,JSONObject index,ReportNativeCP4.Control control,OutputStream output)throws Exception{
  JSONArray files=index.getJSONArray("files");long size=index.getLong("zipBytes"),total=0,partBytes=zipPartBytes(size);int expected=(int)(1+(size-1)/partBytes);
  if(index.optLong("partBytes",ZIP_LIMIT_R30)!=partBytes)throw new IOException("R30_ZIP_PART_BOUND");
  if(size<=ZIP_LIMIT_R30||expected<2||expected>128||files.length()!=expected||index.getLong("expectedVolumes")!=expected||index.getLong("exportedVolumes")!=expected||index.getLong("omittedVolumes")!=0)throw new IOException("R30_ZIP_PART_COUNT");
  java.security.MessageDigest all=java.security.MessageDigest.getInstance("SHA-256");byte[] buffer=new byte[32768];
  for(int i=0;i<files.length();i++){
   checkR30(control);JSONObject row=files.getJSONObject(i);String name=String.format(Locale.ROOT,"STARCORE_FULL_REPORT.zip.part%02d",i+1);long wanted=Math.min(partBytes,size-total);
   if(!"ZIP_PART".equals(row.getString("kind"))||!name.equals(row.getString("name"))||!("delivery/"+name).equals(row.getString("path"))||row.getInt("partNumber")!=i+1||row.getLong("offset")!=total||row.getLong("bytes")!=wanted)throw new IOException("R30_ZIP_PART_IDENTITY");
   File file=ReportArchiveVerifierCP12.inside(job,row.getString("path"));if(!file.isFile()||file.length()!=wanted)throw new IOException("R30_ZIP_PART_SIZE");
   java.security.MessageDigest part=java.security.MessageDigest.getInstance("SHA-256");try(InputStream input=new FileInputStream(file)){for(;;){
    checkR30(control);int n=input.read(buffer);if(n<0)break;
    checkR30(control);all.update(buffer,0,n);part.update(buffer,0,n);
    if(output!=null){checkR30(control);output.write(buffer,0,n);}
   }}
   if(!row.getString("sha256").equals(ReportArchiveCP4.hex(part.digest())))throw new IOException("R30_ZIP_PART_HASH");total+=wanted;
  }
  if(total!=size||index.getLong("totalVolumeBytes")!=size||!index.getString("zipSha256").equals(ReportArchiveCP4.hex(all.digest())))throw new IOException("R30_ZIP_REASSEMBLY_HASH");return true;
 }
 /** Called by the sole owner after try-with-resources has released all readers, streams and input pins. */
 public static void cleanCancelledR30(File job)throws IOException{
  if(new File(job,"published.json").exists())return; // An already published immutable export is preserved.
  // User cancellation releases work, never the last frozen copy or a
  // training original. An explicit discard remains a separate owner action.
  synchronized(OPEN){
   File lease=ReportArchiveVerifierCP12.inside(job,"share.lock");
   if(OPEN.containsKey(lease.getPath()))throw new IOException("REPORT_CLEANUP_ACTIVE_SHARE");
   try(RandomAccessFile io=new RandomAccessFile(lease,"rw");FileLock lock=io.getChannel().tryLock()){
    if(lock==null)throw new IOException("REPORT_CLEANUP_ACTIVE_SHARE");
    for(File piece:DirectoryCursorR31.children(job,4096)){
     String name=piece.getName();
     if(!name.matches("phase[.]partial|members-unsorted-[0-9]+[.]jsonl|report-[0-9]+[.]partial"))continue;
     if(!piece.getAbsoluteFile().equals(piece.getCanonicalFile())||!piece.isFile()||!piece.delete())
      throw new IOException("REPORT_CANCEL_TEMPORARY_CLEANUP");
    }
   }catch(OverlappingFileLockException busy){throw new IOException("REPORT_CLEANUP_ACTIVE_SHARE",busy);}
  }
 }
 /** Age is a scan hint. The only automatic publication retirement is a verified duplicate. */
 public static void pruneOldReports(File root,File current,long now)throws Exception{
  retireOneDuplicate(root,current,now);
 }
 public static void grant(File job,long now)throws Exception{try(Lease pin=shared(job)){ReportJobJournalCP12.Job state=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(new File(job,"job.json"),65536));if(!state.stage.equals("READY_TO_SHARE"))throw new IOException("REPORT_SHARE_NOT_READY");JSONObject lease=new JSONObject();lease.put("expiresWallMs",Math.addExact(now,24*60*60*1000L));ReportJobJournalCP12.writeAtomic(new File(job,"share-until.json"),lease.toString());}}
 /** Explicit user deletion: ignore the soft 24-hour grant, honor actual open reader locks.
  * Caller holds the report-owner lock and has detached the current-job pointer. No file hashing. */
 public static boolean discardByUser(File job)throws Exception {
  if(!job.exists())return true;
  synchronized(OPEN){File lockFile=ReportArchiveVerifierCP12.inside(job,"share.lock");
  if(OPEN.containsKey(lockFile.getCanonicalPath()))return false;
  try(RandomAccessFile io=new RandomAccessFile(lockFile,"rw")){
   FileLock lock;try{lock=io.getChannel().tryLock();}catch(OverlappingFileLockException held){return false;}
   if(lock==null)return false;
   try{
    File trash=ReportArchiveVerifierCP12.inside(job.getParentFile().getParentFile(),"deleted-reports-r69");
    if(!trash.isDirectory()&&!trash.mkdir())throw new IOException("REPORT_USER_DELETE_DIRECTORY");
    File detached=ReportArchiveVerifierCP12.inside(trash,job.getName());
    if(detached.exists()||!job.renameTo(detached))throw new IOException("REPORT_USER_DELETE_DETACH");
    cleanChildren(detached,Collections.<String>emptySet());if(!detached.delete())throw new IOException("REPORT_USER_DELETE_FAILED");
   }finally{lock.release();}
  }
  return true;}
 }
 /** Resume an interrupted deletion from a directory that only explicit user deletion can create. */
 public static void finishUserDeletions(File root)throws IOException {
  File trash=ReportArchiveVerifierCP12.inside(root,"deleted-reports-r69");File[] dirs=DirectoryCursorR31.children(trash,1024);
  for(File directory:dirs){if(!directory.getName().matches("[0-9a-f]{64}")||!directory.getAbsoluteFile().equals(directory.getCanonicalFile()))throw new IOException("REPORT_USER_DELETE_PATH");
   cleanChildren(directory,Collections.<String>emptySet());if(!directory.delete())throw new IOException("REPORT_USER_DELETE_FAILED");}
 }
 /** A quota may retire an equivalent delivery, while unique evidence stays readable. */
 public static void enforceQuota(File root,File current,long quota)throws Exception{
  if(quota>0&&allPhysicalBytes(new File(root,"jobs"))>quota)pruneOldReports(root,current,System.currentTimeMillis());
 }
 private static String sealedDeliveryIdentity(File job)throws Exception{
  if(!job.getAbsoluteFile().equals(job.getCanonicalFile())||!new File(job,"published.json").isFile())return "";
  JSONObject cleanup=new JSONObject(ReportJobJournalCP12.readAtomic(new File(job,"cleanup-r31.json"),16384));
  if(!"CLEANUP_COMPLETE".equals(cleanup.optString("state")))return "";
  JSONObject index=delivery(job);
  String format=index.optString("format"), hash;long bytes;
  if(ZIP_PART_FORMAT_R30.equals(format)){
   hash=index.getString("zipSha256");bytes=index.getLong("zipBytes");
  }else if("SCREPORT_SINGLE_ZIP_R992".equals(format)){
   JSONObject zip=index.getJSONArray("files").getJSONObject(0);
   hash=zip.getString("sha256");bytes=zip.getLong("bytes");
  }else return "";
  return bytes>0&&hash.matches("[0-9a-f]{64}")?format+"|"+bytes+"|"+hash+"|"+index.getString("manifestSha256"):"";
 }
 private static void retireOneDuplicate(File root,File current,long now)throws Exception{
  long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(2);
  ReportNativeCP4.Control control=()->!Thread.currentThread().isInterrupted()&&System.nanoTime()<deadline;
  Map<String,File> retained=new HashMap<>();
  File[] candidates=DirectoryCursorR31.children(new File(root,"jobs"),1024);
  Arrays.sort(candidates,Comparator.comparingLong(File::lastModified).reversed().thenComparing(File::getName));
  for(File candidate:candidates){
   if(!control.shouldContinue())return;
   if(candidate.equals(current)||!candidate.isDirectory()||!candidate.getName().matches("[0-9a-f]{64}"))continue;
   try{
    String identity=sealedDeliveryIdentity(candidate);
    if(identity.isEmpty())continue;
    File keeper=retained.putIfAbsent(identity,candidate);
    if(keeper!=null&&deletePublished(candidate,keeper,identity,now,control))return;
   }catch(Exception damagedOrBusy){
    // The immutable publication and its cleanup state remain independent of the sweep.
    android.util.Log.i("ReportPublication", "Duplicate sweep deferred for "+candidate.getName(),damagedOrBusy);
   }
  }
 }
 private static boolean deletePublished(File job,File keeper,String identity,long now,ReportNativeCP4.Control control)throws Exception{
  File lockFile=ReportArchiveVerifierCP12.inside(job,"share.lock");
  File until=new File(job,"share-until.json");
  try(Lease retained=shared(keeper);RandomAccessFile io=new RandomAccessFile(lockFile,"rw")){
   FileLock exclusive;try{exclusive=io.getChannel().tryLock();}catch(OverlappingFileLockException open){return false;}
   if(exclusive==null)return false;
   try{
    if(until.exists()&&new JSONObject(ReportJobJournalCP12.readAtomic(until,4096)).getLong("expiresWallMs")>now)return false;
    if(!identity.equals(sealedDeliveryIdentity(job))||!identity.equals(sealedDeliveryIdentity(keeper))
      ||!verifyPublishedZip(job,control)||!verifyPublishedZip(keeper,control))return false;
    File copy=ReportArchiveVerifierCP12.inside(job,"delivery");
    File retired=ReportArchiveVerifierCP12.inside(job,"delivery-duplicate-r341");
    File receipt=new File(job,"duplicate-retirement-r341.json");
    JSONObject proof=new JSONObject().put("state","VERIFIED_EQUIVALENT").put("deliveryIdentity",identity)
      .put("retainedJob",keeper.getName()).put("retiredJob",job.getName()).put("verifiedAt",now);
    ReportJobJournalCP12.writeAtomic(receipt,proof.toString());
    if(retired.exists()||!copy.renameTo(retired))return false;
    cleanChildren(retired,Collections.<String>emptySet());
    if(!retired.delete())throw new IOException("REPORT_DUPLICATE_DIRECTORY_CLEANUP");
    ReportJobJournalCP12.writeAtomic(receipt,proof.put("state","DUPLICATE_DELIVERY_RETIRED").toString());
    return true;
   }finally{exclusive.release();}
  }
 }
 /** A verified, sealed single ZIP is sufficient for recovery; legacy multipart reports keep parts. */
 public static boolean verifyPublishedZip(File job,ReportNativeCP4.Control control)throws Exception {
  if(!new File(job,"delivery/index.json").isFile())return false;
  JSONObject index=delivery(job);boolean split=ZIP_PART_FORMAT_R30.equals(index.optString("format"));if(!split&&!"SCREPORT_SINGLE_ZIP_R992".equals(index.optString("format")))return false;
  ReportJobJournalCP12.Job state=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(new File(job,"job.json"),65536));
  if(!"READY_TO_SHARE".equals(state.stage))throw new IOException("REPORT_ZIP_NOT_PUBLISHED");
  return verifySealedZipBytesR344(job,state,index,control);
 }
 private static boolean verifySealedZipBytesR344(File job,ReportJobJournalCP12.Job state,JSONObject index,ReportNativeCP4.Control control)throws Exception{
  if(!state.jobId.equals(index.getString("jobId"))||!state.manifestSha.equals(index.getString("manifestSha256")))
   throw new IOException("REPORT_SEALED_ZIP_JOB_IDENTITY");
  boolean split=ZIP_PART_FORMAT_R30.equals(index.optString("format"));
  if(!split&&!"SCREPORT_SINGLE_ZIP_R992".equals(index.optString("format")))return false;
  if(split){verifyPartsR30(job,index,control);File manifest=ReportArchiveVerifierCP12.inside(job,state.publishedDir+"/manifest.jsonl");if(!state.manifestSha.equals(ReportArchiveCP4.hash(manifest,control)))throw new IOException("REPORT_PUBLISH_HASH");return true;}
  JSONArray files=index.getJSONArray("files");if(files.length()!=1)throw new IOException("REPORT_SINGLE_ZIP_COUNT");
  JSONObject row=files.getJSONObject(0);if(!"SINGLE_ZIP".equals(row.getString("kind"))||!"delivery/STARCORE_FULL_REPORT.zip".equals(row.getString("path")))throw new IOException("REPORT_SINGLE_ZIP_IDENTITY");
  File zip=ReportArchiveVerifierCP12.inside(job,row.getString("path"));
  if(!zip.isFile()||zip.length()<=0||zip.length()!=index.getLong("totalVolumeBytes")
      ||zip.length()!=row.getLong("bytes")||!row.getString("sha256").equals(ReportArchiveCP4.hash(zip,control)))throw new IOException("REPORT_SINGLE_ZIP_HASH");
  File manifest=ReportArchiveVerifierCP12.inside(job,state.publishedDir+"/manifest.jsonl");
  if(!state.manifestSha.equals(ReportArchiveCP4.hash(manifest,control)))throw new IOException("REPORT_PUBLISH_HASH");
  ReportZipR24.verify(zip,manifest,()->control.shouldContinue());
  return true;
 }
 /** Reconstruct a missing pointer only from closed, identical delivery bytes.
  * This step never turns a broken ZIP, a mere input seal or a cancellation into READY. */
 static void rebuildPointerR35(ReportJobJournalCP12 journal,File dir,ReportJobJournalCP12.Job state,
                               ReportNativeCP4.Control control)throws Exception{
  journal.assertOwned();
  File pointer=ReportArchiveVerifierCP12.inside(dir,"published.json");
  if(pointer.exists()||!state.jobId.equals(dir.getName())||!"FAILED".equals(state.stage)
      ||!"FULL_REPORT".equals(state.mode)||!state.evidenceComplete||!state.publishedDir.matches("archive-[0-9]+")
      ||!state.manifestSha.matches("[a-f0-9]{64}")||!journal.directory(state).getCanonicalFile().equals(dir))
      throw new IOException("R35_MISSING_SEAL");
  try(Lease pin=shared(dir)){
   File index=ReportArchiveVerifierCP12.inside(dir,"delivery/index.json");
   String sha=ReportArchiveCP4.hash(index,control);
   JSONObject delivery=new JSONObject(ReportJobJournalCP12.readAtomic(index,65536));
   if(!delivery.getBoolean("evidenceComplete")||state.checksComplete!=delivery.getBoolean("checksComplete")
           ||state.allChecksPassed!=delivery.getBoolean("allChecksPassed")
           ||!verifySealedZipBytesR344(dir,state,delivery,control))throw new IOException("R35_RECOVERY_DELIVERY");
   requireRawCoverageR31(dir,state.publishedDir);
   restoreTrainingInventoryR344(dir,control);
   ReportSemanticVerifierR31.verifyDelivery(dir,state,control);
   if(!control.shouldContinue())throw new InterruptedIOException("R35_POINTER_INTERRUPTED");
   ReportJobJournalCP12.Job old=ReportCustodyR35.job(dir);
   if(pointer.exists()||!old.stage.equals(state.stage)||old.revision!=state.revision||!old.snapshotSha.equals(state.snapshotSha)
           ||!old.manifestSha.equals(state.manifestSha)||!sha.equals(ReportArchiveCP4.hash(index,control)))
       throw new IOException("R35_POINTER_RACE");
   JSONObject body=new JSONObject().put("jobId",state.jobId).put("relativeDir",state.publishedDir)
           .put("manifestSha256",state.manifestSha).put("deliveryIndexSha256",sha)
           .put("evidenceComplete",true).put("checksComplete",state.checksComplete);
   ReportJobJournalCP12.writeAtomic(pointer,body.toString());
   if(!sha.equals(new JSONObject(ReportJobJournalCP12.readAtomic(pointer,4096)).getString("deliveryIndexSha256")))
       throw new IOException("R35_POINTER_READBACK");
  }
 }
 public static void cleanRaw(File job,String archive)throws IOException{
  if(ReportInputsLeaseCP12.currentThreadHoldsInput())throw new IOException("REPORT_CLEANUP_INPUTS_STILL_OPEN");
  // The provider holds this lease until the actual PFD closes, including recovery exports.
  synchronized(OPEN){File lockFile=ReportArchiveVerifierCP12.inside(job,"share.lock");
   if(OPEN.containsKey(lockFile.getCanonicalPath()))throw new IOException("REPORT_CLEANUP_ACTIVE_SHARE");
   try(RandomAccessFile io=new RandomAccessFile(lockFile,"rw")){
    FileLock lock;try{lock=io.getChannel().tryLock();}catch(OverlappingFileLockException busy){throw new IOException("REPORT_CLEANUP_ACTIVE_SHARE",busy);}
    if(lock==null)throw new IOException("REPORT_CLEANUP_ACTIVE_SHARE");
    try{
     File root=job.getParentFile().getParentFile();
     if("r981_reports".equals(root.getName())){
      try(ReportInputsLeaseCP12 inputs=ReportInputsLeaseCP12.tryAcquireExclusive(root.getParentFile())){
       if(inputs==null)throw new IOException("REPORT_CLEANUP_EXTERNAL_INPUT_PIN");
       cleanRawOwned(job,archive);
      }
     }else cleanRawOwned(job,archive);
    }finally{lock.release();}
   }
  }
 }
 /** Reopen the inventory member from a verified publication made by an older cleaner. */
 static void restoreTrainingInventoryR344(File job,ReportNativeCP4.Control control)throws Exception{
  final String name="training-requests-r344.jsonl";
  File target=ReportArchiveVerifierCP12.inside(job,name);
  if(target.exists())return;
  File receipt=ReportArchiveVerifierCP12.inside(job,ReportSemanticVerifierR31.RECEIPT);
  if(!receipt.isFile())return;
  JSONObject proof=new JSONObject(ReportJobJournalCP12.readAtomic(receipt,65536)).optJSONObject("rawPayloadCoverageR341");
  if(proof==null||!proof.has("trainingInventorySha256"))return;
  String hash=proof.getString("trainingInventorySha256");
  File descriptors=ReportArchiveVerifierCP12.inside(job,"attachments.jsonl");
  if(!hash.matches("[0-9a-f]{64}")||!proof.getString("attachmentDescriptorSha256").equals(ReportArchiveCP4.hash(descriptors,control)))
   throw new IOException("REPORT_INVENTORY_DESCRIPTOR_CHANGED");
  long expected=-1;
  try(ReportArchiveVerifierCP12.LineReader rows=new ReportArchiveVerifierCP12.LineReader(new FileInputStream(descriptors),8192)){
   byte[] line;
   while((line=rows.next())!=null){
    if(!control.shouldContinue())throw new InterruptedIOException("REPORT_INVENTORY_CANCELLED");
    JSONObject row=new JSONObject(new String(line,java.nio.charset.StandardCharsets.UTF_8));
    if(!name.equals(row.getString("logicalName")))continue;
    if(expected>=0||!hash.equals(row.getString("sha256"))||!"FIXED_VERIFIED".equals(row.getString("state")))
     throw new IOException("REPORT_INVENTORY_DESCRIPTOR_IDENTITY");
    expected=row.getLong("bytes");
    if(expected<0)throw new IOException("REPORT_INVENTORY_MEMBER_SIZE");
   }
  }
  JSONObject index=delivery(job);
  ReportJobJournalCP12.Job state=ReportJobJournalCP12.Job.parse(readCustodyMetadata(job,"job.json",65536));
  if(expected<0||!verifySealedZipBytesR344(job,state,index,control))throw new IOException("REPORT_INVENTORY_DELIVERY_UNVERIFIED");
  JSONArray files=index.getJSONArray("files");
  java.util.Vector<InputStream> opened=new java.util.Vector<>();
  File temp=File.createTempFile("training-recovery-",".part",job);
  try{
   for(int i=0;i<files.length();i++)opened.add(new FileInputStream(ReportArchiveVerifierCP12.inside(job,files.getJSONObject(i).getString("path"))));
   try(java.util.zip.ZipInputStream zip=new java.util.zip.ZipInputStream(new BufferedInputStream(new SequenceInputStream(opened.elements())))){
    java.util.zip.ZipEntry entry;
    while((entry=zip.getNextEntry())!=null){
     if(!control.shouldContinue())throw new InterruptedIOException("REPORT_INVENTORY_CANCELLED");
     if(!name.equals(entry.getName()))continue;
     try(FileOutputStream out=new FileOutputStream(temp)){
      byte[] buffer=new byte[32768];long count=0;int n;
      while((n=zip.read(buffer))!=-1){
       if(!control.shouldContinue())throw new InterruptedIOException("REPORT_INVENTORY_CANCELLED");
       count=Math.addExact(count,n);if(count>expected)throw new IOException("REPORT_INVENTORY_MEMBER_SIZE");out.write(buffer,0,n);
      }
      if(count!=expected)throw new IOException("REPORT_INVENTORY_MEMBER_SIZE");
      out.getFD().sync();
     }
     if(!hash.equals(ReportArchiveCP4.hash(temp,control)))throw new IOException("REPORT_INVENTORY_MEMBER_HASH");
     if(!temp.renameTo(target))throw new IOException("REPORT_INVENTORY_PUBLISH");
     return;
    }
   }
   throw new IOException("REPORT_INVENTORY_MEMBER_MISSING");
  }finally{
   for(InputStream in:opened)in.close();
   if(temp.exists()&&!temp.delete())throw new IOException("REPORT_INVENTORY_TEMP_CLEANUP");
  }
 }

 private static void cleanRawOwned(File job,String archive)throws IOException{
  try{
   if(!verifyPublishedZip(job,()->!Thread.currentThread().isInterrupted()))
    throw new IOException("REPORT_REPLACEMENT_INDEX_MISSING_OR_FORMAT_UNKNOWN");
   requireRawCoverageR31(job,archive);
   File directory=ReportArchiveVerifierCP12.inside(job,archive);
   if(new File(job,ReportSemanticVerifierR31.RECEIPT).isFile()){
    ReportJobJournalCP12.Job state=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(new File(job,"job.json"),65536));
    restoreTrainingInventoryR344(job,()->!Thread.currentThread().isInterrupted());
    long[] copies=ReportSemanticVerifierR31.retireVerifiedCopiesR35(job,state,()->!Thread.currentThread().isInterrupted());
    File evidence=ReportArchiveVerifierCP12.inside(job,"copy-release-r35.json");
    if(copies[1]>0||!evidence.exists()){
     JSONObject receipt=new JSONObject().put("jobId",state.jobId).put("manifest",state.manifestSha)
             .put("retainedDeliveryReferences",copies[0]).put("releasedWorkspaceCopies",copies[1])
             .put("releasedRegularBytes",copies[2]).put("at",System.currentTimeMillis());
     ReportJobJournalCP12.writeAtomic(evidence,receipt.toString());
    }
    File[] parts=DirectoryCursorR31.children(directory,4096);
    for(File part:parts)if(part.getName().matches("P[0-9]{6}\\.bin")){
     if(!part.getAbsoluteFile().equals(part.getCanonicalFile())||!part.isFile()||!part.delete())throw new IOException("REPORT_PART_CLEANUP_FAILED");
    }
   }else{
    // Legacy delivery cannot substitute for its private archive without the semantic receipt.
    // Keep the real archive parts and verify them before retiring the redundant snapshot.
    ReportJobJournalCP12.Job state=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(new File(job,"job.json"),65536));
    if(!ReportArchiveVerifierCP12.verify(directory,state.jobId,ReportArchiveVerifierCP12.nativeDecoder(4L<<20),
      ()->!Thread.currentThread().isInterrupted(),null).evidenceComplete)
     throw new IOException("REPORT_LEGACY_REPLACEMENT_INCOMPLETE");
   }
   // Only release verified, reproducible workspace members. Unknown files,
   // training inventories and prior negative receipts are kept even if the
   // current version does not understand them.
   Set<String> keep=new HashSet<>(Arrays.asList("job.json","published.json","delivery","share.lock","share-until.json",
           "R30_SUCCESSFUL_SUMMARY_CANDIDATE.json",ReportSemanticVerifierR31.RECEIPT,"attachments.jsonl",
           "source-manifest.json","training-requests-r344.jsonl","cleanup-r31.json","recovered-failure-r344.json",
           ReportCustodyR35.ORIGINAL,"custody-r35.json","custody-retry-r344.json",archive));
   for(File f:DirectoryCursorR31.children(job,4096)){
    String name=f.getName();
    if(name.equals("snapshot.db")||name.equals("inputs-complete.json")||name.equals("runtime-observation.json")
            ||name.matches("members-(unsorted|sorted)-[0-9]+[.]jsonl"))continue;
    keep.add(name);
   }
   cleanChildren(job,keep);
  }catch(IOException error){throw error;}catch(Exception error){throw new IOException("REPORT_CLEANUP_VERIFICATION_FAILED",error);}
 }
 /** FULL_RAW can retire its private DB only when the verified archive actually contains that exact DB. */
 static void requireRawCoverageR31(File job,String archive)throws Exception{
  ReportJobJournalCP12.Job state=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(new File(job,"job.json"),65536));
  File request=new File(job.getParentFile().getParentFile(),"requests/"+state.requestId+".json");boolean raw=false,known=false;
  if(request.isFile()){
   JSONObject row=new JSONObject(ReportJobJournalCP12.readAtomic(request,65536));
   if(!state.requestId.equals(row.getString("requestId"))||!state.mode.equals(row.getString("mode"))
     ||!state.releaseHash.equals(row.getString("releaseHash")))throw new IOException("REPORT_CLEANUP_REQUEST_IDENTITY");
   if(row.has("includeRawEvidence")){raw=row.getBoolean("includeRawEvidence");known=true;}
  }
  File manifest=new File(job,archive+"/manifest.jsonl");if(manifest.length()>64L*1024*1024)throw new IOException("REPORT_CLEANUP_MANIFEST_BUDGET");
  boolean contains=false;String scope="";int linesRead=0;try(ReportArchiveVerifierCP12.LineReader lines=new ReportArchiveVerifierCP12.LineReader(new FileInputStream(ReportArchiveVerifierCP12.inside(job,archive+"/manifest.jsonl")),8192)){byte[] bytes;while((bytes=lines.next())!=null){if(++linesRead>200000||Thread.currentThread().isInterrupted())throw new IOException("REPORT_CLEANUP_MANIFEST_SCAN_BOUND");JSONObject row=new JSONObject(new String(bytes,java.nio.charset.StandardCharsets.UTF_8));if("member".equals(row.optString("kind"))&&"snapshot.db".equals(row.optString("name")))contains=state.snapshotSha.equals(row.optString("raw_sha256"))&&state.snapshotBytes==row.optLong("raw_bytes",-1);if("footer".equals(row.optString("kind")))scope=row.optString("scope");}}
  boolean manifestRaw="FULL_REPORT_SINGLE_SNAPSHOT_AND_FROZEN_ATTACHMENTS".equals(scope);
  boolean diagnostic="COMPLETE_DIAGNOSTIC_R64_RAW_PAYLOADS_EXCLUDED".equals(scope);
  if(!known){if(!diagnostic&&!manifestRaw)throw new IOException("REPORT_CLEANUP_COVERAGE_UNKNOWN");raw=manifestRaw;}
  File semantic=ReportArchiveVerifierCP12.inside(job,ReportSemanticVerifierR31.RECEIPT);
  if(semantic.isFile()){
   JSONObject proof=new JSONObject(ReportJobJournalCP12.readAtomic(semantic,65536));
   if(!state.jobId.equals(proof.getString("jobId"))||!state.snapshotSha.equals(proof.getString("snapshotSha256"))
     ||raw!=proof.getBoolean("rawEvidence"))throw new IOException("REPORT_CLEANUP_PROFILE_OR_SNAPSHOT_MISMATCH");
  }
  if(raw&&!contains)throw new IOException("REPORT_FULL_RAW_MEMBER_MISSING_PROTECTED");
  File snapshot=ReportArchiveVerifierCP12.inside(job,"snapshot.db");
  if(snapshot.exists()&&(!snapshot.isFile()||snapshot.length()!=state.snapshotBytes
      ||!state.snapshotSha.equals(ReportArchiveCP4.hash(snapshot,()->!Thread.currentThread().isInterrupted()))))
   throw new IOException("REPORT_CLEANUP_WORKSPACE_SNAPSHOT_CHANGED");

 }
 /** Retire only caller-authorized recovery copies and respect actual cross-process share readers. */
 public static boolean tryDeleteRecoveryR31(File directory)throws IOException{
  synchronized(OPEN){File lockFile=ReportArchiveVerifierCP12.inside(directory,"share.lock");if(OPEN.containsKey(lockFile.getCanonicalPath()))return false;
  try(RandomAccessFile io=new RandomAccessFile(lockFile,"rw")){
   FileLock lock;try{lock=io.getChannel().tryLock();}catch(OverlappingFileLockException busy){return false;}if(lock==null)return false;
   try{cleanChildren(directory,new HashSet<String>(Arrays.asList("share.lock")));}finally{lock.release();}
  }
  if(lockFile.exists()&&!lockFile.delete())throw new IOException("REPORT_RECOVERY_LOCK_CLEANUP");if(!directory.delete())throw new IOException("REPORT_RECOVERY_DIRECTORY_CLEANUP");return true;}
 }
 private static void cleanChildren(File directory,Set<String> keep)throws IOException{cleanChildren(directory,keep,0,new int[]{0});}
 private static void cleanChildren(File directory,Set<String> keep,int depth,int[] entries)throws IOException{
  if(depth>16)throw new IOException("REPORT_CLEANUP_DEPTH_LIMIT");
  try(DirectoryCursorR31 cursor=DirectoryCursorR31.open(directory)){File file;while((file=cursor.next())!=null){
   if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("REPORT_CLEANUP_CANCELLED");
   if(++entries[0]>200000)throw new IOException("REPORT_CLEANUP_ENTRY_LIMIT");if(keep.contains(file.getName()))continue;
   if(!file.getAbsoluteFile().equals(file.getCanonicalFile()))throw new IOException("REPORT_CLEANUP_SYMLINK");
   if(file.isDirectory())cleanChildren(file,Collections.<String>emptySet(),depth+1,entries);
   if(!file.delete())throw new IOException("REPORT_CLEANUP_FAILED");
  }}
 }

 static void pruneTerminal(ReportJobJournalCP12 journal,String current)throws Exception {
  File root=journal.root();
  long deadline=android.os.SystemClock.elapsedRealtime()+120000L;
  File cursor=new File(root,"failed-custody-cursor-r344.json");
  String after="";
  if(cursor.isFile())try{after=new JSONObject(ReportJobJournalCP12.readAtomic(cursor,512)).optString("jobId");}
  catch(IOException|JSONException unreadable){android.util.Log.w("ReportPublicationCP12","Restarting custody scan",unreadable);}
  File[] jobs=DirectoryCursorR31.children(new File(root,"jobs"),1024);
  Arrays.sort(jobs,Comparator.comparing(File::getName));
  int first=0;
  while(first<jobs.length&&jobs[first].getName().compareTo(after)<=0)first++;
  for(int offset=0;offset<jobs.length;offset++){
   File directory=jobs[(first+offset)%jobs.length];
   if(directory.getName().equals(current)||!new File(directory,"published.json").isFile()
           ||!new File(directory,"snapshot.db").isFile())continue;
   try{
    ReportJobJournalCP12.Job state=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(new File(directory,"job.json"),65536));
    if(!state.jobId.equals(directory.getName())||!"FAILED".equals(state.stage))continue;
    if(journal.recoverSealedPublicationR344(state,()->!Thread.currentThread().isInterrupted()
            &&android.os.SystemClock.elapsedRealtime()<deadline))ReportCleanupR31.enrollReadyDirectoryR31(directory,state);
   }catch(InterruptedIOException stop){throw stop;}
   catch(Exception protectedInput){
    String detail=String.valueOf(protectedInput.getMessage());
    String reason=detail.matches("[A-Z][A-Z0-9_:.]{1,150}")?detail:protectedInput.getClass().getSimpleName();
    ReportJobJournalCP12.writeAtomic(new File(directory,"custody-retry-r344.json"),new JSONObject()
            .put("jobId",directory.getName()).put("reason",reason).put("at",System.currentTimeMillis()).toString());
    android.util.Log.w("ReportPublicationCP12","Failed publication retained: "+directory.getName(),protectedInput);
   }
   ReportJobJournalCP12.writeAtomic(cursor,new JSONObject().put("jobId",directory.getName()).toString());
   break;
  }
  pruneTerminal(root,current);
 }

 public static void pruneTerminal(File root,String current)throws Exception {
  for(File directory:DirectoryCursorR31.children(new File(root,"jobs"),1024)){
   String id=directory.getName();
   if(id.equals(current)||!id.matches("[0-9a-f]{64}"))continue;
   ReportJobJournalCP12.Job state;
   try{state=ReportJobJournalCP12.Job.parse(readCustodyMetadata(directory,"job.json",65536));}
   catch(Exception unreadable){continue;}
   if(!id.equals(state.jobId))continue;
   if(new File(directory,"published.json").exists()){
    if("READY_TO_SHARE".equals(state.stage))ReportCleanupR31.enrollReadyDirectoryR31(directory,state);
    continue;
   }
   if(!"FAILED".equals(state.stage)&&!"CANCELLED".equals(state.stage)&&!"RETENTION_READY".equals(state.stage))continue;
   // Retention pages have a separate durable receipt. Full report inputs can
   // outlive their request, including a cancellation before the ZIP was sealed.
   if("FULL_REPORT".equals(state.mode)&&containsUnreleasedInput(directory))continue;
   if(tryDeleteRecoveryR31(directory))ReportJobJournalCP12.removeCancellation(root,state.jobId);
  }
 }

 private static boolean containsUnreleasedInput(File directory)throws IOException{
  try(DirectoryCursorR31 cursor=DirectoryCursorR31.open(directory)){
   File child;
   while((child=cursor.next())!=null){
    String name=child.getName();
    if(!"job.json".equals(name)&&!"share.lock".equals(name))return true;
   }
  }
  return false;
 }

 /** Expire terminal metadata, including failures before request publication. Pending work is protected. */
 public static void pruneRequestMetadata(File root,long now)throws Exception {
  ReportBudgetSU2.pruneHeavyRecovery(root,now);   // R13-P34: heavy recovery/saf parts: newest 3, at most 24h
  File requests=new File(root,"requests");File[] files=DirectoryCursorR31.children(requests,4096);
  // Clean old installations before enforcing retention. A historical backlog is not an export failure.
  Set<String> pending=ReportRequestQueueCP12.pendingIds(root);List<File> terminal=new ArrayList<>();
  for(File file:files){
   if(!file.getName().matches("[0-9a-f]{64}\\.ack\\.json"))continue;
   String id=file.getName().substring(0,64);if(pending.contains(id))continue;
   JSONObject ack=new JSONObject(ReportJobJournalCP12.readAtomic(file,8192));
   String stage=ack.optString("stage",ack.optString("state",""));
   if(!stage.equals("READY_TO_SHARE")&&!stage.equals("FAILED")&&!stage.equals("CANCELLED")&&!stage.equals("VERIFIED_READBACK"))continue;
   File request=new File(requests,id+".json");
   if(request.exists()){
    JSONObject body=new JSONObject(ReportJobJournalCP12.readAtomic(request,65536));
    if(body.optString("mode","").equals("RETENTION_PAGE"))continue;
   }
   terminal.add(file);
  }
  Collections.sort(terminal,(a,b)->Long.compare(a.lastModified(),b.lastModified()));int retained=terminal.size();
  for(File ack:terminal){
   if(retained<=256&&now-ack.lastModified()<7*24*60*60*1000L)continue;
   String id=ack.getName().substring(0,64);
   boolean protectedRecovery=false;for(String kind:new String[]{"recovery","saf-parts"})if(new File(root,kind+"/"+id).isDirectory()&&!ReportBudgetSU2.retirableRecovery(root,id))protectedRecovery=true;if(protectedRecovery)continue;
   String cancelJob=new JSONObject(ReportJobJournalCP12.readAtomic(ack,8192)).optString("jobId","");
   File request=new File(requests,id+".json");
   if(cancelJob.matches("[0-9a-f]{64}")){
    File workspace=ReportArchiveVerifierCP12.inside(root,"jobs/"+cancelJob);
    if(workspace.isDirectory()&&!new File(workspace,"published.json").exists()&&containsUnreleasedInput(workspace))continue;
   }
   boolean allRetired=true;
   for(String relative:new String[]{"observations/"+id,"recovery/"+id,"saf-parts/"+id}) {
    File generated=ReportArchiveVerifierCP12.inside(root,relative);
    if(generated.isDirectory()&&!tryDeleteRecoveryR31(generated))allRetired=false;
   }
   if(!allRetired)continue; // ACK remains discoverable after the final reader closes.
   if(request.exists()&&!request.delete())throw new IOException("REPORT_REQUEST_METADATA_CLEANUP");
   if(!ack.delete())throw new IOException("REPORT_REQUEST_METADATA_CLEANUP");
   ReportJobJournalCP12.removeCancellation(root,id);
   if(cancelJob.matches("[0-9a-f]{64}"))ReportJobJournalCP12.removeCancellation(root,cancelJob);
   File receipt=ReportArchiveVerifierCP12.inside(root,"saf/"+id+".json");
   if(receipt.exists()&&!receipt.delete())throw new IOException("REPORT_REQUEST_METADATA_CLEANUP");
   for(String relative:new String[]{"observations/"+id,"recovery/"+id,"saf-parts/"+id}){
    File generated=ReportArchiveVerifierCP12.inside(root,relative);
    if(generated.isDirectory()){
     if(!tryDeleteRecoveryR31(generated))continue;
    }
   }
   File failure=ReportArchiveVerifierCP12.inside(root,"failures/"+id+".txt");
   if(failure.exists()&&!failure.delete())throw new IOException("REPORT_EXPIRED_FAILURE_CLEANUP");
   retained--;
  }
 }

}
