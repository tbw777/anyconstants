# External sources and import profiles

This directory contains pinned external source snapshots and the profiles that
turn them into normalized TSV tables for the generator. Snapshots may be CSV,
TSV, XML, JSON, plain text or tzdb files.
The raw files, download URLs, SHA-256 hashes, retrieval times and licenses are
recorded in [`sources.lock.tsv`](sources.lock.tsv) and the human-readable
[`SOURCES.md`](SOURCES.md).

There are currently **163 profiles** and **39 pinned upstream files** (including
upstream license texts). **136** profiles use the IANA XML adapter; the others
use tabular CSV, the Language Subtag, tzdb, Unicode or CLDR adapters described
below.

## Pipeline

```text
constants-sources/                     constants-src/
  sources.tsv                          manual TSV tables
  external/  (pinned snapshots)        aggregators.tsv
  profiles/                                 │
       │                                    │
       ▼  importSourceProfiles              │
build/generated/constants-sources-tsv/      │
       │                                    │
       └──────────────┬─────────────────────┘
                      ▼  generateConstants
                 src/main/java/
```

`importSourceProfiles` reads local files only and writes normalized TSV to
`build/generated/constants-sources-tsv/`. `generateConstants` and `verifyConstants`
depend on that task and merge the generated TSV with the manual tables from
`constants-src/`.

One constant class has exactly one canonical source: a manual TSV table or a
profile. If both define the same class, the generator fails with a duplicate
class error. Generated TSV is an intermediate build artifact and is not
committed. Generated Java and the downloaded snapshots are committed.

## Downloading and checking sources

`downloadSources` is a separate, manually invoked task:

```powershell
.\gradlew.bat downloadSources
```

It performs network requests and is intentionally **not** part of the build,
`generateConstants` or `verifyConstants`. It reads the hand-maintained
[`sources.tsv`](sources.tsv), downloads every entry, stores the files at their
declared paths, and rewrites `sources.lock.tsv` and `SOURCES.md`. Generation
always works from already-downloaded local files.

`checkSources` performs the same downloads into a temporary directory and
compares the results with `sources.lock.tsv`. It never modifies local files,
the lock file or `SOURCES.md`:

```powershell
.\gradlew.bat checkSources
```

It prints one status per source (`UNCHANGED`, `CHANGED`, `NEW` or `REMOVED`)
and exits with a non-zero code when any upstream update or drift is detected.

`sources.tsv` columns:

```text
id<TAB>url<TAB>file<TAB>expectedContentType<TAB>maxBytes<TAB>license<TAB>notes
```

`expectedContentType` is a media type without parameters and is compared
case-insensitively with the response header before the body is read;
`maxBytes` is a positive byte limit checked against both Content-Length and
the streamed body. The explicit value `*/*` permits a source endpoint that
omits Content-Type; it is used only for the official Language Subtag Registry
endpoint, whose payload is still protected by the SHA-256 lock and by the
adapter's row/field contract.

`sources.lock.tsv` is machine-readable and records:

```text
id<TAB>url<TAB>finalUrl<TAB>file<TAB>sha256<TAB>bytes<TAB>contentType<TAB>retrievedAt<TAB>license<TAB>notes
```

The downloader accepts HTTP and HTTPS, follows redirects, checks HTTP success
and the media type in `expectedContentType`, enforces `maxBytes` (including
against a declared Content-Length) and computes SHA-256 while writing. A
failure does not replace already downloaded files or the manifests.

Downloads retry transient network errors and HTTP 408, 429, 500, 502, 503 and
504 responses. Defaults are a 15-second connect timeout, a 180-second read
timeout, two retries and a one-second delay; the CLI can override them with
`--connect-timeout`, `--read-timeout`, `--retries` and `--retry-delay-millis`.

Files under `external/` are kept byte-for-byte. The repository
`.gitattributes` marks them with `-text`, so Git does not normalize their line
endings and the recorded SHA-256 values remain stable across checkouts.

## Import profiles

A profile is a UTF-8 `key=value` file under `profiles/`. Lines starting with
`#` are comments. Values are trimmed; no escape processing is performed.
Backslashes in regular expressions are therefore written literally. For
character options, `\t` denotes a tab.

