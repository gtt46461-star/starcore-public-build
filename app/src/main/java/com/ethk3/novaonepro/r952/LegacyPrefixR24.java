package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;

/** LP1. Old feature code never receives the caller's mutable or uncut list.
 * A current canonical revision cannot be moved back to an earlier clock.
 * Any missing original leaves the requested suffix incomplete. */
final class LegacyPrefixR24 {
    static final String ROLE="PK10_DEVELOPMENT_DRAW_ONLY_R24";
    static final int WIDTH=121;
    static final class Unavailable extends IllegalArgumentException {
        final String reason;
        Unavailable(String why){super("R24_PREFIX_"+why);reason=getMessage();}
    }
    static void need(boolean ok,String why){if(!ok)throw new Unavailable(why);}
    static boolean sha(String h){return h!=null&&h.matches("[a-f0-9]{64}");}

    static final class Original {
        final String issue,hash,revision;
        final long opened,fetched,seen,confirmed,available;
        final int[] digits;
        final boolean authoritative;
        Original(String issue,long opened,long fetched,long seen,long confirmed,int[] digits,
                 String hash,String revision,boolean authoritative) {
            this.issue=issue;this.opened=opened;this.fetched=fetched;
            this.seen=seen;this.confirmed=confirmed;
            this.digits=digits==null?null:digits.clone();
            this.hash=hash;this.revision=revision;this.authoritative=authoritative;
            available=Math.max(Math.max(fetched,seen),confirmed);
        }
        String identity(){
            return issue+"|"+opened+"|"+fetched+"|"+seen+"|"+confirmed+"|"+hash+"|"+revision;
        }
        void verify(){
            need(authoritative && sha(hash) && sha(revision),"SOURCE_AUTHORITY");
            need(opened>0 && fetched>=opened && seen>=opened && confirmed>=opened,"SOURCE_CLOCK");
            need(digits!=null && digits.length==10,"DIGIT_COUNT");
            int mask=0;
            for(int d:digits) {
                need(d>=1&&d<=10&&(mask&(1<<d))==0,"PERMUTATION");
                mask|=1<<d;
            }
            Models.Draw d=new Models.Draw();
            d.issue=issue;d.numbers=digits.clone();d.openTime=opened;
            need(hash.equals(DrawHashR36.sha256V2(d)),"SOURCE_BYTES");
        }
    }

    final String base,target,source,output;
    final long cutoff,latest;
    final List<Original> rows;
    final double[][] deep=new double[10][10],frequency16=new double[10][10];
    final double entropy;

