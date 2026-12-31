# anyconstants

**Compile-time constants for Java 8. Inlined by javac at every use site.**

A Java 8 library of named, compile-time constants built from official
registries and reviewed TSV tables.

> **Compile-time by design.** Every exported value is a genuine
> `public static final` primitive or `String` field. `javac` inlines it at the
> use site, so no registry, initialization code, parser or reflection is
> involved. Use anyconstants wherever code still contains an unnamed
> string, number, status code, MIME type, charset, port, locale tag,
> time-zone identifier or other well-defined value—not only inside dedicated
> reference code.

- **38,832 public constants** in **359 holder classes**
- **23 topic packages**
- **163 source profiles**, each with row-count and field-count contracts
- **39 pinned upstream files**, including license texts
- **Compile-time values**, resolved by `javac` at the point of use

The compiled classes in the jar are only holder classes and aggregate aliases:
no registry parser, classpath scan or reflection is involved.

## At a glance

| Metric | Value |
| --- | ---: |
| Public constants in holder classes | 38,832 |
| Holder classes | 359 |
| Aggregate alias classes | 36 |
| Topic packages | 23 |
| Pinned upstream files | 39 |
| Source import profiles | 163 |
| Source adapters | 9 |
| Automated tests | 44 |
| Java source/target | 8 |

![anyconstants coverage](docs/coverage-map.png)

The numbers above exclude aggregate aliases. A field is a compile-time
constant: `javac` embeds its value at use sites, so normal field access does
not initialize the holder class. Holder classes are `final` with private
constructors; they are namespaces, not types to instantiate or implement.

## Use it wherever a value has no name

This is not a reference-only module. If application, library or build code
contains a well-defined value that currently appears as a raw literal, use the
named constant at the point of use instead of introducing another local
`private static final` copy.

- **Intent survives review.** `SERVICE_UNAVAILABLE` says more than `503`.
- **Discovery is built in.** IDE completion exposes values you would otherwise
  have to look up and retype.
- **A whole class of static-analysis findings disappears.** Duplicate string
  literal and magic-number checks have nothing to flag when the value is a
  named constant.
- **Protocol work is less error-prone.** Hex code points, wire numbers, ports,
  cipher suites and language subtags are easy to mistype.
- **Constant expressions.** Values work in `switch` labels and other
  compile-time expression positions without lookup machinery.
- **Data is reproducible.** Every imported table has a pinned upstream file,
  SHA-256 record and profile contract.

### Closed static-analysis findings

![Before and after using named constants: SonarQube, SonarLint, PMD, Checkstyle, IntelliJ IDEA, Qodana, SpotBugs, Error Prone and Semgrep](docs/static-analysis.png)

The benefit is tool-agnostic. Representative Java checks include:

| Analyzer or family | Relevant rules and inspections |
| --- | --- |
| SonarQube, SonarCloud, SonarLint | Java **S1192** duplicate string literals; **S109** magic numbers |
| PMD | `AvoidDuplicateLiterals`, `AvoidLiteralsInIfCondition` |
| Checkstyle | `MultipleStringLiterals`, `MagicNumber` |
| IntelliJ IDEA, Qodana | duplicated-string and magic-number inspections |
| SpotBugs, FindBugs, Error Prone, Semgrep | hard-coded-literal and custom literal rules when enabled |
| Codacy and similar rule aggregators | the underlying Java rules enabled for the project |

These tools only see a symbolic reference after the value is replaced by
`MimeApplicationConstants.APPLICATION_JSON` or
`HttpHeaderConstants.CONTENT_TYPE`. Numeric rules likewise stop treating `503`
as an unexplained literal when it is written as
`HttpStatusServerErrorConstants.SERVICE_UNAVAILABLE`. Exact rule names and IDs
vary by analyzer version and plugin.

This is a source-level benefit and does not suppress analyzers. The library
also does not claim that arbitrary user literals are covered: it provides the
named value, while the consuming code chooses to use it. Because values are
inlined by `javac`, analyzers that inspect bytecode or generated code can still
observe the final literal—that inlining is a deliberate feature of the
compile-time model.

## Install

The build coordinates are:

```text
io.github.tbw777:anyconstants:1.0
```

