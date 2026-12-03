package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.TypedAtomMoleculeGraphR930;
import com.ethk3.novaonepro.V51ChecksumEngine;
import com.ethk3.novaonepro.r952.CandidateCompilerR952.Modern;
import com.ethk3.novaonepro.r952.DevelopmentProductionCP12.FeatureAtomHistoryR79;
import java.io.ByteArrayInputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

public final class B06HistoricalValidation {
    public static void main(String[] args) throws Exception {
        byte[] body = Files.readAllBytes(Path.of(args[0]));
        String protocolJson = Files.readString(Path.of(args[1]));
        String protocolHash = V51ChecksumEngine.sha256(protocolJson);
        Map<String, Object> protocol = StrictCanonicalJson.readContextObject(protocolJson);
        CandidateAstR952 ast = CandidateAstR952.parse(Files.readString(Path.of(args[2])));
        TreeSet<String> required = new TreeSet<>();
        for (TypedAtomMoleculeGraphR930.NodeSpec node : ast.graphSpec.nodes) {
            if (node.kind == TypedAtomMoleculeGraphR930.NodeKind.ATOM) required.add(node.source);
        }
        int expectedSpecs = required.size();
        List<AtomSpecCP4> specs = new ArrayList<>();
        try (var lines = Files.lines(Path.of(args[3]))) {
            lines.forEach(line -> {
                var row = StrictCanonicalJson.readAtomObject(line);
                if (required.remove(row.get("atomId"))) specs.add(AtomSpecCP4.fromAssetLine(line));
            });
        }
        if (!required.isEmpty() || specs.size() != expectedSpecs) throw new AssertionError("Original atom closure");
        CandidateCompilerR952.Program program = CandidateCompilerR952.compile(ast, ast.graphSpec.manifest, specs);
        Method rawAtoms = DevelopmentProductionCP12.class.getDeclaredMethod("dataAtoms",
                CandidateCompilerR952.Program.class, DevelopmentInputCP9.Input.class, int.class,
                HistoricalTrainingReceiptCP12.Row.class, FeatureAtomHistoryR79.class);
        rawAtoms.setAccessible(true);
        MemoryBudgetCP4 budget = new MemoryBudgetCP4(32L << 20);
        var header = new DevelopmentInputCP9.Header((String) protocol.get("header"));
        try (var input = DevelopmentInputCP9.read(new ByteArrayInputStream(body), body.length,
                     (String) protocol.get("inputHash"), header, budget);
             var history = new FeatureAtomHistoryR79(input, ast.position, budget)) {
            var split = input.split(program.manifest.requiredHistory);
            List<DevelopmentTrainerCP9.Row> rows = new ArrayList<>();
            for (int ordinal = 0; ordinal < split.trainN + 120; ordinal++) {
                int i = ordinal < split.trainN ? split.trainFirst + ordinal : split.validationFirst + ordinal - split.trainN;
                var bound = HistoricalTrainingReceiptCP12.readFor(null, program, protocol, input.issue(i), input.openTime(i));
                @SuppressWarnings("unchecked")
                var atoms = (Map<String, TypedAtomMoleculeGraphR930.Value>) rawAtoms.invoke(null, program, input, i, bound, history);
                rows.add(WorldFeatureComputationR974.rawTrainingRowCP11(program, input, i,
                        protocolHash, atoms, bound.experts, bound.hash, budget));
            }
            String marker = V51ChecksumEngine.sha256("B06 archived numeric host verification");
            Modern shape = new Modern(ast.graphSpec.modelKind, ast.family, program.manifest.inputDimension,
                    0, 0, split.trainN, ((Number) protocol.get("seed")).longValue(), input.issue(split.validationEnd - 1),
                    program.manifest.hash, Modern.normalizerHash(List.of(), new double[0], new double[0]),
                    program.manifest.graphHash, marker, new double[0], new double[0], new double[0],
                    new int[0], new double[0], new int[0], new int[0], new double[0], List.of());
            var dataset = new DevelopmentTrainerCP9.Dataset(shape, protocolHash, input.inputHash, List.of(), List.of(), rows, split.trainN);
            var state = DevelopmentTrainerCP9.start(dataset);
            for (int step = 0; !state.complete(); step++) {
                DevelopmentTrainerCP9.step(dataset, state);
                if (step == 777) {
                    byte[] checkpoint = DevelopmentTrainerCP9.checkpoint(dataset, state);
                    state = DevelopmentTrainerCP9.restore(dataset, checkpoint);
                    if (!Arrays.equals(checkpoint, DevelopmentTrainerCP9.checkpoint(dataset, state)))
                        throw new AssertionError("Native format checkpoint parity");
                }
            }
            if (state.optimizerSteps() != 0) throw new AssertionError("Fixed graph must not fabricate gradient steps");
            var tapeField = DevelopmentTrainerCP9.State.class.getDeclaredField("bestTape");
            tapeField.setAccessible(true);
            byte[] originalTape = ((byte[])tapeField.get(state)).clone();
            if (!TrainingCasCP12.hex(TrainingCasCP12.sha().digest(originalTape)).equals(state.orderedPredictionHash()))
                throw new AssertionError("Stored ordered prediction tape digest");
            Files.write(Path.of(args[4]), originalTape);
            System.out.println("DEVELOPMENT_VALIDATION|source=" + BuildConfig.SOURCE_COMMIT_R26
                    + "|hits=" + state.validationHits() + "|rows=120|ce=" + state.validationCE()
                    + "|brier=" + state.validationBrier() + "|tape=" + state.orderedPredictionHash()
                    + "|protocol=" + protocolHash + "|input=" + input.inputHash);
            String checkpointHash = TrainingCasCP12.hex(TrainingCasCP12.sha().digest(DevelopmentTrainerCP9.checkpoint(dataset, state)));
            System.out.println("ARCHIVED_RULE_KERNEL_READBACK|source=" + BuildConfig.SOURCE_COMMIT_R26 + "|decoded=" + rows.size()
                    + "|train=" + split.trainN + "|validation=120|rows=" + dataset.rowsHash
                    + "|checkpoint=" + checkpointHash
                    + "|validationTape=" + state.orderedPredictionHash() + "|optimizerSteps=" + state.optimizerSteps()
                    + "|hostIndependent=1|sqlite=0|signedAndroid=0|quality=NOT_ASSESSED");
        }
    }
}