    LegacyPrefixR24(String game,String role,String base,String target,long cutoff,
                    List<Original> input,int required) {
        need("PK10".equals(game)&&ROLE.equals(role),"ROLE");
        need(TargetIssueResolver.isValid(base)&&TargetIssueResolver.isValid(target)&&
                TargetIssueResolver.sequenceOrdinalSU1(target)==TargetIssueResolver.sequenceOrdinalSU1(base)+1,
                "TARGET_CLOCK");
        need(input!=null && !input.isEmpty() && input.size()<=5000 && required>=1 && required<=WIDTH,
                "INPUT_RANGE");
        this.base=base;this.target=target;this.cutoff=cutoff;
        TreeMap<String,Original> visible=new TreeMap<>();
        for(Original r:input) {
            need(r!=null && TargetIssueResolver.isValid(r.issue),"ISSUE");
            if(r.issue.compareTo(base)>0)continue;
            // Ignore a later correction only if the frozen original is also
            // available. The gap check below cannot silently substitute it.
            if(r.available>=cutoff)continue;
            r.verify();
            Original existing=visible.get(r.issue);
            if(existing!=null)need(existing.identity().equals(r.identity()),"CONFLICT");
            else visible.put(r.issue,r);
        }
        need(!visible.isEmpty() && visible.lastKey().equals(base),"NO_VISIBLE_HEAD");
        while(visible.size()>required)visible.pollFirstEntry();
        need(visible.size()==required,"SOURCE_GAP");
        rows=Collections.unmodifiableList(new ArrayList<>(visible.values()));
        List<DeepFeatureEngine.DrawRecord> read=new ArrayList<>(required);
        long ordinal=TargetIssueResolver.sequenceOrdinalSU1(base)-required+1;
        long last=0,newest=0;
        StringBuilder evidence=new StringBuilder(ROLE).append('|').append(base).append('|').append(target)
                .append('|').append(cutoff).append('|').append(required);
        for(Original row:rows){
            need(row.opened>last && TargetIssueResolver.sequenceOrdinalSU1(row.issue)==ordinal++,"SOURCE_GAP");
            newest=Math.max(newest,row.available);
            last=row.opened;
            evidence.append('\n').append(row.identity());
            StringBuilder code=new StringBuilder();
            for(int digit:row.digits){if(code.length()>0)code.append(',');code.append(digit);}
            read.add(new DeepFeatureEngine.DrawRecord(row.issue,code.toString(),row.opened));
        }
        need(last<cutoff && cutoff<=last+55000L,"PREDRAW_CUTOFF");
        source=sha256(evidence.toString());
        latest=newest;
        DeepFeatureEngine.DeepFeatureSet set=new DeepFeatureEngine().buildFeatureSet(
                Collections.unmodifiableList(read),base);
        need(set.drawCount==required && base.equals(set.baseIssue) &&
                base.equals(read.get(read.size()-1).issue),"LEGACY_SIZE");
        entropy=set.globalEntropy;
        StringBuilder result=new StringBuilder(source).append('|').append(Double.toHexString(entropy));
        int width=Math.min(16,required);
        for(int p=0;p<10;p++) {
            int[] sample=new int[10];
            for(int i=required-width;i<required;i++)sample[rows.get(i).digits[p]-1]++;
            for(int n=0;n<10;n++){
                DeepFeatureEngine.NumberFeature f=set.numberFeatures[p][n];
                need(f.position==p+1 && f.number==n+1 && f.sampleCount==required &&
                        f.freq16==sample[n]/(double)width,"LEGACY_READBACK");
                double value=f.freq16-f.freq64;
                need(Double.isFinite(value)&&Math.abs(value)<=1,"LEGACY_VALUE");
                deep[p][n]=value;
                frequency16[p][n]=f.freq16;
                result.append('|').append(Double.toHexString(f.freq16)).append('|').append(Double.toHexString(f.freq64));
            }
        }
        output=sha256(result.toString());
    }

    static LegacyPrefixR24 read(SQLiteDatabase db,String base,long cutoff) {
        long last=TargetIssueResolver.sequenceOrdinalSU1(base);
        String first=TargetIssueResolver.fromSequenceOrdinalSU1(last-WIDTH+1);
        List<Original> rows=new ArrayList<>(WIDTH);
        try(Cursor c=db.rawQuery("SELECT d.issue,d.open_time,d.fetch_time,d.first_seen_at,c.updated_at,"+
                "d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10,d.draw_hash_v2,"+
                "c.evidence_hash,c.canonical_draw_hash,d.dirty,c.status,c.conflict_count,c.source_count "+
                "FROM draws d LEFT JOIN "+DbHelper.TABLE_R811_DRAW_CANONICAL+" c ON c.target_issue=d.issue "+
                "WHERE d.issue>=? AND d.issue<=? ORDER BY d.issue LIMIT "+(WIDTH+1),new String[]{first,base})){
            while(c.moveToNext()){
                int[] digits=new int[10];
                for(int p=0;p<10;p++)digits[p]=c.getInt(5+p);
                String hash=c.getString(15),revision=c.getString(16);
                boolean confirmed="CONFIRMED_CANONICAL_DRAW".equals(c.getString(19)) &&
                        !c.isNull(18) && c.getInt(18)==0 && !c.isNull(20) && c.getInt(20)==0 &&
                        c.getInt(21)>0 && hash!=null && hash.equals(c.getString(17));
                rows.add(new Original(c.getString(0),c.getLong(1),c.getLong(2),c.getLong(3),c.getLong(4),
                        digits,hash,revision,confirmed));
            }
        }
        return new LegacyPrefixR24("PK10",ROLE,base,TargetIssueResolver.fromSequenceOrdinalSU1(last+1),
                cutoff,rows,WIDTH);
    }
}
