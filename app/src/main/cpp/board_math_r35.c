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
