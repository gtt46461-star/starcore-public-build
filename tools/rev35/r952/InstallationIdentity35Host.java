package com.ethk3.novaonepro.r952;

import android.content.*;
import android.content.pm.*;
import com.ethk3.novaonepro.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Android package manager projection in a private test process. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,packageName="com.starcore.research.r13.inspection")
public final class InstallationIdentity35Host {
    private BuildIdentity.VerificationReport install(long code,String version)throws Exception{
        Context app=new ContextWrapper(RuntimeEnvironment.getApplication()){
            @Override public String getPackageName(){return BuildConfig.APPLICATION_ID;}
        };
        PackageInfo installed=new PackageInfo();
        installed.packageName=app.getPackageName();
        installed.versionName=version;installed.setLongVersionCode(code);
        installed.applicationInfo=new ApplicationInfo();installed.applicationInfo.packageName=installed.packageName;
        Shadows.shadowOf(app.getPackageManager()).installPackage(installed);
        PackageInfo actual=app.getPackageManager().getPackageInfo(app.getPackageName(),0);
        assertEquals(code,actual.getLongVersionCode());assertEquals(version,actual.versionName);
        return BuildIdentity.verifyReport(app);
    }
    private boolean versionAccepted(BuildIdentity.VerificationReport report){
        for(var check:report.checks)if("VERSION".equals(check.id))return check.hard&&check.passed;
        fail("no version gate");return false;
    }
    @Test public void lowCodeCannotBorrowCurrentName()throws Exception{
        var report=install(BuildConfig.VERSION_CODE-1,BuildConfig.VERSION_NAME);
        assertFalse(versionAccepted(report));assertTrue(report.hardBlocked());
    }
    @Test public void sameLowBitsCannotHideAnotherMajorVersion()throws Exception{
        var report=install((1L<<32)+BuildConfig.VERSION_CODE,BuildConfig.VERSION_NAME);
        assertFalse(versionAccepted(report));assertTrue(report.hardBlocked());
    }
    @Test public void newIdentityAcceptsOnlyTheGeneratedNameAndCode()throws Exception{
        assertTrue(versionAccepted(install(BuildConfig.VERSION_CODE,BuildConfig.VERSION_NAME)));
        assertFalse(versionAccepted(install(BuildConfig.VERSION_CODE,BuildConfig.VERSION_NAME+"-other")));
    }
}
