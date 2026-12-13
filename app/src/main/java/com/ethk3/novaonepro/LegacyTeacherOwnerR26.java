package com.ethk3.novaonepro;
import android.content.Context;
import android.content.res.AssetManager;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.*;import java.lang.ref.*;import java.nio.charset.StandardCharsets;import java.util.*;
/** Original125 archive/VM owner. Shared teacher state and per-frame work have separate explicit lifetimes. */
public final class LegacyTeacherOwnerR26 {
    private static final String ASSET="research/r967_history/R908_125_algorithms.tsv";
    private static volatile LegacyTeacherOwnerR26 instance;
    // Retiring the VM body must retain its reloadable asset source without retaining a Context.
    // This is the application's manager; this owner closes each opened stream, never the manager.
    private static AssetManager assetManagerR31;
    // The registry intentionally keeps the fixed public binding after the reloadable VM body retires.
    private static MemoryBudgetR31.Lease registryMetadataR31;private static String registeredBindingHashR31;
    private static final ThreadLocal<Frame> FRAME=new ThreadLocal<>();
    private static final ReferenceQueue<Object> COLLECTED_R31=new ReferenceQueue<>();
    private static final Runnable REAPER_R31=LegacyTeacherOwnerR26::reapCollectedR31;
    private static final Map<Reference<?>,ReferenceOwnerR31> REFERENCES_R31=new IdentityHashMap<>();
    private final long stateAt;
    private final AlgorithmGenomeR908 genome;private final String stateText,trained,identity;private final Map<String,String> binding;
    private MemoryBudgetR31.Lease sharedLeaseR31;private int studentsR31,framesR31;
    private static final class ReferenceOwnerR31{final LegacyTeacherOwnerR26 owner;final boolean frame;MemoryBudgetR31.Lease privateLease;ReferenceOwnerR31(LegacyTeacherOwnerR26 owner,boolean frame,MemoryBudgetR31.Lease lease){this.owner=owner;this.frame=frame;privateLease=lease;}}
    private static final class Frame{final long[] issues,open,available;final int[][] draws;final int cursor;double[][] projection;String actionDigest,inputDigest;Reference<?> reference;Frame(long[] i,long[] o,long[] a,int[][] d,int c){issues=i;open=o;available=a;draws=d;cursor=c;}}
    private static final class InputPendingR31 extends IllegalStateException implements FailureDispositionR31.ClassifiedFailure{InputPendingR31(String m){super(m);}public String failureCategory(){return "DEPENDENCY";}public String operation(){return "F23_ORIGINAL_TEACHER";}public String phase(){return "CAUSAL_INPUT";}public String commitOutcomeName(){return "NOT_SUBMITTED";}}
    private static MemoryBudgetR31.Lease admitR31(String phase,long bytes){MemoryBudgetR31.Admission a=MemoryBudgetR31.processBudget().tryAcquire("f23-original-"+phase,FeatureCacheR27.realtimeAllocationScopeR31()?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL,bytes,()->Thread.currentThread().isInterrupted());if(!a.acquired())throw new MemoryBudgetR31.CapacityWait(a.reason);return a.lease;}
    private static final class AssetBoundsR31{final long bytes,maxLine;final String hash;AssetBoundsR31(long b,long l,String h){bytes=b;maxLine=l;hash=h;}}
    private static AssetBoundsR31 assetBoundsR31(AssetManager assets)throws IOException{
        try(MemoryBudgetR31.Lease bufferOwner=admitR31("asset-count-buffer",8192);InputStream in=assets.open(ASSET)){byte[] buffer=new byte[8192];long count=0,line=0,max=0;java.security.MessageDigest digest;try{digest=java.security.MessageDigest.getInstance("SHA-256");}catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}int n;while((n=in.read(buffer))!=-1){count+=n;if(count>4L<<20)throw new IOException("F23_ASSET_BOUND");digest.update(buffer,0,n);for(int i=0;i<n;i++){if(buffer[i]=='\n'){max=Math.max(max,line);line=0;}else line++;}}max=Math.max(max,line);StringBuilder h=new StringBuilder(64);for(byte b:digest.digest())h.append(String.format(Locale.ROOT,"%02x",b&255));return new AssetBoundsR31(count,max,h.toString());}
    }
    private LegacyTeacherOwnerR26(AssetManager assets,AssetBoundsR31 measured)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(InputStream in=assets.open(ASSET)){byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){if(bytes.size()+n>measured.bytes)throw new IOException("F23_ASSET_CHANGED_DURING_READ");bytes.write(buffer,0,n);if(bytes.size()>4<<20)throw new IOException("F23_ASSET_BOUND");}}
        String text=new String(bytes.toByteArray(),StandardCharsets.UTF_8);if(!PolicyIdentityR26.sha256(text).equals(measured.hash))throw new IOException("F23_ASSET_CHANGED_DURING_READ");String[] lines=text.split("\n");String[] header=lines[0].trim().split("\t",-1);Map<String,Integer> index=new HashMap<>();for(int i=0;i<header.length;i++)index.put(header[i],i);String[] selected=null;double best=-1;int count=0;
        for(int line=1;line<lines.length;line++){if(lines[line].isEmpty())continue;String[] row=lines[line].split("\t",-1);if(row.length!=header.length)throw new IOException("F23_ARCHIVE_COLUMNS");count++;double rate=Double.parseDouble(row[index.get("dev_hit_rate")]);if(selected==null||rate>best||(rate==best&&row[0].compareTo(selected[0])<0)){selected=row;best=rate;}}
        if(count!=125||selected==null)throw new IOException("F23_ARCHIVE_DENOMINATOR");genome=AlgorithmGenomeR908.parse(selected[index.get("genome_spec")]);stateText=selected[index.get("state_blob")];AlgorithmGenomeVmR908.State state=AlgorithmGenomeVmR908.State.decodeStrict(stateText);if(!state.encode().equals(stateText)||!genome.structuralHash.equals(selected[index.get("structural_hash")]))throw new IOException("F23_ORIGINAL_IDENTITY");trained=selected[index.get("trained_until_issue")];if(!TargetIssueResolver.isValid(trained))throw new IOException("F23_TRAINING_CUTOFF");
        stateAt=Long.parseLong(selected[index.get("updated_at")]);
        if(stateAt<=0||LegacyFlowR24.unavailable(selected[index.get("status")])||RetiredProgramsR24.contains(genome.structuralHash))
            throw new IOException("F23_ARCHIVED_STATE_UNAVAILABLE");
        Map<String,String> b=new TreeMap<>();b.put("abi","1");b.put("asset",PolicyIdentityR26.sha256(text));b.put("teacher",genome.structuralHash);b.put("state",PolicyIdentityR26.sha256(stateText));b.put("scope","LEGACY_REPORTED_PREFERENCE_PROJECTION_V1");binding=Collections.unmodifiableMap(b);identity=PolicyIdentityR26.sha256(PolicyIdentityR26.canonical(binding));
    }
    private long retainedBytesR31(){long instructions=genome.scoreProgram.size()+genome.updateProgram.size();long chars=genome.canonical().length()+stateText.length()+trained.length()+identity.length();for(Map.Entry<String,String> e:binding.entrySet())chars+=e.getKey().length()+e.getValue().length();return 4096+4*chars+256*instructions;}
    private static synchronized LegacyTeacherOwnerR26 loadedOwnerR31(){
        reapCollectedR31();if(instance!=null)return instance;if(assetManagerR31==null)throw new InputPendingR31("F23_NOT_REGISTERED");
        try{AssetBoundsR31 measured=assetBoundsR31(assetManagerR31);
            if(!HistoricalGenomeImportR967.SOURCE_SHA.equals(measured.hash))throw new IOException("F23_ORIGINAL_ARCHIVE_SHA256");
            long bootstrap=8*measured.bytes+4*measured.maxLine+65536;
            try(MemoryBudgetR31.Lease temporary=admitR31("asset-parse-workspace",bootstrap)){LegacyTeacherOwnerR26 loaded=new LegacyTeacherOwnerR26(assetManagerR31,measured);loaded.sharedLeaseR31=admitR31("shared-immutable-owner",loaded.retainedBytesR31());instance=loaded;return loaded;}
        }catch(IOException e){throw new IllegalStateException("F23_ORIGINAL_ARCHIVE_BLOCKED",e);}
    }
    public static synchronized TeacherLedgerR24.Source originalR24(Context context) {
        Context app=context.getApplicationContext();
        assetManagerR31=(app==null?context:app).getAssets();
        MemoryBudgetR31.processBudget().registerReclaimer(REAPER_R31);
        LegacyTeacherOwnerR26 owner=loadedOwnerR31();
        return new TeacherLedgerR24.Source(owner.binding,owner.genome.canonical(),owner.stateText,
                owner.trained,owner.stateAt);
    }

    /** Never wait on the writer while holding the shared VM monitor. The binding is
     * reconstructed in each process from its own verified asset and a committed row. */
    public static void registerRuntimeR24(DbStore store) {
        Context context=store.contextForR26();
        TeacherLedgerR24.Source source=originalR24(context);
        DatabaseCoordinator owner=store.coordinatorForResearchR952();
        owner.runAtomicWriteOrThrowF01("R24_F23_ORIGINAL",db->{
            source.publish(db,System.currentTimeMillis());
            return 0;
        });
        if (!source.matches(store.readable())) throw new IllegalStateException("F23_ORIGINAL_READBACK");
        register(context);
        Map<String,String> bound=FamilyRegistryR26.legacyBinding();
        owner.runAtomicWriteOrThrowF01("R24_F23_BOUND",db->{
            source.confirm(db,bound,System.currentTimeMillis());
            return 0;
        });
    }

    public static synchronized void register(Context context){if(context==null)throw new IllegalArgumentException("F23_CONTEXT");Context app=context.getApplicationContext();assetManagerR31=(app==null?context:app).getAssets();if(assetManagerR31==null)throw new InputPendingR31("F23_ASSETS_UNAVAILABLE");MemoryBudgetR31.processBudget().registerReclaimer(REAPER_R31);LegacyTeacherOwnerR26 owner=loadedOwnerR31();String bindingHash=PolicyIdentityR26.sha256(PolicyIdentityR26.canonical(owner.binding));if(registeredBindingHashR31!=null&&!registeredBindingHashR31.equals(bindingHash))throw new IllegalStateException("F23_ORIGINAL_BINDING_DRIFT");MemoryBudgetR31.Lease metadata=registryMetadataR31;if(metadata==null){long chars=0;for(Map.Entry<String,String> e:owner.binding.entrySet())chars+=e.getKey().length()+e.getValue().length();metadata=admitR31("registry-fixed-binding",4096+4*chars+256L*owner.binding.size());}boolean published=false;try{FamilyRegistryR26.bindLegacyTeacher(owner.binding,LegacyTeacherOwnerR26::buildBoundR31);registryMetadataR31=metadata;registeredBindingHashR31=bindingHash;published=true;}finally{if(!published&&registryMetadataR31==null)metadata.close();}}
    private static synchronized OnlineModelsSU2.Model buildBoundR31(Map<String,String> binding){LegacyTeacherOwnerR26 owner=loadedOwnerR31();if(!binding.equals(owner.binding))throw new IllegalArgumentException("F23_SOURCE_BINDING");reapCollectedR31();if(REFERENCES_R31.size()>=4096)throw new MemoryBudgetR31.CapacityWait(MemoryBudgetR31.WaitReason.OWNER_LIMIT);TeacherReferenceR31 teacher=new TeacherReferenceR31(owner);teacher.reference=new WeakReference<Object>(teacher,COLLECTED_R31);REFERENCES_R31.put(teacher.reference,new ReferenceOwnerR31(owner,false,null));owner.studentsR31++;try{return new DistillationFamilyR26(teacher);}catch(RuntimeException|Error failed){teacher.releaseReferenceR31();throw failed;}}
    private static final class TeacherReferenceR31 implements DistillationFamilyR26.MemoryBoundTeacherR31{
        LegacyTeacherOwnerR26 owner;Reference<?> reference;TeacherReferenceR31(LegacyTeacherOwnerR26 owner){this.owner=owner;}
        private LegacyTeacherOwnerR26 active(){synchronized(LegacyTeacherOwnerR26.class){if(owner==null||owner.sharedLeaseR31.isClosed())throw new java.util.concurrent.CancellationException("F23_TEACHER_REFERENCE_CLOSED");return owner;}}
        public double[][] marginal(){return active().projection();}public String identity(){return active().identity;}
        public MemoryBudgetR31.Lease sharedOwnerLeaseR31(){return active().sharedLeaseR31;}public long ownedReferenceBytesR31(){return 384;}
        public void studentLeaseR31(MemoryBudgetR31.Lease owned){synchronized(LegacyTeacherOwnerR26.class){ReferenceOwnerR31 record=REFERENCES_R31.get(reference);if(record==null)throw new IllegalStateException("F23_STUDENT_REFERENCE");record.privateLease=owned;}}
        public void releaseReferenceR31(){synchronized(LegacyTeacherOwnerR26.class){if(owner==null)return;LegacyTeacherOwnerR26.releaseReferenceR31(reference);owner=null;reference=null;}}
    }
    private static void releaseReferenceR31(Reference<?> key){ReferenceOwnerR31 record=REFERENCES_R31.remove(key);if(record==null)return;if(record.frame)record.owner.framesR31--;else record.owner.studentsR31--;if(record.privateLease!=null)record.privateLease.close();if(record.owner.framesR31<0||record.owner.studentsR31<0)throw new IllegalStateException("F23_REFERENCE_UNDERFLOW");}
    private static synchronized void reapCollectedR31(){for(int n=0;n<4096;n++){Reference<?> reference=COLLECTED_R31.poll();if(reference==null)break;releaseReferenceR31(reference);}}
    public static synchronized boolean releaseUnusedOwnerR31(){reapCollectedR31();LegacyTeacherOwnerR26 owner=instance;if(owner==null)return true;if(owner.studentsR31!=0||owner.framesR31!=0)return false;owner.sharedLeaseR31.close();instance=null;return true;}
    private static synchronized void attachFrameR31(LegacyTeacherOwnerR26 owner,Frame frame){if(frame.reference!=null)return;if(owner.sharedLeaseR31.isClosed())throw new InputPendingR31("F23_OWNER_RETIRED_RETRY");if(REFERENCES_R31.size()>=4096)throw new MemoryBudgetR31.CapacityWait(MemoryBudgetR31.WaitReason.OWNER_LIMIT);owner.framesR31++;MemoryBudgetR31.Lease output=null;try{output=admitR31("frame-projection-and-digests",2048);frame.reference=new WeakReference<Object>(frame,COLLECTED_R31);REFERENCES_R31.put(frame.reference,new ReferenceOwnerR31(owner,true,output));}catch(RuntimeException|Error failure){if(output!=null)output.close();owner.framesR31--;throw failure;}}
    private static synchronized void closeFrameR31(Frame frame){if(frame==null)return;if(frame.reference!=null)releaseReferenceR31(frame.reference);frame.reference=null;frame.projection=null;frame.actionDigest=null;frame.inputDigest=null;}
    public static void enter(long[] issues,long[] open,long[] available,int[][] draws,int cursor){if(cursor<0||cursor>=draws.length||issues.length!=draws.length||open.length!=draws.length||available.length!=draws.length)throw new IllegalArgumentException("F23_FRAME");closeFrameR31(FRAME.get());FRAME.set(new Frame(issues,open,available,draws,cursor));}
    public static void leave(){Frame frame=FRAME.get();FRAME.remove();closeFrameR31(frame);}
    /** Derived row uses only a caller-supplied actual source frame; no dates/availability are synthesized. */
    public static final class RowFrameScopeR31 implements AutoCloseable{private final Frame prior,derived;private boolean closed;private RowFrameScopeR31(Frame prior,Frame derived){this.prior=prior;this.derived=derived;FRAME.set(derived);}public void close(){if(closed)return;if(FRAME.get()!=derived)throw new IllegalStateException("F23_ROW_FRAME_SCOPE");closeFrameR31(derived);FRAME.set(prior);closed=true;}}
    public static RowFrameScopeR31 rowFrameR31(String issue,int[] draw){Frame source=FRAME.get();if(source==null)throw new InputPendingR31("F23_ACTUAL_SOURCE_FRAME_REQUIRED");long value;try{value=Long.parseLong(issue);}catch(NumberFormatException bad){throw new InputPendingR31("F23_ACTUAL_SOURCE_ISSUE_REQUIRED");}int found=-1;for(int i=0;i<=source.cursor;i++)if(source.issues[i]==value){found=i;break;}if(found<0||!Arrays.equals(draw,source.draws[found]))throw new InputPendingR31("F23_SOURCE_FRAME_ROW_MISMATCH");return new RowFrameScopeR31(source,new Frame(source.issues,source.open,source.available,source.draws,found));}
    private static long projectionBytesR31(int rows){long history=rows*(2L*(128+2*(32+4*10))+128);long inputChars=10L*120*AlgorithmGenomeR908.INPUTS*24,outputChars=10L*120*24;return history+8*(inputChars+outputChars)+32768;}
    public static synchronized Map<String,Object> memorySnapshotR31(){reapCollectedR31();LegacyTeacherOwnerR26 owner=instance;Map<String,Object> m=new LinkedHashMap<>();m.put("ownerLoaded",owner!=null);m.put("sharedOwnerDeclaredBytes",owner==null?0:owner.sharedLeaseR31.bytes());m.put("registryMetadataDeclaredBytes",registryMetadataR31==null?0:registryMetadataR31.bytes());m.put("registryMetadataLifetime","FIXED_BINDING_PROCESS_LIFETIME;SEPARATE_FROM_RELOADABLE_VM_BODY");m.put("studentReferences",owner==null?0:owner.studentsR31);m.put("frameReferences",owner==null?0:owner.framesR31);m.put("referenceRecords",REFERENCES_R31.size());m.put("studentConstructorEnvelope",DistillationFamilyR26.constructorEnvelopeR31());m.put("bootstrapEnvelope","8*ACTUAL_ASSET_BYTES+4*MAX_LINE_BYTES+65536;SOURCE_PARSE_COPIES");m.put("projectionEnvelope","2_HISTORY_COPIES+ORIGINAL_INPUT_OUTPUT_DIGEST_CHAR_BUFFERS+VM_DP_WORKSPACE;HISTORY_MAX480");m.put("borrowedInputs","CALLER_ARRAYS_AND_APPLICATION_ASSET_MANAGER_ARE_EXTERNAL_OWNERS_NOT_RECOUNTED");m.put("releaseEvidence","VM_BODY_STUDENT_FRAME_LEASES_RETURNED_AND_OWNED_REFERENCES_DROPPED;FIXED_REGISTRY_METADATA_RETAINED;NOT_MEASURED_HEAP_FREE");return Collections.unmodifiableMap(m);}
    public static Map<String,Object> auditCurrentFrame(){
        LegacyTeacherOwnerR26 owner;synchronized(LegacyTeacherOwnerR26.class){owner=loadedOwnerR31();Frame frame=FRAME.get();if(frame==null)throw new InputPendingR31("F23_FROZEN_INPUT_REQUIRED");attachFrameR31(owner,frame);}
        double[][] p=owner.projection();Frame f=FRAME.get();Map<String,Object> audit=new TreeMap<>();audit.put("teacherIdentity",owner.identity);audit.put("originalStateDigest",PolicyIdentityR26.sha256(owner.stateText));audit.put("trainedUntil",owner.trained);audit.put("naturalQualification",false);audit.put("availability",p==null?"INSUFFICIENT_CAUSAL_INPUT":"ORIGINAL_VM_EXECUTED");if(p!=null){audit.put("originalVMActionDigest",f.actionDigest);audit.put("originalVMInputDigest",f.inputDigest);List<Object> rows=new ArrayList<>();for(double[] row:p){List<Object> values=new ArrayList<>();for(double q:row)values.add(q);rows.add(values);}audit.put("preferenceProjectionDigest",PolicyIdentityR26.sha256(PolicyIdentityR26.canonical(rows)));}return audit;
    }
    private double[][] projection(){Frame f=FRAME.get();if(f==null)throw new InputPendingR31("F23_FROZEN_INPUT_REQUIRED");attachFrameR31(this,f);if(f.projection!=null)return f.projection;if(f.cursor<24)return null;
        long freeze = f.open[f.cursor] - 5000L;
        if (f.open[f.cursor] <= 5000L || f.issues[f.cursor]<=0 ||
                !LegacyAgendaR24.visible(trained,stateAt,String.valueOf(f.issues[f.cursor]),freeze)) return null;
        try(MemoryBudgetR31.Lease workspace=admitR31("projection-workspace",projectionBytesR31(Math.min(480,f.cursor)))){
        ArrayList<Models.Draw> history=new ArrayList<>();long previous=0;for(int i=Math.max(0,f.cursor-480);i<f.cursor;i++){if(f.issues[i]<=previous||f.issues[i]>=f.issues[f.cursor]||f.open[i]<=0||f.available[i]<f.open[i]||f.available[i]>=freeze||(previous>0&&TargetIssueResolver.sequenceOrdinalSU1(String.valueOf(f.issues[i]))!=TargetIssueResolver.sequenceOrdinalSU1(String.valueOf(previous))+1))return null;Models.Draw d=new Models.Draw();d.issue=String.valueOf(f.issues[i]);d.openTime=f.open[i];d.fetchTime=f.available[i];d.numbers=f.draws[i].clone();if(!d.isValid()||!TargetIssueResolver.isValid(d.issue))throw new IllegalArgumentException("F23_INVALID_SOURCE");history.add(d);previous=f.issues[i];}
        if (TargetIssueResolver.sequenceOrdinalSU1(String.valueOf(previous))+1 !=
                TargetIssueResolver.sequenceOrdinalSU1(String.valueOf(f.issues[f.cursor]))) return null;
        HistoricalStrategyInventionR908.Profile profile=HistoricalStrategyInventionR908.Profile.from(history);if(!profile.ready)return null;AlgorithmGenomeVmR908.State state=AlgorithmGenomeVmR908.State.decodeStrict(stateText);String before=state.encode();AlgorithmGenomeVmR908.Scorer scorer=new AlgorithmGenomeVmR908.Scorer(genome,state);double[][] score=new double[10][10];StringBuilder inputBytes=new StringBuilder("ORIGINAL_R932_INPUTS_V1"),outputBytes=new StringBuilder("ORIGINAL_R908_ACTIONS_V1");
        for(int pos=0;pos<10;pos++){ExecutionBudgetR26.poll();double[][] features=new double[10][];for(int n=0;n<10;n++)features[n]=FrozenConsumerRecipeR932.inputs(profile,pos+1,n+1);double z=0;for(int a=0;a<8;a++)for(int b=a+1;b<9;b++)for(int c=b+1;c<10;c++){double[] x=new double[AlgorithmGenomeR908.INPUTS];for(int j=0;j<x.length;j++)x[j]=(features[a][j]+features[b][j]+features[c][j])/3;for(double feature:x)inputBytes.append('|').append(Double.toHexString(feature));double original=scorer.score(pos+1,x);outputBytes.append('|').append(Double.toHexString(original));double preference=Math.exp(original/.2);z+=preference;score[pos][a]+=preference/3;score[pos][b]+=preference/3;score[pos][c]+=preference/3;}for(int n=0;n<10;n++)score[pos][n]=Math.log(Math.max(1e-12,score[pos][n]/z));}
        if(!before.equals(state.encode()))throw new IllegalStateException("F23_ORIGINAL_STATE_MUTATED");f.actionDigest=PolicyIdentityR26.sha256(outputBytes.toString());f.inputDigest=PolicyIdentityR26.sha256(inputBytes.toString());f.projection=ExactPermutationR26.infer(score,ExecutionBudgetR26.current()).marginal;return f.projection;
        }
    }
}
