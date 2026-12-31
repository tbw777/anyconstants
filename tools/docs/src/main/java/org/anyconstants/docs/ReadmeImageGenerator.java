package org.anyconstants.docs;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Generates the two data illustrations embedded in the README. The generator
 * reads the current committed holder classes and source manifests so that the
 * statistics in the images cannot silently drift from the source tree.
 *
 * <p>It uses only Java AWT and no third-party graphics library. The companion
 * {@code exportArchitectureDiagram} Gradle task handles the architecture image.
 */
public final class ReadmeImageGenerator {
    private static final Color NAVY = color(0x0F172A);
    private static final Color SLATE = color(0x475569);
    private static final Color MUTED = color(0x64748B);
    private static final Color BACKGROUND = color(0xF8FAFC);
    private static final Color WHITE = color(0xFFFFFF);
    private static final Color BORDER = color(0xCBD5E1);
    private static final Color INDIGO = color(0x4F46E5);
    private static final Color BLUE = color(0x0EA5E9);
    private static final Color AMBER = color(0xF59E0B);
    private static final Color STEEL = color(0x64748B);
    private static final Color GREEN = color(0x059669);
    private static final Color GREEN_BG = color(0xECFDF5);
    private static final Color GREEN_BORDER = color(0x6EE7B7);
    private static final Color RED = color(0xDC2626);
    private static final Color RED_BG = color(0xFEF2F2);
    private static final Color RED_BORDER = color(0xFCA5A5);
    private static final Color LIGHT_BORDER = color(0xE2E8F0);

    private static final Set<String> WEB_AND_NETWORK = new HashSet<String>(Arrays.asList(
            "charset", "http", "mime", "network", "tls", "dns", "quic", "dhcp", "ssh"));
    private static final Set<String> LOCALE_AND_UNICODE = new HashSet<String>(Arrays.asList(
            "locale", "unicode"));
    private static final Set<String> TIME_AND_CURRENCY = new HashSet<String>(Arrays.asList(
            "time", "currency"));

    private static final Pattern PACKAGE = Pattern.compile("^package\\s+([^;]+);",
            Pattern.MULTILINE);

    private final String sans;
    private final String mono;

    private ReadmeImageGenerator() {
        sans = preferredFont("Segoe UI", Font.SANS_SERIF);
        mono = preferredFont("Consolas", Font.MONOSPACED);
    }

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Paths.get(".") : Paths.get(args[0]);
        root = root.toAbsolutePath().normalize();
        Stats stats = Stats.collect(root);
        Path docs = root.resolve("docs");
        Files.createDirectories(docs);

