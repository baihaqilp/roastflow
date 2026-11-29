package com.flx.porto.roastflow.operations;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.procurement.model.dto.CreateCherryLotRequest;
import com.flx.porto.roastflow.procurement.repository.CoffeeVarietyRepository;
import com.flx.porto.roastflow.procurement.repository.FarmRepository;
import com.flx.porto.roastflow.procurement.repository.PurchaseRepository;
import com.flx.porto.roastflow.procurement.repository.SupplierRepository;
import com.flx.porto.roastflow.procurement.service.CherryLotService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.testcontainers.containers.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

// Runs the real scripts/verify-backup.sh against a dump of the fully migrated test schema (needs bash and Docker, like Testcontainers).
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class BackupRestoreIntegrationTest {

    @Autowired private PostgreSQLContainer postgres;
    @Autowired private CherryLotService cherryLotService;
    @Autowired private SupplierRepository supplierRepository;
    @Autowired private FarmRepository farmRepository;
    @Autowired private CoffeeVarietyRepository coffeeVarietyRepository;
    @Autowired private PurchaseRepository purchaseRepository;

    @Test
    void shouldRestoreAFullyMigratedDumpWithTheVerifyScript(@TempDir Path backupDir) throws Exception {
        String suffix = UUID.randomUUID().toString();
        Purchase purchase = purchaseRepository.save(new Purchase(
                supplierRepository.save(new Supplier("Backup " + suffix, "0812", "Banjarnegara")),
                farmRepository.save(new Farm("Backup " + suffix, "Banjarnegara")),
                coffeeVarietyRepository.save(new CoffeeVariety("Backup " + suffix)),
                LocalDate.of(2026, 10, 1), new BigDecimal("35000"), new BigDecimal("20.000")));
        cherryLotService.create(new CreateCherryLotRequest(purchase.getId(), "CH-BAK-" + suffix.substring(0, 8), new BigDecimal("20.000")));

        Container.ExecResult dump = postgres.execInContainer("pg_dump", "--format=custom", "--no-owner", "--no-privileges",
                "-U", postgres.getUsername(), "-d", postgres.getDatabaseName(), "-f", "/tmp/roundtrip.dump");
        assertThat(dump.getExitCode()).as(dump.getStderr()).isZero();

        Path dumpFile = backupDir.resolve("roundtrip.dump");
        postgres.copyFileFromContainer("/tmp/roundtrip.dump", dumpFile.toString());
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(dumpFile)));
        Files.writeString(backupDir.resolve("roundtrip.dump.sha256"), sha + "  roundtrip.dump\n");

        Process verify = new ProcessBuilder("bash", "scripts/verify-backup.sh", dumpFile.toString())
                .redirectErrorStream(true)
                .start();
        boolean finished = verify.waitFor(4, TimeUnit.MINUTES);
        String output = new String(verify.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertThat(finished).as("verify-backup.sh timed out").isTrue();
        assertThat(verify.exitValue()).as(output).isZero();
        assertThat(output)
                .contains("Checksum OK", "Restore OK", "Flyway version: " + latestMigrationVersion(), "Backup verified")
                .containsPattern("Ledger vs stock mismatches: \\d+")
                .containsPattern("cherry_lots: [1-9]\\d*");
    }

    @Test
    void shouldRejectATamperedDump(@TempDir Path backupDir) throws Exception {
        Path dumpFile = backupDir.resolve("tampered.dump");
        Files.writeString(dumpFile, "not a real dump");
        Files.writeString(backupDir.resolve("tampered.dump.sha256"), "0".repeat(64) + "  tampered.dump\n");

        Process verify = new ProcessBuilder("bash", "scripts/verify-backup.sh", dumpFile.toString())
                .redirectErrorStream(true)
                .start();
        assertThat(verify.waitFor(1, TimeUnit.MINUTES)).isTrue();

        assertThat(verify.exitValue()).isNotZero();
        assertThat(new String(verify.getInputStream().readAllBytes(), StandardCharsets.UTF_8)).doesNotContain("Restore OK");
    }

    // The dump must carry the newest schema, whatever migration that is now.
    private static int latestMigrationVersion() throws java.io.IOException {
        try (var files = Files.list(Path.of("src/main/resources/db/migration"))) {
            return files.map(file -> file.getFileName().toString())
                    .filter(name -> name.matches("V\\d+__.*\\.sql"))
                    .mapToInt(name -> Integer.parseInt(name.substring(1, name.indexOf("__"))))
                    .max()
                    .orElseThrow();
        }
    }
}
