package com.ethk3.novaonepro.strategyv2;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Full continuation state of the existing rotating-position AtomNet/FTRL experiment. This is not a ten-position
 * probability-surface model. Weights AND Adam, replay samples, dropout/replay RNG, learning rate, risk checkpoint,
 * FTRL z/n/w, and the last learned issue are published together with their checksum. No Java object deserialization.
 * RuntimeR27/AtomWorldR27 use this codec before learning and after a successful database commit. */
public final class ModelArtifactR29 {
    public static final String ABI = "ATOMREPLAY_R27_ROTATING_POSITION_HIT_V1";
    /** R30-B03-05 registered resume tolerance: training N steps after decode equals N uninterrupted steps exactly
     * (the codec is lossless: weights, Adam slots, RNG, replay buffer, cursors). The checkpoint is published as one
     * row of r29_model_checkpoint in the same writer transaction as the cursor, so a crash keeps either the old or
     * the new state, never a mix. */
    public static final double TOLERANCE = 0.0;
    private static final int MAGIC = 0x29A70002, LEGACY_MAGIC = 0x29A70001, MAX_BYTES = 64 << 20, MAX_INPUT = 4096;
    public static final String DDL = "CREATE TABLE IF NOT EXISTS r29_model_checkpoint(owner TEXT PRIMARY KEY,feature_abi TEXT NOT NULL,dataset_hash TEXT NOT NULL,trained_through TEXT NOT NULL,state_hash TEXT NOT NULL,artifact BLOB NOT NULL,updated_at INTEGER NOT NULL)";
    public static final String LEGACY_DDL = "CREATE TABLE IF NOT EXISTS r29_legacy_model_checkpoint(owner TEXT NOT NULL,artifact_hash TEXT NOT NULL,artifact BLOB NOT NULL,trained_through TEXT NOT NULL,online_steps INTEGER NOT NULL,learning_rate REAL NOT NULL,last_check_logloss REAL,archived_at INTEGER NOT NULL,reason TEXT NOT NULL,PRIMARY KEY(owner,artifact_hash))";
    public static final String PRESERVE_LEGACY = "INSERT OR IGNORE INTO r29_legacy_model_checkpoint(owner,artifact_hash,artifact,trained_through,online_steps,learning_rate,last_check_logloss,archived_at,reason) SELECT owner,artifact_hash,artifact,trained_through,online_steps,learning_rate,last_check_logloss,updated_at,'LEGACY_PARTIAL_STATE_PRESERVED_BEFORE_R29_RETRAIN' FROM r27_atomnet_state WHERE owner='ATOMNET' AND NOT EXISTS(SELECT 1 FROM r29_model_checkpoint WHERE owner='ATOMNET_FTRL')";
    public static final String LEGACY_NO_UPDATE = "CREATE TRIGGER IF NOT EXISTS r29_legacy_model_no_update BEFORE UPDATE ON r29_legacy_model_checkpoint BEGIN SELECT RAISE(ABORT,'R29_LEGACY_MODEL_IMMUTABLE'); END";
    public static final String LEGACY_NO_DELETE = "CREATE TRIGGER IF NOT EXISTS r29_legacy_model_no_delete BEFORE DELETE ON r29_legacy_model_checkpoint BEGIN SELECT RAISE(ABORT,'R29_LEGACY_MODEL_IMMUTABLE'); END";
    public final AtomNetTrainerR27 trainer;
    public final FtrlR27 ftrl;
    public final String datasetHash, trainedThrough;
    public boolean receiptCursorRequiresPersistenceRecovery;
    public java.util.Map<String,Object> continuationIntegrity(){java.util.Map<String,Object> r=new java.util.LinkedHashMap<>();r.put("numericOptimizerState","FULLY_PERSISTED_WEIGHTS_ADAM_RNG_REPLAY_FTRL");r.put("receiptCursor",receiptCursorRequiresPersistenceRecovery?"REQUIRES_EXISTING_DATABASE_LOWER_BOUND":"PERSISTED");r.put("missingOptimizerInitializationAllowed",false);return r;}

