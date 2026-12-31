package org.anyconstants.generator;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Reads an IANA XML registry export (the machine-readable format published
 * under ftp.iana.org/assignments) and selects one subregistry by id.
 *
 * <p>All registries in the chosen IANA registry group are loaded from a single
 * committed snapshot. Records whose numeric value is a range, or whose value
 * cannot be represented by the requested Java integer type, are intentionally
 * skipped; the profile's {@code expect.fields} contract makes that selection
 * explicit and detects upstream layout changes.
 */
public final class IanaXmlFormatAdapter implements SourceFormatAdapter {
    private static final String IANA_NAMESPACE = "http://www.iana.org/assignments";
    private static final String EMPTY_VALUE = "(empty)";
    private static final Set<String> OPTIONS = new HashSet<String>(Arrays.asList(
            "iana.registry", "iana.name.fields", "iana.value.fields",
            "iana.filter.field", "iana.filter.include",
            "iana.name.require", "iana.name.collision", "iana.name.javaSafe",
            "iana.value.suffixNames", "iana.name.skip.regex", "iana.range.bound"));

    @Override
    public List<SourceField> read(SourceProfile profile, Path sourceFile) throws IOException {
        SourceAdapterSupport.validateOptions(profile, OPTIONS);
        String registryId = SourceAdapterSupport.requireNonEmpty(profile, "iana.registry");
        FieldType type = FieldType.parse(profile.requiredOption("type"));
        String strFormat = profile.option("strFormat") == null ? "" : profile.option("strFormat");
        FieldTransform nameTransform = FieldTransform.parse(profile, "name");
        FieldTransform valueTransform = FieldTransform.parse(profile, "value");
        List<String> nameFields = fields(profile, "iana.name.fields",
                "description,name,type,mnemonic,meaning,flag,method,error,identifier");
        List<String> valueFields = fields(profile, "iana.value.fields",
                "value,type,name,number,bit,version,prefix");
        boolean nameRequired = profile.booleanOption("iana.name.require", false);
        boolean suffixNames = profile.booleanOption("iana.value.suffixNames", false);
        boolean javaSafe = profile.booleanOption("iana.name.javaSafe", false);
        Pattern skipName = nameSkipPattern(profile);
        String rangeBound = profile.option("iana.range.bound") == null
                ? "none" : profile.option("iana.range.bound");
        if (!"none".equals(rangeBound) && !"lower".equals(rangeBound)
                && !"upper".equals(rangeBound)) {
            throw new GeneratorException(profile.location()
                    + ": iana.range.bound must be 'none', 'lower' or 'upper'.");
        }
        String collision = profile.option("iana.name.collision") == null
                ? "error" : profile.option("iana.name.collision");
        if (!"error".equals(collision) && !"suffix".equals(collision)
                && !"skip".equals(collision)) {
            throw new GeneratorException(profile.location()
                    + ": iana.name.collision must be 'error', 'suffix' or 'skip'.");
        }

        List<String> filterValues = filterValues(profile);
        Document document = parseXml(profile, sourceFile);
        Element registry = findRegistry(profile, document, registryId);
        List<Element> records = directChildren(registry, null, "record");
        SourceAdapterSupport.checkRows(profile, records.size());

        List<SourceField> result = new ArrayList<SourceField>();
        Map<String, SourceField> byName = new LinkedHashMap<String, SourceField>();
        for (int i = 0; i < records.size(); i++) {
            Element record = records.get(i);
            Map<String, List<String>> values = recordValues(record);
            if (!matchesFilter(profile, values, filterValues)) {
                continue;
            }
            String rawValue = first(values, valueFields);
            if (rawValue == null) {
                continue;
            }
            String rawName = first(values, nameFields);
            if (rawName == null) {
                if (nameRequired) {
                    continue;
                }
                rawName = rawValue;
            }
            if (skipName != null && skipName.matcher(rawName).find()) {
                continue;
            }

            String value = valueTransform.apply(rawValue);
            String scalar = type.isInteger() ? integerScalar(value, type, rangeBound) : value;
            if (scalar == null) {
                continue;
            }
            String name = nameTransform.apply(rawName);
            if (suffixNames) {
                name = name + "_" + SourceAdapterSupport.identifierSuffix(scalar);
            }
            name = SourceAdapterSupport.ensureIdentifier(name, javaSafe, profile,
                    "IANA record " + (i + 1));
            SourceField field = new SourceField(name, type.javaName(), scalar, strFormat, i + 1);
            addField(profile, result, byName, field, collision, records.size());
        }
        if (result.isEmpty()) {
            throw new GeneratorException(profile.location()
                    + ": IANA registry '" + registryId + "' produced no constants.");
        }
        SourceAdapterSupport.checkFields(profile, result.size());
        return result;
    }