The project is not published to Maven Central yet. Publish it to your configured
GitHub Packages or external Maven repository, or install it locally:

```powershell
.\gradlew.bat publishToMavenLocal
```

Then use the normal coordinates:

```xml
<dependency>
  <groupId>io.github.tbw777</groupId>
  <artifactId>anyconstants</artifactId>
  <version>1.0</version>
</dependency>
```

The Java package root is `org.anyconstants`, a neutral namespace independent of
the author's GitHub account. For example, HTTP header constants are imported
from `org.anyconstants.http.header.HttpHeaderConstants`. The Maven group ID is
`io.github.tbw777` and is independent of the Java package.

## A practical tour

The examples below use the generated classes directly. They are all ordinary
`public static final` fields, so static imports work as well.

### 1. HTTP responses and media types

```java
import org.anyconstants.charset.CharsetUnicodeConstants;
import org.anyconstants.http.contenttype.HttpContentTypeParameterConstants;
import org.anyconstants.http.header.HttpHeaderConstants;
import org.anyconstants.http.status.HttpStatusServerErrorConstants;
import org.anyconstants.mime.MimeApplicationConstants;

String contentType = MimeApplicationConstants.APPLICATION_PROBLEM_JSON
        + "; " + HttpContentTypeParameterConstants.CHARSET
        + "=" + CharsetUnicodeConstants.UTF_8;

Map<String, String> headers = new LinkedHashMap<>();
headers.put(HttpHeaderConstants.CONTENT_TYPE, contentType);
headers.put(HttpHeaderConstants.ACCEPT, MimeApplicationConstants.APPLICATION_JSON);

int status = HttpStatusServerErrorConstants.SERVICE_UNAVAILABLE;
String statusText = HttpStatusServerErrorConstants.SERVICE_UNAVAILABLE_STR;
```

The status is an `int`, while `SERVICE_UNAVAILABLE_STR` is its wire string.
Use `HttpStatusClientErrorConstants` for 4xx values and
`HttpStatusSuccessConstants` for 2xx values.

### 2. TLS, ALPN and service ports

```java
import org.anyconstants.tls.TlsAlpnProtocolIdConstants;
import org.anyconstants.tls.TlsCipherSuiteConstants;
import org.anyconstants.network.ServiceNameTcpPortConstants;
import org.anyconstants.tls.TlsExtensionTypeConstants;

int port = ServiceNameTcpPortConstants.HTTPS_443;
String alpn = TlsAlpnProtocolIdConstants.HTTP_2_OVER_TLS;
int extension = TlsExtensionTypeConstants.SERVER_NAME;

int selectedCipherSuite = TlsCipherSuiteConstants.TLS_AES_128_GCM_SHA256;
switch (selectedCipherSuite) {
    case TlsCipherSuiteConstants.TLS_AES_128_GCM_SHA256:
    case TlsCipherSuiteConstants.TLS_AES_256_GCM_SHA384:
    case TlsCipherSuiteConstants.TLS_CHACHA20_POLY1305_SHA256:
        // modern AEAD suites from the IANA TLS registry
        break;
    default:
        throw new IllegalArgumentException("Unsupported cipher suite");
}
```

TLS cipher suite values are integer code points (for example,
`TLS_AES_128_GCM_SHA256 == 4865`). The full port tables append the decimal port
to the service name because the same service can appear on several ports and
transport protocols.

### 3. DNS, QUIC and SSH protocol code

```java
import org.anyconstants.dns.DnsResourceRecordTypeConstants;
import org.anyconstants.dns.DnsResponseCodeConstants;
import org.anyconstants.dns.DnssecAlgorithmConstants;
import org.anyconstants.quic.QuicFrameTypeConstants;
import org.anyconstants.ssh.SshEncryptionAlgorithmConstants;

int rrType = DnsResourceRecordTypeConstants.HTTPS;
int rcode = DnsResponseCodeConstants.NXDOMAIN;
int dnssecAlgorithm = DnssecAlgorithmConstants.ED25519;
long quicStreamBase = QuicFrameTypeConstants.STREAM;
String sshCipher = SshEncryptionAlgorithmConstants.AES128_CTR;
```

