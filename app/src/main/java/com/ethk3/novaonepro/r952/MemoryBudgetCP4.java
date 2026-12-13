package com.ethk3.novaonepro.r952;
import java.util.*;
/** Conservative bytes include object/array overhead; reserve before allocation, evict only unpinned immutable values. */
public final class MemoryBudgetCP4 {
 public final long limit;private long used,peak;
 public MemoryBudgetCP4(long limit){if(limit<0)throw new IllegalArgumentException("MEMORY_LIMIT");this.limit=limit;}
 // Optional SCDEV pages share the existing hard limit. An active caller
 // holds its ordinary parser or graph reservation; unreferenced entries
 // are the first thing discarded when mandatory work needs the bytes.
 private static final class Reusable {
  final Object value;final long bytes;
  Reusable(Object value,long bytes){this.value=value;this.bytes=bytes;}
 }
 private final LinkedHashMap<String,Reusable> reusable=new LinkedHashMap<>(16,.75f,true);
 private long retained,hits,misses,evictions;
 private void evictReusable(long target){
  if(retained<=target)return;
  Iterator<Reusable> it=reusable.values().iterator();
  while(retained>target&&it.hasNext()){
   Reusable r=it.next();it.remove();retained-=r.bytes;used-=r.bytes;evictions++;
  }
 }
 synchronized <T> T lookupR24(String key,Class<T> type){
  Reusable r=reusable.get(key);
  if(r==null){misses++;return null;}
  hits++;return type.cast(r.value);
 }
 // Group plain historical scalars in fixed-size slots. Recomputing a
 // missing slot is charged as a miss even if its neighbors are available.
 static final int BLOCK_ROWS_R24=64;
 private static final class AtomBlock {
  final AtomEvaluatorCP4.Result[] values=new AtomEvaluatorCP4.Result[BLOCK_ROWS_R24];
 }
 synchronized AtomEvaluatorCP4.Result atomR24(String key,int slot){
  Reusable found=reusable.get(key);
  AtomEvaluatorCP4.Result item=found==null?null:((AtomBlock)found.value).values[slot];
  if(item==null)misses++;else hits++;
  return item;
 }
 synchronized void retainAtomR24(String key,int slot,AtomEvaluatorCP4.Result result){
  Reusable found=reusable.get(key);
  AtomBlock block;
  if(found==null){
   block=new AtomBlock();
   if(!rememberR24(key,block,768+112L*BLOCK_ROWS_R24))return;
  }else block=(AtomBlock)found.value;
  AtomEvaluatorCP4.Result old=block.values[slot];
  if(old==null)block.values[slot]=result;
  else if(old.present!=result.present||Double.doubleToLongBits(old.value)!=Double.doubleToLongBits(result.value)
          ||!Objects.equals(old.reason,result.reason))throw new IllegalStateException("R24_ATOM_REPLAY_DRIFT");
 }
 synchronized boolean replaceMatrixWorkR24(String key,Object next,long bytes){
  if(!key.startsWith("R24_PREFIX_PROGRESS/"))throw new IllegalArgumentException("MATRIX_PREFIX_WORK_KEY");
  Reusable previous=reusable.remove(key);
  if(previous!=null){used-=previous.bytes;retained-=previous.bytes;}
  return next==null||rememberR24(key,next,bytes);
 }
 synchronized boolean rememberR24(String key,Object item,long bytes){
  long ceiling=Math.min(2L<<20,limit/4);
  if(bytes<128||bytes>ceiling||bytes>limit-(used-retained))return false;
  if(reusable.containsKey(key))return true;
  evictReusable(Math.min(ceiling-bytes,limit-(used-retained)-bytes));
  reusable.put(key,new Reusable(item,bytes));used+=bytes;peak=Math.max(peak,used);retained+=bytes;return true;
 }
 /** A single client-owned slot. Charge it like any other evictable
  * parse. A successful lookup never exempts an active reader from
  * reserving its own live bytes. No client can name another's slot. */
 public static final class ParseSlotR24<T> {
  private final String key="SC_PARSE_SLOT|"+UUID.randomUUID().toString();
  private final Class<T> type;
  public ParseSlotR24(Class<T> type){this.type=Objects.requireNonNull(type);}
  public T get(MemoryBudgetCP4 budget){return budget.lookupR24(key,type);}
  public boolean offer(MemoryBudgetCP4 budget,T value,long bytes){
   Objects.requireNonNull(type.cast(value));
   synchronized(budget){
    Reusable prior=budget.reusable.remove(key);
    if(prior!=null){budget.used-=prior.bytes;budget.retained-=prior.bytes;}
    return budget.rememberR24(key,value,bytes);
   }
  }
 }
 public synchronized void trimReusableR24(){evictReusable(0);}
 public synchronized long[] reuseR24(){return new long[]{retained,reusable.size(),hits,misses,evictions};}
 public synchronized boolean reserve(long bytes){
  if(bytes<0||bytes>limit-(used-retained))return false;
  if(bytes>limit-used)evictReusable(limit-(used-retained)-bytes);
  used+=bytes;peak=Math.max(peak,used);return true;
 }
 public synchronized void release(long bytes){if(bytes<0||bytes>used-retained)throw new IllegalStateException("MEMORY_ACCOUNTING");used-=bytes;}
 public synchronized long peakReservedR24(){return peak;}
 public synchronized long used(){return used;}
 /** Reserve before allocation; the returned token owns exactly one release. */
 public Lease acquire(long bytes){if(bytes<0)throw new IllegalArgumentException("MEMORY_RESERVATION");if(!reserve(bytes))throw new IllegalStateException("ALGORITHM_MEMORY_BUDGET");return new Lease(this,bytes);}
 public static final class Lease implements AutoCloseable {
  private MemoryBudgetCP4 owner;public final long bytes;
  private Lease(MemoryBudgetCP4 owner,long bytes){this.owner=owner;this.bytes=bytes;}
  public synchronized void close(){if(owner!=null){owner.release(bytes);owner=null;}}
 }

 public static long algorithmTotal(long maxMemory){return Math.min(16L<<20,maxMemory/16);}
 public static final class Cache<K,V> {
  private static final class Entry<V>{final V value;final long bytes;int pins;Entry(V v,long b){value=v;bytes=b;}}
  private final MemoryBudgetCP4 budget;private final LinkedHashMap<K,Entry<V>> entries=new LinkedHashMap<>(16,.75f,true);
  public Cache(MemoryBudgetCP4 budget){this.budget=budget;}
  public synchronized V pin(K key){Entry<V>e=entries.get(key);if(e==null)return null;e.pins++;return e.value;}
  public synchronized void unpin(K key){Entry<V>e=entries.get(key);if(e==null||e.pins<1)throw new IllegalStateException("CACHE_PIN");e.pins--;}
  public synchronized boolean put(K key,V value,long bytes){if(entries.containsKey(key))throw new IllegalArgumentException("IMMUTABLE_CACHE_KEY_REUSE");if(bytes<64||bytes>budget.limit)return false;
   if(!budget.reserve(bytes)){trimTo(Math.max(0,budget.limit-bytes));if(!budget.reserve(bytes))return false;}
   entries.put(key,new Entry<>(value,bytes));return true;}
  public synchronized long trimTo(long target){Iterator<Map.Entry<K,Entry<V>>>it=entries.entrySet().iterator();while(budget.used()>target&&it.hasNext()){Entry<V>e=it.next().getValue();if(e.pins==0){it.remove();budget.release(e.bytes);}}return budget.used();}
  public synchronized int size(){return entries.size();}
 }
}
