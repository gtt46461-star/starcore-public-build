package com.ethk3.novaonepro;
import org.json.JSONObject;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.concurrent.atomic.AtomicReference;
import java.io.Closeable;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.Writer;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.BufferedWriter;
import java.io.OutputStreamWriter;
import java.io.FilterWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/** CP4 proposed implementation. Owns report metadata only; never creates DbStore or writes business state. */
public final class ReportCatalogCP4 {
    public static final int PAGE_UTF8_BYTES = 2 * 1024 * 1024;
    private static final int MAX_RECORD_UTF8_BYTES = 128 * 1024;
    private static final int SQL_CHUNK_CHARS = 8192;
    private static final int MAX_CHECKS = 2048;
    private ReportCatalogCP4() {}
    private static final AtomicReference<CancellationSignal> ACTIVE_CANCEL = new AtomicReference<CancellationSignal>();
    public static void cancelActive() { CancellationSignal c=ACTIVE_CANCEL.get();if(c!=null)c.cancel(); }
    private static Cursor query(SQLiteDatabase db,String sql,String[] args) { return db.rawQuery(sql,args,ACTIVE_CANCEL.get()); }

    private static final class SchemaHeader {
        final String type,name,table;
        final long rowid,rootPage,sqlChars;
        SchemaHeader(Cursor c) {
            rowid=c.getLong(0);type=c.getString(1);name=c.getString(2);table=c.getString(3);
            rootPage=c.getLong(4);sqlChars=c.isNull(5)?-1:c.getLong(5);
        }
    }

