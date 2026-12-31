package org.anyconstants.generator;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Explicit, manually invoked downloader and update checker for external
 * source files. It is not part of the Java source build: generation always
 * reads already-downloaded files from the working tree. The download record is
 * written next to the plan as sources.lock.tsv and the human-readable
 * SOURCES.md.
 */
public final class SourceDownloader {
    private static final String PLAN_HEADER =
            "id\turl\tfile\texpectedContentType\tmaxBytes\tlicense\tnotes";
    private static final String LOCK_HEADER =
            "id\turl\tfinalUrl\tfile\tsha256\tbytes\tcontentType\tretrievedAt\tlicense\tnotes";
    private static final String LOCK_FILE = "sources.lock.tsv";
    private static final String SUMMARY_FILE = "SOURCES.md";
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");
    private static final int MAX_REDIRECTS = 5;

    private SourceDownloader() {
    }

    public static Result run(Path planFile) throws IOException {
        return run(planFile, new Options());
    }

    public static Result run(Path planFile, Options options) throws IOException {
        final Plan plan = parsePlan(planFile);
        validateOptions(options);
        final List<TempDownload> downloaded = new ArrayList<TempDownload>();
        try {
            for (SourceEntry entry : plan.entries) {
                Path target = GeneratorFiles.resolveWithin(plan.root, entry.file,
                        "source '" + entry.id + "' file");
                Path parent = target.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Path temp = Files.createTempFile(parent == null ? plan.root : parent,
                        ".anyconstants-download-", ".tmp");
                TempDownload item = new TempDownload(null, temp, target);
                downloaded.add(item);
                item.source = download(entry, temp, options);
            }
            for (TempDownload item : downloaded) {
                Files.move(item.temp, item.target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            deleteTemps(downloaded);
            throw e;
        } catch (RuntimeException e) {
            deleteTemps(downloaded);
            throw e;
        }

        List<DownloadedSource> sources = new ArrayList<DownloadedSource>(downloaded.size());
        for (TempDownload item : downloaded) {
            sources.add(item.source);
        }
        writeLock(plan.lock, sources);
        writeSummary(plan.summary, plan.plan, plan.lock, sources);
        return new Result(plan.plan, plan.lock, plan.summary, sources);
    }

    /**
     * Downloads sources to a temporary directory and compares them with the
     * committed lock file. No workspace file or manifest is modified.
     */
    public static CheckResult check(Path planFile) throws IOException {
        return check(planFile, new Options());
    }

    public static CheckResult check(Path planFile, Options options) throws IOException {
        Plan plan = parsePlan(planFile);
        validateOptions(options);
        Map<String, LockEntry> lock = readLock(plan);
        Path tempDirectory = Files.createTempDirectory("anyconstants-source-check-");
        List<CheckState> states = new ArrayList<CheckState>();
        try {
            for (SourceEntry entry : plan.entries) {
                Path temp = Files.createTempFile(tempDirectory, entry.id + "-", ".tmp");
                try {
                    DownloadedSource remote = download(entry, temp, options);
                    LockEntry known = lock.remove(entry.id);
                    if (known == null) {
                        states.add(new CheckState(entry.id, "NEW", "not present in " + LOCK_FILE));
                    } else if (!known.sha256.equals(remote.sha256)
                            || !known.url.equals(entry.url)
                            || !known.finalUrl.equals(remote.finalUrl)
                            || !known.file.equals(entry.file)) {
                        states.add(new CheckState(entry.id, "CHANGED",
                                "sha256 " + known.sha256 + " -> " + remote.sha256));
                    } else {
                        states.add(new CheckState(entry.id, "UNCHANGED", ""));
                    }
                } finally {
                    Files.deleteIfExists(temp);
                }
            }
            for (LockEntry removed : lock.values()) {
                states.add(new CheckState(removed.id, "REMOVED",
                        "present in " + LOCK_FILE + " but not in the plan"));
            }
        } finally {
            deleteDirectoryQuietly(tempDirectory);
        }
        return new CheckResult(plan.plan, plan.lock, states);
    }

    private static Plan parsePlan(Path planFile) throws IOException {
        if (planFile == null) {
            throw new GeneratorException("Sources manifest path is required.");
        }
        Path plan = planFile.toAbsolutePath().normalize();
        if (!Files.isRegularFile(plan)) {
            throw new GeneratorException("Sources manifest does not exist: " + plan);
        }
        Path root = plan.getParent();
        Path lock = root.resolve(LOCK_FILE);
        Path summary = root.resolve(SUMMARY_FILE);
        String[] lines = GeneratorFiles.readUtf8(plan).split("\\r\\n|\\r|\\n", -1);
        boolean headerSeen = false;
        List<SourceEntry> entries = new ArrayList<SourceEntry>();
        Set<String> ids = new LinkedHashSet<String>();
        Set<String> targets = new LinkedHashSet<String>();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            String location = plan + ":" + (i + 1);
            String[] parts = line.split("\t", -1);
            if (!headerSeen) {
                if (parts.length != 7 || !PLAN_HEADER.equals(line.trim())) {
                    throw new GeneratorException(location + ": expected header '" + PLAN_HEADER + "'.");
                }
                headerSeen = true;
                continue;
            }
            if (parts.length != 7) {
                throw new GeneratorException(location + ": expected 7 tab-separated columns: "
                        + "id, url, file, expectedContentType, maxBytes, license, notes.");
            }
            String id = parts[0].trim();
            String url = parts[1].trim();
            String file = parts[2].trim();
            String expectedContentType = parts[3].trim();
            String maxBytesText = parts[4].trim();
            String license = parts[5].trim();
            String notes = parts[6].trim();
            if (id.isEmpty() || !ID.matcher(id).matches()) {
                throw new GeneratorException(location + ": invalid source id '" + id + "'.");
            }
            if (url.isEmpty()) {
                throw new GeneratorException(location + ": source URL is required.");
            }
            try {
                URL parsed = new URL(url);
                if (!"http".equals(parsed.getProtocol()) && !"https".equals(parsed.getProtocol())) {
                    throw new GeneratorException(location + ": source URL must use http or https: "
                            + url);
                }
            } catch (MalformedURLException e) {
                throw new GeneratorException(location + ": invalid source URL '" + url + "'.", e);
            }
            if (expectedContentType.isEmpty()) {
                throw new GeneratorException(location + ": expectedContentType is required.");
            }
            if (expectedContentType.indexOf(';') >= 0 || expectedContentType.indexOf(' ') >= 0) {
                throw new GeneratorException(location
                        + ": expectedContentType must be a media type without parameters: '"
                        + expectedContentType + "'.");
            }
            long maxBytes;
            try {
                maxBytes = Long.parseLong(maxBytesText);
            } catch (NumberFormatException e) {
                throw new GeneratorException(location + ": maxBytes must be a positive integer.");
            }
            if (maxBytes <= 0) {
                throw new GeneratorException(location + ": maxBytes must be positive.");
            }
            if (!ids.add(id)) {
                throw new GeneratorException(location + ": duplicate source id '" + id + "'.");
            }
            Path target = GeneratorFiles.resolveWithin(root, file, "source '" + id + "' file");
            if (target.equals(plan) || target.equals(lock) || target.equals(summary)) {
                throw new GeneratorException(location
                        + ": source file must not overwrite the plan or manifests.");
            }
            if (!targets.add(target.toString())) {
                throw new GeneratorException(location + ": duplicate source file '" + file + "'.");
            }
            entries.add(new SourceEntry(id, url, file, expectedContentType, maxBytes, license, notes));
        }
        if (!headerSeen) {
            throw new GeneratorException(plan + ": manifest header is missing.");
        }
        if (entries.isEmpty()) {
            throw new GeneratorException(plan + ": manifest contains no sources.");
        }
        return new Plan(plan, root, lock, summary, entries);
    }

    private static Map<String, LockEntry> readLock(Plan plan) throws IOException {
        Map<String, LockEntry> result = new LinkedHashMap<String, LockEntry>();
        if (!Files.isRegularFile(plan.lock)) {
            return result;
        }
        String[] lines = GeneratorFiles.readUtf8(plan.lock).split("\\r\\n|\\r|\\n", -1);
        boolean headerSeen = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            String location = plan.lock + ":" + (i + 1);
            String[] parts = line.split("\t", -1);
            if (!headerSeen) {
                if (parts.length != 10 || !LOCK_HEADER.equals(line.trim())) {
                    throw new GeneratorException(location + ": unexpected lock header.");
                }
                headerSeen = true;
                continue;
            }
            if (parts.length != 10) {
                throw new GeneratorException(location + ": expected 10 tab-separated columns.");
            }
            String id = parts[0].trim();
            if (!ID.matcher(id).matches()) {
                throw new GeneratorException(location + ": invalid source id '" + id + "'.");
            }
            if (result.put(id, new LockEntry(id, parts[1], parts[2], parts[3], parts[4])) != null) {
                throw new GeneratorException(location + ": duplicate source id '" + id + "'.");
            }
        }
        if (!headerSeen) {
            throw new GeneratorException(plan.lock + ": lock header is missing.");
        }
        return result;
    }

