package android.content;

import java.util.*;

/** Host adapter only. Pass values through to real SQLite bind parameters. */
public final class ContentValues {
    private final Map<String,Object> values=new LinkedHashMap<>();
    public void put(String k,String v){values.put(k,v);}
    public void put(String k,Long v){values.put(k,v);}
    public void put(String k,Integer v){values.put(k,v);}
    public void put(String k,Double v){values.put(k,v);}
    public void put(String k,byte[] v){values.put(k,v);}
    public void putNull(String k){values.put(k,null);}
    public Set<Map.Entry<String,Object>> valueSet(){return Collections.unmodifiableMap(values).entrySet();}
}