    /** Caller checks cancellation, available space and durable job ownership. Throw on cancellation. */
    public interface Progress { void checkpoint(String phase, long completed) throws IOException; }
    /** Root archive owner supplies buffered file writers, then records their hashes in the immutable manifest. */
    public interface Pages {
        Writer open(int pageNumber) throws IOException;
        void committed(int pageNumber, long utf8Bytes, long records) throws IOException;
    }
    /** Bind only one of the96 canonical pure snapshot evaluators; absent implementations abort. */
    public interface CheckRunner { CheckResult run(SnapshotQuery input) throws Exception; }
    public enum CheckKind { ASSERTION, DIAGNOSTIC, REFERENCE }
    public static final class CheckResult {
        public final String executionState,domainOutcome,health,state,reason,evidence;
        public CheckResult(String execution,String outcome,String health,String reason,String evidence){
            if(!"EXECUTED".equals(execution)&&!"READ_ERROR".equals(execution)&&!"CANCELLED".equals(execution))throw new IllegalArgumentException("CHECK_EXECUTION_STATE");
            if(outcome==null||outcome.isEmpty()||health==null||!health.matches("PASS|OBSERVED|WARN|FAIL|NOT_PROVEN|UNKNOWN|NOT_APPLICABLE"))throw new IllegalArgumentException("CHECK_OUTCOME");
            this.executionState=execution;this.domainOutcome=bounded(outcome);this.health=health;this.state=this.domainOutcome;this.reason=bounded(reason);this.evidence=bounded(evidence);
        }
        public CheckResult(String state,String reason,String evidence){this("EXECUTED",state,ReportCheckRegistryCP12.health(state),reason,evidence);}
    }
    public static final class CheckSpec {
        public final String id, section, sourcePath, sourceMethod, queryContract, evidenceMember;
        public final boolean required;
        public final CheckKind kind;
        public final CheckRunner runner;
        public CheckSpec(String id, String section, String sourcePath, String sourceMethod,
                String queryContract, String evidenceMember, boolean required, CheckRunner runner) {
            this(id,section,sourcePath,sourceMethod,queryContract,evidenceMember,required,
                    required?CheckKind.DIAGNOSTIC:CheckKind.REFERENCE,runner);
        }
        public CheckSpec(String id,String section,String sourcePath,String sourceMethod,
                String queryContract,String evidenceMember,boolean required,CheckKind kind,CheckRunner runner) {
            this.id = bounded(id); this.section = bounded(section); this.sourcePath = bounded(sourcePath);
            this.sourceMethod = bounded(sourceMethod); this.queryContract = bounded(queryContract);
            this.evidenceMember = bounded(evidenceMember); this.required = required; this.runner = runner;
            if(kind==null)throw new IllegalArgumentException("CHECK_KIND");this.kind=kind;
            if (id == null || id.length() == 0) throw new IllegalArgumentException("CHECK_ID");
        }
    }
    /** A completed computation may truthfully report FAIL; a count is never its replacement. */
    public static boolean hasCompleteResult(CheckSpec spec,CheckResult result) {
        if(spec==null||result==null||!"EXECUTED".equals(result.executionState)
                ||result.evidence==null||result.evidence.trim().isEmpty())return false;
        switch(spec.kind){
            case ASSERTION:return "PASS".equals(result.domainOutcome)||"FAIL".equals(result.domainOutcome);
            case DIAGNOSTIC:return !result.domainOutcome.isEmpty();
            case REFERENCE:return "N/A".equals(result.domainOutcome)&&"NOT_APPLICABLE".equals(result.health);
            default:throw new AssertionError(spec.kind);
        }
    }
    public static boolean isHealthy(CheckSpec spec,CheckResult result){
        if(!hasCompleteResult(spec,result))return false;
        if(spec.kind==CheckKind.REFERENCE)return true;
        if(spec.kind==CheckKind.ASSERTION)return "PASS".equals(result.domainOutcome);
        return "PASS".equals(result.health)||"OBSERVED".equals(result.health);
    }
    public static final class SnapshotQuery {
        private final SQLiteDatabase db;
        private SnapshotQuery(SQLiteDatabase db) { this.db = db; }
        /** Scalar integer-only API prevents new huge raw TEXT/BLOB allocations in check adapters. */
        public long scalarLong(String sql, String[] args) {
            if (sql == null || !sql.trim().toUpperCase(java.util.Locale.ROOT).startsWith("SELECT ")
                    || sql.indexOf(';') >= 0) throw new IllegalArgumentException("CHECK_SELECT_ONLY");
            try (Cursor c = query(db,sql,args)) {
                if (!c.moveToFirst() || c.getColumnCount() != 1 || c.isNull(0)
                        || c.getType(0) != Cursor.FIELD_TYPE_INTEGER) {
                    throw new IllegalStateException("CHECK_SCALAR_INTEGER_REQUIRED");
                }
                long value = c.getLong(0);
                if (c.moveToNext()) throw new IllegalStateException("CHECK_SCALAR_MULTIPLE_ROWS");
                return value;
            }
        }
    }
    /** Reuse complete table_info results on this immutable handle. Uncached tables use PRAGMA directly. */
    private static final class ColumnCache {
        final Map<String,List<ReportDiagnosticEvidenceR64.Column>> tables=new HashMap<>();
        long remaining;
        ColumnCache(boolean compact){remaining=compact?2L*1024*1024:0;}
        void collect(SQLiteDatabase db,JsonPages out,String table,Progress progress)throws IOException {
            List<ReportDiagnosticEvidenceR64.Column> columns=remaining>0?new ArrayList<>():null;
            pragma(out,db,"table_info",table,progress,columns);
            if(columns==null)return;
            long size=96L+2L*table.length();
            for(ReportDiagnosticEvidenceR64.Column c:columns)
                size+=96L+2L*c.name.length()+(c.type==null?0L:2L*c.type.length());
            if(size<=remaining){tables.put(table,columns);remaining-=size;}
        }
    }
    public static final class Result {
        private final SQLiteDatabase snapshot;
        private final ColumnCache columnCache;
        List<ReportDiagnosticEvidenceR64.Column> columns(SQLiteDatabase source,String table) {
            if (snapshot != source) throw new IllegalArgumentException("REPORT_CATALOG_SNAPSHOT_MISMATCH");
            return columnCache.tables.get(table);
        }
        private final Map<String,Long> tableCounts;
        Long tableCount(SQLiteDatabase source,String table) {
            if (snapshot != source) throw new IllegalArgumentException("REPORT_CATALOG_SNAPSHOT_MISMATCH");
            return tableCounts.get(table);
        }
        public final long objects, rows, checks, unevaluated, queryErrors;
        public final int tables;
        public final String scope;
        public final List<File> indexFiles;
        public final boolean evidenceCatalogComplete, checksComplete, allChecksPassed;
        private Result(SQLiteDatabase snapshot,Map<String,Long> tableCounts,ColumnCache columnCache,long objects,long tables,long rows,long checks,long unevaluated,long queryErrors,
                boolean evidenceCatalogComplete,boolean checksComplete,boolean allChecksPassed) {
            this.columnCache=columnCache;
            this.snapshot=snapshot;
            this.tableCounts=Collections.unmodifiableMap(tableCounts);
            if(tables>Integer.MAX_VALUE)throw new IllegalArgumentException("TOO_MANY_TABLES");
            this.objects=objects;this.tables=(int)tables;this.rows=rows;this.checks=checks;
            this.scope="COMPLETE_DIAGNOSTICS_FROM_IMMUTABLE_SNAPSHOT";
            this.indexFiles=Collections.emptyList();
            this.unevaluated=unevaluated;this.queryErrors=queryErrors;
            this.evidenceCatalogComplete=evidenceCatalogComplete;this.checksComplete=checksComplete;this.allChecksPassed=allChecksPassed;
        }
        private Result(Result r,List<File> files) {
            this.columnCache=r.columnCache;
            this.snapshot=r.snapshot;
            this.tableCounts=r.tableCounts;
            this.objects=r.objects;this.tables=r.tables;this.rows=r.rows;this.checks=r.checks;
            this.unevaluated=r.unevaluated;this.queryErrors=r.queryErrors;
            this.evidenceCatalogComplete=r.evidenceCatalogComplete;this.checksComplete=r.checksComplete;this.allChecksPassed=r.allChecksPassed;
            this.scope=r.scope;this.indexFiles=Collections.unmodifiableList(new ArrayList<File>(files));
        }
    }