`QUIC STREAM` is registered as the range `0x08..0x0f`; the constant is its
lower-bound frame type, as documented in the generated table's source comment.
Assigned scalar values from the other registries are emitted directly; common
reserved and unassigned labels are omitted.

### 4. Locale, time, calendars and currency precision

```java
import java.util.Locale;
import org.anyconstants.locale.Bcp47LanguageSubtagConstants;
import org.anyconstants.locale.Bcp47RegionSubtagConstants;
import org.anyconstants.locale.Bcp47ScriptSubtagConstants;
import org.anyconstants.time.CalendarSystemConstants;
import org.anyconstants.time.TimeZoneRegistryConstants;
import org.anyconstants.currency.CurrencyFractionConstants;

Locale locale = Locale.forLanguageTag(
        Bcp47LanguageSubtagConstants.EN + "-"
                + Bcp47ScriptSubtagConstants.LATN + "-"
                + Bcp47RegionSubtagConstants.REGION_US);

String zoneId = TimeZoneRegistryConstants.EUROPE_PARIS;
String calendar = CalendarSystemConstants.ISLAMIC_CIVIL;
int kwdMinorDigits = CurrencyFractionConstants.KWD_DIGITS;
```

The BCP 47 tables cover language, extlang, script, region, variant,
grandfathered and redundant records. `TimeZoneRegistryConstants` contains the
union of the current and historical tzdb identifier files. Currency precision
comes from CLDR's `currencyData.fractions` table, where `KWD_DIGITS` is 3.

### 5. Unicode analysis and emoji

```java
import org.anyconstants.unicode.UnicodeBlockConstants;
import org.anyconstants.unicode.UnicodeEmojiConstants;
import org.anyconstants.unicode.UnicodeGeneralCategoryConstants;
import org.anyconstants.unicode.UnicodeScriptConstants;
import org.anyconstants.math.MeasurementUnitConstants;

int start = UnicodeBlockConstants.BASIC_LATIN_START;                 // 0
int end = UnicodeBlockConstants.BASIC_LATIN_END;                     // 127
String hexEnd = UnicodeBlockConstants.BASIC_LATIN_END_STR;           // "0x7f"
String script = UnicodeScriptConstants.LATIN;                        // "Latn"
String category = UnicodeGeneralCategoryConstants.UPPERCASE_LETTER;  // "Lu"
String emoji = UnicodeEmojiConstants.EMOJI_GRINNING_FACE;
String unit = MeasurementUnitConstants.LENGTH_METER;
```

Unicode block constants include both endpoints and optional hex `_STR` forms.
The canonical emoji table contains all fully-qualified Emoji 16.0 sequences;
the separate component table contains the nine skin-tone components.

### 6. JVM flags, SQL states and payload limits

```java
import java.util.Arrays;
import java.util.List;
import org.anyconstants.file.FileSizeConstants;
import org.anyconstants.jvm.LauncherFlags;
import org.anyconstants.sql.SqlStateConstants;

String sqlState = SqlStateConstants.SYNTAX_ERROR;
long payloadLimit = 64 * FileSizeConstants.BYTES_PER_MIB;
List<String> jvmArgs = Arrays.asList(
        LauncherFlags.XMS + "128m",
        LauncherFlags.XMX + "512m");
```

There are also curated tables for JCA/JWA names, OIDs and key sizes, JVM
launcher/diagnostic flags, regular expressions, encoding alphabets, file
extensions, environment variables and more. See the package overview below for
the exact holder classes.

## What is covered

The library combines reviewed TSV tables with pinned snapshots from standards
organizations. The largest additions are protocol registries that are often
copied manually into projects:

