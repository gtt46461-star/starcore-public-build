import org.junit.runner.*;
import org.junit.runner.notification.*;
import org.junit.runners.BlockJUnit4ClassRunner;

/** Invoke the actual compiled case bodies with a plain host runner. */
public final class Runner {
    public static void main(String[] args)throws Exception{
        System.out.println("HOST_JDBC_ONLY sqlite="+org.sqlite.SQLiteJDBCLoader.getVersion()+" NO_ANDROID_RESULT");
        int tests=0,errors=0;
        for(String name:args){
            Class<?> test=Class.forName("com.ethk3.novaonepro."+name);
            Result r=new JUnitCore().run(new BlockJUnit4ClassRunner(test));
            System.out.println(name+" hostCases="+r.getRunCount()+" hostFailed="+r.getFailureCount()
                    +" skipped="+r.getIgnoreCount()+" assumptions="+r.getAssumptionFailureCount());
            for(Failure f:r.getFailures())System.out.println(f.getTestHeader()+" "+f.getTrace());
            tests+=r.getRunCount();errors+=r.getFailureCount()+r.getIgnoreCount()+r.getAssumptionFailureCount();
        }
        if(tests==0||errors!=0)throw new AssertionError("JDBC cases="+tests+" failures or skipped="+errors);
    }
}