Required options are `id`, `source` and `target`. Paths are relative to this
directory (`constants-sources/`); `target` is relative to the generated TSV root
and must point inside a package directory. The optional `format` defaults to
`tabular`.

Every profile declares both `expect.rows` and `expect.fields`. What they count
depends on the adapter:

| Adapter | `expect.rows` | `expect.fields` |
| --- | --- | --- |
| Tabular CSV | Data records before row filtering | Constants after row filtering |
| IANA XML | All records in the selected registry | Constants after filters/range rules/name deduplication |
| Language Subtag | All registry records | Records of the selected `subtag.type` |
| tzdb | Identifiers found before deduplication | Unique identifiers emitted |
| UCD Blocks | Unicode block rows | Start and end fields (before `_STR` variants) |
| UCD property aliases | Rows for the selected property | Emitted alias constants |
| Emoji | Records with the selected status | Unique emitted emoji constants |
| JSON key set | Entries at `json.path` | Entries passing `json.require.field` |
| CLDR currency fractions | Currency entries | `_DIGITS` and `_ROUNDING` fields |

A contract failure reports the profile, source file and observed count. The
upstream file is not changed and generation stops.

### Tabular CSV options

| Option | Default | Meaning |
| --- | --- | --- |
| `encoding` | `UTF-8` | Charset used to decode the CSV. |
| `delimiter` | `,` | Field delimiter; use `\t` for a tab. |
| `quote` | `"` | Quote character, or `none`. |
| `escape` | same as `quote` | Escape character, or `none`. Equal quote/escape means doubled quotes. |
| `header` | `true` | Whether the first non-skipped record is a header. |
| `skip.rows` | `0` | Number of non-empty records to skip before the header or headerless data. |
| `comment.prefix` | none | Skip physical lines beginning with this prefix at a record boundary. Comment markers inside quoted fields are ordinary data. |
| `expect.rows` | optional | Exact number of non-empty data records after comments, `skip.rows` and the header, before row filtering. |
| `expect.fields` | optional | Exact number of constants emitted after `row.include` filtering, before generated `_STR` variants. |
| `expect.columns` | optional | Exact column count; checked on the header and/or every data row. |
| `header.required` | optional | Comma-separated header names that must exist; requires `header=true`. |
| `name.column` | required | Name column: header name, zero-based index (headerless), or `#N` for an explicit index. |
| `value.column` | required | Value column, using the same syntax. |
| `type` | one of `type`/`type.column` | Fixed Java type (`String`, `char`, `boolean`, `byte`, `short`, `int`, `long`, `float`, `double`). |
| `type.column` | | Column containing the Java type per row. |
| `strFormat` | optional | Fixed `strFormat` (`dec`, `iso3`, `hex`). |
| `strFormat.column` | | Column containing `strFormat` per row. |
| `source.title` | optional | Source title copied into generated TSV comments. |
| `source.url` | optional | Source page copied into generated TSV comments. |
| `source.license` | optional | License copied into generated TSV comments. |
| `source.note` | optional | Note copied into generated TSV comments. |

Quoted fields may contain delimiters, doubled quotes and line breaks. Blank
physical lines are ignored. Unknown tabular options are rejected. Source
contract options fail with a file and line reference when an upstream snapshot
stops matching the expected row/column layout.

Names and values support the following ordered transformations:

1. `name.trim` / `value.trim` (`true` or `false`)
2. `name.replace.N.regex` with `name.replace.N.with`, numbered from 1
3. `name.lower` or `name.upper` (`true` or `false`, not both); the same for `value`
4. `name.prefix`, `name.suffix`, `value.prefix` and `value.suffix`

Transformations are field-specific options. For example:

```properties
name.column=Description
name.trim=true
name.replace.1.regex=\s*\([^)]*\)\s*$
name.replace.1.with=
name.replace.2.regex=[^A-Za-z0-9]+
name.replace.2.with=_
name.upper=true
type=int
strFormat=dec
```

Rows can be filtered with `row.filter.column` and either:

