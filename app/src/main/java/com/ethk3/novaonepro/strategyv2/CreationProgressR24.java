package com.ethk3.novaonepro.strategyv2;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * An in-process view of work in phase two, when no policy has been
 * submitted yet. A frame contains no model, choices, input rows or
 * outcomes. A reader cannot advance, publish or cancel the worker.
 */
final class CreationProgressR24 {
    private final AtomicReference<Frame> latest=new AtomicReference<>();
    private static final long MAX_AGE=45_000_000_000L;
    private static final class Frame {
        final Object owner;
        final String dataset,stage;
        final long generation,cursor,when;
        final int inspected,produced,joint,train;
        Frame(Session s,String step,long now){
            owner=s.token;dataset=s.dataset;generation=s.generation;cursor=s.cursor;
            stage=step;when=now;inspected=s.seen;produced=s.filled;joint=s.boards;train=s.train;
        }
    }
    final class Session implements AutoCloseable {
        private final Object token=new Object();
        private final long generation,cursor;
        private final String dataset;
        private final int train;
        private int seen,filled,boards;
        private Session(String data,long gen,long clock,int rows,long now){
            dataset=data;generation=gen;cursor=clock;train=rows;
            latest.set(new Frame(this,"准备本轮分析",now));
        }
        void record(String stage,List<PolicySpecR27> births,long now){
            Frame f=latest.get();
            if(f==null||f.owner!=token)return;
            if(births.size()<seen){close();return;}
            for(;seen<births.size();seen++){
                PolicySpecR27 p=births.get(seen);
                if(p!=null){filled++;if(BoardProgramR24.root(p))boards++;}
            }
            latest.compareAndSet(f,new Frame(this,stage,now));
        }
        @Override public void close(){
            Frame f=latest.get();
            if(f!=null&&f.owner==token)latest.compareAndSet(f,null);
        }
    }
    Session start(String data,long gen,long clock,int rows,long now){
        return data==null||data.isEmpty()||gen<0||clock<=0||rows<=0?null:new Session(data,gen,clock,rows,now);
    }
    String describe(String data,long gen,long cursor,long now){
        Frame f=latest.get();
        if(f==null||gen!=f.generation||!f.dataset.equals(data)||cursor!=f.cursor||
                now-f.when<0||now-f.when>MAX_AGE)return "";
        return "本轮进度 · "+f.stage+" · 训练段 "+f.train+" 期\n"
                +"已处理 "+f.inspected+" 项，候选草稿 "+f.produced+" 条，其中十位联选 "+f.joint+" 条\n"
                +"尚未入库，校验后才能计为新公式";
    }
}
