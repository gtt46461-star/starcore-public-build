/*
 * Stateless ten-place assignment and movement operations. Strict evaluation
 * order matches BoardOrderR24 and BoardJourneyR24. No retained Java pointers,
 * no I/O and no access to any draw other than the caller's current sample.
 */
#include <jni.h>
#include <math.h>
#include <stdint.h>
#include <string.h>

#define ENTRY(name) Java_com_ethk3_novaonepro_strategyv2_BoardMathR35_##name
enum { K=10, CELL=K*K, MASK=(1<<K)-1, MAX_DIM=6 };

static int range(JNIEnv *env,jarray values,int offset,int length) {
    if (values && offset>=0 && length>=0 && (*env)->GetArrayLength(env,values)-length>=offset) return 1;
    jclass error=(*env)->FindClass(env,"java/lang/IllegalArgumentException");
    if(error)(*env)->ThrowNew(env,error,"R35_BOARD_SHAPE");
    return 0;
}

static int checkpoint(JNIEnv *env,jclass owner,jmethodID poll) {
    (*env)->CallStaticVoidMethod(env,owner,poll);
    return !(*env)->ExceptionCheck(env);
}

/* Keep all eight original poll sites. A stopped calculation never copies
 * partially differentiated probabilities to the caller. */
JNIEXPORT jdouble JNICALL ENTRY(partition)(JNIEnv *env,jclass owner,
                                            jdoubleArray potential,jdoubleArray result) {
    if(!range(env,potential,0,CELL)||!range(env,result,0,CELL))return 0.;
    jmethodID poll=(*env)->GetStaticMethodID(env,owner,"checkpoint","()V");
    if(!poll)return 0.;
    double x[CELL],prefix[MASK+1]={1.},adjoint[MASK+1],out[CELL]={0.};
    (*env)->GetDoubleArrayRegion(env,potential,0,CELL,x);
    if((*env)->ExceptionCheck(env))return 0.;
    for(unsigned m=0;m<MASK;m++){
        if((m&255)==0&&!checkpoint(env,owner,poll))return 0.;
        const int start=K*__builtin_popcount(m);
        const double mass=prefix[m];
        for(unsigned j=MASK^m;j;j&=j-1){
            const unsigned bit=j&-j;
            prefix[m|bit]+=mass*x[start+__builtin_ctz(bit)];
        }
    }
    const double z=prefix[MASK];
    if(!(z>0.)||!isfinite(z))return z;
    adjoint[MASK]=1./z;
    for(int m=MASK-1;m>=0;m--){
        if((m&255)==0&&!checkpoint(env,owner,poll))return 0.;
        const int start=K*__builtin_popcount((unsigned)m);
        double back=0.;
        for(unsigned j=MASK^(unsigned)m;j;j&=j-1){
            const unsigned bit=j&-j;
            const int e=start+__builtin_ctz(bit);
            const double term=x[e]*adjoint[m|bit];
            back+=term;
            out[e]+=prefix[m]*term;
        }
        adjoint[m]=back;
    }
    (*env)->SetDoubleArrayRegion(env,result,0,CELL,out);
    return z;
}

static int valid_dim(JNIEnv *env,int dim) {
    if(dim==4||dim==MAX_DIM)return 1;
    return range(env,NULL,0,0);
}

/* Copy one scale, never pin a heap object or keep a Java array between calls. */
JNIEXPORT void JNICALL ENTRY(normalize)(JNIEnv *env,jclass owner,jdoubleArray basis,jint first,jint dim) {
    (void)owner;
    if(!valid_dim(env,dim)||!range(env,basis,first,CELL*dim))return;
    double x[MAX_DIM*CELL];
    (*env)->GetDoubleArrayRegion(env,basis,first,CELL*dim,x);
    if((*env)->ExceptionCheck(env))return;
    for(int i=0;i<dim;i++){
        double norm=1.;
        for(int k=i;k<CELL*dim;k+=dim)norm+=x[k]*x[k];
        double inv=1./sqrt(norm);
        for(int k=i;k<CELL*dim;k+=dim)x[k]*=inv;
    }
    (*env)->SetDoubleArrayRegion(env,basis,first,CELL*dim,x);
}

