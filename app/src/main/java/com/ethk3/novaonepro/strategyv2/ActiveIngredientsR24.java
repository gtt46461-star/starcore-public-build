package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/** Per-runtime research inputs. The active database pointer alone isn't
 * enough: a new dataset may begin with the previous generation number.
 * Never apply an earlier slice's component weights to its successor.
 */
final class ActiveIngredientsR24 {
    private String dataset="",run="",builtOn="";
    private int generation=-1;
    private List<Node> compounds=Collections.emptyList(),subtrees=Collections.emptyList();
    synchronized boolean built(String owner,int index){
        return generation==index&&builtOn.equals(owner);
    }
    synchronized void completed(String owner,int index){
        builtOn=owner;generation=index;
    }
    synchronized int generation(){return generation;}
    private void bind(String owner){
        if(dataset.equals(owner))return;
        dataset=owner;run="";generation=-1;builtOn="";
        subtrees=Collections.emptyList();compounds=Collections.emptyList();
    }
    synchronized void publish(String owner,String key,List<Node> nodes){
        bind(owner);
        if(!key.equals(run)||key.isEmpty()){generation=-1;builtOn="";}
        run=key;compounds=new ArrayList<>(nodes);
    }
    synchronized void append(String owner,Node node){
        bind(owner);
        var copy=new ArrayList<>(subtrees);
        copy.remove(node);copy.add(node);
        // The previous derived working set is independent of the live
        // publication. Eviction never modifies durable source records.
        while(copy.size()>32)copy.remove(0);
        subtrees=copy;
    }
    synchronized List<Node> forDataset(String owner){
        if(!owner.equals(dataset))return Collections.emptyList();
        var result=new LinkedHashSet<Node>(compounds);result.addAll(subtrees);
        return Collections.unmodifiableList(new ArrayList<>(result));
    }
    static String pointer(SQLiteDatabase db,String kind,String dataset){
        String sql="SELECT r.run_id FROM r31_atom_result_active a JOIN r31_atom_result_run r "+
                "ON r.run_id=a.run_id AND r.kind=a.kind WHERE a.kind=? AND r.state='PUBLISHED' "+
                "AND r.dataset_hash=? AND r.operator_version=?";
        try(var c=db.rawQuery(sql,new String[]{kind,dataset,AtomPublicationStoreR31.OPERATOR})){
            return c.moveToFirst()?c.getString(0):"";
        }
    }
    static void unchanged(SQLiteDatabase db,String kind,String key,String dataset){
        if(!key.equals(pointer(db,kind,dataset)))throw AtomPublicationStoreR31.dependency("INGREDIENT_RUN_CHANGED");
    }
}