| Area | Pinned upstream data | Main generated classes |
| --- | --- | --- |
| HTTP | IANA HTTP Status Code Registry | `HttpStatus*Constants` |
| TLS | IANA TLS Parameters and TLS Extensions | `TlsCipherSuiteConstants`, `TlsExtensionTypeConstants`, `TlsAlpnProtocolIdConstants` |
| DNS/DNSSEC | IANA DNS Parameters, DNSSEC algorithms, DS, DANE/TLSA, SSHFP, DNSKEY and NSEC3 | `DnsResourceRecordTypeConstants`, `DnsResponseCodeConstants`, `Dane*Constants` |
| QUIC | IANA QUIC Parameters | `QuicVersionConstants`, `QuicTransportParameterConstants`, `QuicFrameTypeConstants` |
| DHCP | IANA BOOTP/DHCP Parameters | `DhcpOptionConstants`, `DhcpMessageTypeConstants` |
| SSH | IANA SSH Parameters | `SshEncryptionAlgorithmConstants`, `SshKeyExchangeAlgorithmConstants`, `SshAgentMessageTypeConstants` |
| MIME/charset | Full IANA Media Types and Character Sets registries | `IanaMediaType*Constants`, `IanaCharsetConstants` |
| URI/ports/TLD | IANA URI Schemes, service-name/port and root-zone registries | `IanaUriSchemeConstants`, `ServiceName*PortConstants`, `IanaRootTldConstants` |
| Locale | IANA Language Subtag Registry (BCP 47) | `Bcp47*SubtagConstants`, `Bcp47GrandfatheredTagConstants` |
| Time | IANA tzdb, CLDR calendar systems | `TimeZoneRegistryConstants`, `CalendarSystemConstants` |
| Unicode | Unicode 16.0 UCD, Emoji 16.0 and CLDR 49.0.0 | `UnicodeBlockConstants`, `UnicodeScriptConstants`, `UnicodeEmojiConstants` |
| Currency | ISO 4217 and CLDR currency fractions | `CurrencyAlphaConstants`, `CurrencyFractionConstants` |

### Visible data highlights

- **1,435** root-zone TLDs, including IDN labels.
- **597** IANA time-zone identifiers after merging current zones, links and
  backward-compatible names.
- **9,303** BCP 47 records: 8,278 languages, 259 extlangs, 225 scripts, 305
  regions, 143 variants, 67 redundant tags and 26 grandfathered tags.
- **3,781** fully-qualified emoji plus **9** component characters from Emoji
  16.0.
- **338** Unicode blocks (start/end pairs with hex string variants), **172**
  scripts and **38** general categories.
- **2,402** IANA media-type registrations across ten top-level trees.
- **11,553** service-name/port constants across TCP, UDP, SCTP, DCCP and
  unspecified-protocol tables.
- **136** holder classes generated from **17** IANA XML registry exports.

The scope is deliberately standards-based. Unofficial datasets of localized
display names are not bundled, and CLDR's localized display strings are not
emitted; only stable identifiers and numeric metadata are used.

## Architecture

![anyconstants architecture](docs/architecture.png)

The build itself reads only local files. A manual `downloadSources` task
refreshes the snapshots and provenance manifests; `checkSources` performs a
read-only comparison against the lock file; `generateConstants` normalizes
inputs through profiles and emits deterministic Java.

Editable diagram source: [docs/architecture.drawio](docs/architecture.drawio).

All README images are reproducible from the repository: `exportArchitectureDiagram`
renders the architecture PNG through the draw.io CLI, while
`generateReadmeIllustrations` derives the coverage and static-analysis images
from the current holder classes and source manifests. Run `generateReadmeImages`
to regenerate all three.

### Source pipeline

The pipeline has three kinds of inputs:

1. **Reviewed TSV tables** under `constants-src/` for hand-curated constants.
2. **Pinned source snapshots** under `constants-sources/external/`, covering TLS,
   DNS, QUIC, DHCP, SSH, URI, character sets, media types, ports, tzdb, BCP 47,
   CLDR, Unicode and the Countries Dataset. It holds CSV, XML, JSON and text
   files.
3. **Profiles** under `constants-sources/profiles/` that declare how each snapshot
   becomes a normalized TSV table.

The normalization layer has nine adapters:

| Adapter | Responsibility |
| --- | --- |
| Tabular CSV | Dialect, columns, transforms and row filters for ordinary CSV/TSV files |
| `IanaXmlFormatAdapter` | Select an IANA subregistry by id, parse its records and normalize scalar values |
| `LanguageSubtagFormatAdapter` | Parse BCP 47 `%%` records and select one record type |
| `TzdbFormatAdapter` | Merge zone/link files and remove duplicate identifiers |
| `UcdBlocksFormatAdapter` | Turn `Blocks.txt` ranges into inclusive start/end constants |
| `UcdPropertyValueAliasesFormatAdapter` | Map Unicode short and long property aliases |
| `EmojiFormatAdapter` | Convert code-point sequences and Unicode short names into constants |
| `JsonKeySetFormatAdapter` | Emit identifier sets from nested CLDR JSON |
| `CldrCurrencyFractionFormatAdapter` | Emit paired minor-unit digits and rounding constants |

