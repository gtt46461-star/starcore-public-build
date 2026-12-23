package com.ethk3.novaonepro.strategyv2;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** R27-033 AtomNet (docs/06 6.2): in → 32 → 16 → {1 sigmoid (K3 hit), 10 softmax (number at the position)}, ReLU,
 * dropout 0.1 while training, loss = BCE + 0.5·CE + 1e-4·L2, Adam. ≤ 7k parameters at in = 172. Pure Java. */
public final class AtomNetR27 {
    public static final String POSITION_INPUT_ABI = "R30_ATOMNET_TEN_POSITION_ONEHOT_V1";
    public static double[] positionedInput(double[] atoms, int position) {
        if (position < 1 || position > 10) throw new IllegalArgumentException("R30_MODEL_POSITION");
        double[] result = java.util.Arrays.copyOf(atoms, atoms.length + 10);
        result[atoms.length + position - 1] = 1.0;
        return result;
    }
    public static final int H1 = 32, H2 = 16; public static final double DROPOUT = 0.1, L2 = 1e-4, CE_WEIGHT = 0.5;
    public final int in;
    final double[] w1, b1, w2, b2, wh, bh, wc, bc; // hidden1, hidden2, hit head, class head
    // Adam moments
    private final double[][] m, v; private long adamT;
    static final class OptimizerStep {
        final long adamStep;
        final int batchSize;
        final String inputHash, parametersBefore, parametersAfter;
        final double gradientNorm,parameterChange,batchLoss;
        OptimizerStep(long adamStep,int batchSize,String inputHash,String parametersBefore,String parametersAfter,
                double gradientNorm,double parameterChange,double batchLoss){
            this.adamStep=adamStep;
            this.batchSize=batchSize;
            this.inputHash=inputHash;
            this.parametersBefore=parametersBefore;
            this.parametersAfter=parametersAfter;
            this.gradientNorm=gradientNorm;
            this.parameterChange=parameterChange;
            this.batchLoss=batchLoss;
        }
    }
    private OptimizerStep lastStep;
    private boolean referenceHitReadout;
    // v3/v4 embed the new SELECT purpose in the immutable weights themselves.
    // Old v1/v2 models can never be relabelled by changing a DB descriptor.
    private boolean rankedR24;
    String protocolR24(){return rankedR24?RankSelectionR24.PROTOCOL:AtomNetSessionR30.LEARNING_PROTOCOL;}
    void startRankingR24(){
        if(adamT!=0||referenceHitReadout||rankedR24)throw new IllegalStateException("R24_RANK_FRESH_START");
        rankedR24=true;
    }
    long updatesR24(){return adamT;}
    static boolean knownR24(int v){return v>=0x27A70001&&v<=0x27A70004;}
    Out rawR24(double[] input){return rawForward(input,null);}
    OptimizerStep lastStep(){return lastStep;}

    public AtomNetR27(int in, long seed) {
        this(in);
        StatsR27.SplitMix r = new StatsR27.SplitMix(seed);
        init(w1, in, r); init(w2, H1, r); init(wh, H2, r); init(wc, H2, r);
        bh[0] = Math.log(0.3 / 0.7);
    }
    // A restored network receives every parameter and both optimizer
    // slots from the checkpoint. Only a new learner draws a prior.
    private AtomNetR27(int in) {
        this.in=in;
        w1=new double[in*H1]; b1=new double[H1]; w2=new double[H1*H2]; b2=new double[H2];
        wh=new double[H2]; bh=new double[1]; wc=new double[H2*10]; bc=new double[10];
        double[][] p=params(); m=new double[p.length][]; v=new double[p.length][];
        for(int i=0;i<p.length;i++){m[i]=new double[p[i].length];v[i]=new double[p[i].length];}
    }
    static void init(double[] w, int fanIn, StatsR27.SplitMix r) { double s = Math.sqrt(2.0 / fanIn); for (int i = 0; i < w.length; i++) w[i] = r.gaussian() * s; }
    double[][] params() { return new double[][] {w1, b1, w2, b2, wh, bh, wc, bc}; }
    public int parameterCount() { int n = 0; for (double[] p : params()) n += p.length; return n; }