    private static Result withFiles(Result r,List<File> files) {
        return new Result(r,files);
    }
    // Read the frozen registry without invoking a runner. A split between a
    // contract and its result is legal, but a lost, mixed or repeated row is not.
    static final class ReadableChecksR35 {
        private final List<CheckSpec> registry=ReportCheckRegistryCP12.checks(null);
        private final boolean raw;
        private int index;
        private boolean awaiting;
        private List<ReportBodyRefsR35.Reference> refs=Collections.emptyList();
        ReadableChecksR35(boolean raw){this.raw=raw;}
        private void require(boolean ok,String what)throws IOException{
            if(!ok)throw new IOException("REPORT_CHECK_"+what+":"+
                    (index<registry.size()?registry.get(index).id:"END"));
        }
        void accept(JSONObject row)throws IOException{
            refs=Collections.emptyList();
            String kind=row.optString("kind","");
            boolean contract="check_contract".equals(kind);
            if(!contract&&!"check_result".equals(kind))return;
            require(index<registry.size()&&contract!=awaiting,"ORDER");
            CheckSpec spec=registry.get(index);
            require(spec.id.equals(row.opt("id")),"IDENTITY");
            String member=raw?spec.evidenceMember:"DIAGNOSTIC_SCOPE.json";
            if(contract){
                require(spec.section.equals(row.opt("section"))&&spec.sourcePath.equals(row.opt("source_path"))
                        &&spec.sourceMethod.equals(row.opt("source_method"))&&spec.queryContract.equals(row.opt("query_contract"))
                        &&member.equals(row.opt("evidence_member"))&&Boolean.valueOf(spec.required).equals(row.opt("required"))
                        &&spec.kind.name().equals(row.opt("check_kind")),"CONTRACT");
            }else{
                String state=row.optString("execution_state","");
                require(row.opt("domain_outcome") instanceof String
                        &&row.optString("domain_outcome").equals(row.opt("state")),"OUTCOME");
                if("EXECUTED".equals(state)){
                    require(row.opt("evidence") instanceof String&&!row.optString("evidence").trim().isEmpty(),"EMPTY_BODY");
                    refs=ReportBodyRefsR35.parse(row.optString("evidence"));
                    CheckResult observed=new CheckResult(state,row.optString("domain_outcome"),
                            row.optString("health"),row.optString("reason"),row.optString("evidence"));
                    require(Boolean.valueOf(hasCompleteResult(spec,observed)).equals(row.opt("completes_contract")),"COMPLETION");
                }else{
                    require(("READ_ERROR".equals(state)||"CANCELLED".equals(state))
                            &&Boolean.FALSE.equals(row.opt("completes_contract"))
                            &&!row.optString("reason","").trim().isEmpty()
                            &&(!row.has("evidence_member")||member.equals(row.opt("evidence_member"))),"FIRST_ERROR");
                }
                index++;
            }
            awaiting=contract;
        }
        void finish()throws IOException{require(index==registry.size()&&!awaiting,"INCOMPLETE");}
    }