    public ModelArtifactR29(AtomNetTrainerR27 trainer, FtrlR27 ftrl, String datasetHash, String trainedThrough) {
        if (trainer == null || ftrl == null || datasetHash == null || trainedThrough == null) throw new IllegalArgumentException("R29_MODEL_STATE_REQUIRED");
        this.trainer = trainer; this.ftrl = ftrl; this.datasetHash = datasetHash; this.trainedThrough = trainedThrough;
    }

    public void recoverReceiptCursorFromPersistence(int next){if(next<0)throw new IllegalArgumentException("RECEIPT_CURSOR_LOWER_BOUND");trainer.nextEpochReceipt=Math.max(trainer.nextEpochReceipt,next);receiptCursorRequiresPersistenceRecovery=false;}
    /** Source-derived serialized upper bound; no encoding/allocation of model arrays is needed. */
    public long serializedBoundR31(){long bytes=8192+16L+24L*trainer.net.parameterCount()+(trainer.checkpoint==null?0:trainer.checkpoint.length)+24L*ftrl.d+3L*(datasetHash.length()+trainedThrough.length());for(AtomNetTrainerR27.Sample sample:trainer.buffer)bytes+=128L+3L*sample.issue.length()+8L*sample.x.length;return bytes;}
    public static ModelArtifactR29 decode(android.database.sqlite.SQLiteDatabase db,byte[] bytes,String expectedHash){byte[] raw=CheckpointArtifactsR26.resolveSerializedR31(db,bytes);try(MemoryBudgetR31.Lease read=CheckpointArtifactsR26.readReservationR31("optimizer-decode",6L*raw.length+1048576)){return decode(raw,expectedHash);}}
    public byte[] encode() {
        if(receiptCursorRequiresPersistenceRecovery)throw new IllegalStateException("LEGACY_RECEIPT_CURSOR_REQUIRES_EXISTING_DB_RECOVERY");
        try {
            int initial=(int)Math.min(4L<<20,serializedBoundR31());
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(initial);
            DataOutputStream out = new DataOutputStream(bytes);
            AtomWireR24 wire=new AtomWireR24();
            out.writeInt(MAGIC); out.writeUTF(ABI); out.writeUTF(datasetHash); out.writeUTF(trainedThrough);
            blob(out, trainer.net.encode()); blob(out, trainer.checkpoint == null ? new byte[0] : trainer.checkpoint);
            out.writeLong(trainer.rng.state); out.writeDouble(trainer.onlineLr); out.writeLong(trainer.onlineSteps); out.writeLong(trainer.sinceCheck);
            out.writeDouble(trainer.lastCheckLogloss); out.writeDouble(trainer.lastCheckSe);
            out.writeInt(trainer.nextEpochReceipt);
            out.writeInt(trainer.buffer.size());
            for (AtomNetTrainerR27.Sample s : trainer.buffer) {
                out.writeUTF(s.issue); out.writeInt(s.y); out.writeInt(s.cls); out.writeInt(s.x.length);
                wire.doubles(out,s.x);
            }
            out.writeInt(ftrl.d); out.writeDouble(ftrl.alpha); out.writeDouble(ftrl.beta); out.writeDouble(ftrl.l1); out.writeDouble(ftrl.l2); out.writeLong(ftrl.updates);
            for (double[] a : new double[][] {ftrl.z, ftrl.n, ftrl.w}) wire.doubles(out,a);
            out.close(); byte[] result = bytes.toByteArray();
            if (result.length > MAX_BYTES) throw new IOException("checkpoint exceeds budget");
            return result;
        } catch (IOException failure) { throw new IllegalStateException("R29_MODEL_ENCODE", failure); }
    }