- `row.include` — comma-separated filter values; or
- `row.include.file` — one value per line, blank lines and `#` comments ignored.

The two include options are mutually exclusive. Every include value must
match at least one row. `row.filter.ignoreCase=true` compares values
case-insensitively. `row.order=source` keeps source order (default);
`row.order=include` emits rows in the order of the include values.

The column named by `row.filter.column` is compared after trimming, without
applying the name/value transforms.

## Custom adapters

Set `format` to a fully qualified class name to handle a layout that is not a
simple table. The class must implement
[`SourceFormatAdapter`](../tools/generator/src/main/java/org/anyconstants/generator/SourceFormatAdapter.java)
and have a public no-argument constructor. It is loaded from the generator
classpath and returns `List<SourceField>`.

All adapters receive the `SourceProfile` and the local snapshot path. They can
read additional profile options with `profile.option("...")` and
`profile.requiredOption("...")`; their custom options are validated against an
explicit allowlist. The importer still performs identifier, type, value, `_STR`
collision, duplicate-name and escaping validation.

### IANA XML

[`IanaXmlFormatAdapter`](../tools/generator/src/main/java/org/anyconstants/generator/IanaXmlFormatAdapter.java)
selects one registry from an official IANA XML export. The parser is
namespace-aware, disallows DOCTYPE and external entities, and maps registry
records in document order.

| Option | Meaning |
| --- | --- |
| `iana.registry` | Required subregistry id, for example `tls-parameters-4`. |
| `iana.name.fields` | Comma-separated candidate fields for the constant name; first non-empty wins. |
| `iana.value.fields` | Comma-separated candidate fields for the value; first non-empty wins. |
| `iana.filter.field` / `iana.filter.include` | Optional exact-match filter; `(empty)` selects an empty field. |
| `iana.name.require` | If true, records without a name are skipped instead of falling back to the value. |
| `iana.name.collision` | `error`, `suffix` or `skip` for normalized-name collisions. |
| `iana.name.javaSafe` | Prefix names that start with a non-identifier character with `VALUE_`. |
| `iana.name.skip.regex` | Skip records whose raw name matches; used for reserved/unassigned labels. |
| `iana.value.suffixNames` | Append the normalized value to every name; used by port profiles. |
| `iana.range.bound` | `none`, `lower` or `upper` for values such as `0x08-0x0f`. The QUIC frame profile uses `lower`; most profiles leave range rows out. |

Numeric values may be decimal, hexadecimal, a comma-separated byte pair such
as `0x13,0x01`, or a simple range when `iana.range.bound` is set. Values that
cannot be represented by the requested Java integer type, and every range when
the bound is `none`, are skipped. Names are transformed with the shared
`name.*` options; `value.*` options run before numeric parsing. IANA XML
profiles add no lookup code to the generated library.

### Language Subtag Registry

[`LanguageSubtagFormatAdapter`](../tools/generator/src/main/java/org/anyconstants/generator/LanguageSubtagFormatAdapter.java)
parses the BCP 47 `%%` record format. `subtag.type` selects `language`,
`extlang`, `script`, `region`, `variant`, `grandfathered` or `redundant`.
Folded description lines are joined, `Subtag` or `Tag` supplies the constant
value, and private-use range entries such as `qaa..qtz` are preserved as
literal `String` values. `subtag.name.javaSafe` applies the same identifier
safety rule as the IANA adapter.

### tzdb

[`TzdbFormatAdapter`](../tools/generator/src/main/java/org/anyconstants/generator/TzdbFormatAdapter.java)
reads `zone.tab`, `zone1970.tab`, `zonenow.tab`, `backward` and `etcetera`.
`tzdb.extra.files` is a comma-separated list of additional files relative to
this directory; the primary is `source=`. Zone tables, `Zone`/`Link` lines and
`Rule` continuations are recognized explicitly. Duplicate identifiers are
removed. The profile transforms `/`, `+` and `-` so that `Etc/GMT+1` and
`Etc/GMT-1` keep distinct constant names.

### Unicode