    /** Human-readable results retain every evaluated check and link to the complete raw evidence. */
    public static File writeReadableSummary(File job,Result result,ReportNativeCP4.Control control)throws Exception {
        return writeReadableSummary(job,result,control,new ReportCoverageR24());
    }
    static File writeReadableSummary(File job,Result result,ReportNativeCP4.Control control,
                                     ReportCoverageR24 coverage)throws Exception {
        File file=new File(job,"REPORT_DETAILS.txt");
        try(FileOutputStream fd=new FileOutputStream(file);Writer out=new BufferedWriter(new OutputStreamWriter(ReportIoR31.protect(file,fd,control),StandardCharsets.UTF_8),8192)) {
            out.write("STARCORE 全软件检测报告\n版本："+ReleaseManifestR926.VERSION_NAME+"\n发布哈希："+ReleaseManifestR926.MANIFEST_SHA256+"\n");
            out.write("证据归档完整="+result.evidenceCatalogComplete+"；检查执行完整="+result.checksComplete+"；全部检查通过="+result.allChecksPassed+"\n");
            out.write("以上三项含义不同。报告能完整导出，不代表功能全部完成，也不代表高胜率已获验证。\n");
            out.write("结构对象="+result.objects+"；数据表="+result.tables+"；数据行="+result.rows+"；检测项="+result.checks+"；未执行="+result.unevaluated+"；查询错误="+result.queryErrors+"\n");
            JSONObject source=new JSONObject(ReportCoverageR24.readSource(new File(job,ReportCoverageR24.SOURCE)));
            JSONObject checkpointAudit=source.optJSONObject("r26CheckpointAuditR32");if(checkpointAudit!=null)out.write("原始检查点附件状态="+checkpointAudit.optString("state")+"；源证据闭包已核验="+checkpointAudit.optBoolean("sourceClosureVerified")+"；缺失="+checkpointAudit.optLong("missingObjects")+"；损坏="+checkpointAudit.optLong("corruptObjects")+"；无法读取="+checkpointAudit.optLong("unreadableObjects")+"；未核验="+checkpointAudit.optLong("byteVerificationNotRun")+"；逐项详情="+CheckpointReportAuditR32.MEMBER+"。这些缺口不等于健康或已修复。\n");
            boolean raw=source.optBoolean("rawEvidenceIncluded",false);
            out.write(raw?"完整原始证据：snapshot.db包含一致快照的全部表、全部行；关联训练输入、模型、保留归档、安装包和源码调用索引按清单收齐并校验。压缩无损，不裁剪数据。\n":"完整诊断：全部检测基于同一完整快照；包含全表结构与计数、完整研究元数据、运行证据、文件状态、源码调用索引及当前升级清单。原始数据库页与训练二进制留在原位置，另存备份不影响这些检查。逐项取证范围见DIAGNOSTIC_SCOPE.json；未运行、缺失与检查失败不代表通过。\n");
            out.write("完整主链：开奖→历史完整性→TargetIssue/PIT→原子/分子/矩阵→特征/研究/训练→验证/冻结/校准→Future-OOS/挑战者/证书→主链/PreDraw→DecisionGateEngine唯一REAL→SettlementEngine唯一结算→反馈/进化/融合→下一期。\n");
            out.write("如何判定升级落实：逐项核对总账中源文件、测试证据和本报告运行结果；缺少对应证据必须保留未验证状态。代码存在、记录数或旧测试通过不能替代当前设备运行证据。\n");
            out.write("胜率/覆盖/稳定性：必须使用足量自然Future-OOS、同窗口基线、置信区间、校准误差、连败/回撤和延迟。历史训练结果不能保证未来达到40%。\n\n全部检测项目、执行结果、原因与证据：\n");
            ReadableChecksR35 checks=new ReadableChecksR35(raw);
            long completed=0;
            for(File page:result.indexFiles)try(ReportArchiveVerifierCP12.LineReader rows=new ReportArchiveVerifierCP12.LineReader(new FileInputStream(page),131072)){
                int number=0;
                byte[] line;while((line=rows.next())!=null){if(!control.shouldContinue())throw new InterruptedIOException("REPORT_CANCELLED");
                    number++;
                    String original=new String(line,StandardCharsets.UTF_8);
                    JSONObject row=new JSONObject(original);String kind=row.optString("kind","");
                    checks.accept(row);
                    coverage.observe(row);
                    if(kind.equals("check_contract")||kind.equals("check_result")){
                        out.write(page.getName()+"#L"+number+"\n");
                        // Keep the exact UTF-8 JSONL record and its terminating LF.
                        // The historical reader scans lines starting with check_result.
                        out.write(original);
                        for(ReportBodyRefsR35.Reference ref:checks.refs){
                            ref.verify(job,control);
                            out.write(ref.location(row.getString("id")));
                        }
                    }else if(kind.equals("check_spec")||kind.contains("error")||kind.equals("catalog_result")){
                        out.write(row.toString());out.write('\n');
                    }
                    // The first catalog pages can contain only schema records.
                    // Credit rows after validation, reference checks and writes.
                    if((++completed&63L)==0)control.onIndexProgress("写入检测目录",completed);
                }
                if(number>0&&(completed&63L)!=0)control.onIndexProgress("写入检测目录",completed);
            }
            checks.finish();
            out.write("\n整改依据：查询/结构错误先修复对应表、迁移和调用接口；任务失败核对目标期、lease、terminal_code与原始异常；训练/证书为零沿原子→矩阵→训练输入→验证→Future→证书逐段核对消费者回执。每项修改需真实文件差异、复现测试、运行复验。\n");
            out.flush();fd.getFD().sync();
        }
        return file;
    }