#define READ(name,offset,len,dst) do { \
    (*env)->GetDoubleArrayRegion(env,name,offset,len,dst); \
    if((*env)->ExceptionCheck(env))return; \
} while(0)
#define WRITE(name,len,src) do { \
    (*env)->SetDoubleArrayRegion(env,name,0,len,src); \
    if((*env)->ExceptionCheck(env))return; \
} while(0)

/* Match the signed, weighted sample order exactly. Aggregate the lower triangle
 * only. In particular we do not average per-row fits or reweight a late issue. */
JNIEXPORT void JNICALL ENTRY(update)(JNIEnv *env,jclass owner,
        jint dim,jint horizon,jdouble weight,jdoubleArray basis,jintArray paid,
        jdoubleArray original,jdoubleArray issued,jdoubleArray proposal,
        jdoubleArray normal,jdoubleArray rhs,jdoubleArray receipt) {
    (void)owner;
    if(!valid_dim(env,dim))return;
    if(horizon<0||horizon>=4||(dim==MAX_DIM)!=(proposal!=NULL)){
        range(env,NULL,0,0);
        return;
    }
    const int off=horizon*CELL;
    if(!range(env,basis,off*dim,CELL*dim)||!range(env,paid,0,K)
            ||!range(env,original,off,CELL)||!range(env,issued,off,CELL)
            ||(proposal&&!range(env,proposal,off,CELL))
            ||!range(env,normal,0,dim*dim)||!range(env,rhs,0,dim)||!range(env,receipt,0,5))return;
    double gram[MAX_DIM*MAX_DIM],b[MAX_DIM],v[5],x[MAX_DIM*CELL],before[CELL],after[CELL],offer[CELL];
    jint y[K];
    (*env)->GetIntArrayRegion(env,paid,0,K,y);
    if((*env)->ExceptionCheck(env))return;
    READ(basis,off*dim,CELL*dim,x);
    READ(original,off,CELL,before);
    READ(issued,off,CELL,after);
    if(proposal)READ(proposal,off,CELL,offer);
    READ(normal,0,dim*dim,gram);
    READ(rhs,0,dim,b);
    READ(receipt,0,2,v);
    v[2]=v[3]=v[4]=0.;
    for(int k=0;k<CELL;k++){
        double delta=(y[k/K]==k%K+1?1.:0.)-before[k];
        double used=after[k]-before[k];
        if(proposal){
            v[2]+=offer[k]*delta;
            v[3]+=offer[k]*offer[k];
            v[4]+=used*used;
        }
        v[0]+=weight*used*delta;
        v[1]+=weight*used*used;
        const double *row=x+k*dim;
        for(int i=0;i<dim;i++){
            const double a=weight*row[i];
            b[i]+=a*delta;
            for(int j=0;j<=i;j++)gram[i*dim+j]+=a*row[j];
        }
    }
    WRITE(normal,dim*dim,gram);
    WRITE(rhs,dim,b);
    WRITE(receipt,5,v);
}

/* Copy only the selected 100-cell rows. No pin spans a call or a poll. */
static int read_sites(JNIEnv *env,jintArray latest,jint *sites) {
    if(!range(env,latest,0,K))return 0;
    (*env)->GetIntArrayRegion(env,latest,0,K,sites);
    if((*env)->ExceptionCheck(env))return 0;
    unsigned used=0;
    for(int i=0;i<K;i++){
        if(sites[i]<1||sites[i]>K)return range(env,NULL,0,0);
        used|=1u<<(sites[i]-1);
    }
    return used==MASK||range(env,NULL,0,0);
}

#define INTS(src,dst) do { \
    (*env)->GetIntArrayRegion(env,src,0,CELL,dst); \
    if((*env)->ExceptionCheck(env))return; \
} while(0)