    private static Pattern nameSkipPattern(SourceProfile profile) {
        String regex = profile.option("iana.name.skip.regex");
        if (regex == null) {
            return null;
        }
        if (regex.isEmpty()) {
            throw new GeneratorException(profile.location()
                    + ": iana.name.skip.regex must not be empty.");
        }
        try {
            return Pattern.compile(regex);
        } catch (PatternSyntaxException e) {
            throw new GeneratorException(profile.location()
                    + ": invalid iana.name.skip.regex: " + e.getDescription());
        }
    }

    private static List<String> fields(SourceProfile profile, String option, String defaults) {
        String value = profile.option(option) == null ? defaults : profile.option(option);
        List<String> result = new ArrayList<String>();
        Set<String> seen = new LinkedHashSet<String>();
        for (String part : value.split(",", -1)) {
            String field = part.trim();
            if (field.isEmpty() || !seen.add(field)) {
                throw new GeneratorException(profile.location() + ": option '" + option
                        + "' must contain unique, non-empty comma-separated field names.");
            }
            result.add(field);
        }
        return result;
    }

    private static List<String> filterValues(SourceProfile profile) {
        boolean hasField = profile.hasOption("iana.filter.field");
        boolean hasInclude = profile.hasOption("iana.filter.include");
        if (hasField != hasInclude) {
            throw new GeneratorException(profile.location()
                    + ": iana.filter.field and iana.filter.include must be used together.");
        }
        List<String> result = new ArrayList<String>();
        if (!hasInclude) {
            return result;
        }
        String field = SourceAdapterSupport.requireNonEmpty(profile, "iana.filter.field");
        String include = profile.option("iana.filter.include");
        if (include.isEmpty()) {
            throw new GeneratorException(profile.location()
                    + ": option 'iana.filter.include' must not be empty.");
        }
        Set<String> seen = new LinkedHashSet<String>();
        for (String part : include.split(",", -1)) {
            String value = part.trim();
            if (value.isEmpty() || !seen.add(value)) {
                throw new GeneratorException(profile.location()
                        + ": option 'iana.filter.include' must contain unique, non-empty values.");
            }
            result.add(value);
        }
        return result;
    }

    private static boolean matchesFilter(SourceProfile profile, Map<String, List<String>> values,
                                         List<String> filterValues) {
        if (filterValues.isEmpty()) {
            return true;
        }
        String field = profile.requiredOption("iana.filter.field");
        String actual = first(values, Arrays.asList(field));
        if (actual == null) {
            actual = EMPTY_VALUE;
        }
        for (String wanted : filterValues) {
            if (actual.equals(wanted)) {
                return true;
            }
        }
        return false;
    }

    private static void addField(SourceProfile profile, List<SourceField> result,
                                 Map<String, SourceField> byName, SourceField field,
                                 String collision, int recordCount) {
        SourceField existing = byName.get(field.name);
        if (existing == null) {
            byName.put(field.name, field);
            result.add(field);
            return;
        }
        if (sameValue(existing, field)) {
            return;
        }
        if ("error".equals(collision)) {
            throw new GeneratorException(profile.location() + ": duplicate constant name '"
                    + field.name + "' at IANA record " + field.line
                    + "; set iana.name.collision=suffix or skip.");
        }
        if ("skip".equals(collision)) {
            return;
        }
        String base = field.name + "_" + SourceAdapterSupport.identifierSuffix(field.value);
        String candidate = base;
        int counter = 2;
        while (true) {
            SourceField previous = byName.get(candidate);
            if (previous == null) {
                SourceField replacement = new SourceField(candidate, field.type, field.value,
                        field.strFormat, field.line);
                byName.put(candidate, replacement);
                result.add(replacement);
                return;
            }
            if (sameValue(previous, field)) {
                return;
            }
            candidate = base + "_" + counter++;
            if (counter > recordCount + 2) {
                throw new GeneratorException(profile.location()
                        + ": unable to resolve duplicate IANA constant name for '"
                        + field.name + "'.");
            }
        }
    }

    private static boolean sameValue(SourceField left, SourceField right) {
        return left.type.equals(right.type) && left.value.equals(right.value)
                && left.strFormat.equals(right.strFormat);
    }