    /** Required service entry: native backup handles must all be closed before Android opens this copy. */
    public static Result write(ReportReadContextCP4 context, File jobDirectory,Progress progress) throws Exception {
        SQLiteDatabase snapshot=context.snapshotReadOnly();
        if(jobDirectory==null||!jobDirectory.isDirectory()||!new File(snapshot.getPath()).getCanonicalPath().startsWith(jobDirectory.getCanonicalPath()+File.separator))throw new IOException("REPORT_CONTEXT_DIRECTORY");
        CancellationSignal cancellation=context.cancellationSignal();
        if(!ACTIVE_CANCEL.compareAndSet(null,cancellation))throw new IOException("CATALOG_ALREADY_RUNNING");
        try{FilePages sink=new FilePages(jobDirectory);Result result=export(context,snapshot,context.snapshotSha256(),context.snapshotSha256(),ReportCheckRegistryCP12.checks(context),sink,progress);context.finishArtifacts();return withFiles(result,sink.files);}finally{ACTIVE_CANCEL.compareAndSet(cancellation,null);}
    }
    /** Deliberately fails rather than manufacturing own-process observations or unbound evaluators. */
    public static Result write(SQLiteDatabase snapshot,File directory)throws Exception{throw new IOException("REPORT_READ_CONTEXT_REQUIRED");}
    private static String sha256(File file) throws Exception {
        MessageDigest d=MessageDigest.getInstance("SHA-256");byte[] b=new byte[65536];
        try(FileInputStream in=new FileInputStream(file)){int n;while((n=in.read(b))!=-1){
            if(Thread.currentThread().isInterrupted() || (ACTIVE_CANCEL.get()!=null && ACTIVE_CANCEL.get().isCanceled()))throw new InterruptedIOException("HASH_CANCELLED");d.update(b,0,n);}}
        StringBuilder out=new StringBuilder(64);for(byte x:d.digest()){int v=x&255;if(v<16)out.append('0');out.append(Integer.toHexString(v));}return out.toString();
    }
    private static final class FilePages implements Pages {
        final File directory;final List<File> files=new ArrayList<File>();
        File pending;FileOutputStream stream;
        FilePages(File job) throws IOException {
            directory=new File(job,"catalog");if(!directory.isDirectory() && !directory.mkdir())throw new IOException("CATALOG_DIRECTORY");
            if(!directory.getCanonicalPath().startsWith(job.getCanonicalPath()+File.separator))throw new IOException("CATALOG_PATH_ESCAPE");
            File[] old=DirectoryCursorR31.children(directory,4096);
            // Regeneration of this immutable snapshot is idempotent; no files outside catalog-NNNN names are deleted.
            for(File f:old)if(f.getName().matches("catalog-[0-9]{4,}\\.jsonl(?:\\.partial)?") && !f.delete())throw new IOException("CATALOG_RESET_FAILED");
        }
        public Writer open(int page) throws IOException {
            if(page<1)throw new IOException("CATALOG_INVALID_PAGE");
            pending=new File(directory,String.format(java.util.Locale.ROOT,"catalog-%04d.jsonl.partial",page));
            if(pending.exists())throw new IOException("CATALOG_PARTIAL_EXISTS");
            stream=new FileOutputStream(pending);final FileOutputStream fd=stream;
            return new FilterWriter(new BufferedWriter(new OutputStreamWriter(ReportIoR31.protect(pending,fd,null),StandardCharsets.UTF_8),16384)){
                public void close() throws IOException {try{flush();fd.getFD().sync();}finally{super.close();}}
            };
        }
        public void committed(int page,long bytes,long records) throws IOException {
            if(bytes>PAGE_UTF8_BYTES || records==0)throw new IOException("CATALOG_PAGE_CONTRACT");
            File target=new File(directory,String.format(java.util.Locale.ROOT,"catalog-%04d.jsonl",page));
            if(target.exists() || pending==null || !pending.renameTo(target))throw new IOException("CATALOG_RENAME");
            files.add(target);pending=null;stream=null;
        }
    }
    private static CheckResult runCheckpointedCheck(ReportReadContextCP4 context, ReportCheckSliceR344 slice,
            CheckSpec check, SnapshotQuery input) throws Exception {
        while (true) {
            try {
                return context.runCheck(check.id,check.runner,input,ReportCheckSliceR344.CHECK_MS);
            } catch (ReportReadContextCP4.ReportReadFailureCP4 failure) {
                ReportCheckSliceR344.requireOutput(failure);
                if (!failure.code.startsWith("REPORT_CHECK_TIMEOUT|") || !slice.retryAfterTimeout(check.id))
                    throw failure;
            }
        }
    }