Reliability is enforced at three levels:

- Every profile has `expect.rows` and `expect.fields` contracts. A schema or
  selection change fails the import instead of silently changing the API.
- IANA XML parsing is namespace-aware, rejects DOCTYPE/external entities and
  applies explicit scalar, range, filter and collision rules. The strict JSON
  parser rejects duplicate keys, trailing data and excessive nesting.
- Downloads enforce Content-Type and size limits, retry transient failures and
  write through temporary files. A failed download leaves existing snapshots
  and manifests untouched.

The official Language Subtag Registry endpoint currently omits `Content-Type`.
That single source uses the explicitly documented `*/*` plan value; its SHA-256
lock and record/field contracts still verify the payload. See
[constants-sources/README.md](constants-sources/README.md) for the complete profile and
adapter reference.

### Provenance and update checks

Exact URLs, final URLs, local paths, SHA-256 hashes, byte sizes, retrieval
times, content types, licenses and notes are recorded in
[constants-sources/sources.lock.tsv](constants-sources/sources.lock.tsv) and
[constants-sources/SOURCES.md](constants-sources/SOURCES.md). Both are embedded in the
jar together with the license texts and [NOTICE.md](NOTICE.md).

```powershell
# refresh snapshots and manifests (network access)
.\gradlew.bat downloadSources

# compare upstream with the lock file without writing to the workspace
.\gradlew.bat checkSources
```

`checkSources` prints `UNCHANGED`, `CHANGED`, `NEW` or `REMOVED` per source and
exits non-zero when anything drifts.

## Package overview

Counts are public fields in holder classes and include generated `_STR`
variants where present. They do not include aggregate aliases.

| Package | Fields | Contents |
| --- | ---: | --- |
| `charset` | 362 | Charset names, aliases and the full IANA Character Sets table |
| `common` | 130 | Common strings, chars and numbers |
| `country` | 196 | ISO 3166-1 alpha-2, alpha-3 and numeric country codes |
| `crypto` | 312 | JCA/JWA names, OIDs, PEM labels, key sizes and providers |
| `currency` | 429 | ISO 4217 codes and CLDR currency fraction metadata |
| `dhcp` | 287 | BOOTP/DHCP options, message types, statuses and sub-options |
| `dns` | 391 | DNS RR types, RCODEs, DNSSEC, DANE, SSHFP and related registries |
| `encoding` | 86 | Base64/Base32/Base16, BOM, URL and escape constants |
| `file` | 151 | Extensions, file sizes, dots and file-related constants |
| `http` | 991 | Methods, headers, schemes, status codes, HTTP/2, CSP and wire constants |
| `jvm` | 256 | Launcher, memory, GC, JIT, diagnostic, runtime and module flags |
| `locale` | 9,592 | ISO 639 codes, locale tags and complete BCP 47 subtag tables |
| `math` | 363 | Mathematical, IEEE 754, physical-unit and CLDR measurement-unit identifiers |
| `mime` | 3,212 | Curated MIME types plus all IANA media-type trees |
| `network` | 13,731 | Ports, service names, schemes, TLDs, IP ranges and MAC constants |
| `quic` | 102 | QUIC versions, transport parameters, frame types and error codes |
| `regex` | 130 | Common regular-expression patterns |
| `sql` | 129 | SQL type names, limits and SQLSTATE codes |
| `ssh` | 325 | SSH message numbers, algorithms, names and agent protocol values |
| `system` | 193 | System properties, environment variables and line separators |
| `time` | 764 | Units, epochs, formats, patterns, calendar systems and IANA time zones |
| `tls` | 768 | TLS cipher suites, extensions, alerts, groups, ALPN and related values |
| `unicode` | 5,932 | Character constants, blocks, scripts, categories, emoji and CLDR identifiers |

The 36 aggregate classes (`HttpHeaderConstants`, `MimeConstants`,
`NetworkConstants`, `TimeConstants`, and others) re-expose fields from related
holders. They are convenience aliases, not additional data.