        ReadmeImageGenerator generator = new ReadmeImageGenerator();
        generator.write(generator.coverageImage(stats), docs.resolve("coverage-map.png"));
        generator.write(generator.staticAnalysisImage(), docs.resolve("static-analysis.png"));
        System.out.println("Generated docs/coverage-map.png from " + stats.holders()
                + " holder classes, " + stats.fieldCount() + " constants, "
                + stats.packageFields.size() + " packages, " + stats.profiles()
                + " source profiles and " + stats.sources() + " pinned sources.");
        System.out.println("Generated docs/static-analysis.png.");
    }

    private void write(BufferedImage image, Path target) throws IOException {
        ImageIO.write(image, "png", target.toFile());
    }

    private BufferedImage coverageImage(Stats stats) {
        int width = 1800;
        int height = 1120;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = graphics(image);

        fill(graphics, 0, 0, width, height, BACKGROUND);
        fill(graphics, 0, 0, width, 10, NAVY);
        text(graphics, "anyconstants at a glance", 70, 54, font(Font.BOLD, 50), NAVY);
        text(graphics, "Compile-time values from standards. Every value is inlined by javac at its use site.",
                72, 124, font(Font.PLAIN, 23), SLATE);

        int web = fields(stats, WEB_AND_NETWORK);
        int locale = fields(stats, LOCALE_AND_UNICODE);
        int time = fields(stats, TIME_AND_CURRENCY);
        int core = stats.fieldCount() - web - locale - time;
        int[] values = {web, locale, time, core};
        Color[] colors = {INDIGO, BLUE, AMBER, STEEL};
        int total = stats.fieldCount();

        graphics.setStroke(new BasicStroke(1f));
        double angle = 90.0;
        for (int i = 0; i < values.length; i++) {
            double extent = -360.0 * values[i] / total;
            graphics.setColor(colors[i]);
            graphics.fill(new Arc2D.Double(75, 245, 550, 550, angle, extent, Arc2D.PIE));
            angle += extent;
        }
        fillEllipse(graphics, 190, 360, 320, 320, BACKGROUND);
        center(graphics, format(stats.fieldCount()), 350, 417, font(Font.BOLD, 64), NAVY);
        center(graphics, "public constants", 350, 492, font(Font.PLAIN, 24), SLATE);
        center(graphics, "in " + format(stats.holders()) + " holder classes", 350, 530,
                font(Font.PLAIN, 19), MUTED);

        drawLegendRow(graphics, 80, 850, INDIGO, "Web, network & protocol registries", web);
        drawLegendRow(graphics, 80, 886, BLUE, "Locale & Unicode", locale);
        drawLegendRow(graphics, 80, 922, AMBER, "Time, calendars & currency", time);
        drawLegendRow(graphics, 80, 958, STEEL, "JVM, core & utility", core);

        int px = 760;
        int py = 210;
        roundedPanel(graphics, px, py, 965, 870, 28, WHITE, BORDER, 2);
        fillRoundRect(graphics, px + 45, py + 43, 130, 4, 2, INDIGO);
        text(graphics, "Built from standards", px + 45, py + 66, font(Font.BOLD, 32), NAVY);
        text(graphics, "The large domains are backed by pinned upstream files, not hand-copied tables.",
                px + 45, py + 110, font(Font.PLAIN, 19), SLATE);

        String[][] metrics = {
                {format(stats.sources()), "pinned upstream files (including licenses)"},
                {format(stats.profiles()), "source profiles with row + field contracts"},
                {format(stats.ianaXmlExports), "IANA XML registry groups"},
                {format(stats.packageFields.size()), "topic packages"},
        };
        int my = py + 160;
        for (String[] metric : metrics) {
            text(graphics, metric[0], px + 45, my, font(Font.BOLD, 50), INDIGO);
            text(graphics, metric[1], px + 175, my + 12, font(Font.PLAIN, 22), SLATE);
            my += 80;
        }

        graphics.setColor(LIGHT_BORDER);
        graphics.setStroke(new BasicStroke(2f));
        graphics.drawLine(px + 45, py + 555, px + 920, py + 555);
        text(graphics, "Largest holder domains (fields)", px + 45, py + 580,
                font(Font.BOLD, 22), NAVY);

        List<Map.Entry<String, Integer>> bars = new ArrayList<Map.Entry<String, Integer>>(
                stats.packageFields.entrySet());
        Collections.sort(bars, (left, right) -> {
            int byCount = Integer.compare(right.getValue(), left.getValue());
            return byCount != 0 ? byCount : left.getKey().compareTo(right.getKey());
        });
        Color[] barColors = {INDIGO, BLUE, color(0x7C3AED), color(0x0891B2), color(0x0F766E)};
        int max = bars.isEmpty() ? 1 : bars.get(0).getValue();
        int by = py + 625;
        for (int i = 0; i < bars.size() && i < 5; i++) {
            Map.Entry<String, Integer> bar = bars.get(i);
            text(graphics, bar.getKey(), px + 45, by, font(Font.PLAIN, 18), SLATE);
            int barWidth = Math.max(16, Math.round(440f * bar.getValue() / max));
            fillRoundRect(graphics, px + 200, by + 5, barWidth, 17, 8, barColors[i]);
            text(graphics, format(bar.getValue()), px + 200 + barWidth + 14, by,
                    font(Font.PLAIN, 18), NAVY);
            by += 42;
        }
        return image;
    }

    private BufferedImage staticAnalysisImage() {
        int width = 1800;
        int height = 1140;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = graphics(image);

        fill(graphics, 0, 0, width, height, BACKGROUND);
        fill(graphics, 0, 0, width, 10, NAVY);
        text(graphics, "Close a recurring class of static-analysis findings", 70, 52,
                font(Font.BOLD, 45), NAVY);
        text(graphics, "Use the domain value as a named constant instead of repeating a bare string or number.",
                72, 116, font(Font.PLAIN, 22), SLATE);

        drawAnalysisPanel(graphics, 65, RED, RED_BG, RED_BORDER, "BEFORE  /  RAW LITERALS",
                new String[]{
                        "headers.put(\"Content-Type\",",
                        "            \"application/json\");",
                        "headers.put(\"Accept\", \"application/json\");",
                        "",
                        "if (status == 503) {",
                        "    return response(503);",
                        "}",
                },
                new String[]{
                        "SonarQube / SonarLint S1192 — duplicated string literals",
                        "PMD AvoidDuplicateLiterals — repeated strings",
                        "Checkstyle MultipleStringLiterals — duplicate literals",
                        "SonarQube S109 / Checkstyle MagicNumber — numeric literals",
                        "IntelliJ IDEA / Qodana — duplicate-literal inspections",
                        "SpotBugs · Error Prone · Semgrep · Codacy — related rules",
                },
                false);
        drawAnalysisPanel(graphics, 935, GREEN, GREEN_BG, GREEN_BORDER, "AFTER  /  NAMED CONSTANTS",
                new String[]{
                        "headers.put(HttpHeaderConstants.CONTENT_TYPE,",
                        "    MimeApplicationConstants.APPLICATION_JSON);",
                        "headers.put(HttpHeaderConstants.ACCEPT,",
                        "    MimeApplicationConstants.APPLICATION_JSON);",
                        "",
                        "if (status ==",
                        "    HttpStatusServerErrorConstants.SERVICE_UNAVAILABLE) {",
                        "    return response(HttpStatusServerErrorConstants",
                        "        .SERVICE_UNAVAILABLE);",
                        "}",
                },
                new String[]{
                        "Readable intent: the type and the value are named.",
                        "IDE completion, search and safe rename work.",
                        "No new duplicate-literal or magic-number findings.",
                        "javac still inlines the value at compile time.",
                },
                true);

        fillRoundRect(graphics, 65, 950, 1670, 140, 20, color(0xEFF6FF));
        outlineRoundRect(graphics, 65, 950, 1670, 140, 20, color(0xBFDBFE), 2);
        text(graphics,
                "Why it works: analyzers inspect source-level literals, while javac embeds the compile-time value. "
                        + "Checks on bytecode or generated code can still see that literal.",
                100, 970, font(Font.PLAIN, 18), color(0x1E3A8A));
        text(graphics,
                "Also relevant: SonarLint, Qodana, SpotBugs, Error Prone, Semgrep, Codacy and custom PMD or Checkstyle rulesets.",
                100, 1002, font(Font.PLAIN, 18), color(0x1E3A8A));
        text(graphics,
                "Arbitrary user strings still need their own named constants; the library covers these standard domains.",
                100, 1034, font(Font.PLAIN, 18), color(0x1E3A8A));
        return image;
    }

    private void drawAnalysisPanel(Graphics2D graphics, int x, Color color, Color fillColor,
                                   Color borderColor, String heading, String[] code,
                                   String[] findings, boolean positive) {
        roundedPanel(graphics, x, 195, 800, 730, 26, fillColor, borderColor, 3);
        text(graphics, heading, x + 36, 223, font(Font.BOLD, 25), color);
        graphics.setColor(borderColor);
        graphics.setStroke(new BasicStroke(2f));
        graphics.drawLine(x + 36, 266, x + 764, 266);

        fillRoundRect(graphics, x + 28, 292, 744, 300, 18, WHITE);
        outlineRoundRect(graphics, x + 28, 292, 744, 300, 18, LIGHT_BORDER, 2);
        fillRoundRect(graphics, x + 28, 610, 744, 275, 18, WHITE);
        outlineRoundRect(graphics, x + 28, 610, 744, 275, 18, LIGHT_BORDER, 2);

        int codeSize = 19;
        String[] allCode = code;
        int codeX = x + 45;
        int availableCode = (x + 772) - codeX - 20;
        codeSize = fitSize(mono, Font.PLAIN, codeSize, 14, allCode, availableCode);
        int codeLeading = codeSize + 8;
        for (int i = 0; i < allCode.length; i++) {
            text(graphics, allCode[i], codeX, 318 + i * codeLeading,
                    font(mono, Font.PLAIN, codeSize), NAVY);
        }

        int findingSize = 18;
        int availableFindings = (x + 764) - (x + 140) - 8;
        findingSize = fitSize(sans, Font.PLAIN, findingSize, 12, findings, availableFindings);
        int step = findingSize + 20;
        int fy = 626;
        for (String finding : findings) {
            if (positive) {
                fillEllipse(graphics, x + 35, fy + 9, 24, 24, GREEN);
                center(graphics, "i", x + 47, fy + 10, font(Font.BOLD, 15), WHITE);
            } else {
                fillEllipse(graphics, x + 35, fy + 9, 24, 24, RED);
                center(graphics, "!", x + 47, fy + 10, font(Font.BOLD, 15), WHITE);
            }
            text(graphics, finding, x + 72, fy, font(sans, Font.PLAIN, findingSize),
                    positive ? color(0x065F46) : color(0x991B1B));
            fy += step;
        }
    }

    private void drawLegendRow(Graphics2D graphics, int x, int y, Color color,
                               String label, int value) {
        fillRoundRect(graphics, x, y, 18, 18, 5, color);
        text(graphics, label, x + 30, y - 3, font(Font.PLAIN, 20), SLATE);
        textRight(graphics, format(value), 565, y - 3, font(Font.PLAIN, 20), NAVY);
    }

    private int fields(Stats stats, Set<String> packages) {
        int result = 0;
        for (String packageName : packages) {
            Integer count = stats.packageFields.get(packageName);
            if (count != null) {
                result += count;
            }
        }
        return result;
    }

    private int fitSize(String family, int style, int initial, int minimum,
                        String[] lines, int availableWidth) {
        int size = initial;
        while (size > minimum) {
            Font candidate = font(family, style, size);
            FontMetrics metrics = graphicsStub().getFontMetrics(candidate);
            boolean fits = true;
            for (String line : lines) {
                if (metrics.stringWidth(line) > availableWidth) {
                    fits = false;
                    break;
                }
            }
            if (fits) {
                return size;
            }
            size--;
        }
        return minimum;
    }

    private BufferedImage stubImage;
    private Graphics2D stubGraphics;

    private Graphics2D graphicsStub() {
        if (stubGraphics == null) {
            stubImage = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
            stubGraphics = stubImage.createGraphics();
        }
        return stubGraphics;
    }

    private Graphics2D graphics(BufferedImage image) {
        Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING,
                RenderingHints.VALUE_RENDER_QUALITY);
        graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        return graphics;
    }

    private Font font(int style, int size) {
        return font(sans, style, size);
    }

    private Font font(String family, int style, int size) {
        return new Font(family, style, size);
    }

    private void text(Graphics2D graphics, String value, int x, int top, Font font,
                      Color color) {
        graphics.setFont(font);
        graphics.setColor(color);
        graphics.drawString(value, x, top + graphics.getFontMetrics().getAscent());
    }

    private void textRight(Graphics2D graphics, String value, int right, int top,
                           Font font, Color color) {
        graphics.setFont(font);
        graphics.setColor(color);
        int width = graphics.getFontMetrics().stringWidth(value);
        graphics.drawString(value, right - width, top + graphics.getFontMetrics().getAscent());
    }

    private void center(Graphics2D graphics, String value, int centerX, int top,
                        Font font, Color color) {
        graphics.setFont(font);
        graphics.setColor(color);
        FontMetrics metrics = graphics.getFontMetrics();
        graphics.drawString(value, centerX - metrics.stringWidth(value) / 2,
                top + metrics.getAscent());
    }

    private void fill(Graphics2D graphics, int x, int y, int width, int height, Color color) {
        graphics.setColor(color);
        graphics.fillRect(x, y, width, height);
    }

    private void fillRoundRect(Graphics2D graphics, int x, int y, int width, int height,
                               int arc, Color color) {
        graphics.setColor(color);
        graphics.fill(new RoundRectangle2D.Double(x, y, width, height, arc * 2.0, arc * 2.0));
    }

    private void outlineRoundRect(Graphics2D graphics, int x, int y, int width, int height,
                                  int arc, Color color, int strokeWidth) {
        graphics.setColor(color);
        graphics.setStroke(new BasicStroke(strokeWidth));
        graphics.draw(new RoundRectangle2D.Double(x, y, width, height, arc * 2.0, arc * 2.0));
    }

    private void roundedPanel(Graphics2D graphics, int x, int y, int width, int height,
                              int arc, Color fillColor, Color borderColor, int strokeWidth) {
        graphics.setColor(new Color(15, 23, 42, 18));
        graphics.fill(new RoundRectangle2D.Double(x + 4, y + 6, width, height,
                arc * 2.0, arc * 2.0));
        graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.10f));
        graphics.setColor(Color.BLACK);
        graphics.fill(new RoundRectangle2D.Double(x + 3, y + 5, width, height,
                arc * 2.0, arc * 2.0));
        graphics.setComposite(AlphaComposite.SrcOver);
        fillRoundRect(graphics, x, y, width, height, arc, fillColor);
        outlineRoundRect(graphics, x, y, width, height, arc, borderColor, strokeWidth);
    }

    private void fillEllipse(Graphics2D graphics, int x, int y, int width, int height,
                             Color color) {
        graphics.setColor(color);
        graphics.fillOval(x, y, width, height);
    }

    private static Color color(int rgb) {
        return new Color(rgb);
    }

    private static String format(int value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    private static String preferredFont(String preferred, String fallback) {
        Set<String> available = new HashSet<String>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        return available.contains(preferred) ? preferred : fallback;
    }

    private static final class Stats {
        final Map<String, Integer> packageFields = new TreeMap<String, Integer>();
        final int holders;
        final int fieldCount;
        final int profiles;
        final int sources;
        final int ianaXmlExports;

        private Stats(int holders, int fieldCount, int profiles, int sources,
                      int ianaXmlExports) {
            this.holders = holders;
            this.fieldCount = fieldCount;
            this.profiles = profiles;
            this.sources = sources;
            this.ianaXmlExports = ianaXmlExports;
        }

        static Stats collect(Path root) throws IOException {
            Path sourceRoot = root.resolve("src/main/java");
            final int[] holders = {0};
            final int[] fieldCount = {0};
            final Map<String, Integer> packageFields = new TreeMap<String, Integer>();
            Files.walkFileTree(sourceRoot, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
                        throws IOException {
                    if (!file.getFileName().toString().endsWith(".java")) {
                        return FileVisitResult.CONTINUE;
                    }
                    String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                    if (text.startsWith("// Generated from aggregators.tsv")) {
                        return FileVisitResult.CONTINUE;
                    }
                    holders[0]++;
                    int count = fieldCount(text);
                    fieldCount[0] += count;
                    Matcher matcher = PACKAGE.matcher(text);
                    if (matcher.find()) {
                        String packageName = matcher.group(1);
                        String prefix = "org.anyconstants.";
                        if (packageName.startsWith(prefix)) {
                            String rest = packageName.substring(prefix.length());
                            int dot = rest.indexOf('.');
                            String topic = dot < 0 ? rest : rest.substring(0, dot);
                            Integer previous = packageFields.get(topic);
                            packageFields.put(topic, (previous == null ? 0 : previous) + count);
                        }
                    }
                    return FileVisitResult.CONTINUE;
                }
            });

            int profiles = 0;
            Path profilesDir = root.resolve("constants-sources/profiles");
            if (Files.isDirectory(profilesDir)) {
                try (Stream<Path> paths = Files.walk(profilesDir)) {
                    profiles = (int) paths.filter(path -> path.getFileName().toString()
                            .endsWith(".properties")).count();
                }
            }
            Path lock = root.resolve("constants-sources/sources.lock.tsv");
            int sources = dataRows(lock);
            int ianaXml = 0;
            List<String> lines = Files.readAllLines(root.resolve("constants-sources/sources.tsv"),
                    StandardCharsets.UTF_8);
            for (String line : lines) {
                if (line.trim().isEmpty() || line.trim().startsWith("#")
                        || line.startsWith("id\t")) {
                    continue;
                }
                String[] parts = line.split("\t", -1);
                if (parts.length > 1 && parts[1].startsWith("https://ftp.iana.org/assignments/")
                        && parts[1].endsWith(".xml")) {
                    ianaXml++;
                }
            }

            Stats result = new Stats(holders[0], fieldCount[0], profiles, sources, ianaXml);
            result.packageFields.putAll(packageFields);
            return result;
        }

        private static int dataRows(Path file) throws IOException {
            if (!Files.isRegularFile(file)) {
                return 0;
            }
            int count = 0;
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("id\t")) {
                    continue;
                }
                count++;
            }
            return count;
        }

        private static int fieldCount(String text) {
            int count = 0;
            int index = 0;
            String marker = "    public static final ";
            while ((index = text.indexOf(marker, index)) >= 0) {
                count++;
                index += marker.length();
            }
            return count;
        }

        int holders() {
            return holders;
        }

        int fieldCount() {
            return fieldCount;
        }

        int profiles() {
            return profiles;
        }

        int sources() {
            return sources;
        }
    }
}