    public static final class Out { public double pHit; public final double[] pClass = new double[10]; final double[] h1 = new double[H1], h2 = new double[H2]; final boolean[] d1 = new boolean[H1], d2 = new boolean[H2]; }

    public Out forward(double[] x, StatsR27.SplitMix dropout) {
        Out scores=rawForward(x,dropout);
        if(dropout==null&&referenceHitReadout)scores.pHit=StatsR27.BASE;
        return scores;
    }

    double validationHitR341(double[] x){return rawForward(x,null).pHit;}
    boolean referenceHitReadoutR341(){return referenceHitReadout;}
    void bindHitReadoutR341(StatsR27.Moments pairedBrierGain){
        referenceHitReadout=pairedBrierGain.n<BrierSkillR27.MIN_N
                ||pairedBrierGain.mean-StatsR27.Z95*pairedBrierGain.se()<=0;
    }

    Out cutSharedR24(double[] x){return evaluateR24(x,null,true);}
    private Out rawForward(double[] x,StatsR27.SplitMix dropout){
        return evaluateR24(x,dropout,false);
    }
    private Out evaluateR24(double[] x,StatsR27.SplitMix dropout,boolean cutShared){
        if (x == null || x.length != in) throw new IllegalArgumentException("R30_MODEL_INPUT_SHAPE");
        Out o = new Out();
        for (int j = 0; j < H1; j++) { double s = b1[j]; for (int i = 0; i < in; i++) s += w1[j * in + i] * x[i]; o.h1[j] = Math.max(0, s); if (dropout != null) { o.d1[j] = dropout.chance(DROPOUT); o.h1[j] = o.d1[j] ? 0 : o.h1[j] / (1 - DROPOUT); } }
        for (int k = 0; k < H2; k++) { double s = b2[k]; for (int j = 0; j < H1; j++) s += w2[k * H1 + j] * o.h1[j]; o.h2[k] = Math.max(0, s); if (dropout != null) { o.d2[k] = dropout.chance(DROPOUT); o.h2[k] = o.d2[k] ? 0 : o.h2[k] / (1 - DROPOUT); } }
        if(cutShared)java.util.Arrays.fill(o.h2,0);
        double z = bh[0]; for (int k = 0; k < H2; k++) z += wh[k] * o.h2[k];
        o.pHit = 1 / (1 + Math.exp(-StatsR27.clamp(z, -30, 30)));
        double mx = Double.NEGATIVE_INFINITY; double[] zc = new double[10];
        for (int c = 0; c < 10; c++) { double s = bc[c]; for (int k = 0; k < H2; k++) s += wc[c * H2 + k] * o.h2[k]; zc[c] = s; mx = Math.max(mx, s); }
        double sum = 0; for (int c = 0; c < 10; c++) { o.pClass[c] = Math.exp(zc[c] - mx); sum += o.pClass[c]; }
        for (int c = 0; c < 10; c++) o.pClass[c] /= sum;
        return o;
    }
    public double predict(double[] x) { return forward(x, null).pHit; }

