package com.ethk3.novaonepro.strategyv2;
import java.io.*;
/** Expected-score distillation from an explicitly bound legacy preference projection, plus real-label NLL.
 * Teacher preference is not represented as calibrated hit probability or transferred evidence. */
public final class DistillationFamilyR26 implements TemporalModelR26,TrainingDiagnosticsR26,AutoCloseable {
    public interface Teacher {double[][] marginal();String identity();}
    /** Only an independently admitted shared owner may terminate the private graph walk here. */
    public interface MemoryBoundTeacherR31 extends Teacher {
        MemoryBudgetR31.Lease sharedOwnerLeaseR31();long ownedReferenceBytesR31();void studentLeaseR31(MemoryBudgetR31.Lease owned);void releaseReferenceR31();
    }
    // Source shape: bias[10][10], context[100][10], student/ref/diagnostics, plus FamilyStream's 2048 envelope.
    public static long constructorEnvelopeR31(){return (32+8*10+10*(32+8*10))+(32+8*100+100*(32+8*10))+128+384+1536+2048;}
    Object sharedTeacherIdentityR31(){return teacher instanceof MemoryBoundTeacherR31?teacherId:null;}
    private static final ThreadLocal<MemoryBudgetR31.Lease> OUTER_CONSTRUCTOR_R31=new ThreadLocal<>();
    public static final class ConstructorScopeR31 implements AutoCloseable{private final MemoryBudgetR31.Lease prior;private ConstructorScopeR31(MemoryBudgetR31.Lease lease){if(lease==null||lease.isClosed()||lease.bytes()<constructorEnvelopeR31())throw new IllegalArgumentException("F23_CONSTRUCTOR_ADMISSION");prior=OUTER_CONSTRUCTOR_R31.get();OUTER_CONSTRUCTOR_R31.set(lease);}public void close(){if(prior==null)OUTER_CONSTRUCTOR_R31.remove();else OUTER_CONSTRUCTOR_R31.set(prior);}}
    public static ConstructorScopeR31 useConstructorReservationR31(MemoryBudgetR31.Lease lease){return new ConstructorScopeR31(lease);}
    private static final ThreadLocal<MemoryBudgetR31.Lease> OUTER_READ_R31=new ThreadLocal<>();
    public static final class ReadScopeR31 implements AutoCloseable{private final MemoryBudgetR31.Lease prior;private ReadScopeR31(MemoryBudgetR31.Lease lease){if(lease==null||lease.isClosed()||lease.bytes()<constructorEnvelopeR31())throw new IllegalArgumentException("F23_READ_ADMISSION");prior=OUTER_READ_R31.get();OUTER_READ_R31.set(lease);}public void close(){if(prior==null)OUTER_READ_R31.remove();else OUTER_READ_R31.set(prior);}}
    public static ReadScopeR31 useReadReservationR31(MemoryBudgetR31.Lease lease){return new ReadScopeR31(lease);}
    private final MemoryBudgetR31.Lease privateLeaseR31;private final boolean ownsLeaseR31;
    private static MemoryBudgetR31.Lease admitR31(String phase,long bytes){MemoryBudgetR31.Admission a=MemoryBudgetR31.processBudget().tryAcquire("f23-student-"+phase,FeatureCacheR27.realtimeAllocationScopeR31()?MemoryBudgetR31.Kind.REALTIME:MemoryBudgetR31.Kind.MODEL,bytes,()->Thread.currentThread().isInterrupted());if(!a.acquired())throw new MemoryBudgetR31.CapacityWait(a.reason);return a.lease;}
    private boolean closedR31;
    private void requireOpenR31(){if(closedR31)throw new java.util.concurrent.CancellationException("F23_STUDENT_CLOSED");}
    @Override public void close(){if(closedR31)return;closedR31=true;traceR24=null;if(teacher instanceof MemoryBoundTeacherR31)((MemoryBoundTeacherR31)teacher).releaseReferenceR31();bias=new double[0][];context=new double[0][];previous=null;last=null;if(ownsLeaseR31)privateLeaseR31.close();}
    private final Teacher teacher;private final String teacherId;private double[][] bias,context;private int[] previous;private long t,distilled;private TrainingDiagnosticsR26.Step last;
    public DistillationFamilyR26(Teacher teacher){if(teacher==null||teacher.identity()==null||teacher.identity().isEmpty())throw new IllegalArgumentException("F23_TEACHER_REQUIRED");this.teacher=teacher;teacherId=teacher.identity();MemoryBudgetR31.Lease outer=OUTER_CONSTRUCTOR_R31.get();ownsLeaseR31=outer==null;privateLeaseR31=outer==null?admitR31("constructor",constructorEnvelopeR31()):outer;boolean ready=false;try{bias=new double[10][10];context=new double[100][10];if(teacher instanceof MemoryBoundTeacherR31)((MemoryBoundTeacherR31)teacher).studentLeaseR31(ownsLeaseR31?privateLeaseR31:null);ready=true;}finally{if(!ready){if(ownsLeaseR31)privateLeaseR31.close();if(teacher instanceof MemoryBoundTeacherR31)((MemoryBoundTeacherR31)teacher).releaseReferenceR31();}}}
    private double[][] scores(){return scores(bias,context);}
    private double[][] scores(double[][] b,double[][] c){double[][] s=new double[10][10];for(int p=0;p<10;p++)for(int n=0;n<10;n++)s[p][n]=b[p][n]+(previous==null?0:c[p*10+n][previous[p]-1]);return s;}
    public void resetTemporalContext(){previous=null;last=null;}
    public int stateWidth(){return 3;}
    public void predict(float[][] p,float[] st){requireOpenR31();ExactPermutationR26.Result r=ExactPermutationR26.infer(scores(),null);for(int i=0;i<10;i++)for(int j=0;j<10;j++)p[i][j]=(float)r.marginal[i][j];st[0]=(float)Math.log1p(t);st[1]=(float)Math.log1p(distilled);st[2]=0;}
    public TrainingDiagnosticsR26.Step lastTrainingStep(){return last;}
    public long completedTrainingUpdates(){return t;}
    public String optimizerProtocol(){return "F23_EXACT_JOINT_EXPECTED_SCORE_DISTILLATION_SGD_LR002_CLIP8|KNOWN_LIFETIME";}
    private static double loss(double[][] scores,ExactPermutationR26.Result r,int[] draw,double[][] target,double alpha){double value=r.logZ;for(int p=0;p<10;p++)for(int n=0;n<10;n++)value-=((1-alpha)*(draw[p]==n+1?1:0)+alpha*(target==null?0:target[p][n]))*scores[p][n];return value;}
    private TeacherTraceR24 traceR24;
    boolean sampleTeacherR24() {
        return teacher instanceof MemoryBoundTeacherR31 && t>=24 && (distilled==0 || t%16==0);
    }
    void observeTeacherR24(TeacherTraceR24 trace){traceR24=trace;}
    public void update(int[] draw){
        TeacherTraceR24 trace=traceR24;
        traceR24=null;
        requireOpenR31();OnlineModelsSU2.requireDraw(draw);ExecutionBudgetR26.poll();if(t==Long.MAX_VALUE||distilled==Long.MAX_VALUE)throw new IllegalStateException("F23_UPDATE_CLOCK");if(!teacherId.equals(teacher.identity()))throw new IllegalStateException("F23_TEACHER_IDENTITY_DRIFT");double[][] supplied=teacher.marginal(),target=null;double alpha=supplied==null?0:.35;
        if(supplied!=null){if(supplied.length!=10)throw new IllegalArgumentException("F23_TEACHER_SHAPE");target=new double[10][10];for(int p=0;p<10;p++){if(supplied[p]==null||supplied[p].length!=10)throw new IllegalArgumentException("F23_TEACHER_SHAPE");System.arraycopy(supplied[p],0,target[p],0,10);}for(int p=0;p<10;p++){double row=0,col=0;for(int n=0;n<10;n++){double q=target[p][n];if(!Double.isFinite(q)||q<0||q>1)throw new IllegalArgumentException("F23_TEACHER_RANGE");row+=q;col+=target[n][p];}if(Math.abs(row-1)>1e-6||Math.abs(col-1)>1e-6)throw new IllegalArgumentException("F23_TEACHER_INCOHERENT");}}
        double[][] before=scores();ExactPermutationR26.Result r=ExactPermutationR26.infer(before,null);double[][] nextBias=new double[10][],nextContext=new double[100][];for(int p=0;p<10;p++)nextBias[p]=bias[p].clone();for(int i=0;i<100;i++)nextContext[i]=context[i].clone();double gradient=0,delta=0;
        for(int p=0;p<10;p++)for(int n=0;n<10;n++){double soft=target==null?0:target[p][n],g=r.marginal[p][n]-((1-alpha)*(draw[p]==n+1?1:0)+alpha*soft);gradient+=g*g;nextBias[p][n]=bound(bias[p][n]-.02*g);double d=nextBias[p][n]-bias[p][n];delta+=d*d;if(previous!=null){gradient+=g*g;nextContext[p*10+n][previous[p]-1]=bound(context[p*10+n][previous[p]-1]-.02*g);d=nextContext[p*10+n][previous[p]-1]-context[p*10+n][previous[p]-1];delta+=d*d;}}
        double[][] after=scores(nextBias,nextContext);StringBuilder input=new StringBuilder("F23_FIXED_PRE_LABEL_STUDENT_TEACHER_V1|").append(teacherId).append('|').append(t).append('|').append(alpha);if(previous!=null)for(int x:previous)input.append('|').append(x);if(target!=null)for(double[] row:target)for(double x:row)input.append('|').append(Double.toHexString(x));ExactPermutationR26.Result fitted=ExactPermutationR26.infer(after,null);
        TrainingDiagnosticsR26.Step step=new TrainingDiagnosticsR26.Step(t+1,loss(before,r,draw,target,alpha),loss(after,fitted,draw,target,alpha),Math.sqrt(gradient),Math.sqrt(delta),PolicyIdentityR26.sha256(input.toString()),"EXACT_PERMUTATION_LOG_PARTITION_MINUS_BLENDED_TARGET_EXPECTED_SCORE;TRUE_LABEL_AND_FIXED_TEACHER_MARGINAL_WEIGHT="+alpha+";NOT_CALIBRATED_TEACHER_HIT_PROBABILITY;BIAS_AND_ACTIVE_CONTEXT_ONLY");
        if(trace!=null && target!=null)
            trace.measure(teacherId,step,previous,draw,target,alpha,r.marginal,fitted.marginal,bias,context,nextBias,nextContext);
        int[] nextPrevious=draw.clone();ExecutionBudgetR26.poll();if(!teacherId.equals(teacher.identity()))throw new IllegalStateException("F23_TEACHER_IDENTITY_DRIFT");bias=nextBias;context=nextContext;previous=nextPrevious;t++;if(target!=null)distilled++;last=step;
        if(trace!=null && target!=null)trace.finish(this);
    }
    static double bound(double x){return Math.max(-8,Math.min(8,x));}
    public void write(DataOutput o)throws IOException{requireOpenR31();o.writeInt(0x26230001);o.writeUTF(teacherId);o.writeLong(t);o.writeLong(distilled);o.writeBoolean(previous!=null);if(previous!=null)for(int n:previous)o.writeInt(n);for(double[][] m:new double[][][]{bias,context})for(double[] row:m)for(double x:row)o.writeDouble(x);}
    private String readTeacherBindingR31(DataInput in)throws IOException{int expected=0;for(int i=0;i<teacherId.length();i++){char c=teacherId.charAt(i);expected+=c>=1&&c<=127?1:c<=2047?2:3;if(expected>65535)throw new IOException("F23_TEACHER_IDENTITY_UTF_BOUND");}int length=in.readUnsignedShort();if(length!=expected)throw new IOException("F23_TEACHER_BINDING");byte[] encoded=new byte[length+2];encoded[0]=(byte)(length>>>8);encoded[1]=(byte)length;in.readFully(encoded,2,length);return new DataInputStream(new ByteArrayInputStream(encoded)).readUTF();}
    public void read(DataInput in)throws IOException{requireOpenR31();try(MemoryBudgetR31.Lease workspace=OUTER_READ_R31.get()==null?admitR31("codec-read",constructorEnvelopeR31()+3L*teacherId.length()):null){
        if(in.readInt()!=0x26230001||!teacherId.equals(readTeacherBindingR31(in)))throw new IOException("F23_TEACHER_BINDING");long restoredT=in.readLong(),restoredDistilled=in.readLong();int present=in.readUnsignedByte();if(restoredT<0||restoredDistilled<0||restoredDistilled>restoredT||present>1)throw new IOException("F23_CURSOR");int[] restoredPrevious=null;if(present==1){restoredPrevious=new int[10];for(int i=0;i<10;i++)restoredPrevious[i]=in.readInt();try{OnlineModelsSU2.requireDraw(restoredPrevious);}catch(IllegalArgumentException bad){throw new IOException("F23_CONTEXT",bad);}}double[][] restoredBias=new double[10][10],restoredContext=new double[100][10];for(double[][] m:new double[][][]{restoredBias,restoredContext})for(double[] row:m)for(int j=0;j<row.length;j++){row[j]=in.readDouble();if(!Double.isFinite(row[j])||Math.abs(row[j])>8)throw new IOException("F23_PARAMETER");}if(!teacherId.equals(teacher.identity()))throw new IOException("F23_TEACHER_IDENTITY_DRIFT");t=restoredT;distilled=restoredDistilled;previous=restoredPrevious;bias=restoredBias;context=restoredContext;last=null;
    }}
}