JNIEXPORT void JNICALL ENTRY(movement)(JNIEnv *env,jclass owner,jlong query,jint count,
        jintArray latest,jintArray flow,jintArray previous,jintArray order,
        jshortArray same,jshortArray next,jdoubleArray result,jint offset,jint stride) {
    (void)owner;
    jint sites[K],f[CELL],p[CELL],o[CELL];
    if(!valid_dim(env,stride)||!range(env,result,offset,CELL*stride)||
       !range(env,flow,0,CELL)||!range(env,previous,0,CELL)||!range(env,order,0,CELL)||
       !range(env,same,0,CELL*CELL)||!range(env,next,0,CELL*CELL)||!read_sites(env,latest,sites))return;
    const uint64_t q=(uint64_t)query;
    unsigned used=0;
    int dest[K];
    for(int i=0;i<K;i++){
        dest[i]=(q>>(4*i))&15;
        used|=1u<<dest[i];
    }
    if(used!=MASK||q>>40||count<1||count>4096){range(env,NULL,0,0);return;}
    INTS(flow,f);INTS(previous,p);INTS(order,o);
    int here[CELL]={0},there[CELL]={0};
    int64_t equal=0;
    for(int i=0;i<K;i++){
        const int edge=i*K+dest[i];
        equal+=p[edge];
        jshort a[CELL],b[CELL];
        (*env)->GetShortArrayRegion(env,same,edge*CELL,CELL,a);
        if((*env)->ExceptionCheck(env))return;
        (*env)->GetShortArrayRegion(env,next,edge*CELL,CELL,b);
        if((*env)->ExceptionCheck(env))return;
        for(int j=0;j<CELL;j++){here[j]+=a[j];there[j]+=b[j];}
    }
    const double inv=1./sqrt(count),avg=(equal-count)/(double)K;
    double x[MAX_DIM*CELL]={0.};
    for(int i=0;i<K;i++)for(int j=0;j<K;j++){
        const int k=i*K+j,out=stride*(j*K+sites[i]-1);
        x[out]=(f[k]-.1*count)*inv;
        x[out+1]=o[k]*inv;
        x[out+2]=((double)here[k]-p[k]-avg-count*((dest[i]==j?1.:0.)-.1)/(K-1))*inv;
        x[out+3]=((double)there[k]-f[k]-avg)*inv;
    }
    (*env)->SetDoubleArrayRegion(env,result,offset,CELL*stride,x);
}

/* Retain the first four coordinates of the same stamp. Only the two
 * time-ordered path contrasts share this output with movement(). */
JNIEXPORT void JNICALL ENTRY(bridge)(JNIEnv *env,jclass owner,jint n,jint m,jintArray latest,
        jintArray all,jintArray tail,jdoubleArray result,jint offset) {
    (void)owner;
    jint sites[K],a[CELL],b[CELL];
    if(!range(env,result,offset,CELL*MAX_DIM)||!range(env,all,0,CELL)||
       !range(env,tail,0,CELL)||!read_sites(env,latest,sites))return;
    if(m<1||m>4096||n<1||n>4096-m){range(env,NULL,0,0);return;}
    double x[MAX_DIM*CELL],left[CELL],right[CELL];
    INTS(all,a);INTS(tail,b);
    READ(result,offset,CELL*MAX_DIM,x);
    const double old=1./sqrt(n),now=1./sqrt(m);
    for(int k=0;k<CELL;k++){
        left[k]=((double)a[k]-b[k]-.1*n)*old;
        right[k]=(b[k]-.1*m)*now;
    }
    for(int i=0;i<K;i++)for(int j=0;j<K;j++){
        double forward=0.,reverse=0.;
        for(int mid=0;mid<K;mid++){
            forward+=left[i*K+mid]*right[mid*K+j];
            reverse+=right[i*K+mid]*left[mid*K+j];
        }
        const int dst=MAX_DIM*(j*K+sites[i]-1)+4;
        x[dst]=(forward+reverse)*.5;
        x[dst+1]=(forward-reverse)*.5;
    }
    (*env)->SetDoubleArrayRegion(env,result,offset,CELL*MAX_DIM,x);
}

JNIEXPORT void JNICALL ENTRY(balance)(JNIEnv *env,jclass owner,jdoubleArray matrix,jint offset) {
    (void)owner;
    if(!range(env,matrix,offset,CELL))return;
    double p[CELL];
    READ(matrix,offset,CELL,p);
    for(int step=0;step<12;step++){
        double norm[K]={0.},max=0.;
        for(int k=0;k<CELL;k++)norm[k%K]+=p[k];
        for(int j=0;j<K;j++){
            const double v=fabs(norm[j]-1.);
            if(isnan(v)||v>max)max=v;
        }
        for(int i=0;i<K;i++){
            double total=0.;
            for(int j=0;j<K;j++)total+=(p[i*K+j]/=norm[j]);
            for(int j=0;j<K;j++)p[i*K+j]/=total;
        }
        if(step>0&&max<1.e-9)break;
    }
    (*env)->SetDoubleArrayRegion(env,matrix,offset,CELL,p);
}

