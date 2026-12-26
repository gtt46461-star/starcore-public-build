package com.ethk3.novaonepro.research.slowstage;

import java.io.*;
import java.nio.channels.FileLock;
import java.util.*;
import java.util.zip.CRC32;

/** Java 7 reference. One private journal and one writer. No Android trading API. */
public final class StageClock implements Closeable {
    public enum Lane { EARLY, BACKGROUND }
    public static final String MODE="SHADOW_ONLY";
    private static final int MAGIC=0x53544331, MAX=32768;
    private final RandomAccessFile file;
    private final Map<String,String> events=new HashMap<String,String>();
    private final Map<String,Long> firstSeen=new HashMap<String,Long>();
    private final Map<String,Long> water=new HashMap<String,Long>();
    private boolean failed=false;
    private static void require(boolean b,String reason) {
        if(!b) throw new IllegalArgumentException(reason);
    }
    private static String token(String s) {
        require(s!=null && s.matches("[a-zA-Z0-9_.:-]{1,128}"),"token");
        return s;
    }
    // Research calendar, day serial 0001..1440. Supply a verified game calendar in production.
    public static long due(String issue) {
        require(issue!=null && issue.matches("[2][0-9]{11}"),"issue");
        int n=Integer.parseInt(issue.substring(8));
        require(n>=1 && n<=1440,"serial");
        GregorianCalendar c=new GregorianCalendar(TimeZone.getTimeZone("UTC"),Locale.US);
        c.setLenient(false); c.clear();
        c.set(Integer.parseInt(issue.substring(0,4)),Integer.parseInt(issue.substring(4,6))-1,
              Integer.parseInt(issue.substring(6,8)));
        return c.getTimeInMillis()+n*60000L+3000L;
    }
    public static long deadline(String i,Lane l) {
        require(l!=null,"lane");
        return due(i)-(l==Lane.EARLY?55000L:5000L);
    }
    public static long cutoff(String i,Lane l) {
        return deadline(i,l)-(l==Lane.EARLY?1000L:0L);
    }
    public StageClock(File path) throws IOException {
        file=new RandomAccessFile(path,"rw");
        try {
            FileLock lock=file.getChannel().tryLock();
            if(lock==null)throw new IOException("journal busy");
            recover();
        } catch(IOException e){file.close();throw e;}
          catch(RuntimeException e){file.close();throw e;}
    }
    private static int crc(byte[] b){CRC32 c=new CRC32(); c.update(b);return (int)c.getValue();}
    // Only an incomplete final record may be dropped. A complete bad record blocks opening.
    private void recover() throws IOException {
        long end=file.length(),p=0;
        while(p<end) {
            if(end-p<12)break;
            int marker=file.readInt(),size=file.readInt(),check=file.readInt();
            if(marker!=MAGIC||size<1||size>MAX||check!=~size)throw new IOException("bad header");
            if(end-p<16+size)break;
            byte[] b=new byte[size];file.readFully(b);
            if(file.readInt()!=crc(b))throw new IOException("bad record");
            if(!step(new String(b,"UTF-8"),true))throw new IOException("duplicate journal record");
            p=file.getFilePointer();
        }
        if(p!=end){file.setLength(p);file.getFD().sync();}
        file.seek(p);
    }
    private static String key(String g,String i,String type) {return token(g)+"/"+i+"/"+type;}
    private long clock(String game){Long t=water.get(game);return t==null?0:t;}
    private static long n(String s){return Long.parseLong(s);}
    private static void numbers(String body,boolean ticket) {
        require(body!=null,"null vector");
        if(ticket&&"PASS".equals(body))return;
        String[] x=body.split("-",-1);
        require(x.length==(ticket?4:10),"length");
        boolean[] used=new boolean[11];
        for(int j=0;j<x.length;j++){
            int a=Integer.parseInt(x[j]);
            require(a>=1&&a<=10&&Integer.toString(a).equals(x[j])&&!used[a],"invalid number");
            if(!ticket||j!=0)used[a]=true;
            if(ticket&&j>=2)require(a>Integer.parseInt(x[j-1]),"ticket order");
        }
    }
    private static String format(String g,String i,String type,long at,String body){
        token(g);due(i);
        return g+"|"+i+"|"+type+"|"+at+"|"+body;
    }
    private static String payload(String line){return line.substring(line.lastIndexOf('|')+1);}
    // One sample per target. A successful early frame takes precedence, even if PASS.
    private Lane sampleLane(String g,String i){
        String early=events.get(key(g,i,"END_EARLY"));
        if(early!=null&&!"MISSED".equals(payload(early)))return Lane.EARLY;
        String bg=events.get(key(g,i,"END_BACKGROUND"));
        return early!=null&&bg!=null&&!"MISSED".equals(payload(bg))?Lane.BACKGROUND:null;
    }
    private synchronized boolean step(String line,boolean replay) throws IOException {
        if(failed)throw new IOException("reopen journal");
        String[] z=line.split("\\|",-1);require(z.length==5,"schema");
        String g=z[0],i=z[1],op=z[2],body=z[4],id=key(g,i,op);
        long now=n(z[3]),target=due(i);
        String prior=events.get(id);
        if(prior!=null) {
            require(prior.equals(line),"conflict"); return false;
        }
        require(now>=clock(g),"backdated");
        boolean consume=false;
        String visibleKey=null;long visibleAt=0;
        if("PLAN".equals(op)){
            require(now<=target-56000L && "v1".equals(body),"plan too late");
        } else {
            require(events.containsKey(key(g,i,"PLAN")),"unregistered");
            if("RECEIPT".equals(op)){
                String[] a=body.split(",",-1);require(a.length==2,"receipt");
                visibleKey=g+"/"+target;visibleAt=n(a[0]);
                require(target<=n(a[0])&&n(a[0])<=now,"first seen");numbers(a[1],false);
            } else if("LEARN".equals(op)){
                String label=events.get(key(g,i,"RECEIPT"));
                require(sampleLane(g,i)!=null,"missing training frame");
                require(label!=null&&n(label.split("\\|",-1)[3])<now,"unreleased receipt");
                String[] a=body.split(",",-1);require(a.length==2,"checkpoint");
                require(token(a[0]).equals(version(g))&&!token(a[1]).equals(a[0]),"stale version");
                require(!"seed".equals(a[1])&&!events.containsKey(g+"/prior/"+a[1]),"reused version");
                consume=true;
            } else {
                boolean freeze=op.startsWith("FREEZE_");
                require(freeze||op.startsWith("END_"),"operation");
                Lane l=Lane.valueOf(op.substring(op.indexOf('_')+1));
                if(freeze){
                    require(!events.containsKey(key(g,i,"END_"+l)),"closed");
                    String[] a=body.split(",",-1);require(a.length==7,"frame");
                    long first=n(a[0]),latest=n(a[1]),feedback=n(a[2]),published=n(a[3]);
                    visibleKey=g+"/"+(target-60000L);visibleAt=first;
                    require(target-60000L<=first&&first<=latest,"previous draw");
                    require(feedback>=0&&published>=feedback,"publication");
                    long bound=Math.max(latest,published);
                    require(bound<=now&&bound<cutoff(i,l)&&now<=cutoff(i,l),"input late");
                    require(n(a[4])>=12&&n(a[4])<=5000,"depth");
                    token(a[5]);require(token(a[6]).equals(version(g)),"model version");
                    Long v=water.get(g+"/published");
                    require(v==null||v<=published,"checkpoint time");
                    Long latestUsed=water.get(g+"/feedback");
                    require(latestUsed==null||latestUsed<=feedback,"feedback clock");
                } else if("MISSED".equals(body)){
                    require(now>deadline(i,l),"premature timeout");
                } else {
                    require(events.containsKey(key(g,i,"FREEZE_"+l)),"missing freeze");
                    require(now<=deadline(i,l),"completion late");
                    numbers(body,true);
                }
            }
        }
        if(visibleKey!=null){
            Long v=firstSeen.get(visibleKey);
            require(v==null||v.longValue()==visibleAt,"first visibility conflict");
        }
        if(!replay){
            byte[] b=line.getBytes("UTF-8");require(b.length<=MAX,"record too large");
            try{
                file.writeInt(MAGIC);file.writeInt(b.length);file.writeInt(~b.length);
                file.write(b);file.writeInt(crc(b));file.getFD().sync();
            }catch(IOException ex){failed=true;throw ex;}
        }
        if(visibleKey!=null)firstSeen.put(visibleKey,visibleAt);
        events.put(id,line);water.put(g,now);
        if(consume){
            String next=body.split(",")[1];
            events.put(g+"/version",next);events.put(g+"/prior/"+next,i);water.put(g+"/published",now);
            long last=n(events.get(key(g,i,"RECEIPT")).split("\\|",-1)[3]);
            Long max=water.get(g+"/feedback");
            water.put(g+"/feedback",max==null?last:Math.max(last,max));
        }
        return true;
    }
    public synchronized String version(String game){
        String v=events.get(token(game)+"/version");return v==null?"seed":v;
    }
    public boolean plan(String g,String i,long at)throws IOException{
        return step(format(g,i,"PLAN",at,"v1"),false);
    }
    public boolean freeze(String g,String i,Lane lane,long at,long firstSeenPrevious,long latestFrame,
                          long maxFeedback,long published,int depth,String frameId,String modelId)throws IOException{
        return step(format(g,i,"FREEZE_"+lane,at,firstSeenPrevious+","+latestFrame+","+maxFeedback+","+
            published+","+depth+","+token(frameId)+","+token(modelId)),false);
    }
    public boolean finish(String g,String i,Lane lane,long at,String ticket)throws IOException{
        numbers(ticket,true);
        return step(format(g,i,"END_"+lane,at,ticket),false);
    }
    public boolean miss(String g,String i,Lane lane,long at)throws IOException{
        return step(format(g,i,"END_"+lane,at,"MISSED"),false);
    }
    public boolean receipt(String g,String i,long received,long firstVisible,String result)throws IOException{
        numbers(result,false);
        return step(format(g,i,"RECEIPT",received,firstVisible+","+result),false);
    }
    public boolean consume(String g,String i,long at,String oldVersion,String newVersion)throws IOException{
        return step(format(g,i,"LEARN",at,token(oldVersion)+","+token(newVersion)),false);
    }
    public synchronized String status(String g,String i,Lane lane){
        due(i);require(lane!=null,"lane");
        String s=events.get(key(g,i,"END_"+lane));
        if(s!=null)return payload(s);
        if(events.containsKey(key(g,i,"FREEZE_"+lane)))return "FROZEN";
        return events.containsKey(key(g,i,"PLAN"))?"WAIT":"ABSENT";
    }
    /** Reconstruct an unconsumed background unit. Cold recovery can requery by the planned calendar. */
    public static final class Sample {
        public final Lane lane;
        public final String frameId, frozenVersion, action, result;
        public final long firstVisible, received;
        private Sample(Lane lane,String frame,String end,String label) {
            this.lane=lane;
            String[] f=payload(frame).split(","),p=payload(label).split(",");
            frameId=f[5];frozenVersion=f[6];action=payload(end);result=p[1];
            firstVisible=n(p[0]);received=n(label.split("\\|",-1)[3]);
        }
    }
    public synchronized Sample pending(String g,String i,long before) {
        due(i);Lane l=sampleLane(g,i);String label=events.get(key(g,i,"RECEIPT"));
        if(learned(g,i)||label==null||l==null)return null;
        Sample s=new Sample(l,events.get(key(g,i,"FREEZE_"+l)),events.get(key(g,i,"END_"+l)),label);
        return s.received<before?s:null;
    }
    public synchronized boolean learned(String g,String i){due(i);return events.containsKey(key(g,i,"LEARN"));}
    public synchronized void close() throws IOException{failed=true;file.close();}
}
