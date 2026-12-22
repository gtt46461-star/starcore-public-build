package com.ethk3.novaonepro.strategyv2;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;import java.lang.reflect.*;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;
/** Declared ownership/fault-injection tests; controlled measurements are not Android evidence. */
public final class R31FamilyAdmissionTest {
 static final class Probe implements MemoryBudgetR31.Probe {long used=1000,max=100000000;public MemoryBudgetR31.Measurement measure(){return new MemoryBudgetR31.Measurement(11,"SYNTHETIC_OWNERSHIP_UNIT",max,used,-1,-1,-1,null,System.nanoTime(),0);}}
 static Object field(Object x,String key)throws Exception{Field f=x.getClass().getDeclaredField(key);f.setAccessible(true);return f.get(x);}
 static long n(Map<String,Object> m,String k){return((Number)m.get(k)).longValue();}
 @SuppressWarnings("unchecked") static FeatureCacheR27.FamilyStream stream(FeatureCacheR27 c,int f)throws Exception{return((Map<Integer,FeatureCacheR27.FamilyStream>)field(c,"streams")).get(f);}
 static byte[] state(FeatureCacheR27.FamilyStream s)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();s.model.write(new DataOutputStream(b));return b.toByteArray();}
 @Test public void deniedConstructorDoesNotPublishAModelOrMatrix()throws Exception{
  Probe probe=new Probe();probe.max=1000000;MemoryBudgetR31 memory=new MemoryBudgetR31(probe,new MemoryBudgetR31.Config());SharedFeatureStoreR31 store=new SharedFeatureStoreR31(memory,100000);try(FeatureCacheR27 c=new FeatureCacheR27(ReplayDatasetR27.synthetic(2,3210,null),8,memory,store)){try{c.family(1,3);fail();}catch(MemoryBudgetR31.CapacityWait expected){assertEquals(MemoryBudgetR31.WaitReason.DECLARED_CAPACITY,expected.reason);}assertNull(stream(c,3));assertEquals(0,n(memory.snapshot(),"activeLeaseCount"));}finally{store.close();}
 }
 @Test public void everyBuiltinModelDeclaresItsSourceBoundAndNeuralPrivateTapeBeforePublication()throws Exception{
  Probe probe=new Probe();MemoryBudgetR31 memory=new MemoryBudgetR31(probe,new MemoryBudgetR31.Config());Method shape=FeatureCacheR27.FamilyStream.class.getDeclaredMethod("modelShapeR31",Object.class);shape.setAccessible(true);
  for(String id:FamilyRegistryR26.EXECUTABLE){if(id.equals("F23"))continue;FeatureCacheR27.FamilyStream s=new FeatureCacheR27.FamilyStream(Integer.parseInt(id.substring(1)),memory);try{MemoryBudgetR31.Lease lease=(MemoryBudgetR31.Lease)field(field(s,"ownerR31"),"model");long actual=((Number)shape.invoke(null,s.model)).longValue();assertEquals(MemoryBudgetR31.Kind.MODEL,lease.kind);assertTrue(id,lease.bytes()>=actual+2048);if(id.compareTo("F03")>=0&&id.compareTo("F07")<=0)assertTrue(actual>=2129920);}finally{s.closeForkOwnerR31();}assertEquals(id,0,n(memory.snapshot(),"activeLeaseCount"));}
 }
 @Test public void nativeFloatMatrixFitsFormerlyRejectedWorkload()throws Exception{
  Probe probe=new Probe();probe.max=4000000;probe.used=700000;MemoryBudgetR31 memory=new MemoryBudgetR31(probe,new MemoryBudgetR31.Config());SharedFeatureStoreR31 store=new SharedFeatureStoreR31(memory,100000);try(FeatureCacheR27 c=new FeatureCacheR27(ReplayDatasetR27.synthetic(2000,3211,null),8,memory,store)){
   // The controlled heap must include this exact constructed model before it can cover its
   // primitive payload. Count the actual F12 arrays independently of budget materialization.
   FeatureCacheR27.FamilyStream constructed=new FeatureCacheR27.FamilyStream(12,memory);double[][][] counts=(double[][][])field(constructed.model,"count");long[] support=(long[])field(constructed.model,"support");long modelPayload=8L*support.length;for(double[][] block:counts)for(double[] row:block)modelPayload+=8L*row.length;
   @SuppressWarnings("unchecked")Map<Integer,FeatureCacheR27.FamilyStream> owned=(Map<Integer,FeatureCacheR27.FamilyStream>)field(c,"streams");owned.put(12,constructed);probe.used=700000+modelPayload;
   // The old double-matrix case failed at this exact pressure. Now it must fit,
   // with the original prediction for every row and no second model instance.
   double[] actual=c.family(1,12);
   assertSame(constructed,stream(c,12));
   assertEquals(20000,actual.length);
   assertEquals(1999,constructed.fed);
   MemoryBudgetR31.Lease stored=(MemoryBudgetR31.Lease)field(field(constructed,"ownerR31"),"currentMatrix");
   assertEquals(128L+2000*100*Float.BYTES,stored.bytes());
   try(FeatureCacheR27 expected=new FeatureCacheR27(c.data)){
    assertArrayEquals(expected.family(1,12),actual,0);
   }
  }finally{store.close();}
 }
 @Test public void matrixRefusalKeepsAValidEmptyModelThenRecoversWithoutReset()throws Exception{
  Probe probe=new Probe();probe.max=4000000;probe.used=700000;MemoryBudgetR31 memory=new MemoryBudgetR31(probe,new MemoryBudgetR31.Config());SharedFeatureStoreR31 store=new SharedFeatureStoreR31(memory,100000);try(FeatureCacheR27 c=new FeatureCacheR27(ReplayDatasetR27.synthetic(4000,3211,null),8,memory,store)){
   // Same 1,600,000-byte payload as 2,000 double rows. This is now 4,000 native float rows.
   // The controlled heap must include this exact constructed model before it can cover its
   // primitive payload. Count the actual F12 arrays independently of budget materialization.
   FeatureCacheR27.FamilyStream constructed=new FeatureCacheR27.FamilyStream(12,memory);double[][][] counts=(double[][][])field(constructed.model,"count");long[] support=(long[])field(constructed.model,"support");long modelPayload=8L*support.length;for(double[][] block:counts)for(double[] row:block)modelPayload+=8L*row.length;
   @SuppressWarnings("unchecked")Map<Integer,FeatureCacheR27.FamilyStream> owned=(Map<Integer,FeatureCacheR27.FamilyStream>)field(c,"streams");owned.put(12,constructed);probe.used=700000+modelPayload;
   try{c.family(1,12);fail();}catch(MemoryBudgetR31.CapacityWait expected){assertEquals(MemoryBudgetR31.WaitReason.DECLARED_CAPACITY,expected.reason);}FeatureCacheR27.FamilyStream s=stream(c,12);assertNotNull(s);assertEquals(0,s.fed);assertEquals(0,s.values.length);byte[] before=state(s);probe.used=1000+modelPayload;double[] actual=c.family(1,12);assertSame(s,stream(c,12));assertEquals(40000,actual.length);assertFalse(Arrays.equals(before,state(s)));assertEquals(3999,s.fed);
  }finally{store.close();}
 }
 @Test public void oldAndNewMatricesKeepSeparateDeclarationsWhileOldBackingIsStillReachable()throws Exception{
  Probe probe=new Probe();MemoryBudgetR31 memory=new MemoryBudgetR31(probe,new MemoryBudgetR31.Config());FeatureCacheR27.FamilyStream s=new FeatureCacheR27.FamilyStream(12,memory);ReplayDatasetR27 data=ReplayDatasetR27.synthetic(3,3212,null);List<ReplayDatasetR27.Row> prefix=new ArrayList<>();for(int i=0;i<2;i++)prefix.add(new ReplayDatasetR27.Row(data.issues[i],data.ordinals[i],data.draws[i]));
  s.beginUseR31();try{s.advance(ReplayDatasetR27.of(prefix));float[] old=s.values;MemoryBudgetR31.Lease oldLease=(MemoryBudgetR31.Lease)field(field(s,"ownerR31"),"currentMatrix");s.advance(data);MemoryBudgetR31.Lease current=(MemoryBudgetR31.Lease)field(field(s,"ownerR31"),"currentMatrix");assertNotSame(old,s.values);assertNotSame(oldLease,current);assertFalse(oldLease.isClosed());assertFalse(current.isClosed());assertTrue(n(memory.snapshot(),"declaredJavaWorkingBytes")>=oldLease.bytes()+current.bytes());s.closeForkOwnerR31();assertFalse("active use keeps current matrix until actual finally",current.isClosed());assertFalse(oldLease.isClosed());java.lang.ref.Reference.reachabilityFence(old);}finally{s.endUseR31();}assertEquals(0,s.values.length);
 }
 static final class BlockUpdate implements TemporalModelR26 {
  final OnlineModelsSU2.Model actual;final CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);boolean blocked;
  BlockUpdate(OnlineModelsSU2.Model m){actual=m;}public int stateWidth(){return actual.stateWidth();}public void predict(float[][] p,float[] st){actual.predict(p,st);}public void update(int[] d){actual.update(d);if(!blocked){blocked=true;entered.countDown();for(;;)try{release.await();break;}catch(InterruptedException ignored){}}}public void resetTemporalContext(){if(actual instanceof TemporalModelR26)((TemporalModelR26)actual).resetTemporalContext();}public void write(DataOutput o)throws IOException{actual.write(o);}public void read(DataInput i)throws IOException{actual.read(i);}
 }
 @Test public void closeAndCancelledFutureCannotReleaseModelOrMatrixBeforeBodyExits()throws Exception{
  Probe probe=new Probe();MemoryBudgetR31 memory=new MemoryBudgetR31(probe,new MemoryBudgetR31.Config());SharedFeatureStoreR31 store=new SharedFeatureStoreR31(memory,1000000);FeatureCacheR27 c=new FeatureCacheR27(ReplayDatasetR27.synthetic(40,3213,null),8,memory,store);FeatureCacheR27.FamilyStream s=new FeatureCacheR27.FamilyStream(12,memory);BlockUpdate wrapper=new BlockUpdate(s.model);Field m=s.getClass().getDeclaredField("model");m.setAccessible(true);m.set(s,wrapper);@SuppressWarnings("unchecked")Map<Integer,FeatureCacheR27.FamilyStream> map=(Map<Integer,FeatureCacheR27.FamilyStream>)field(c,"streams");map.put(12,s);MemoryBudgetR31.Lease model=(MemoryBudgetR31.Lease)field(field(s,"ownerR31"),"model");ExecutorService worker=Executors.newSingleThreadExecutor();CountDownLatch exited=new CountDownLatch(1);Future<?> future=worker.submit(()->{try{c.family(1,12);}finally{exited.countDown();}});
  try{assertTrue(wrapper.entered.await(2,TimeUnit.SECONDS));future.cancel(true);c.close();assertEquals(1,exited.getCount());assertFalse(model.isClosed());assertTrue(n(memory.snapshot(),"activeLeaseCount")>0);}finally{wrapper.release.countDown();worker.shutdown();assertTrue(worker.awaitTermination(3,TimeUnit.SECONDS));c.close();store.close();}assertEquals(0,exited.getCount());assertTrue(model.isClosed());
 }
 @Test public void historyCannotSpendRealtimeReserveAndExplicitLiveContextDoesNotLeak()throws Exception{
  Probe probe=new Probe();probe.max=10000000;probe.used=6200000;MemoryBudgetR31 memory=new MemoryBudgetR31(probe,new MemoryBudgetR31.Config());SharedFeatureStoreR31 store=new SharedFeatureStoreR31(memory,1000000);try(FeatureCacheR27 c=new FeatureCacheR27(ReplayDatasetR27.synthetic(12,3214,null),8,memory,store)){
   try{c.family(1,12);fail();}catch(MemoryBudgetR31.CapacityWait expected){assertEquals(MemoryBudgetR31.WaitReason.DECLARED_CAPACITY,expected.reason);}double[] target=new double[120];c.familyIntoR31(1,12,target,true);assertNull(((ThreadLocal<?>)fieldStatic("CRITICAL_ALLOCATION_R31")).get());Object owner=field(stream(c,12),"ownerR31");for(String name:new String[]{"model","currentMatrix","checkpoint"})assertEquals(name,MemoryBudgetR31.Kind.REALTIME,((MemoryBudgetR31.Lease)field(owner,name)).kind);
   try{c.family(1,8);fail("history cannot inherit completed live scope");}catch(MemoryBudgetR31.CapacityWait expected){assertEquals(MemoryBudgetR31.WaitReason.DECLARED_CAPACITY,expected.reason);}try{c.familyIntoR31(1,8,new double[1],true);fail();}catch(IllegalArgumentException expected){assertEquals("R31_FAMILY_OUTPUT_LENGTH",expected.getMessage());}assertNull(((ThreadLocal<?>)fieldStatic("CRITICAL_ALLOCATION_R31")).get());
  }finally{store.close();}
 }
 static Object fieldStatic(String name)throws Exception{Field f=FeatureCacheR27.class.getDeclaredField(name);f.setAccessible(true);return f.get(null);}
 @Test public void reusableRowWriterPreservesTheExactDataOutputPrimitiveAndModifiedUtfContract()throws Exception{
  Class<?> type=Class.forName("com.ethk3.novaonepro.strategyv2.FeatureCacheR27$FamilyStream$RowOutputR31");Constructor<?> constructor=type.getDeclaredConstructor();constructor.setAccessible(true);Object writer=constructor.newInstance();Method reset=type.getDeclaredMethod("reset",byte[].class);reset.setAccessible(true);byte[] actual=new byte[4096];reset.invoke(writer,(Object)actual);ByteArrayOutputStream expected=new ByteArrayOutputStream();DataOutputStream reference=new DataOutputStream(expected);writeContract((DataOutput)writer);writeContract(reference);assertArrayEquals(expected.toByteArray(),Arrays.copyOf(actual,expected.size()));Arrays.fill(actual,(byte)77);reset.invoke(writer,(Object)actual);writeContract((DataOutput)writer);assertArrayEquals(expected.toByteArray(),Arrays.copyOf(actual,expected.size()));
 }
 static void writeContract(DataOutput out)throws Exception{out.writeBoolean(true);out.writeBoolean(false);out.writeByte(256);out.writeShort(-1);out.writeChar(65535);for(int value:new int[]{Integer.MIN_VALUE,0,Integer.MAX_VALUE})out.writeInt(value);for(long value:new long[]{Long.MIN_VALUE,0,Long.MAX_VALUE})out.writeLong(value);for(float value:new float[]{-0f,0f,Float.NaN,Float.NEGATIVE_INFINITY,Float.MAX_VALUE})out.writeFloat(value);for(double value:new double[]{-0d,0d,Double.NaN,Double.POSITIVE_INFINITY,Double.MIN_VALUE,Double.MAX_VALUE})out.writeDouble(value);out.writeUTF("A\u0000\u007f\u0080\u07ff\u0800\uffff\ud83d\ude80");out.writeChars("原始中文");out.writeBytes("AZ\u00ff");out.write(new byte[]{0,-1,42});out.write(new byte[]{1,2,3,4},1,2);}
}
