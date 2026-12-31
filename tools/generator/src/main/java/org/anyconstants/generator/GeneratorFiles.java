package org.anyconstants.generator;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;

final class GeneratorFiles {
    private GeneratorFiles() {
    }

    static String readUtf8(Path file) throws IOException {
        return decode(file, StandardCharsets.UTF_8);
    }

    static String decode(Path file, Charset charset) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        try {
            String text = charset.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
            if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
                text = text.substring(1);
            }
            return text;
        } catch (CharacterCodingException e) {
            throw new IOException("Invalid " + charset.name() + " input in " + file + ": "
                    + e.getMessage(), e);
        }
    }

    static void writeUtf8(Path file, String content) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
    }

    static Path resolveWithin(Path root, String relative, String what) {
        if (relative == null || relative.trim().isEmpty()) {
            throw new GeneratorException(what + " must not be empty.");
        }
        Path base = root.toAbsolutePath().normalize();
        final Path path;
        try {
            path = Paths.get(relative);
        } catch (InvalidPathException e) {
            throw new GeneratorException(what + " is not a valid path: '" + relative + "'.", e);
        }
        if (path.isAbsolute()) {
            throw new GeneratorException(what + " must be relative: '" + relative + "'.");
        }
        Path resolved = base.resolve(path).normalize();
        if (!resolved.startsWith(base) || resolved.equals(base)) {
            throw new GeneratorException(what + " escapes its root directory: '" + relative + "'.");
        }
        return resolved;
    }
}
