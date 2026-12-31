package org.anyconstants.generator;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Extension point for source layouts that cannot be expressed by a tabular
 * profile. Implementations must be public classes with a public no-argument
 * constructor and are selected with {@code format=<fully-qualified-class>}.
 */
public interface SourceFormatAdapter {
    List<SourceField> read(SourceProfile profile, Path sourceFile) throws IOException;
}
