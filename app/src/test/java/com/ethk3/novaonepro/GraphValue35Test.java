package com.ethk3.novaonepro;

import static com.ethk3.novaonepro.TypedAtomMoleculeGraphR930.*;
import static org.junit.Assert.*;

import com.ethk3.novaonepro.r952.TypedOperationsCP4;
import java.util.*;
import java.util.concurrent.*;
import org.junit.Test;

public final class GraphValue35Test {
    private static NodeSpec make(String name,Operator op,String... parents){
        var ids=new ArrayList<String>();
        for(String s:parents)ids.add(NEW_NAMESPACE+":"+s);
        return new NodeSpec(NEW_NAMESPACE,name,"portfolio"+name,op==null?NodeKind.ATOM:NodeKind.MOLECULE,
                ValueType.SCORE_VECTOR10,new Shape(1,10),Stage.FROZEN_PREDRAW,"mass",1,24,MissingPolicy.REJECT,
                "FIXTURE","FREEZE",0L,ids,op,null,false,"AST3_R35");
    }

    @Test public void typedBranchMatchesPrechangeBytesUnderSimultaneousQueries() throws Exception{
        var nodes=new ArrayList<NodeSpec>();nodes.add(make("x",null));nodes.add(make("u0",null));
        for(int i=1;i<=32;i++)nodes.add(make("u"+i,i%2==0?Operator.MEAN:Operator.MULTIPLY,"x","u"+(i-1)));
        var g=new Graph("FIXTURE","BEFORE","1",nodes);
        var storage=new LinkedHashMap<String,Value>();
        double[] x={.3,.1,.05,.4,.012,.009,.1,.07,.08,.007};
        for(int i=0;i<2;i++){
            storage.put(nodes.get(i).qualifiedId(),Value.present(x,"202612260100",1234L,0,sha256("test"+i)));
            x[i]/=2.;
        }
        var input=new FrozenInputs("202612260101",1240L,sha256("frozen"),storage);
        storage.clear();
        var pool=Executors.newFixedThreadPool(2);
        try {
            List<Future<Evaluation>> pending=new ArrayList<>();
            for(int i=0;i<16;i++)pending.add(pool.submit(()->evaluate(g,input)));
            for(var task:pending){
                var result=task.get(15,TimeUnit.SECONDS);
                assertEquals("693dd29b6af41c15939293c95fa975774efc2b6d0e7bf752bcb7bf90995ffa8b",result.evaluationHash);
                assertEquals(new ArrayList<>(g.byQualifiedId.keySet()),new ArrayList<>(result.values.keySet()));
                assertThrows(UnsupportedOperationException.class,()->result.values.clear());
                var v=result.require(nodes.get(0).qualifiedId());
                v.valuesCopy()[0]=.77;v.maskCopy()[0]=false;
                assertEquals(.3,v.get(0),0.);assertTrue(v.present(0));
                var a=v.valuesCopy();var b=result.require(NEW_NAMESPACE+":u0").valuesCopy();
                for(int i=1;i<=32;i++){
                    var out=result.require(NEW_NAMESPACE+":u"+i);
                    for(int k=0;k<10;k++){
                        b[k]=i%2==0?(a[k]+b[k])/2.:a[k]*b[k];
                        assertEquals(Double.doubleToLongBits(b[k]),Double.doubleToLongBits(out.get(k)));
                    }
                    assertEquals("202612260100",out.maxSourceIssue);assertEquals(1234L,out.availableAtMs);
                }
            }
        } finally {pool.shutdownNow();}
    }

    @Test public void missingValuesAndEveryBinaryExponentKeepTheOriginalCanonicalEncoding(){
        var rng=new Random(754);
        double[] x=new double[4096];boolean[] mask=new boolean[x.length];
        for(int i=0;i<x.length;i++){
            long bits=(long)(i/2)<<52|((long)i<<63)|(rng.nextLong()&0xfffffffffffffL);
            x[i]=Double.longBitsToDouble(bits);
            mask[i]=Double.isFinite(x[i])&&i%7!=0;
        }
        x[0]=+0.;x[1]=-0.;x[2]=Double.MIN_VALUE;x[3]=Double.MAX_VALUE;
        String source=sha256("source");
        var v=new Value(x,mask,"047",11,712,source);
        var expected=new StringBuilder("R958_VALUE2|047|11|").append(source);
        for(int i=0;i<x.length;i++)expected.append('|').append(mask[i]?1:0).append(':')
                .append(Long.toHexString(Double.doubleToLongBits(x[i])));
        assertEquals(expected.toString(),v.canonicalWithoutHash());
        assertEquals(sha256(expected.toString()),v.valueHash);
        mask[4095]=true;
        assertThrows(IllegalArgumentException.class,()->new Value(x,mask,"047",11,712,source));
        assertEquals(sha256(expected.toString()),v.valueHash);
    }

