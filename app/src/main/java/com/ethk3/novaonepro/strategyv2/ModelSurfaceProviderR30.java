package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** Actual AtomNet number head, immutable model/outputs, and the same strict PIT guard used by policy freezing. */
public final class ModelSurfaceProviderR30 {
    private ModelSurfaceProviderR30(){}
    public static final int HISTORY_ROWS=480;
    public static final class FrozenModelRef {
        public final String modelHash,weightsHash; public final long trainedThroughOrdinal,availableAt;
        public final boolean legacyWeightsOnlyIdentity;public final String learningProtocol;
        private final byte[] weights;private byte[] storageReferenceR31;
        public FrozenModelRef(byte[] weights,long through,long available){this(weights,through,available,null);}
        private FrozenModelRef(byte[] weights,long through,long available,String original){
            this.weights=weights.clone();weightsHash=StatsR27.sha256(this.weights);trainedThroughOrdinal=through;availableAt=available;
            final String encoded;
            try{encoded=ModelArtifactR29.network(this.weights).protocolR24();}
            catch(java.io.IOException invalid){throw new Blocked("INVALID_MODEL_ARTIFACT");}
            String descriptor=HashingSU1.fields("R30_REPAIR_MODEL_REF_2",weightsHash,AtomNetSessionR30.ABI,encoded,Long.toString(through),Long.toString(available));
            String priorReplay=HashingSU1.fields("R30_REPAIR_MODEL_REF_2",weightsHash,AtomNetSessionR30.ABI,AtomNetSessionR30.LEGACY_LEARNING_PROTOCOL,Long.toString(through),Long.toString(available));
            String priorDescriptor=HashingSU1.fields("R30_REPAIR_MODEL_REF_1",weightsHash,AtomNetSessionR30.ABI,Long.toString(through),Long.toString(available));
            legacyWeightsOnlyIdentity=weightsHash.equals(original);
            if(RankSelectionR24.PROTOCOL.equals(encoded)&&original!=null&&!descriptor.equals(original))
                throw new Blocked("R24_RANK_PROTOCOL_SUBSTITUTION");
            if(legacyWeightsOnlyIdentity)learningProtocol="LEGACY_WEIGHTS_ONLY_ORIGIN_UNKNOWN";
            else if(priorDescriptor.equals(original))learningProtocol="LEGACY_UNIFORM_63";
            else if(priorReplay.equals(original))learningProtocol=AtomNetSessionR30.LEGACY_LEARNING_PROTOCOL;
            else if(original==null||descriptor.equals(original))learningProtocol=encoded;
            else throw new Blocked("ARTIFACT_IDENTITY_MISMATCH");
            modelHash=original==null?descriptor:original;
            if(available<=0||through<0)throw new IllegalArgumentException("MODEL_AVAILABILITY_UNKNOWN");
        }
        static FrozenModelRef archived(String hash,byte[] bytes,long through,long available){return new FrozenModelRef(bytes,through,available,hash);}
        static FrozenModelRef archived(android.database.sqlite.SQLiteDatabase db,String hash,byte[] stored,long through,long available){byte[] bytes=CheckpointArtifactsR26.resolveSerializedR31(db,stored);if(!CheckpointArtifactsR26.reference(stored))return archived(hash,bytes,through,available);return admittedR31(bytes,through,available,hash,stored);}
        static FrozenModelRef publishedR31(byte[] bytes,long through,long available,byte[] stored){return admittedR31(bytes,through,available,null,stored);}
        private static FrozenModelRef admittedR31(byte[] bytes,long through,long available,String original,byte[] stored){
            if(!CheckpointArtifactsR26.reference(stored)||!StatsR27.sha256(bytes).equals(CheckpointArtifactsR26.referenceHash(stored)))throw new Blocked("ARTIFACT_STORAGE_IDENTITY");
            MemoryBudgetR31.Admission a=MemoryBudgetR31.processBudget().tryAcquire("atomnet-immutable-published-weights",MemoryBudgetR31.Kind.MODEL,bytes.length+512L,()->Thread.currentThread().isInterrupted());if(!a.acquired())throw new MemoryBudgetR31.CapacityWait(a.reason);boolean owned=false;
            try{FrozenModelRef ref=new FrozenModelRef(bytes,through,available,original);ref.storageReferenceR31=stored.clone();a.lease.allocatedPrimitiveArrayR31(ref.weights);a.lease.closeWhenPrivateBackingCollectedR31(ref.weights);owned=true;return ref;}finally{if(!owned)a.lease.close();}
        }
        byte[] storedWeightsR31(){return storageReferenceR31==null?weights():storageReferenceR31.clone();}
        public byte[] weights(){return weights.clone();}
    }
    public static final class Pit {
        public final long targetOrdinal,featureThroughOrdinal,featureAvailableAt,preparedAt,frozenAt,deadlineAt;
        public final int position; public final String historyHash; private final double[] inputs;
        public Pit(long target,long featureThrough,int position,String historyHash,double[] inputs,long featureAt,long prepared,long frozen,long deadline){
            targetOrdinal=target;featureThroughOrdinal=featureThrough;this.position=position;this.historyHash=historyHash;this.inputs=inputs.clone();
            featureAvailableAt=featureAt;preparedAt=prepared;frozenAt=frozen;deadlineAt=deadline;
        }
    }
    public static final class Surface {
        public final String modelHash,historyHash,probabilityHash;
        final String inputDigestR24;
        public final long targetOrdinal,trainedThroughOrdinal,modelAvailableAt,featureThroughOrdinal,featureAvailableAt,preparedAt,frozenAt,deadlineAt;
        public final int position;private final double[] p;
        private Surface(String model,String history,double[] probabilities,String inputDigest,long target,long through,long available,long featureThrough,long featureAt,int pos,long prepared,long frozen,long deadline){
            modelHash=model;historyHash=history;p=probabilities.clone();inputDigestR24=inputDigest;targetOrdinal=target;trainedThroughOrdinal=through;modelAvailableAt=available;
            featureThroughOrdinal=featureThrough;featureAvailableAt=featureAt;position=pos;preparedAt=prepared;frozenAt=frozen;deadlineAt=deadline;
            probabilityHash=StatsR27.sha256(Storeless.bytes(p));validate(this);
        }
        public double[] probabilities(){return p.clone();}
        void copyProbabilities(double[] dst,int offset){System.arraycopy(p,0,dst,offset,p.length);}
    }
    public static final class Blocked extends IllegalStateException { public Blocked(String reason){super("R30_MODEL_BLOCKED:"+reason);} }
    public static Surface predict(Pit pit,FrozenModelRef model){
        return new FrozenNetwork(model).predict(pit).surface;
    }
    /** Decode the immutable version once for a set of positions. Only an
     * inference method is exposed. In particular, the caller cannot supply
     * another network for this version or mutate its optimizer. */
    static final class FrozenNetwork {
        private final FrozenModelRef model;
        private final AtomNetR27 net;
        FrozenNetwork(FrozenModelRef ref){
            if(ref==null)throw new Blocked("NO_FROZEN_MODEL");
            model=ref;net=AtomNetR27.decode(model.weights);
        }
        Prediction predict(Pit pit){
            if(pit==null)throw new Blocked("NO_FROZEN_MODEL");
            if(pit.inputs.length!=net.in||net.in<11)throw new Blocked("FEATURE_ABI_MISMATCH");
            if(pit.position<1||pit.position>10)throw new Blocked("FEATURE_POSITION_MISMATCH");
            for(int i=0;i<pit.inputs.length;i++){
                double value=pit.inputs[i];
                if(!Double.isFinite(value))throw new Blocked("FEATURE_INPUT_NONFINITE");
                if(i>=net.in-10&&value!=(i-(net.in-10)==pit.position-1?1:0))
                    throw new Blocked("FEATURE_POSITION_MISMATCH");
            }
            AtomNetR27.Out output=net.forward(pit.inputs,null);
            double[] p=NumberRankerAdapterR30.probabilities(output);
            Surface s=new Surface(model.modelHash,pit.historyHash,p,StatsR27.sha256(Storeless.bytes(pit.inputs)),pit.targetOrdinal,model.trainedThroughOrdinal,model.availableAt,pit.featureThroughOrdinal,pit.featureAvailableAt,pit.position,pit.preparedAt,pit.frozenAt,pit.deadlineAt);
            if(!Double.isFinite(output.pHit)||output.pHit<0||output.pHit>1)throw new Blocked("HIT_HEAD");
            return new Prediction(s,output.pHit);
        }
    }
    static final class Prediction {
        final Surface surface;
        final double hit;
        private Prediction(Surface surface,double hit){this.surface=surface;this.hit=hit;}
    }
    /** Only the database adapter uses archived, pre-deadline probability receipts; it must verify history and hash. */
    static Surface archived(String model,String history,double[] probabilities,long target,long through,long available,long featureThrough,long featureAt,int pos,long prepared,long frozen,long deadline){
        return new Surface(model,history,probabilities,null,target,through,available,featureThrough,featureAt,pos,prepared,frozen,deadline);
    }
    private static final java.util.regex.Pattern HASH=java.util.regex.Pattern.compile("[0-9a-f]{64}");
    static void validate(Surface s){
        if(s.modelHash==null||!HASH.matcher(s.modelHash).matches()||s.historyHash==null||s.historyHash.isEmpty()||s.modelAvailableAt<=0||s.featureAvailableAt<=0)throw new Blocked("MISSING_PROVENANCE");
        PitGuardR30.Freeze f=new PitGuardR30.Freeze();f.targetOrdinal=s.targetOrdinal;f.trainedThroughOrdinal=s.trainedThroughOrdinal;f.featureThroughOrdinal=s.featureThroughOrdinal;
        f.position=s.position;f.probabilities=s.p;f.modelAvailableAt=s.modelAvailableAt;f.featureAvailableAt=s.featureAvailableAt;f.preparedAt=s.preparedAt;f.frozenAt=s.frozenAt;f.deadlineAt=s.deadlineAt;
        if(s.p.length==10){int[] order=new int[10];ReplayEvaluatorR27.top3(s.p,order);f.k3=new int[]{order[0]+1,order[1]+1,order[2]+1};}
        List<String> violations=PitGuardR30.check(f);if(!violations.isEmpty())throw new Blocked(String.join(",",violations));
    }
    public static String historyHash(ReplayDatasetR27 d,int targetRow){
        return historyHash(d,Math.max(0,targetRow-HISTORY_ROWS),targetRow);
    }
    public static String historyHash(ReplayDatasetR27 d,int first,int targetRow){
        if(first<0||first>targetRow||targetRow>d.size()||targetRow-first>HISTORY_ROWS)
            throw new IllegalArgumentException("R24_HISTORY_SUFFIX");
        java.security.MessageDigest hash;
        try{hash=java.security.MessageDigest.getInstance("SHA-256");}
        catch(java.security.NoSuchAlgorithmException missing){throw new IllegalStateException("R27_SHA256",missing);}
        // Keep the V1 bytes exact, including UTF-8 and decimal conversion.
        // Bound temporary text to a few rows, even for a 480-row window.
        var text=new StringBuilder(640);
        text.append("R30_MODEL_HISTORY_480_V1");
        byte[] bytes=new byte[640];
        for(int t=first;t<targetRow;t++){
            text.append('|').append(d.issues[t]).append(':').append(d.ordinals[t]);
            for(int n:d.draws[t])text.append(':').append(n);
            if(text.length()>=512){feed(hash,bytes,text);text.setLength(0);}
        }
        feed(hash,bytes,text);
        text.setLength(0);
        for(byte x:hash.digest())
            text.append(Character.forDigit((x>>4)&15,16)).append(Character.forDigit(x&15,16));
        return text.toString();
    }
    private static void feed(java.security.MessageDigest hash,byte[] bytes,StringBuilder text){
        int n=text.length();
        if(n<=bytes.length){
            int j=0;
            for(;j<n&&text.charAt(j)<128;j++)bytes[j]=(byte)text.charAt(j);
            if(j==n){hash.update(bytes,0,n);return;}
        }
        hash.update(text.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    public interface Source { Surface at(int row,int position); String reason(int row,int position); }
    public static final Source NONE=new Source(){public Surface at(int r,int p){return null;}public String reason(int r,int p){return "NO_ARCHIVED_OR_FROZEN_MODEL";}};
    public static Source source(Map<Long,Surface> rows,Map<Long,String> blocked){
        Map<Long,Surface> immutable=Collections.unmodifiableMap(new HashMap<>(rows));Map<Long,String> reasons=Collections.unmodifiableMap(new HashMap<>(blocked));
        return new Source(){public Surface at(int r,int p){return immutable.get(key(r,p));}public String reason(int r,int p){String why=reasons.get(key(r,p));if(why==null)why=reasons.get(-1L);return why==null?"NO_ARCHIVED_OR_FROZEN_MODEL":why;}};
    }
    static long key(int row,int position){return row*10L+position-1;}
    static final class Storeless {
        static byte[] bytes(double[] p){java.nio.ByteBuffer b=java.nio.ByteBuffer.allocate(p.length*8);for(double x:p)b.putDouble(x);return b.array();}
    }
    /** ABI probe exercises real inference, not absent historical models or synthetic quality. */
    public static String goldenHash(){
        AtomNetR27 n=new AtomNetR27(12,30);StringBuilder b=new StringBuilder("R30_MODEL_SURFACE_ABI_V2|").append(AtomNetSessionR30.LEARNING_PROTOCOL);
        for(int i=0;i<64;i++){double[] x=AtomNetR27.positionedInput(new double[]{i/64.,(i%7)/7.},i%10+1);for(double p:NumberRankerAdapterR30.probabilities(n,x))b.append('|').append(Double.toHexString(p));}
        return StatsR27.sha256(b.toString());
    }
}