## Development

```powershell
# run the complete test suite
.\gradlew.bat test

# normalize all profiles into intermediate TSV tables
.\gradlew.bat importSourceProfiles

# regenerate committed Java sources
.\gradlew.bat generateConstants

# check that committed Java matches the TSV and profiles
.\gradlew.bat verifyConstants

# refresh or verify external snapshots (network; separate tasks)
.\gradlew.bat downloadSources
.\gradlew.bat checkSources

# regenerate all README images (architecture export requires the draw.io CLI)
.\gradlew.bat generateReadmeImages

# regenerate only the two data illustrations (pure Java, no draw.io needed)
.\gradlew.bat generateReadmeIllustrations

# re-export only docs/architecture.png using the draw.io desktop CLI
.\gradlew.bat exportArchitectureDiagram
```

Do not edit files under `src/main/java/` manually. Edit a manual TSV under
`constants-src/`, or change a profile/snapshot under `constants-sources/`, then run
`generateConstants`. Generated TSV lives under `build/` and is not committed.
[`constants-src/README.md`](constants-src/README.md) documents the manual TSV
format.

CI in [.github/workflows/ci.yml](.github/workflows/ci.yml) runs the tests and
`verifyConstants` on JDK 8 and 17. The release workflow in
[.github/workflows/release.yml](.github/workflows/release.yml) tests and
publishes a version from a `v*` tag.

## Design boundaries

Only scalar compile-time values are emitted: primitives and `String`. Values
that cannot be compile-time constants in Java are excluded—for example
`byte[]` values, runtime-computed environment data and mutable collections.
There are no lookup methods, regex builders, encoders or parsers in the jar;
those remain application concerns.

Registry-specific boundaries are intentional:

- Reserved and unassigned rows are filtered by explicit profile rules, and
  range-only rows are not scalar constants. Allocated QUIC frame ranges are the
  deliberate exception: the lower-bound frame type is emitted for values such
  as `ACK` and `STREAM`.
- BCP 47 private-use ranges (`qaa..qtz`, `Qaaa..Qabx`, `QM..QZ`, `XA..XZ`) are
  kept verbatim as `String` range constants rather than expanded.
- The port tables use `SERVICE_PORT` names because service names are not
  globally unique across ports and transport protocols.
- The CLDR `fractions` table only contains currencies with explicit fraction
  data; values not listed there use CLDR's implied defaults and are not
  invented by this library.
- Registries with no allocated rows are not turned into empty classes.

Each profile's row and field counts make these selections reviewable and
detect upstream changes.

## Publishing

```powershell
# local Maven repository
.\gradlew.bat publishToMavenLocal

# version override for a local or CI publication
.\gradlew.bat "-PreleaseVersion=1.0" publish
```

The project publishes the main jar, sources jar, Javadoc jar, POM and Gradle
module metadata. GitHub Packages is enabled by `GITHUB_REPOSITORY`,
`GITHUB_ACTOR` and `GITHUB_TOKEN`; a generic repository is enabled by
`MAVEN_REPO_URL`, `MAVEN_REPO_USERNAME` and `MAVEN_REPO_PASSWORD`. Signing is
enabled by `SIGNING_KEY` and optionally `SIGNING_PASSWORD`.

Pushing a tag such as `v1.0` runs
[.github/workflows/release.yml](.github/workflows/release.yml), which derives
version `1.0`, tests the build and publishes it.

The main, sources and Javadoc jars embed [LICENSE.txt](LICENSE.txt),
[NOTICE.md](NOTICE.md), and the upstream license texts for the Countries
Dataset, Unicode, CLDR and tzdb; the main jar also embeds the source manifests.
For a local release-version override, pass `-PreleaseVersion=<version>`.

## License

The library code and project documentation are licensed under the MIT License;
see [LICENSE.txt](LICENSE.txt). External source data retains its upstream
license as recorded in [constants-sources/SOURCES.md](constants-sources/SOURCES.md),
[constants-sources/sources.lock.tsv](constants-sources/sources.lock.tsv) and
[NOTICE.md](NOTICE.md). Upstream data is used as public registry data or under
the license stated for each file; attribution is provided without implying
endorsement.
