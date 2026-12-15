package com.ethk3.novaonepro;

import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/** GD2. A short optional wait ahead of the ordinary single flight. No deadline,
 * consumer selection, evidence or decision is created by this scheduler. */
final class SelectionWindowR24 {
    static final long FIVE=5000, PERIOD=60000, MAX_SKEW=1000;
    static final class Key {
        final String game,base,target,hash;
        final long generation;
        Key(String game,String base,String target,long generation,String hash){
            this.game=game; this.base=base; this.target=target; this.generation=generation; this.hash=hash;
        }
        @Override public boolean equals(Object o) {
            if(!(o instanceof Key))return false;
            Key b=(Key)o;
            return generation==b.generation && Objects.equals(game,b.game)&&Objects.equals(base,b.base)
                    &&Objects.equals(target,b.target)&&Objects.equals(hash,b.hash);
        }
        @Override public int hashCode(){return Objects.hash(game,base,target,generation,hash);}
    }
    /** Eight distinct recent commits within this instance. Include queuing, claim,
     * actual inference, commit return and readback. An overrun invalidates the window.
     * Reserve twice the slowest measured interval and never less than the original
     * one-shot recovery reserve. No estimate is carried across restart. */
    static final class Budget {
        private final long[] observed=new long[8];
        private int next;
        private long lastOrdinal;
        synchronized void observe(long ordinal,long elapsed,boolean verified) {
            if(ordinal<=0||!verified||elapsed<=0||elapsed>FIVE){
                Arrays.fill(observed,0);next=0;lastOrdinal=0;return;
            }
            if(ordinal<=lastOrdinal)return;
            if(lastOrdinal>0&&ordinal!=lastOrdinal+1){Arrays.fill(observed,0);next=0;}
            observed[next]=elapsed;next=(next+1)%observed.length;lastOrdinal=ordinal;
        }
        synchronized long reserve(long target) {
            if(lastOrdinal<=0||target!=lastOrdinal+1)return 0;
            long peak=0;
            for(long n:observed){if(n<=0)return 0;peak=Math.max(peak,n);}
            return Math.max(1250,2*peak);
        }
    }
    static final class Anchor {
        final String base,boot;
        final long open,wall,mono;
        Anchor(String base,String boot,long open,long wall,long mono){
            this.base=base; this.boot=boot; this.open=open; this.wall=wall; this.mono=mono;
        }
        long limit(String base,String boot,long wall,long mono,long deadline,long deadlineMono,long reserve, long margin) {
            if(!this.base.equals(base)||this.boot.isEmpty()||!this.boot.equals(boot)||open<=0||this.wall<open
                    ||this.mono<=0||wall<this.wall||mono<this.mono||deadline-open!=PERIOD||deadlineMono<=mono
                    ||reserve<=0||reserve>=FIVE||margin<0||margin>=PERIOD||wall>=deadline
                    ||Math.abs((wall-this.wall)-(mono-this.mono))>MAX_SKEW
                    ||Math.abs((deadline-wall)-(deadlineMono-mono))>MAX_SKEW)return 0;
            // Convert once using the *first* committed draw, never a retry's requestAt.
            long remaining=Math.min(FIVE,PERIOD-margin);
            long byAnchor=this.mono+(open-this.wall)+remaining;
            long byDeadline=Math.min(deadlineMono-PERIOD,mono+(open-wall))+remaining;
            long cutoff=Math.min(byAnchor,byDeadline)-reserve;
            return cutoff>mono?cutoff:0;
        }
    }
    static final class Race {
        final Key key;
        final long until;
        final AtomicBoolean done=new AtomicBoolean();
        Race(Key key,long until){this.key=key;this.until=until;}
        boolean win(boolean ready,long now){
            if(now<=0 || (ready ? now>=until : now<until))return false;
            return done.compareAndSet(false,true);
        }
        boolean stop(){return done.compareAndSet(false,true);}
    }
    private SelectionWindowR24(){}
}