    /** One Adam step on a mini-batch. y = K3 hit (0/1), cls = number at the position (0..9, or −1 when unknown).
     * Returns the batch loss before the step. */
    public double trainBatch(double[][] xs, int[] y, int[] cls, double lr, StatsR27.SplitMix rng) {
        int n=xs.length;
        if(n<1||y.length!=n||cls.length!=n||adamT==Long.MAX_VALUE||!Double.isFinite(lr)||lr<0)
            throw new IllegalArgumentException("R34_ATOMNET_STEP_INPUT");
        for(int b=0;b<n;b++){
            if(xs[b]==null||xs[b].length!=in||y[b]<0||y[b]>1||cls[b]<-1||cls[b]>9)
                throw new IllegalArgumentException("R34_ATOMNET_STEP_INPUT");
            for(double feature:xs[b])if(!Double.isFinite(feature))throw new IllegalArgumentException("R34_ATOMNET_NONFINITE_FEATURE");
        }
        long rngBefore=rng==null?0:rng.state;
        double[][] p = params(); double[][] g = new double[p.length][];
        for (int i = 0; i < p.length; i++) g[i] = new double[p[i].length];
        double loss = 0;
        for (int b = 0; b < n; b++) {
            double[] x = xs[b]; Out o = rawForward(x, rng);
            loss -= y[b] == 1 ? Math.log(Math.max(1e-12, o.pHit)) : Math.log(Math.max(1e-12, 1 - o.pHit));
            if (cls[b] >= 0) loss -= CE_WEIGHT * Math.log(Math.max(1e-12, o.pClass[cls[b]]));
            double dz = o.pHit - y[b]; double[] dh2 = new double[H2];
            for (int k = 0; k < H2; k++) { g[4][k] += dz * o.h2[k]; dh2[k] += dz * wh[k]; }
            g[5][0] += dz;
            if (cls[b] >= 0) for (int c = 0; c < 10; c++) {
                double dc = CE_WEIGHT * (o.pClass[c] - (c == cls[b] ? 1 : 0));
                for (int k = 0; k < H2; k++) { g[6][c * H2 + k] += dc * o.h2[k]; dh2[k] += dc * wc[c * H2 + k]; }
                g[7][c] += dc;
            }
            double[] dh1 = new double[H1];
            for (int k = 0; k < H2; k++) {
                if (o.h2[k] <= 0) continue; double d = dh2[k] / (1 - (rng == null ? 0 : DROPOUT));
                for (int j = 0; j < H1; j++) { g[2][k * H1 + j] += d * o.h1[j]; dh1[j] += d * w2[k * H1 + j]; }
                g[3][k] += d;
            }
            for (int j = 0; j < H1; j++) {
                if (o.h1[j] <= 0) continue; double d = dh1[j] / (1 - (rng == null ? 0 : DROPOUT));
                for (int i = 0; i < in; i++) g[0][j * in + i] += d * x[i];
                g[1][j] += d;
            }
        }
        double gradientNormSquared=0,parameterChangeSquared=0;
        long nextStep=adamT+1;
        double b1c = 1 - Math.pow(0.9, nextStep), b2c = 1 - Math.pow(0.999, nextStep);
        double[][] nextM=new double[p.length][],nextV=new double[p.length][];
        for(int i=0;i<p.length;i++){
            nextM[i]=new double[p[i].length];nextV[i]=new double[p[i].length];
            for(int k=0;k<p[i].length;k++){
                double gr=g[i][k]/n+((i%2==0)?L2*p[i][k]:0);
                nextM[i][k]=0.9*m[i][k]+0.1*gr;
                nextV[i][k]=0.999*v[i][k]+0.001*gr*gr;
                double before=p[i][k];
                g[i][k]=before-lr*(nextM[i][k]/b1c)/(Math.sqrt(nextV[i][k]/b2c)+1e-8);
                double change=g[i][k]-before;
                gradientNormSquared+=gr*gr;
                parameterChangeSquared+=change*change;
            }
        }
        if(!Double.isFinite(loss)||!Double.isFinite(gradientNormSquared)||!Double.isFinite(parameterChangeSquared)){
            if(rng!=null)rng.state=rngBefore;
            throw new IllegalStateException("R34_ATOMNET_NONFINITE_OPTIMIZER");
        }
        String inputHash=batchHash(xs,y,cls);
        String parametersBefore=parameterHashR342(p), parametersAfter=parameterHashR342(g);
        for(int i=0;i<p.length;i++){
            System.arraycopy(g[i],0,p[i],0,p[i].length);
            m[i]=nextM[i];v[i]=nextV[i];
        }
        adamT=nextStep;
        lastStep=new OptimizerStep(adamT,n,inputHash,parametersBefore,parametersAfter,
                Math.sqrt(gradientNormSquared),Math.sqrt(parameterChangeSquared),loss/n);
        return lastStep.batchLoss;
    }