    @Test public void canonicalPrefixMatchesIndependentUtf8AfterTheLargestNode() throws Exception {
        var rng=new Random(10835);
        var digest=java.security.MessageDigest.getInstance("SHA-256");
        var source=sha256("canonical");
        for(String issue:new String[]{"9".repeat(64),"0","","跨期🤖","abc\ud800x","1".repeat(65)}) {
            for(int width:new int[]{32,1,31,3,33,2,10}) {
                double[] x=new double[width];
                boolean[] mask=new boolean[width];
                for(int i=0;i<width;i++) {
                    x[i]=width==32 ? -Double.MAX_VALUE : Double.longBitsToDouble(rng.nextLong());
                    mask[i]=Double.isFinite(x[i])&&i%3!=0;
                }
                var value=new Value(x,mask,issue,width==32?Long.MAX_VALUE:0L,1,source.toUpperCase(Locale.US));
                byte[] text=value.canonicalWithoutHash().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                byte[] hash=digest.digest(text);
                StringBuilder expected=new StringBuilder(64);
                for(byte b:hash)expected.append(Integer.toHexString(256+(b&255)).substring(1));
                assertEquals(expected.toString(),value.valueHash);
            }
        }
        byte[] buffer={97,98,99,4};
        assertEquals(sha256("abc"),V51ChecksumEngine.sha256Prefix35(buffer,3));
        assertEquals(sha256(""),V51ChecksumEngine.sha256Prefix35(buffer,0));
        assertEquals(sha256(""),V51ChecksumEngine.sha256(null));
        assertThrows(IllegalStateException.class,()->sha256(null));
        assertThrows(IllegalArgumentException.class,()->V51ChecksumEngine.sha256Prefix35(null,0));
        assertThrows(IllegalArgumentException.class,()->V51ChecksumEngine.sha256Prefix35(buffer,-1));
        assertThrows(IllegalArgumentException.class,()->V51ChecksumEngine.sha256Prefix35(buffer,5));
        assertEquals(sha256("a"),V51ChecksumEngine.sha256Prefix35(buffer,1));
    }

    @Test public void typedAliasingAndMaskedDivisionsStayIsolated(){
        double[] data={2.,4.};boolean[] mask={true,true};
        var x=new TypedOperationsCP4.Value(data,mask);
        data[0]=0;mask[1]=false;
        var b=new TypedOperationsCP4.Value(data,mask);
        var zero=new double[0];
        var y=TypedOperationsCP4.apply("SAFE_DIVIDE",2,new TypedOperationsCP4.Value[]{x,b},zero);
        assertArrayEquals(new boolean[]{false,false},y.present);
        y.x[0]=9;y.present[1]=true;
        assertEquals(2.,x.x[0],0.);assertFalse(b.present[1]);
        var one=new TypedOperationsCP4.Value(new double[]{1},new boolean[]{true});
        var chosen=TypedOperationsCP4.apply("CONDITIONAL",2,new TypedOperationsCP4.Value[]{one,x,b},zero);
        chosen.x[0]=99;chosen.present[1]=false;
        assertEquals(2.,x.x[0],0.);assertTrue(x.present[1]);
        assertThrows(IllegalArgumentException.class,()->TypedOperationsCP4.validateValue("PROBABILITY",x));
        var product=new TypedOperationsCP4.Value(new double[]{Double.MAX_VALUE},new boolean[]{true});
        assertThrows(IllegalArgumentException.class,()->TypedOperationsCP4.apply(
                "SCALAR_MULTIPLY_VECTOR10",10,new TypedOperationsCP4.Value[]{product,
                        new TypedOperationsCP4.Value(new double[]{2,1,1,1,1,1,1,1,1,1},
                                new boolean[]{true,true,true,true,true,true,true,true,true,true})},zero));
    }

    @Test public void eachInputMustPrecedeBothTheTargetIssueAndTheFreeze(){
        var x=make("x",null);
        var g=new Graph("FIXTURE","BEFORE","1",List.of(x));
        var id=x.qualifiedId();String s=sha256("test");
        for(Value bad:new Value[]{Value.present(new double[10],"0102",42,1,s),
                Value.present(new double[10],"0101",43,1,s),Value.present(new double[9],"0101",41,1,s)}){
            var f=new FrozenInputs("102",42,s,Map.of(id,bad));
            assertThrows(IllegalArgumentException.class,()->evaluate(g,f));
        }
        var missing=new FrozenInputs("102",42,s,Map.of(id,Value.missing(10,"101",41,1,s)));
        assertThrows(IllegalStateException.class,()->evaluate(g,missing));
        var valid=new FrozenInputs("102",42,s,Map.of(id,Value.present(new double[10],"101",42,1,s)));
        assertEquals(10,evaluate(g,valid).require(id).presentCount());
    }
}
