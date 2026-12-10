package com.example.backend.storage.migration;

import com.example.backend.storage.S3ImageStorage;
import com.example.backend.storage.S3StorageConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Optional;

public final class NeonImageMigrationCommand {
    private static final DateTimeFormatter REPORT_TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private NeonImageMigrationCommand() {
    }

    public static void main(String[] args) throws Exception {
        Options options = parseOptions(args);
        if (options.help()) {
            printUsage();
            return;
        }

        ImageStorageMigration.MigrationSummary summary;
        if (options.dryRun()) {
            summary = new ImageStorageMigration(Optional.empty(), System.out::println)
                    .run(options.sourceDirectory(), options.reportPath(), true);
        } else {
            try (AnnotationConfigApplicationContext context = createNeonStorageContext()) {
                S3ImageStorage storage = context.getBean(S3ImageStorage.class);
                summary = new ImageStorageMigration(Optional.of(storage), System.out::println)
                        .run(options.sourceDirectory(), options.reportPath(), false);
            }
        }

        printSummary(summary);
        if (summary.hasFailuresOrConflicts()) {
            throw new IllegalStateException(
                    "Image migration completed with " + summary.failed()
                            + " failed file(s) and " + summary.conflicts() + " conflict(s).");
        }
    }

    private static AnnotationConfigApplicationContext createNeonStorageContext() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource("image-migration", Map.of("app.storage.provider", "neon")));
        context.register(S3StorageConfiguration.class, S3ImageStorage.class);
        context.refresh();
        return context;
    }

    private static Options parseOptions(String[] args) {
        String configuredSource = System.getenv("APP_STORAGE_DIR");
        Path sourceDirectory = Path.of(
                configuredSource == null || configuredSource.isBlank() ? "uploads" : configuredSource);
        Path reportPath = Path.of("target", "neon-image-migration-"
                + LocalDateTime.now().format(REPORT_TIMESTAMP) + ".csv");
        boolean dryRun = false;
        boolean help = false;

        for (String argument : args) {
            if (argument.equals("--dry-run")) {
                dryRun = true;
            } else if (argument.equals("--help") || argument.equals("-h")) {
                help = true;
            } else if (argument.startsWith("--source-dir=")) {
                sourceDirectory = Path.of(argument.substring("--source-dir=".length()));
            } else if (argument.startsWith("--report=")) {
                reportPath = Path.of(argument.substring("--report=".length()));
            } else {
                throw new IllegalArgumentException("Unrecognized migration option: " + argument);
            }
        }
        return new Options(sourceDirectory, reportPath, dryRun, help);
    }

    private static void printSummary(ImageStorageMigration.MigrationSummary summary) {
        System.out.println("Image storage migration summary");
        System.out.println("Total files discovered: " + summary.totalFilesDiscovered());
        System.out.println("Uploaded and verified: " + summary.uploadedAndVerified());
        System.out.println("Already present and verified: " + summary.alreadyExistsAndVerified());
        System.out.println("Dry-run entries: " + summary.dryRun());
        System.out.println("Failed: " + summary.failed());
        System.out.println("Conflicts: " + summary.conflicts());
        System.out.println("Skipped: " + summary.skipped());
        System.out.println("Total bytes transferred: " + summary.bytesTransferred());
    }

    private static void printUsage() {
        System.out.println("""
                Usage: NeonImageMigrationCommand [--source-dir=PATH] [--report=PATH] [--dry-run]

                --source-dir  Filesystem storage root (defaults to APP_STORAGE_DIR, then uploads)
                --report      New CSV report path (defaults to target/neon-image-migration-<timestamp>.csv)
                --dry-run     Scan and report without initializing Neon storage or uploading files
                """);
    }

    private record Options(Path sourceDirectory, Path reportPath, boolean dryRun, boolean help) {
    }
}
