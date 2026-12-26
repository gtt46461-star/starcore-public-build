package android.system;
/** File identity from the host's actual unix file-system attributes. */
public final class StructStat {
    public final long st_dev,st_ino;
    StructStat(long dev,long ino){st_dev=dev;st_ino=ino;}
}