    public static ModelArtifactR29 decode(byte[] bytes, String expectedHash) {
        if (bytes == null || bytes.length > MAX_BYTES || !StatsR27.sha256(bytes).equals(expectedHash)) throw new IllegalArgumentException("R29_MODEL_CHECKSUM");
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
            int version = in.readInt();
            if ((version != MAGIC && version != LEGACY_MAGIC) || !ABI.equals(in.readUTF())) throw new IOException("feature ABI");
            String dataset = in.readUTF(), through = in.readUTF(); byte[] net = blob(in), checkpoint = blob(in);
            AtomNetR27 restored=network(net);
            AtomNetTrainerR27 tr=new AtomNetTrainerR27(restored,in.readLong());
            if (checkpoint.length > 0 && network(checkpoint).in != restored.in) throw new IOException("rollback shape");
            tr.checkpoint = checkpoint.length == 0 ? null : checkpoint;
            tr.onlineLr = finite(in.readDouble()); tr.onlineSteps = in.readLong(); tr.sinceCheck = in.readLong();
            if (tr.onlineLr < 0 || tr.onlineSteps < 0 || tr.sinceCheck < 0) throw new IOException("training cursor");
            tr.lastCheckLogloss = in.readDouble(); tr.lastCheckSe = in.readDouble();
            if (Double.isInfinite(tr.lastCheckLogloss) || Double.isInfinite(tr.lastCheckSe) || tr.lastCheckSe < 0) throw new IOException("check state");
            tr.nextEpochReceipt = version == MAGIC ? bounded(in.readInt(), 0, Integer.MAX_VALUE) : 0;
            int n = bounded(in.readInt(), 0, AtomNetTrainerR27.REPLAY);
            AtomWireR24 wire=new AtomWireR24();
            for (int i = 0; i < n; i++) {
                String issue = in.readUTF(); int y = bounded(in.readInt(), 0, 1), cls = bounded(in.readInt(), 0, 9);
                int dim = bounded(in.readInt(), 1, MAX_INPUT); if (dim != restored.in) throw new IOException("sample shape");
                double[] x = new double[dim]; wire.readFinite(in,x);
                tr.buffer.add(new AtomNetTrainerR27.Sample(x, y, cls, issue));
            }
            int dim = bounded(in.readInt(), 1, MAX_INPUT);
            double alpha = finite(in.readDouble()), beta = finite(in.readDouble()), l1 = finite(in.readDouble()), l2 = finite(in.readDouble());
            if (alpha <= 0 || beta < 0 || l1 < 0 || l2 < 0) throw new IOException("FTRL parameters");
            FtrlR27 f = new FtrlR27(dim, alpha, beta, l1, l2); f.updates = in.readLong(); if (f.updates < 0) throw new IOException("FTRL cursor");
            for (double[] a : new double[][] {f.z, f.n, f.w}) wire.readFinite(in,a);
            for (double value : f.n) if (value < 0) throw new IOException("negative accumulator");
            if (in.read() != -1) throw new IOException("trailing bytes");
            ModelArtifactR29 result=new ModelArtifactR29(tr,f,dataset,through);result.receiptCursorRequiresPersistenceRecovery=version==LEGACY_MAGIC;return result;
        } catch (IOException | RuntimeException failure) { throw new IllegalArgumentException("R29_MODEL_DECODE", failure); }
    }

    static AtomNetR27 network(byte[] bytes) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
        int version=in.readInt();
        if(!AtomNetR27.knownR24(version))throw new IOException("network ABI");
        bounded(in.readInt(), 1, MAX_INPUT);
        if (in.readLong() < 0) throw new IOException("optimizer step");
        // The decoder verifies the exact shape, every floating value
        // and every second moment before returning a network.
        AtomNetR27 net;
        try{net=AtomNetR27.decode(bytes);}
        catch(IllegalStateException invalid){throw new IOException("network values",invalid);}
        // Check the complete canonical encoding, including optimizer slots, not just the weights.
        if (!java.util.Arrays.equals(net.encode(), bytes)) throw new IOException("network encoding");
        return net;
    }
    static double finite(double d) throws IOException { if (!Double.isFinite(d)) throw new IOException("nonfinite state"); return d; }
    static int bounded(int n, int lo, int hi) throws IOException { if (n < lo || n > hi) throw new IOException("state length"); return n; }
    static void blob(DataOutputStream out, byte[] data) throws IOException { out.writeInt(data.length); out.write(data); }
    static byte[] blob(DataInputStream in) throws IOException {
        int n = bounded(in.readInt(), 0, Math.min(MAX_BYTES, in.available())); byte[] data = new byte[n]; in.readFully(data); return data;
    }
}
