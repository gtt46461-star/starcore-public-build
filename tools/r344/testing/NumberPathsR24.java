package com.ethk3.novaonepro;

import java.lang.reflect.*;
import java.util.*;

/** Compile in two separate JVMs with either pinned NumberBehaviorEngine and the same SHA helper.
 * Every public result field including leaf doubles is compared. Timings are descriptive only. */
public final class NumberPathsR24 {
    private static void add(StringBuilder b,Object x) throws Exception{
        if(x==null){b.append("null;");return;}
        Class<?> type=x.getClass();
        if(x instanceof Double){b.append('d').append(Long.toHexString(Double.doubleToRawLongBits((Double)x))).append(';');return;}
        if(x instanceof String||x instanceof Number||x instanceof Boolean||type.isEnum()){
            String s=x.toString();
            b.append(type.getSimpleName()).append(s.length()).append(':').append(s);
        }else if(type.isArray()){
            b.append('[');for(int i=0;i<Array.getLength(x);i++)add(b,Array.get(x,i));b.append(']');
        }else if(x instanceof Iterable){
            b.append('(');for(Object v:(Iterable<?>)x)add(b,v);b.append(')');
        }else{
            Field[] fields=type.getFields();
            Arrays.sort(fields,Comparator.comparing(Field::getName));
            int n=0;b.append(type.getName()).append('{');
            for(Field f:fields)if(!Modifier.isStatic(f.getModifiers())){
                b.append(f.getName()).append('=');add(b,f.get(x));n++;
            }
            if(n==0)throw new IllegalArgumentException(type.getName());
            b.append('}');
        }
    }

    private static List<NumberBehaviorEngine.DrawRecord> sample(int n,int trial){
        Random r=new Random(0xD12A1234L+trial);
        ArrayList<NumberBehaviorEngine.DrawRecord> rows=new ArrayList<>();
        List<Integer> numbers=new ArrayList<>();
        for(int j=1;j<=10;j++)numbers.add(j);
        for(int i=1;i<=n;i++){
            Collections.shuffle(numbers,r);
            StringBuilder text=new StringBuilder();
            for(int v:numbers)text.append(i%2==0?" | ":",").append(v<10?"0":"").append(v);
            rows.add(new NumberBehaviorEngine.DrawRecord("20261122"+String.format(Locale.ROOT,"%04d",i),
                    text.toString(),1000L+60000L*i));
        }
        if(trial%2==1){
            rows.add(null);rows.add(new NumberBehaviorEngine.DrawRecord("bad","0,99",1));
            Collections.shuffle(rows,r);
        }
        return rows;
    }

    public static void main(String[] args)throws Exception{
        Locale.setDefault(Locale.ROOT);
        NumberBehaviorEngine engine=new NumberBehaviorEngine();
        for(int n:new int[]{0,1,16,63,64,65,96,239,240,241,480,960}){
            for(int t=0;t<3;t++){
                List<NumberBehaviorEngine.DrawRecord> rows=sample(n,t);
                long start=System.nanoTime();
                var result=engine.analyze(rows,"");
                long ns=System.nanoTime()-start;
                if(result.drawCount!=n)throw new AssertionError("ROWS");
                StringBuilder b=new StringBuilder();
                add(b,result);
                System.out.println(n+" "+t+" "+V51ChecksumEngine.sha256(b.toString())+" "+ns);
            }
        }
    }
}