    static String parameterHashR342(double[][] layers){
        try{
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            digest.update("R342_ATOMNET_PARAMETERS_1".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            // Preserve the original big-endian layer count and canonical
            // IEEE bytes. Feed the provider blocks instead of single scalars.
            ByteBuffer bytes=ByteBuffer.allocate(4096);
            for(double[] layer:layers){
                if(!bytes.hasRemaining()){digest.update(bytes.array());bytes.clear();}
                bytes.putLong(layer.length);
                for(double value:layer){
                    if(!bytes.hasRemaining()){digest.update(bytes.array());bytes.clear();}
                    bytes.putLong(Double.doubleToLongBits(value));
                }
            }
            if(bytes.position()>0)digest.update(bytes.array(),0,bytes.position());
            StringBuilder result=new StringBuilder(64);
            for(byte value:digest.digest())result.append("0123456789abcdef".charAt((value>>>4)&15))
                    .append("0123456789abcdef".charAt(value&15));
            return result.toString();
        }catch(java.security.NoSuchAlgorithmException missing){
            throw new IllegalStateException("R342_ATOMNET_PARAMETER_HASH_UNAVAILABLE",missing);
        }
    }

    private String batchHash(double[][] xs,int[] y,int[] cls){
        try {
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            ByteBuffer row=ByteBuffer.allocate(8+8*in);
            for(int i=0;i<xs.length;i++){
                row.clear();
                row.putInt(y[i]).putInt(cls[i]);
                for(double feature:xs[i])row.putDouble(feature);
                digest.update(row.array());
            }
            StringBuilder result=new StringBuilder(64);
            for(byte value:digest.digest())
                result.append(Character.forDigit((value>>>4)&15,16)).append(Character.forDigit(value&15,16));
            return result.toString();
        } catch(NoSuchAlgorithmException failure){throw new IllegalStateException(failure);}
    }

    public byte[] encode() {
        // Exactly the existing format, including the two Adam accumulators.
        ByteBuffer b=ByteBuffer.allocate(Math.toIntExact(16L+24L*parameterCount()));
        b.putInt((rankedR24?0x27A70003:0x27A70001)+(referenceHitReadout?1:0));
        b.putInt(in);b.putLong(adamT);
        double[][] p=params();
        for(int i=0;i<p.length;i++){
            write(b,p[i]);write(b,m[i]);write(b,v[i]);
        }
        if(b.hasRemaining())throw new IllegalStateException("R24_NETWORK_LENGTH");
        return b.array();
    }
    private static void write(ByteBuffer b,double[] values){
        for(double v:values)b.putLong(Double.doubleToLongBits(v));
    }
    public static AtomNetR27 decode(byte[] bytes) {
        try {
            DataInputStream d = new DataInputStream(new ByteArrayInputStream(bytes));
            int version=d.readInt();
            if(!knownR24(version))throw new IOException("R27_ATOMNET_ABI");
            int input=d.readInt();
            long updates=d.readLong();
            if(input<1||updates<0||bytes.length!=16+24L*(H1*(long)input+H1+H1*H2+2*H2+1+10*H2+10))
                throw new IOException("R34_ATOMNET_OPTIMIZER_SHAPE");
            AtomNetR27 n = new AtomNetR27(input); n.adamT = updates;
            n.referenceHitReadout=version==0x27A70002||version==0x27A70004;
            n.rankedR24=version>=0x27A70003;
            java.nio.DoubleBuffer data=ByteBuffer.wrap(bytes,16,bytes.length-16).asDoubleBuffer();
            double[][] p=n.params();
            for(int i=0;i<p.length;i++)for(double[] a:new double[][] {p[i],n.m[i],n.v[i]}){
                data.get(a);
                for(double value:a)if(!Double.isFinite(value)||a==n.v[i]&&value<0)
                    throw new IOException("R34_ATOMNET_OPTIMIZER_VALUE");
            }
            if(data.hasRemaining())throw new IOException("R34_ATOMNET_OPTIMIZER_SHAPE");
            return n;
        } catch (IOException e) { throw new IllegalStateException(e); }
    }
    public AtomNetR27 copy() { return decode(encode()); }
}