    private static DownloadedSource download(SourceEntry entry, Path temp, Options options)
            throws IOException {
        String context = "source '" + entry.id + "' (" + entry.url + ")";
        DownloadFailure last = null;
        for (int attempt = 0; attempt <= options.retries; attempt++) {
            try {
                return downloadOnce(entry, temp, options);
            } catch (DownloadFailure e) {
                last = e;
                if (!e.retryable || attempt >= options.retries) {
                    break;
                }
                sleep(options.retryDelayMillis, context);
            }
        }
        throw new IOException(context + ": " + last.getMessage(), last);
    }

    private static DownloadedSource downloadOnce(SourceEntry entry, Path temp, Options options)
            throws IOException {
        URL current;
        try {
            current = new URL(entry.url);
        } catch (MalformedURLException e) {
            throw new DownloadFailure("invalid URL", false, e);
        }
        int redirects = 0;
        while (true) {
            if (!"http".equals(current.getProtocol()) && !"https".equals(current.getProtocol())) {
                throw new DownloadFailure("only http and https URLs are supported", false);
            }
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) current.openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(options.connectTimeoutMillis);
                connection.setReadTimeout(options.readTimeoutMillis);
                connection.setRequestProperty("User-Agent", "anyconstants-source-downloader/1.0");
                connection.setRequestProperty("Accept", "text/csv, text/plain, */*");
                int status = connection.getResponseCode();
                if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                    String location = connection.getHeaderField("Location");
                    if (location == null || location.isEmpty()) {
                        throw new DownloadFailure("HTTP " + status
                                + " redirect has no Location header", false);
                    }
                    if (++redirects > MAX_REDIRECTS) {
                        throw new DownloadFailure("too many redirects", false);
                    }
                    try {
                        current = new URL(current, location);
                    } catch (MalformedURLException e) {
                        throw new DownloadFailure("invalid redirect location '" + location + "'",
                                false, e);
                    }
                    continue;
                }
                if (status < 200 || status >= 300) {
                    boolean retryable = status == 408 || status == 429 || status == 500
                            || status == 502 || status == 503 || status == 504;
                    throw new DownloadFailure("HTTP " + status
                            + (connection.getResponseMessage() == null ? ""
                            : " " + connection.getResponseMessage()), retryable);
                }
                String contentType = connection.getContentType();
                String mediaType = mediaType(contentType);
                if (!"*/*".equals(entry.expectedContentType)
                        && !entry.expectedContentType.equalsIgnoreCase(mediaType)) {
                    throw new DownloadFailure("unexpected Content-Type '" + mediaType
                            + "', expected '" + entry.expectedContentType + "'", false);
                }
                long declaredLength = connection.getContentLengthLong();
                if (declaredLength > entry.maxBytes) {
                    throw new DownloadFailure("response is larger than maxBytes="
                            + entry.maxBytes + " (Content-Length=" + declaredLength + ")", false);
                }
                MessageDigest digest = sha256();
                long bytes = 0L;
                try (InputStream input = connection.getInputStream();
                     OutputStream output = Files.newOutputStream(temp,
                             StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                             StandardOpenOption.WRITE)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = input.read(buffer)) >= 0) {
                        if (read == 0) {
                            continue;
                        }
                        if (bytes + read > entry.maxBytes) {
                            throw new DownloadFailure("response exceeds maxBytes="
                                    + entry.maxBytes, false);
                        }
                        output.write(buffer, 0, read);
                        digest.update(buffer, 0, read);
                        bytes += read;
                    }
                }
                String retrievedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
                return new DownloadedSource(entry.id, entry.url, current.toExternalForm(), entry.file,
                        hex(digest.digest()), bytes, contentType == null ? "" : contentType,
                        retrievedAt, entry.license, entry.notes);
            } catch (DownloadFailure e) {
                throw e;
            } catch (IOException e) {
                throw new DownloadFailure(e.getMessage() == null
                        ? e.getClass().getSimpleName() : e.getMessage(), true, e);
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }
    }

    private static void sleep(long millis, String context) throws IOException {
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while waiting to retry " + context, e);
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available in this JVM.", e);
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            result.append(Character.forDigit((value >>> 4) & 0xF, 16));
            result.append(Character.forDigit(value & 0xF, 16));
        }
        return result.toString();
    }

    private static String mediaType(String contentType) {
        if (contentType == null) {
            return "";
        }
        int semicolon = contentType.indexOf(';');
        String value = semicolon < 0 ? contentType : contentType.substring(0, semicolon);
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static void writeLock(Path lock, List<DownloadedSource> sources) throws IOException {
        StringBuilder content = new StringBuilder();
        content.append(LOCK_HEADER).append('\n');
        for (DownloadedSource source : sources) {
            content.append(source.id).append('\t')
                    .append(clean(source.url)).append('\t')
                    .append(clean(source.finalUrl)).append('\t')
                    .append(clean(source.file)).append('\t')
                    .append(source.sha256).append('\t')
                    .append(source.bytes).append('\t')
                    .append(clean(source.contentType)).append('\t')
                    .append(source.retrievedAt).append('\t')
                    .append(clean(source.license)).append('\t')
                    .append(clean(source.notes)).append('\n');
        }
        GeneratorFiles.writeUtf8(lock, content.toString());
    }

    private static void writeSummary(Path summary, Path plan, Path lock,
                                     List<DownloadedSource> sources) throws IOException {
        StringBuilder content = new StringBuilder();
        content.append("# External sources\n\n");
        content.append("This file is generated by `SourceDownloader` from [`")
                .append(plan.getFileName().toString())
                .append("`](").append(plan.getFileName().toString())
                .append("). Do not edit it by hand.\n\n");
        content.append("The machine-readable download record is [`")
                .append(lock.getFileName().toString()).append("`](")
                .append(lock.getFileName().toString())
                .append("). Raw files are stored at the paths listed below and remain under ")
                .append("their upstream licenses.\n");
        for (DownloadedSource source : sources) {
            content.append("\n## ").append(source.id).append("\n\n");
            content.append("- File: `").append(clean(source.file)).append("`\n");
            content.append("- URL: ").append(markdownLink(source.url)).append("\n");
            if (!source.finalUrl.equals(source.url)) {
                content.append("- Resolved URL: ").append(markdownLink(source.finalUrl)).append("\n");
            }
            content.append("- SHA-256: `").append(source.sha256).append("`\n");
            content.append("- Size: ").append(source.bytes).append(" bytes\n");
            content.append("- Retrieved (UTC): `").append(source.retrievedAt).append("`\n");
            if (!source.license.isEmpty()) {
                content.append("- License: ").append(clean(source.license)).append("\n");
            }
            if (!source.notes.isEmpty()) {
                content.append("- Notes: ").append(clean(source.notes)).append("\n");
            }
        }
        GeneratorFiles.writeUtf8(summary, content.toString());
    }

    private static String markdownLink(String url) {
        String clean = clean(url);
        if (clean.indexOf('>') >= 0 || clean.indexOf(' ') >= 0) {
            return "`" + clean.replace("`", "\\`") + "`";
        }
        return "<" + clean + ">";
    }

    private static String clean(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ');
    }

    private static void validateOptions(Options options) {
        if (options == null) {
            throw new GeneratorException("Download options are required.");
        }
        if (options.connectTimeoutMillis <= 0 || options.readTimeoutMillis <= 0) {
            throw new GeneratorException("Download timeouts must be positive.");
        }
        if (options.retries < 0 || options.retryDelayMillis < 0) {
            throw new GeneratorException("Retry count and delay must not be negative.");
        }
    }

    private static void deleteTemps(List<TempDownload> downloads) {
        for (TempDownload item : downloads) {
            try {
                Files.deleteIfExists(item.temp);
            } catch (IOException ignored) {
                // Best-effort cleanup; the original error is more useful.
            }
        }
    }

    private static void deleteDirectoryQuietly(Path directory) {
        if (directory == null || !Files.exists(directory)) {
            return;
        }
        try {
            Files.walkFileTree(directory, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
                        throws IOException {
                    Files.deleteIfExists(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException exc)
                        throws IOException {
                    Files.deleteIfExists(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException ignored) {
            // Best-effort cleanup of the check directory.
        }
    }

    private static String usage() {
        return "Usage: SourceDownloader --sources <sources.tsv> [--check]"
                + " [--connect-timeout <seconds>] [--read-timeout <seconds>]"
                + " [--retries <count>] [--retry-delay-millis <ms>]";
    }

    public static int execute(String[] args) {
        Path plan = null;
        boolean check = false;
        int connectSeconds = 15;
        int readSeconds = 180;
        int retries = 2;
        long retryDelayMillis = 1000L;
        try {
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if ("--sources".equals(arg)) {
                    if (++i >= args.length) {
                        throw new GeneratorException("Missing value for --sources.");
                    }
                    plan = java.nio.file.Paths.get(args[i]);
                } else if ("--check".equals(arg)) {
                    check = true;
                } else if ("--connect-timeout".equals(arg)) {
                    connectSeconds = parseIntArg(args, ++i, "--connect-timeout");
                } else if ("--read-timeout".equals(arg)) {
                    readSeconds = parseIntArg(args, ++i, "--read-timeout");
                } else if ("--retries".equals(arg)) {
                    retries = parseIntArg(args, ++i, "--retries");
                } else if ("--retry-delay-millis".equals(arg)) {
                    if (++i >= args.length) {
                        throw new GeneratorException("Missing value for --retry-delay-millis.");
                    }
                    try {
                        retryDelayMillis = Long.parseLong(args[i]);
                    } catch (NumberFormatException e) {
                        throw new GeneratorException("--retry-delay-millis must be an integer.");
                    }
                } else if ("--help".equals(arg) || "-h".equals(arg)) {
                    System.out.println(usage());
                    return 0;
                } else {
                    throw new GeneratorException("Unknown argument: " + arg);
                }
            }
            if (plan == null) {
                throw new GeneratorException(usage());
            }
            Options options = new Options(
                    Math.multiplyExact(connectSeconds, 1000),
                    Math.multiplyExact(readSeconds, 1000),
                    retries, retryDelayMillis);
            if (check) {
                CheckResult result = check(plan, options);
                for (CheckState state : result.states) {
                    System.out.println(state.status + "\t" + state.id
                            + (state.detail.isEmpty() ? "" : "\t" + state.detail));
                }
                if (result.hasChanges()) {
                    System.out.println("Source updates or drift detected.");
                    return 2;
                }
                System.out.println("All external sources match " + LOCK_FILE + ".");
                return 0;
            }
            Result result = run(plan, options);
            System.out.println("Downloaded " + result.sources.size() + " source file(s); manifest: "
                    + result.lock);
            return 0;
        } catch (GeneratorException e) {
            System.err.println("error: " + e.getMessage());
            return 1;
        } catch (IOException e) {
            System.err.println("error: " + e.getMessage());
            return 1;
        } catch (ArithmeticException e) {
            System.err.println("error: timeout value is too large.");
            return 1;
        }
    }

    private static int parseIntArg(String[] args, int index, String option) {
        if (index >= args.length) {
            throw new GeneratorException("Missing value for " + option + ".");
        }
        try {
            return Integer.parseInt(args[index]);
        } catch (NumberFormatException e) {
            throw new GeneratorException(option + " must be an integer.");
        }
    }

    public static void main(String[] args) {
        int code = execute(args);
        if (code != 0) {
            System.exit(code);
        }
    }

    public static final class Options {
        final int connectTimeoutMillis;
        final int readTimeoutMillis;
        final int retries;
        final long retryDelayMillis;

        public Options() {
            this(15000, 180000, 2, 1000L);
        }

        public Options(int connectTimeoutMillis, int readTimeoutMillis,
                       int retries, long retryDelayMillis) {
            this.connectTimeoutMillis = connectTimeoutMillis;
            this.readTimeoutMillis = readTimeoutMillis;
            this.retries = retries;
            this.retryDelayMillis = retryDelayMillis;
        }
    }

    public static final class Result {
        public final Path plan;
        public final Path lock;
        public final Path summary;
        public final List<DownloadedSource> sources;

        Result(Path plan, Path lock, Path summary, List<DownloadedSource> sources) {
            this.plan = plan;
            this.lock = lock;
            this.summary = summary;
            this.sources = Collections.unmodifiableList(new ArrayList<DownloadedSource>(sources));
        }
    }

    public static final class CheckResult {
        public final Path plan;
        public final Path lock;
        public final List<CheckState> states;

        CheckResult(Path plan, Path lock, List<CheckState> states) {
            this.plan = plan;
            this.lock = lock;
            this.states = Collections.unmodifiableList(new ArrayList<CheckState>(states));
        }

        public boolean hasChanges() {
            for (CheckState state : states) {
                if (!"UNCHANGED".equals(state.status)) {
                    return true;
                }
            }
            return false;
        }
    }

    public static final class CheckState {
        public final String id;
        public final String status;
        public final String detail;

        CheckState(String id, String status, String detail) {
            this.id = id;
            this.status = status;
            this.detail = detail;
        }
    }

    public static final class DownloadedSource {
        public final String id;
        public final String url;
        public final String finalUrl;
        public final String file;
        public final String sha256;
        public final long bytes;
        public final String contentType;
        public final String retrievedAt;
        public final String license;
        public final String notes;

        DownloadedSource(String id, String url, String finalUrl, String file, String sha256,
                         long bytes, String contentType, String retrievedAt, String license,
                         String notes) {
            this.id = id;
            this.url = url;
            this.finalUrl = finalUrl;
            this.file = file;
            this.sha256 = sha256;
            this.bytes = bytes;
            this.contentType = contentType;
            this.retrievedAt = retrievedAt;
            this.license = license;
            this.notes = notes;
        }
    }

    private static final class DownloadFailure extends IOException {
        final boolean retryable;

        DownloadFailure(String message, boolean retryable) {
            super(message);
            this.retryable = retryable;
        }

        DownloadFailure(String message, boolean retryable, Throwable cause) {
            super(message, cause);
            this.retryable = retryable;
        }
    }

    private static final class Plan {
        final Path plan;
        final Path root;
        final Path lock;
        final Path summary;
        final List<SourceEntry> entries;

        Plan(Path plan, Path root, Path lock, Path summary, List<SourceEntry> entries) {
            this.plan = plan;
            this.root = root;
            this.lock = lock;
            this.summary = summary;
            this.entries = entries;
        }
    }

    private static final class SourceEntry {
        final String id;
        final String url;
        final String file;
        final String expectedContentType;
        final long maxBytes;
        final String license;
        final String notes;

        SourceEntry(String id, String url, String file, String expectedContentType,
                    long maxBytes, String license, String notes) {
            this.id = id;
            this.url = url;
            this.file = file;
            this.expectedContentType = expectedContentType;
            this.maxBytes = maxBytes;
            this.license = license;
            this.notes = notes;
        }
    }

    private static final class LockEntry {
        final String id;
        final String url;
        final String finalUrl;
        final String file;
        final String sha256;

        LockEntry(String id, String url, String finalUrl, String file, String sha256) {
            this.id = id;
            this.url = url;
            this.finalUrl = finalUrl;
            this.file = file;
            this.sha256 = sha256;
        }
    }

    private static final class TempDownload {
        DownloadedSource source;
        final Path temp;
        final Path target;

        TempDownload(DownloadedSource source, Path temp, Path target) {
            this.source = source;
            this.temp = temp;
            this.target = target;
        }
    }
}