- [`UcdBlocksFormatAdapter`](../tools/generator/src/main/java/org/anyconstants/generator/UcdBlocksFormatAdapter.java)
  parses `0000..007F; Block Name` rows and emits `NAME_START` and `NAME_END`.
  The optional `strFormat=hex` adds the generated hex `_STR` variants.
- [`UcdPropertyValueAliasesFormatAdapter`](../tools/generator/src/main/java/org/anyconstants/generator/UcdPropertyValueAliasesFormatAdapter.java)
  selects one `ucd.property` (for example `gc` or `sc`); the long alias becomes
  the constant name and the short alias becomes the value.
- [`EmojiFormatAdapter`](../tools/generator/src/main/java/org/anyconstants/generator/EmojiFormatAdapter.java)
  parses `emoji-test.txt`, keeps the configured `emoji.status` and converts
  code-point sequences to Java strings. Identical short names get a deterministic
  code-point suffix.

### JSON / CLDR

- [`JsonKeySetFormatAdapter`](../tools/generator/src/main/java/org/anyconstants/generator/JsonKeySetFormatAdapter.java)
  emits the keys of one nested object selected by `json.path`. Optional
  `json.value.field` takes a string field from each child object, and
  `json.require.field` filters entries that lack a non-empty field.
- [`CldrCurrencyFractionFormatAdapter`](../tools/generator/src/main/java/org/anyconstants/generator/CldrCurrencyFractionFormatAdapter.java)
  reads CLDR `currencyData.fractions` and emits paired `_DIGITS` and
  `_ROUNDING` integer constants.

Both use the package-private strict JSON parser: duplicate keys, trailing data,
invalid numbers, unescaped control characters and nesting deeper than 256 are
rejected.

## Current source families

- **IANA HTTP Status Code Registry** — HTTP status classes; the CSV snapshot is
  imported through tabular profiles.
- **IANA XML exports** — TLS Parameters and TLS Extensions; DNS Parameters,
  DNSSEC algorithms, DS digest types, DANE/TLSA, SSHFP, DNSKEY and NSEC3; QUIC;
  BOOTP/DHCP; SSH; URI Schemes; Character Sets; Media Types; and the Service
  Name and Port Number Registry.
- **IANA Language Subtag Registry** — complete BCP 47 subtag tables, split by
  record type.
- **IANA time zone database** — complete set of 597 zone/link identifiers after
  merging five official files.
- **IANA Root Zone Database** — all 1,435 current TLDs.
- **Unicode 16.0 UCD and Emoji 16.0** — blocks, scripts, general categories,
  canonical emoji sequences and components.
- **Unicode CLDR 49.0.0** — script codes, numbering systems, calendar systems,
  currency fractions, unit-id components and measurement-unit identifiers.
- **Countries Dataset by Brandon Himpfen (MIT)** — ISO 3166-1 alpha-2, alpha-3
  and numeric codes; upstream license stored alongside the snapshot.

Registries with no allocated rows in the current snapshots (for example
NSEC3PARAM flags and empty source subtrees) are not turned into empty classes.
Most reserved and unassigned labels are filtered out by explicit profile rules;
named historical or private-use assignments remain available, and range-only
rows need an explicit mapping such as the QUIC frame-type lower bound. See
[NOTICE.md](../NOTICE.md) for the data-policy details.

## Licensing

External files remain under their upstream licenses. The Countries Dataset is
distributed under the MIT License; its upstream license text is stored at
`external/brandonhimpfen-countries/LICENSE.txt`. IANA protocol registry data is
recorded as public registry data. IANA tzdb files are public domain as stated
in `external/iana/time-zones/LICENSE.txt`. Unicode and CLDR snapshots use the
Unicode License V3; the texts are at `external/unicode/LICENSE.txt` and
`external/cldr/LICENSE.txt`.

The build embeds the project license, [NOTICE.md](../NOTICE.md), all four
upstream license texts under `META-INF/licenses/` and — in the main jar —
`SOURCES.md` and `sources.lock.tsv` under `META-INF/anyconstants/`.

See [`SOURCES.md`](SOURCES.md) for the complete per-file record and
[`NOTICE.md`](../NOTICE.md) for attribution and transformation details.
