package org.anyconstants.generator;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class SourceDownloaderTest {
    private static final String PLAN_HEADER =
            "id\turl\tfile\texpectedContentType\tmaxBytes\tlicense\tnotes";

    @Rule
    public final TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void downloadsSourcesAndWritesProvenanceManifest() throws Exception {
        final String one = "name,value\nA,1\n";
        final String two = "name,value\nB,2\n";
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/one.csv", exchange -> serve(exchange, one, "text/csv; charset=UTF-8"));
        server.createContext("/two.csv", exchange -> serve(exchange, two, "text/plain"));
        server.createContext("/redirect.csv", exchange -> {
            exchange.getResponseHeaders().add("Location", "/two.csv");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        server.start();
        try {
            Path root = temporary.newFolder("sources").toPath();
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            Path plan = root.resolve("sources.tsv");
            write(plan, PLAN_HEADER + "\n"
                    + "one\t" + base + "/one.csv\texternal/one.csv\ttext/csv\t1048576\tCC0\tFirst source\n"
                    + "redirected\t" + base + "/redirect.csv\texternal/nested/two.csv\ttext/plain\t1048576\tExample license\tRedirected source\n");

            SourceDownloader.Result result = SourceDownloader.run(plan);

            assertEquals(2, result.sources.size());
            assertEquals(one, read(root.resolve("external/one.csv")));
            assertEquals(two, read(root.resolve("external/nested/two.csv")));

            String manifest = read(root.resolve("sources.lock.tsv"));
            String[] lines = manifest.split("\n");
            assertEquals("id\turl\tfinalUrl\tfile\tsha256\tbytes\tcontentType\tretrievedAt\tlicense\tnotes",
                    lines[0]);
            assertEquals(3, lines.length);
            String[] first = lines[1].split("\t", -1);
            assertEquals("one", first[0]);
            assertEquals(base + "/one.csv", first[1]);
            assertEquals(base + "/one.csv", first[2]);
            assertEquals("external/one.csv", first[3]);
            assertEquals(sha256(one), first[4]);
            assertEquals(String.valueOf(one.getBytes(StandardCharsets.UTF_8).length), first[5]);
            assertEquals("text/csv; charset=UTF-8", first[6]);
            assertTrue(first[7].matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z"));
            assertEquals("CC0", first[8]);
            assertEquals("First source", first[9]);

            String[] second = lines[2].split("\t", -1);
            assertEquals("redirected", second[0]);
            assertEquals(base + "/redirect.csv", second[1]);
            assertEquals(base + "/two.csv", second[2]);
            assertEquals("external/nested/two.csv", second[3]);
            assertEquals(sha256(two), second[4]);
            assertEquals("text/plain", second[6]);
            assertEquals("Example license", second[8]);

            String summary = read(root.resolve("SOURCES.md"));
            assertTrue(summary.contains("## one\n"));
            assertTrue(summary.contains("## redirected\n"));
            assertTrue(summary.contains("- File: `external/one.csv`\n"));
            assertTrue(summary.contains("- File: `external/nested/two.csv`\n"));
            assertTrue(summary.contains("- URL: <" + base + "/one.csv>\n"));
            assertTrue(summary.contains("- Resolved URL: <" + base + "/two.csv>\n"));
            assertTrue(summary.contains("- SHA-256: `" + sha256(two) + "`\n"));
            assertTrue(summary.contains("- License: Example license\n"));
            assertTrue(summary.contains("- Notes: Redirected source\n"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void failedDownloadLeavesExistingFilesAndManifestUntouched() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/one.csv", exchange -> serve(exchange, "new content\n", "text/csv"));
        server.createContext("/missing.csv", exchange -> {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        server.start();
        try {
            Path root = temporary.newFolder("sources").toPath();
            Files.createDirectories(root.resolve("external"));
            write(root.resolve("external/one.csv"), "old content\n");
            write(root.resolve("sources.lock.tsv"), "old lock\n");
            write(root.resolve("SOURCES.md"), "old summary\n");
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            Path plan = root.resolve("sources.tsv");
            write(plan, PLAN_HEADER + "\n"
                    + "one\t" + base + "/one.csv\texternal/one.csv\ttext/csv\t1048576\tCC0\tfirst\n"
                    + "missing\t" + base + "/missing.csv\texternal/missing.csv\ttext/csv\t1048576\tCC0\tsecond\n");

            try {
                SourceDownloader.run(plan);
                fail("Expected HTTP failure");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains("HTTP 404"));
            }

            assertEquals("old content\n", read(root.resolve("external/one.csv")));
            assertEquals("old lock\n", read(root.resolve("sources.lock.tsv")));
            assertEquals("old summary\n", read(root.resolve("SOURCES.md")));
            assertFalse(Files.exists(root.resolve("external/missing.csv")));
            List<Path> temporaryFiles = new ArrayList<Path>();
            try (Stream<Path> walk = Files.walk(root)) {
                walk.filter(path -> path.getFileName().toString()
                        .startsWith(".anyconstants-download-")).forEach(temporaryFiles::add);
            }
            assertTrue("Temporary downloads must be cleaned up", temporaryFiles.isEmpty());
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void rejectsInvalidPlanAndUnsafePaths() throws Exception {
        Path root = temporary.newFolder("sources").toPath();
        Path plan = root.resolve("sources.tsv");
        write(plan, PLAN_HEADER + "\n"
                + "a\thttps://example.test/a.csv\t../escape.csv\ttext/csv\t1024\tCC0\tnotes\n");
        try {
            SourceDownloader.run(plan);
            fail("Expected unsafe path failure");
        } catch (GeneratorException expected) {
            assertTrue(expected.getMessage().contains("escapes its root"));
        }

        write(plan, PLAN_HEADER + "\n"
                + "a\tftp://example.test/a.csv\ta.csv\ttext/csv\t1024\tCC0\tnotes\n");
        try {
            SourceDownloader.run(plan);
            fail("Expected protocol failure");
        } catch (GeneratorException expected) {
            assertTrue(expected.getMessage().contains("http or https"));
        }

        write(plan, PLAN_HEADER + "\n"
                + "a\thttps://example.test/a.csv\ta.csv\ttext/csv\t1024\tCC0\tnotes\n"
                + "a\thttps://example.test/b.csv\tb.csv\ttext/csv\t1024\tCC0\tnotes\n");
        try {
            SourceDownloader.run(plan);
            fail("Expected duplicate id failure");
        } catch (GeneratorException expected) {
            assertTrue(expected.getMessage().contains("duplicate source id 'a'"));
        }
        assertFalse(Files.exists(root.resolve("a.csv")));
        assertFalse(Files.exists(root.resolve("b.csv")));
    }

    @Test
    public void enforcesContentTypeAndMaxBytes() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/html.csv", exchange -> serve(exchange, "<html>error</html>", "text/html"));
        server.createContext("/big.txt", exchange -> serve(exchange, "0123456789", "text/plain"));
        server.start();
        try {
            Path root = temporary.newFolder("sources").toPath();
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            Path plan = root.resolve("sources.tsv");
            write(plan, PLAN_HEADER + "\n"
                    + "html\t" + base + "/html.csv\texternal/html.csv\ttext/csv\t1024\tCC0\twrong type\n");
            try {
                SourceDownloader.run(plan);
                fail("Expected content type failure");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains("unexpected Content-Type 'text/html'"));
            }
            assertFalse(Files.exists(root.resolve("external/html.csv")));

            write(plan, PLAN_HEADER + "\n"
                    + "big\t" + base + "/big.txt\texternal/big.txt\ttext/plain\t5\tCC0\ttoo large\n");
            try {
                SourceDownloader.run(plan);
                fail("Expected size failure");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains("maxBytes=5"));
            }
            assertFalse(Files.exists(root.resolve("external/big.txt")));
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void explicitWildcardAcceptsSourceWithoutContentTypeHeader() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/legacy.txt", exchange -> {
            byte[] bytes = "legacy format\n".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(bytes);
            }
            exchange.close();
        });
        server.start();
        try {
            Path root = temporary.newFolder("sources").toPath();
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            Path plan = root.resolve("sources.tsv");
            write(plan, PLAN_HEADER + "\n"
                    + "legacy\t" + base + "/legacy.txt\texternal/legacy.txt"
                    + "\t*/*\t1024\tCC0\tNo Content-Type header\n");

            SourceDownloader.Result result = SourceDownloader.run(plan);

            assertEquals(1, result.sources.size());
            assertEquals("legacy format\n", read(root.resolve("external/legacy.txt")));
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void retriesTransientHttpErrors() throws Exception {
        final AtomicInteger attempts = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/flaky.csv", exchange -> {
            if (attempts.incrementAndGet() <= 2) {
                exchange.sendResponseHeaders(503, -1);
                exchange.close();
            } else {
                serve(exchange, "name,value\nA,1\n", "text/csv");
            }
        });
        server.start();
        try {
            Path root = temporary.newFolder("sources").toPath();
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            Path plan = root.resolve("sources.tsv");
            write(plan, PLAN_HEADER + "\n"
                    + "flaky\t" + base + "/flaky.csv\texternal/flaky.csv\ttext/csv\t1024\tCC0\tretry test\n");

            SourceDownloader.Result result = SourceDownloader.run(plan,
                    new SourceDownloader.Options(1000, 5000, 2, 1L));

            assertEquals(1, result.sources.size());
            assertEquals(3, attempts.get());
            assertEquals("name,value\nA,1\n", read(root.resolve("external/flaky.csv")));
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void checkSourcesDetectsChangesWithoutWriting() throws Exception {
        final AtomicReference<String> content = new AtomicReference<String>("name,value\nA,1\n");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/one.csv", exchange -> serve(exchange, content.get(), "text/csv"));
        server.start();
        try {
            Path root = temporary.newFolder("sources").toPath();
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            Path plan = root.resolve("sources.tsv");
            write(plan, PLAN_HEADER + "\n"
                    + "one\t" + base + "/one.csv\texternal/one.csv\ttext/csv\t1024\tCC0\tcheck test\n");
            SourceDownloader.run(plan);
            String originalLock = read(root.resolve("sources.lock.tsv"));
            String originalFile = read(root.resolve("external/one.csv"));
            String originalSummary = read(root.resolve("SOURCES.md"));

            SourceDownloader.CheckResult unchanged = SourceDownloader.check(plan);
            assertFalse(unchanged.hasChanges());
            assertEquals("UNCHANGED", unchanged.states.get(0).status);

            content.set("name,value\nA,2\n");
            SourceDownloader.CheckResult changed = SourceDownloader.check(plan);
            assertTrue(changed.hasChanges());
            assertEquals("CHANGED", changed.states.get(0).status);
            assertTrue(changed.states.get(0).detail.contains("sha256 "));

            assertEquals(originalLock, read(root.resolve("sources.lock.tsv")));
            assertEquals(originalFile, read(root.resolve("external/one.csv")));
            assertEquals(originalSummary, read(root.resolve("SOURCES.md")));
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void checkSourcesReportsNewAndRemovedSources() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/one.csv", exchange -> serve(exchange, "one\n", "text/csv"));
        server.createContext("/two.csv", exchange -> serve(exchange, "two\n", "text/csv"));
        server.start();
        try {
            Path root = temporary.newFolder("sources").toPath();
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            Path plan = root.resolve("sources.tsv");
            write(plan, PLAN_HEADER + "\n"
                    + "one\t" + base + "/one.csv\texternal/one.csv\ttext/csv\t1024\tCC0\tfirst\n");
            SourceDownloader.run(plan);
            String originalLock = read(root.resolve("sources.lock.tsv"));

            write(plan, PLAN_HEADER + "\n"
                    + "one\t" + base + "/one.csv\texternal/one.csv\ttext/csv\t1024\tCC0\tfirst\n"
                    + "two\t" + base + "/two.csv\texternal/two.csv\ttext/csv\t1024\tCC0\tsecond\n");
            SourceDownloader.CheckResult added = SourceDownloader.check(plan);
            assertEquals(2, added.states.size());
            assertEquals("UNCHANGED", added.states.get(0).status);
            assertEquals("NEW", added.states.get(1).status);
            assertEquals("two", added.states.get(1).id);

            write(plan, PLAN_HEADER + "\n"
                    + "two\t" + base + "/two.csv\texternal/two.csv\ttext/csv\t1024\tCC0\tsecond\n");
            SourceDownloader.CheckResult removed = SourceDownloader.check(plan);
            assertTrue(removed.hasChanges());
            assertEquals("NEW", removed.states.get(0).status);
            assertEquals("two", removed.states.get(0).id);
            assertEquals("REMOVED", removed.states.get(1).status);
            assertEquals("one", removed.states.get(1).id);
            assertEquals(originalLock, read(root.resolve("sources.lock.tsv")));
            assertFalse(Files.exists(root.resolve("external/two.csv")));
        } finally {
            server.stop(0);
        }
    }

    private static void serve(HttpExchange exchange, String content, String contentType)
            throws IOException {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
        exchange.close();
    }

    private static void write(Path file, String content) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static String sha256(String content) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] bytes = digest.digest(content.getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder();
        for (byte value : bytes) {
            result.append(String.format("%02x", value & 0xFF));
        }
        return result.toString();
    }
}
