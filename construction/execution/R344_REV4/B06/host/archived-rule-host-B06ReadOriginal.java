import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.r952.CandidateAstR952;
import com.ethk3.novaonepro.r952.DevelopmentInputCP9;
import com.ethk3.novaonepro.r952.MemoryBudgetCP4;
import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public class B06ReadOriginal {
    private static final String HASH = "129c749b58ccfe9884070607d83b7ec51e2f742481495c0d24d2050c7b012f01";
    private static final int EXPECTED_BYTES = 105547;

    public static void main(String[] args) throws Exception {
        byte[] original = Files.readAllBytes(Path.of(args[0]));
        DevelopmentInputCP9.Header header = new DevelopmentInputCP9.Header(Files.readString(Path.of(args[1])));
        CandidateAstR952 ast = CandidateAstR952.parse(Files.readString(Path.of(args[2])));
        if (original.length != EXPECTED_BYTES) throw new AssertionError("Original byte count");
        MemoryBudgetCP4 budget = new MemoryBudgetCP4(16L << 20);
        try (DevelopmentInputCP9.Input input = DevelopmentInputCP9.read(
                new ByteArrayInputStream(original), EXPECTED_BYTES, HASH, header, budget)) {
            DevelopmentInputCP9.Split split = input.split(ast.graphSpec.manifest.requiredHistory);
            if (split.trainN != 1200 || input.rowCount() != 1671
                    || !input.issue(split.trainFirst).equals("202611250218")
                    || !input.issue(split.trainEnd - 1).equals("202611251417")
                    || !input.issue(split.embargo).equals("202611251418")
                    || !input.issue(split.validationFirst).equals("202611251419")
                    || !input.issue(split.validationEnd - 1).equals("202611260098")) {
                throw new AssertionError("Original development split differs");
            }
            System.out.println("B06_ORIGINAL_SCDEV_VERIFIED|source=" + BuildConfig.SOURCE_COMMIT_R26
                    + "|sha256=" + input.inputHash + "|rows=" + input.rowCount()
                    + "|train=" + split.trainN + "|validation=" + (split.validationEnd - split.validationFirst));
        }
        byte[] changed = original.clone();
        changed[4096] ^= 1;
        reject("changed", changed, header, budget);
        reject("truncated", Arrays.copyOf(original, original.length - 1), header, budget);
        DevelopmentInputCP9.Header wrong = new DevelopmentInputCP9.Header(
                header.canonical.replace("577311173", "577311174"));
        reject("wrong-header", original, wrong, budget);
    }

    private static void reject(String name, byte[] bytes, DevelopmentInputCP9.Header header,
            MemoryBudgetCP4 budget) throws Exception {
        try (DevelopmentInputCP9.Input invalid = DevelopmentInputCP9.read(new ByteArrayInputStream(bytes),
                EXPECTED_BYTES, HASH, header, budget)) {
            throw new AssertionError("Altered original accepted: " + name);
        } catch (IllegalArgumentException | EOFException expected) {
            System.out.println("B06_ORIGINAL_SCDEV_REJECTED|" + name + "|" + expected.getClass().getSimpleName()
                    + "|" + expected.getMessage());
        }
    }
}