    private static String first(Map<String, List<String>> values, List<String> fields) {
        for (String field : fields) {
            List<String> candidates = values.get(field);
            if (candidates == null) {
                continue;
            }
            for (String candidate : candidates) {
                if (!candidate.isEmpty()) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private static Map<String, List<String>> recordValues(Element record) {
        Map<String, List<String>> result = new LinkedHashMap<String, List<String>>();
        NodeList children = record.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            String name = node.getLocalName() == null ? node.getNodeName() : node.getLocalName();
            String value = SourceAdapterSupport.collapseWhitespace(node.getTextContent());
            List<String> list = result.get(name);
            if (list == null) {
                list = new ArrayList<String>();
                result.put(name, list);
            }
            list.add(value);
        }
        return result;
    }

    private static String integerScalar(String raw, FieldType type, String rangeBound) {
        String value = raw.replaceAll("\\s+", "");
        if (value.isEmpty()) {
            return null;
        }
        int dash = value.indexOf('-');
        if (dash > 0 && dash < value.length() - 1 && value.indexOf('-', dash + 1) < 0) {
            String lower = integerScalar(value.substring(0, dash), type, "none");
            String upper = integerScalar(value.substring(dash + 1), type, "none");
            if (lower == null || upper == null
                    || new BigInteger(lower).compareTo(new BigInteger(upper)) > 0) {
                return null;
            }
            if ("lower".equals(rangeBound)) {
                return lower;
            }
            if ("upper".equals(rangeBound)) {
                return upper;
            }
            return null;
        }
        BigInteger parsed;
        try {
            if (value.matches("0[xX][0-9A-Fa-f]+")) {
                parsed = new BigInteger(value.substring(2), 16);
            } else if (value.matches("[0-9]+")) {
                parsed = new BigInteger(value, 10);
            } else if (value.matches("(0[xX][0-9A-Fa-f]{1,2},)+0[xX][0-9A-Fa-f]{1,2}")) {
                String[] parts = value.split(",");
                StringBuilder hex = new StringBuilder(parts.length * 2);
                for (String part : parts) {
                    String digits = part.substring(2);
                    if (digits.length() == 1) {
                        hex.append('0');
                    }
                    hex.append(digits);
                }
                parsed = new BigInteger(hex.toString(), 16);
            } else {
                return null;
            }
        } catch (NumberFormatException e) {
            return null;
        }
        BigInteger maximum;
        switch (type) {
            case BYTE:
                maximum = BigInteger.valueOf(Byte.MAX_VALUE);
                break;
            case SHORT:
                maximum = BigInteger.valueOf(Short.MAX_VALUE);
                break;
            case INT:
                maximum = BigInteger.valueOf(Integer.MAX_VALUE);
                break;
            case LONG:
                maximum = BigInteger.valueOf(Long.MAX_VALUE);
                break;
            default:
                return null;
        }
        if (parsed.signum() < 0 || parsed.compareTo(maximum) > 0) {
            return null;
        }
        return parsed.toString();
    }

    private static Element findRegistry(SourceProfile profile, Document document, String id) {
        Element root = document.getDocumentElement();
        List<Element> candidates = new ArrayList<Element>();
        if ("registry".equals(localName(root))) {
            candidates.add(root);
        }
        NodeList nodes = document.getElementsByTagNameNS(documentNamespace(root), "registry");
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE && node != root) {
                candidates.add((Element) node);
            }
        }
        Element match = null;
        for (Element candidate : candidates) {
            if (id.equals(candidate.getAttribute("id"))) {
                if (match != null) {
                    throw new GeneratorException(profile.location()
                            + ": IANA registry id '" + id + "' is ambiguous.");
                }
                match = candidate;
            }
        }
        if (match == null) {
            throw new GeneratorException(profile.location() + ": IANA registry '" + id
                    + "' was not found in " + profile.source() + ".");
        }
        return match;
    }

    private static String documentNamespace(Element root) {
        return root.getNamespaceURI() == null ? IANA_NAMESPACE : root.getNamespaceURI();
    }

    private static String localName(Node node) {
        return node.getLocalName() == null ? node.getNodeName() : node.getLocalName();
    }

    private static List<Element> directChildren(Element parent, String namespace, String name) {
        List<Element> result = new ArrayList<Element>();
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node.getNodeType() != Node.ELEMENT_NODE || !name.equals(localName(node))) {
                continue;
            }
            if (namespace != null && !namespace.equals(node.getNamespaceURI())) {
                continue;
            }
            result.add((Element) node);
        }
        return result;
    }

    private static Document parseXml(SourceProfile profile, Path file) throws IOException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        try {
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd",
                    false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            DocumentBuilder builder = factory.newDocumentBuilder();
            try (InputStream input = Files.newInputStream(file)) {
                return builder.parse(input);
            }
        } catch (ParserConfigurationException e) {
            throw new GeneratorException(profile.location()
                    + ": cannot configure a secure XML parser: " + e.getMessage(), e);
        } catch (SAXException e) {
            throw new GeneratorException(profile.location() + ": invalid IANA XML in "
                    + profile.source() + ": " + e.getMessage(), e);
        }
    }
}
