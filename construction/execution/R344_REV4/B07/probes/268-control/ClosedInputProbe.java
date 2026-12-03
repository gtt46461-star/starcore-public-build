package com.ethk3.novaonepro.r952;
import com.ethk3.novaonepro.AppConfig;
import com.ethk3.novaonepro.DatabaseBackupManifestR926;
import java.nio.file.*;
import java.io.IOException;
public class ClosedInputProbe {
    public static void main(String[] args) throws Exception {
        Path root=Files.createTempDirectory("r344-268-copy-"), from=root.resolve("source"), to=root.resolve("control");
        Path input=Files.createDirectories(from.resolve("databases")).resolve(AppConfig.DB_NAME);
        Files.copy(Path.of(args[0]), input);
        Path cas=Files.createDirectories(from.resolve("files/research-input-v2"));
        byte[] sample={12,31,41,51};
        Path seed=Files.write(root.resolve("cas-seed"),sample);
        String sha=DatabaseBackupManifestR926.sha256File(seed.toFile());
        Path blob=Files.write(cas.resolve(sha+".scdev"),sample);
        for (String name:new String[]{"no_backup/starcore-api-credential-cp12.lock","files/r981_reports/runtime-session.json","files/research-input-v2/publish.lock"}) {
            for(Path dir:new Path[]{from,to}) {
                Path f=dir.resolve(name);
                Files.createDirectories(f.getParent());
                Files.writeString(f,dir.equals(from)?"test-source":"test-target");
            }
        }
        int copied=R343TrainingNativeTest.copyClosedRollingInput(from,to);
        if(copied!=2 || R343TrainingNativeTest.copyClosedRollingInput(from,to)!=2)throw new AssertionError("Expected database and CAS on both runs");
        for(String name:new String[]{"no_backup/starcore-api-credential-cp12.lock","files/r981_reports/runtime-session.json","files/research-input-v2/publish.lock"})
            if(!"test-target".equals(Files.readString(to.resolve(name))))throw new AssertionError("Changed separate process marker");
        if(!DatabaseBackupManifestR926.sha256File(to.resolve("databases").resolve(AppConfig.DB_NAME).toFile()).equals(DatabaseBackupManifestR926.sha256File(input.toFile())))throw new AssertionError("Database mismatch");
        Path cloned=to.resolve("files/research-input-v2").resolve(blob.getFileName());
        Files.write(cloned,new byte[]{13});
        try {R343TrainingNativeTest.copyClosedRollingInput(from,to); throw new AssertionError("Accepted divergent copy");}
        catch(IOException e){if(!e.getMessage().startsWith("Conflicting closed input"))throw e;}
        if(Files.readAllBytes(cloned)[0]!=13) throw new AssertionError("Overwrote conflicting control");
        System.out.println("CLOSED_SQLITE_AND_CAS_IDENTICAL; SECOND_COPY_IDENTICAL; THREE_PROCESS_MARKERS_PRESERVED; DIVERGENT_COPY_REFUSED_UNCHANGED");
    }
}