    /** snapshot must be an already copied, hash-verified, read-only PRIVATE SQLite file. */
    private static Result export(ReportReadContextCP4 context, SQLiteDatabase snapshot, String snapshotId, String snapshotSha256,
            Iterable<CheckSpec> checks, Pages pages, Progress progress) throws IOException {
        if (snapshot == null || !snapshot.isOpen() || !snapshot.isReadOnly())
            throw new IllegalArgumentException("REPORT_REQUIRES_READONLY_SNAPSHOT");
        if (snapshotId == null || snapshotId.length() == 0 || snapshotSha256 == null
                || !snapshotSha256.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("SNAPSHOT_IDENTITY");
        if (checks == null || pages == null || progress == null) throw new IllegalArgumentException("NULL_ARGUMENT");
        Map<String,Long> tableCounts=new HashMap<>();
        boolean compactForCache=false;
        try { compactForCache=context.compactDiagnosticR64(); }
        catch(ReportReadContextCP4.ReportReadFailureCP4 unavailable){/* The catalog records profile errors at its existing validation site. */}
        ColumnCache columnCache=new ColumnCache(compactForCache);
        progress.checkpoint("CATALOG_START",0);
        long objectCount=0, tableCount=0, rowCount=0, checkCount=0, uncomputed=0, errors=0;
        boolean evidenceOK=true, checksOK=true, allPassed=true;
        try (JsonPages out = new JsonPages(pages)) {
            out.line(obj("kind","catalog","revision","CP12_V1","snapshot_id",snapshotId,
                    "snapshot_sha256",snapshotSha256,"raw_evidence_member",context.evidenceMemberR64(),
                    "consistency","SINGLE_IMMUTABLE_SNAPSHOT","count_scope","ALL_TABLES_IN_SQLITE_MASTER",
                    "raw_values_omitted_from_text",true));
            try{
                JSONObject audit=new JSONObject(context.sourceManifest().json).optJSONObject("r26CheckpointAuditR32");
                if(audit!=null){out.line(obj("kind","source_checkpoint_attachment_audit","state",audit.optString("state"),"source_closure_verified",audit.optBoolean("sourceClosureVerified"),"metadata_member",CheckpointReportAuditR32.MEMBER));if(!audit.optBoolean("sourceClosureVerified"))allPassed=false;}
            }catch(org.json.JSONException malformed){throw new IOException("REPORT_CHECKPOINT_AUDIT_MANIFEST_FORMAT",malformed);}
            try {
                String previousType="",previousName="";
                while(true) {
                    List<SchemaHeader> page=new ArrayList<>(64);
                    try(Cursor c=query(snapshot,"SELECT rowid,type,name,tbl_name,rootpage,length(sql) FROM sqlite_master WHERE type>? OR (type=? AND name>?) ORDER BY type,name LIMIT 64",
                            new String[]{previousType,previousType,previousName})) {
                        while(c.moveToNext())page.add(new SchemaHeader(c));
                    }
                    if(page.isEmpty())break;
                    for(SchemaHeader header:page) {
                        progress.checkpoint("SCHEMA_OBJECT",objectCount);
                        String type=header.type,name=header.name,table=header.table;
                        long rootPage=header.rootPage,sqlChars=header.sqlChars;
                        boolean sqlNull=sqlChars<0;
                        if(sqlNull)sqlChars=0;
                        previousType=type;previousName=name;
                        out.line(obj("kind","schema_object","type",type,"name",name,"table",table,
                                "rootpage",rootPage,"sql_chars",sqlChars,"sql_null",sqlNull));
                        // Read only bounded schema fragments, never full payload rows or full DDL strings.
                        for(long pos=1;pos<=sqlChars;pos+=SQL_CHUNK_CHARS) {
                            progress.checkpoint("SCHEMA_SQL_CHUNK",pos);
                            try(Cursor s=query(snapshot,"SELECT substr(sql,?,?) FROM sqlite_master WHERE rowid=?",
                                    new String[]{Long.toString(pos),Integer.toString(SQL_CHUNK_CHARS),Long.toString(header.rowid)})) {
                                if(!s.moveToFirst())throw new IOException("SCHEMA_OBJECT_DISAPPEARED");
                                out.line(obj("kind","schema_sql_chunk","type",type,"name",name,"start_char",pos,"text",s.getString(0)));
                            }
                        }
                        objectCount++;
                        if("table".equals(type)) {
                            tableCount++;
                            try {
                                long n=scalar(snapshot,"SELECT COUNT(*) FROM "+ident(name));
                                if(n<0 || rowCount>Long.MAX_VALUE-n)throw new IllegalStateException("COUNT_OVERFLOW");
                                tableCounts.put(name,n);
                                rowCount+=n;
                                out.line(obj("kind","table_count","table",name,"rows",n,"status","OK"));
                                columnCache.collect(snapshot,out,name,progress);
                                pragma(out,snapshot,"index_list",name,progress);
                                pragma(out,snapshot,"foreign_key_list",name,progress);
                            } catch(RuntimeException failure) {
                                errors++;evidenceOK=false;
                                out.line(obj("kind","table_error","table",name,"reason",boundedFailure(failure),"error_detail",fullFailure(context,failure)));
                            }
                        } else if("index".equals(type)) {
                            try { pragma(out,snapshot,"index_info",name,progress); }
                            catch(RuntimeException failure){errors++;evidenceOK=false;out.line(obj("kind","index_error","name",name,"reason",boundedFailure(failure),"error_detail",fullFailure(context,failure)));}
                        }
                    }
                }
            } catch(RuntimeException failure) {
                errors++;evidenceOK=false;
                out.line(obj("kind","catalog_error","reason",boundedFailure(failure),"error_detail",fullFailure(context,failure)));
            }
            // No derived rate is manufactured from a schema count. Checks retain original semantics in their registered adapters.
            try (ReportCheckSliceR344 slice=new ReportCheckSliceR344(context)) {
            SnapshotQuery input=new SnapshotQuery(snapshot); Set<String> ids=new HashSet<String>();
            for(CheckSpec check:checks) {
                if(check==null || !ids.add(check.id))throw new IOException("CHECK_ID_NULL_OR_DUPLICATE");
                progress.checkpoint("CHECK:"+check.id,checkCount);
                if(++checkCount>MAX_CHECKS)throw new IOException("CHECK_REGISTRY_TOO_LARGE");
                out.line(obj("kind","check_contract","id",check.id,"section",check.section,"source_path",check.sourcePath,
                        "source_method",check.sourceMethod,"query_contract",check.queryContract,"evidence_member",context.compactDiagnosticR64()?"DIAGNOSTIC_SCOPE.json":check.evidenceMember,
                        "required",check.required,"check_kind",check.kind.name()));
                if(check.runner==null)throw new IOException("REPORT_UNBOUND_CANONICAL_HANDLER");
                String resultLine;
                JSONObject prior=slice.next(check.id);
                if (prior!=null) {
                    boolean complete=prior.optBoolean("completes_contract",false);
                    if (prior.has("error_detail")) errors++;
                    if (check.required) {
                        if (!complete) checksOK=false;
                        if (!complete || !isHealthy(check, new CheckResult(prior.optString("execution_state"),
                                prior.optString("domain_outcome"),prior.optString("health"),
                                prior.optString("reason"),prior.optString("evidence")))) allPassed=false;
                    }
                    resultLine=prior.toString();
                } else try {
                    CheckResult result=runCheckpointedCheck(context,slice,check,input);
                    if(result==null)throw new IllegalStateException("NULL_CHECK_RESULT");
                    if("EXECUTED".equals(result.executionState)&&(result.evidence==null||result.evidence.trim().isEmpty()))
                        throw new IllegalStateException("REPORT_CHECK_EMPTY_BODY:"+check.id);
                    boolean complete=hasCompleteResult(check,result);
                    if(ReportCheckRegistryCP12.sourceReadFailedR341(result))context.recordSourceFailureR341("CHECK:"+check.id,result.domainOutcome+"|"+result.reason);
                    if(check.required){if(!complete)checksOK=false;if(!isHealthy(check,result))allPassed=false;}
                    resultLine=obj("kind","check_result","id",check.id,"execution_state",result.executionState,"domain_outcome",result.domainOutcome,"health",result.health,"state",result.state,"reason",result.reason,"evidence",result.evidence,"completes_contract",complete);
                } catch(InterruptedException stop) {
                    Thread.currentThread().interrupt();throw new InterruptedIOException("REPORT_CHECK_INTERRUPTED");
                } catch(IOException stop) { throw stop;
                } catch(Exception failure) {
                    if(Thread.currentThread().isInterrupted()||(ACTIVE_CANCEL.get()!=null&&ACTIVE_CANCEL.get().isCanceled()))throw new InterruptedIOException("REPORT_CHECK_CANCELLED");
                    ReportCheckSliceR344.requireOutput(failure);
                    errors++;if(check.required){checksOK=false;allPassed=false;}
                    context.recordSourceFailureR341("CHECK:"+check.id,boundedFailure(failure));
                    String dependency=ReportReadContextCP4.dependencyFailure(failure);
                    String outcome=dependency==null?"READ_ERROR":"SOURCE_UNAVAILABLE";
                    resultLine=obj("kind","check_result","id",check.id,"execution_state","READ_ERROR","domain_outcome",outcome,"health","UNKNOWN","state",outcome,"reason",dependency==null?boundedFailure(failure):dependency,"error_detail",fullFailure(context,failure),"evidence_member",context.evidenceMemberR64(),"completes_contract",false);
                }
                out.line(resultLine);
                slice.append(resultLine);
            }
            if(checkCount!=96)throw new IOException("REPORT_CANONICAL_HANDLER_COUNT");
            slice.finishCatalog();
            }
            progress.checkpoint("CATALOG_END",checkCount);
            out.line(obj("kind","catalog_result","objects",objectCount,"tables",tableCount,"rows",rowCount,
                    "checks",checkCount,"unevaluated",uncomputed,"errors",errors,
                    "evidence_catalog_complete",evidenceOK,"checks_complete",checksOK,"all_checks_passed",checksOK&&allPassed,
                    "evidence_archive_complete","OWNER_MUST_VERIFY_ALL_MEMBER_HASHES"));
        }
        return new Result(snapshot,tableCounts,columnCache,objectCount,tableCount,rowCount,checkCount,uncomputed,errors,evidenceOK,checksOK,checksOK&&allPassed);
    }
    private static void pragma(JsonPages out,SQLiteDatabase db,String operation,String name,Progress progress) throws IOException {
        pragma(out,db,operation,name,progress,null);
    }
    private static void pragma(JsonPages out,SQLiteDatabase db,String operation,String name,Progress progress,
                               List<ReportDiagnosticEvidenceR64.Column> columns) throws IOException {
        // operation comes solely from the four fixed call sites above.
        try(Cursor c=query(db,"PRAGMA "+operation+"("+ident(name)+")",null)) {
            long n=0;while(c.moveToNext()) {
                progress.checkpoint("SCHEMA_PRAGMA",n++);
                if(columns!=null)columns.add(new ReportDiagnosticEvidenceR64.Column(c));
                StringBuilder b=new StringBuilder(1024);b.append('{');field(b,"kind","pragma_row");b.append(',');field(b,"operation",operation);b.append(',');field(b,"object_name",name);b.append(',');field(b,"pragma_schema",2);
                Set<String> fieldNames=new HashSet<String>();Collections.addAll(fieldNames,"kind","operation","object_name","pragma_schema");
                for(int j=0;j<c.getColumnCount();j++) {String columnName=c.getColumnName(j);if(columnName==null||!fieldNames.add(columnName))throw new IOException("CATALOG_DUPLICATE_PRAGMA_FIELD");b.append(',');quote(b,columnName);b.append(':');
                    if(c.isNull(j))b.append("null");else if(c.getType(j)==Cursor.FIELD_TYPE_INTEGER)b.append(c.getLong(j));
                    else if(c.getType(j)==Cursor.FIELD_TYPE_FLOAT)b.append(Double.toString(c.getDouble(j)));
                    else if(c.getType(j)==Cursor.FIELD_TYPE_BLOB)throw new IllegalStateException("SCHEMA_BLOB_FORBIDDEN");
                    else quote(b,bounded(c.getString(j)));
                }
                b.append('}');out.line(b.toString());
            }
        }
    }
    private static long scalar(SQLiteDatabase db,String sql) {
        try(Cursor c=query(db,sql,null)) {if(!c.moveToFirst())throw new IllegalStateException("NO_COUNT");return c.getLong(0);}
    }
    private static String ident(String s) {if(s==null || s.indexOf('\0')>=0)throw new IllegalArgumentException("SQL_IDENTIFIER");return '"'+s.replace("\"","\"\"")+'"';}
    private static String boundedFailure(Exception error){String text=error.getClass().getSimpleName()+":"+String.valueOf(error.getMessage());return text.length()<=1024?text:text.substring(0,1024);}
    /** Preserve the complete cause chain; large stacks use the same verified text members as normal sections. */
    private static String fullFailure(ReportReadContextCP4 context,Exception error){
        ReportTextCP12 text=new ReportTextCP12(context);
        try{java.io.PrintWriter output=new java.io.PrintWriter(text.writer());error.printStackTrace(output);output.flush();return text.toString();}
        catch(RuntimeException failure){text.abort();throw failure;}
    }
    private static String bounded(String s) {if(s!=null && s.length()>16384)throw new IllegalArgumentException("CATALOG_METADATA_TOO_LARGE");return s;}
    private static String obj(Object... kv) {
        if((kv.length&1)!=0)throw new IllegalArgumentException("JSON_FIELDS");StringBuilder b=new StringBuilder(1024);b.append('{');
        Set<String> fieldNames=new HashSet<String>();
        for(int i=0;i<kv.length;i+=2){if(!(kv[i] instanceof String)||!fieldNames.add((String)kv[i]))throw new IllegalArgumentException("CATALOG_DUPLICATE_JSON_FIELD");if(i>0)b.append(',');field(b,(String)kv[i],kv[i+1]);}return b.append('}').toString();
    }
    private static void field(StringBuilder b,String key,Object value) {
        quote(b,key);b.append(':');if(value==null)b.append("null");else if(value instanceof Boolean || value instanceof Number)b.append(value.toString());else quote(b,bounded(value.toString()));
    }
    private static void quote(StringBuilder b,String s) {
        if(s==null){b.append("null");return;}b.append('"');
        for(int i=0;i<s.length();i++){char c=s.charAt(i);switch(c){case '"':b.append("\\\"");break;case '\\':b.append("\\\\");break;case '\n':b.append("\\n");break;case '\r':b.append("\\r");break;case '\t':b.append("\\t");break;
            default:if(c<32 || Character.isSurrogate(c)){b.append("\\u");String h=Integer.toHexString(c);for(int j=h.length();j<4;j++)b.append('0');b.append(h);}else b.append(c);}}
        b.append('"');
    }
    private static final class JsonPages implements Closeable {
        private final Pages pages;private Writer writer;private int number;private long bytes,records;
        JsonPages(Pages pages){this.pages=pages;}
        void line(String json) throws IOException {
            int n=json.getBytes(StandardCharsets.UTF_8).length+1;
            if(n>MAX_RECORD_UTF8_BYTES)throw new IOException("CATALOG_RECORD_TOO_LARGE");
            if(writer!=null && bytes+n>PAGE_UTF8_BYTES)finish();
            if(writer==null){number++;writer=pages.open(number);if(writer==null)throw new IOException("NULL_PAGE_WRITER");bytes=0;records=0;}
            writer.write(json);writer.write('\n');bytes+=n;records++;
        }
        private void finish() throws IOException {
            Writer old=writer;writer=null;old.close();pages.committed(number,bytes,records);
        }
        public void close() throws IOException {if(writer!=null)finish();}
    }
}
