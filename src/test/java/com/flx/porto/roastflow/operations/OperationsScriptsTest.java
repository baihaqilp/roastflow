package com.flx.porto.roastflow.operations;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

// Runs the real operations scripts with bash; health comes from a file:// URL, Telegram from a local fake, gpg from a temp home.
class OperationsScriptsTest {

    @TempDir
    private Path work;

    private Path backups;
    private Path offsite;
    private Path alerts;
    private Map<String, String> env;

    @BeforeEach
    void setUp() throws IOException {
        backups = Files.createDirectory(work.resolve("backups"));
        offsite = Files.createDirectory(work.resolve("offsite drive"));
        alerts = work.resolve("alerts.log");
        Path gnupg = Files.createDirectory(work.resolve("gnupg"), PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        Path passphrase = Files.writeString(work.resolve("passphrase"), "correct horse battery staple\n");
        Path alertCommand = Files.writeString(work.resolve("alert.sh"), "#!/usr/bin/env bash\necho \"$1\" >> '" + alerts + "'\n");
        alertCommand.toFile().setExecutable(true);

        env = new HashMap<>();
        env.put("GNUPGHOME", gnupg.toString());
        env.put("BACKUP_DIR", backups.toString());
        env.put("ROASTFLOW_BACKUP_PASSPHRASE_FILE", passphrase.toString());
        env.put("ALERT_COMMAND", alertCommand.toString());
        env.put("HEALTH_STATE_FILE", work.resolve("state/health").toString());
        env.put("ROASTFLOW_HEALTH_URL", health("UP"));
    }

    @Test
    void shouldWriteEncryptedOffsiteCopyThatDecryptsToTheOriginal() throws Exception {
        Path dump = backup("roastflow-20261129T140000Z.dump", "supplier phone 081234567890");

        Result result = run("scripts/offsite-copy.sh", offsite.toString());

        assertThat(result.exit()).as(result.output()).isZero();
        Path copy = offsite.resolve("roastflow-20261129T140000Z.dump.gpg");
        assertThat(Files.readString(copy, StandardCharsets.ISO_8859_1)).doesNotContain("081234567890");
        assertThat(offsite.resolve("roastflow-20261129T140000Z.dump.sha256")).exists();
        assertThat(offsite.resolve("roastflow-20261129T140000Z.dump.gpg.partial")).doesNotExist();
        Result decrypted = run("bash", "-c", "gpg --batch --quiet --pinentry-mode loopback --passphrase-file \"$ROASTFLOW_BACKUP_PASSPHRASE_FILE\" --decrypt \"$1\"", "_", copy.toString());
        assertThat(decrypted.output()).isEqualTo(Files.readString(dump));
    }

    // A gpg that corrupts what it writes stands in for a bad disk or a broken encryption step.
    @Test
    void shouldDiscardOffsiteCopyThatDoesNotDecryptToTheOriginal() throws Exception {
        backup("roastflow-20261129T140000Z.dump", "data");
        Path bin = Files.createDirectory(work.resolve("bin"));
        Path fakeGpg = Files.writeString(bin.resolve("gpg"), """
                #!/usr/bin/env bash
                /usr/bin/env -u PATH PATH="$REAL_PATH" gpg "$@" || exit $?
                for arg in "$@"; do [ "$arg" = --symmetric ] && corrupt=1; done
                if [ -n "${corrupt:-}" ]; then
                    while [ $# -gt 0 ]; do [ "$1" = --output ] && printf 'x' | dd of="$2" bs=1 seek=60 conv=notrunc status=none; shift; done
                fi
                """);
        fakeGpg.toFile().setExecutable(true);
        env.put("REAL_PATH", System.getenv("PATH"));
        env.put("PATH", bin + ":" + System.getenv("PATH"));

        Result result = run("scripts/offsite-copy.sh", offsite.toString());

        assertThat(result.exit()).isNotZero();
        assertThat(result.output()).contains("does not decrypt to the original");
        try (var files = Files.list(offsite)) {
            assertThat(files).isEmpty();
        }
    }

    @Test
    void shouldRefuseOffsiteCopyWhenDestinationIsMissing() throws Exception {
        backup("roastflow-20261129T140000Z.dump", "data");
        Path unplugged = work.resolve("unplugged-disk");

        Result result = run("scripts/offsite-copy.sh", unplugged.toString());

        assertThat(result.exit()).isNotZero();
        assertThat(result.output()).contains("does not exist");
        assertThat(unplugged).doesNotExist();
    }

    @Test
    void shouldRefuseOffsiteCopyOfDumpWhoseChecksumDoesNotMatch() throws Exception {
        Path dump = backup("roastflow-20261129T140000Z.dump", "data");
        Files.writeString(dump, "changed after the checksum was taken");

        Result result = run("scripts/offsite-copy.sh", offsite.toString());

        assertThat(result.exit()).isNotZero();
        try (var files = Files.list(offsite)) {
            assertThat(files).isEmpty();
        }
    }

    @Test
    void shouldKeepOnlyTheNewestOffsiteCopies() throws Exception {
        env.put("OFFSITE_KEEP", "2");
        for (int hour = 10; hour <= 13; hour++) {
            Path dump = backup("roastflow-20261129T" + hour + "0000Z.dump", "backup " + hour);
            assertThat(run("scripts/offsite-copy.sh", offsite.toString(), dump.toString()).exit()).isZero();
            Files.setLastModifiedTime(offsite.resolve(dump.getFileName() + ".gpg"), FileTime.from(Instant.now().minus(Duration.ofHours(20 - hour))));
        }

        try (var files = Files.list(offsite)) {
            assertThat(files.map(path -> path.getFileName().toString()).filter(name -> name.endsWith(".gpg")))
                    .containsExactlyInAnyOrder("roastflow-20261129T120000Z.dump.gpg", "roastflow-20261129T130000Z.dump.gpg");
        }
        assertThat(offsite.resolve("roastflow-20261129T100000Z.dump.sha256")).doesNotExist();
    }

    @Test
    void shouldAlertOnceWhenAppGoesDownAndOnceWhenItRecovers() throws Exception {
        backup("roastflow-20261129T140000Z.dump", "data");

        assertThat(run("scripts/healthcheck.sh").exit()).isZero();
        env.put("ROASTFLOW_HEALTH_URL", health("DOWN"));
        Result down = run("scripts/healthcheck.sh");
        Result stillDown = run("scripts/healthcheck.sh");
        env.put("ROASTFLOW_HEALTH_URL", health("UP"));
        Result recovered = run("scripts/healthcheck.sh");

        assertThat(down.exit()).isNotZero();
        assertThat(stillDown.exit()).isNotZero();
        assertThat(recovered.exit()).isZero();
        assertThat(Files.readAllLines(alerts)).containsExactly(
                "FAIL: app not UP at " + health("DOWN"),
                "Recovered: all checks pass");
    }

    // The age grows every hour; alerting on the message text would repeat the alert each run.
    @Test
    void shouldNotRepeatAlertWhileStaleBackupKeepsAging() throws Exception {
        Path dump = backup("roastflow-20261129T140000Z.dump", "data");
        Files.setLastModifiedTime(dump, FileTime.from(Instant.now().minus(Duration.ofHours(30))));
        run("scripts/healthcheck.sh");
        Files.setLastModifiedTime(dump, FileTime.from(Instant.now().minus(Duration.ofHours(31))));
        Result result = run("scripts/healthcheck.sh");

        assertThat(result.output()).contains("newest local backup is 31h old");
        assertThat(Files.readAllLines(alerts)).containsExactly("FAIL: newest local backup is 30h old");
    }

    @Test
    void shouldReportMissingAndStaleOffsiteCopies() throws Exception {
        backup("roastflow-20261129T140000Z.dump", "data");
        env.put("OFFSITE_DIR", work.resolve("not mounted").toString());
        assertThat(run("scripts/healthcheck.sh").output()).contains("offsite folder", "not available");

        env.put("OFFSITE_DIR", offsite.toString());
        Path copy = Files.writeString(offsite.resolve("roastflow-old.dump.gpg"), "x");
        Files.setLastModifiedTime(copy, FileTime.from(Instant.now().minus(Duration.ofDays(9))));
        assertThat(run("scripts/healthcheck.sh").output()).contains("newest offsite copy is 216h old");
    }

    @Test
    void shouldSendTelegramMessageWithoutPrintingTheToken() throws Exception {
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        HttpServer telegram = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        telegram.createContext("/", exchange -> {
            path.set(exchange.getRequestURI().getPath());
            body.set(URLDecoder.decode(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        telegram.start();
        try {
            env.put("TELEGRAM_API_BASE", "http://127.0.0.1:" + telegram.getAddress().getPort());
            env.put("TELEGRAM_BOT_TOKEN", "123456:secret-token");
            env.put("TELEGRAM_CHAT_ID", "987654");

            Result result = run("scripts/notify.sh", "disk 93% full");

            assertThat(result.exit()).as(result.output()).isZero();
            assertThat(path.get()).isEqualTo("/bot123456:secret-token/sendMessage");
            assertThat(body.get()).contains("chat_id=987654", "disk 93% full");
            assertThat(result.output()).doesNotContain("secret-token");
        } finally {
            telegram.stop(0);
        }
    }

    @Test
    void shouldOnlyLogAlertWhenTelegramIsNotConfigured() throws Exception {
        Result result = run("scripts/notify.sh", "backup failed");

        assertThat(result.exit()).isZero();
        assertThat(result.output()).contains("ALERT backup failed", "Telegram not configured");
    }

    // PGHOST points at a closed local port, so this never reaches a real database.
    @Test
    void shouldAlertWhenNightlyBackupFails() throws Exception {
        env.put("PGHOST", "127.0.0.1");
        env.put("PGPORT", "1");

        Result result = run("scripts/nightly.sh");

        assertThat(result.exit()).isNotZero();
        assertThat(Files.readString(alerts)).startsWith("Nightly backup failed");
    }

    @Test
    void shouldLeaveNoHalfWrittenDumpWhenTheDatabaseIsUnreachable() throws Exception {
        env.put("PGHOST", "127.0.0.1");
        env.put("PGPORT", "1");

        Result result = run("scripts/backup.sh");

        assertThat(result.exit()).isNotZero();
        try (var left = Files.list(backups)) {
            assertThat(left).as("files left in the backup folder").isEmpty();
        }
    }

    private Path backup(String name, String content) throws Exception {
        Path dump = Files.writeString(backups.resolve(name), content);
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(dump)));
        Files.writeString(backups.resolve(name + ".sha256"), sha + "  " + name + "\n");
        return dump;
    }

    private String health(String status) throws IOException {
        Path file = work.resolve("health-" + status + ".json");
        Files.writeString(file, "{\"status\":\"" + status + "\"}");
        return file.toUri().toString();
    }

    private Result run(String... command) throws Exception {
        List<String> args = command[0].startsWith("scripts/") ? prepend("bash", command) : List.of(command);
        ProcessBuilder builder = new ProcessBuilder(args).redirectErrorStream(true);
        builder.environment().putAll(env);
        Process process = builder.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(process.waitFor(1, TimeUnit.MINUTES)).as("timed out: " + String.join(" ", command)).isTrue();
        return new Result(process.exitValue(), output);
    }

    private static List<String> prepend(String first, String... rest) {
        List<String> all = new java.util.ArrayList<>(List.of(first));
        all.addAll(List.of(rest));
        return all;
    }

    private record Result(int exit, String output) {
    }
}
