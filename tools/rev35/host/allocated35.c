/* Linux test host only. This mirrors the st_blocks field used by Android's
 * Os.stat. Every lookup invokes stat(2), including repeated paths. */
#include <jni.h>
#include <limits.h>
#include <stdint.h>
#include <string.h>
#include <sys/stat.h>

JNIEXPORT jlong JNICALL Java_com_ethk3_novaonepro_r952_HostBlocks35_allocated
 (JNIEnv *env,jclass owner,jbyteArray encoded) {
    (void)owner;
    if (!encoded) return -1;
    jsize n=(*env)->GetArrayLength(env,encoded);
    char path[PATH_MAX];
    if(n<=0||n>=PATH_MAX)return -1;
    (*env)->GetByteArrayRegion(env,encoded,0,n,(jbyte*)path);
    if((*env)->ExceptionCheck(env)||memchr(path,0,(size_t)n))return -1;
    path[n]=0;
    struct stat st;
    if(stat(path,&st)!=0||st.st_blocks<0||st.st_blocks>INT64_MAX/512)return -1;
    return (jlong)st.st_blocks*512;
}