/* Give exact ties their original integer midrank. Neither row nor symbol
 * ID resolves a tie. The four levels have three signed changes of rank. */
static int midrank(const double *x,int stride,double v) {
    int less=0,same=0;
    const double bound=v-1.e-12;
    for(int i=0;i<K;i++){
        const double z=x[i*stride];
        if(z<bound)less++;
        else if(fabs(z-v)<=1.e-12)same++;
    }
    return less+(same-1)/2;
}

JNIEXPORT void JNICALL ENTRY(order)(JNIEnv *env,jclass owner,jdoubleArray predictions,jshortArray keys) {
    (void)owner;
    enum { H=4, STEPS=2*H-1, DIFF=2*K-1 };
    if(!range(env,predictions,0,H*CELL)||!range(env,keys,0,STEPS*CELL))return;
    double x[H*CELL];
    jshort result[STEPS*CELL];
    READ(predictions,0,H*CELL,x);
    for(int e=0;e<CELL;e++){
        int previousRow=0,previousColumn=0;
        for(int h=0;h<H;h++){
            const int base=h*CELL;
            const double value=x[base+e];
            const int r=midrank(x+base+(e/K)*K,1,value);
            const int c=midrank(x+base+e%K,K,value);
            result[base+e]=(jshort)(base+r*K+c);
            if(h>0){
                int delta=(previousRow-r+K-1)*DIFF+previousColumn-c+K-1;
                result[(H+h-1)*CELL+e]=(jshort)(H*CELL+(h-1)*DIFF*DIFF+delta);
            }
            previousRow=r;previousColumn=c;
        }
    }
    (*env)->SetShortArrayRegion(env,keys,0,STEPS*CELL,result);
}

/* One issued horizon only. Preserve the cell accumulation order on both
 * sides of the linear innovation L X + X R and on both adjoints. */
JNIEXPORT void JNICALL ENTRY(innovation)(JNIEnv *env,jclass owner,jdoubleArray left,
        jdoubleArray right,jdoubleArray state,jint offset,jdoubleArray result) {
    (void)owner;
    if(!range(env,left,offset,CELL)||!range(env,right,offset,CELL)||
       !range(env,state,offset,CELL)||!range(env,result,offset,CELL))return;
    if((*env)->IsSameObject(env,result,left)||(*env)->IsSameObject(env,result,right)||
       (*env)->IsSameObject(env,result,state)){range(env,NULL,0,0);return;}
    double l[CELL],r[CELL],x[CELL],z[CELL];
    READ(left,offset,CELL,l);READ(right,offset,CELL,r);READ(state,offset,CELL,x);
    for(int i=0;i<K;i++)for(int j=0;j<K;j++){
        double sum=0.;
        for(int k=0;k<K;k++)sum+=l[i*K+k]*x[k*K+j]+x[i*K+k]*r[k*K+j];
        z[i*K+j]=sum;
    }
    (*env)->SetDoubleArrayRegion(env,result,offset,CELL,z);
}

JNIEXPORT void JNICALL ENTRY(derivative)(JNIEnv *env,jclass owner,jdoubleArray state,
        jint offset,jdoubleArray delta,jdoubleArray left,jdoubleArray right) {
    (void)owner;
    if(!range(env,state,offset,CELL)||!range(env,delta,0,CELL)||
       !range(env,left,0,CELL)||!range(env,right,0,CELL))return;
    if((*env)->IsSameObject(env,left,right)||(*env)->IsSameObject(env,left,state)||
       (*env)->IsSameObject(env,right,state)||(*env)->IsSameObject(env,left,delta)||
       (*env)->IsSameObject(env,right,delta)){range(env,NULL,0,0);return;}
    double x[CELL],d[CELL],a[CELL],b[CELL];
    READ(state,offset,CELL,x);READ(delta,0,CELL,d);
    for(int i=0;i<K;i++)for(int j=0;j<K;j++){
        double l=0.,r=0.;
        for(int k=0;k<K;k++){
            l+=d[i*K+k]*x[j*K+k];
            r+=x[k*K+i]*d[k*K+j];
        }
        a[i*K+j]=l;b[i*K+j]=r;
    }
    WRITE(left,CELL,a);
    WRITE(right,CELL,b);
}
