# Third-party notices

This project creates compile-time Java constants from snapshots of the sources
listed below. Exact download URLs, immutable local paths, SHA-256 checksums,
retrieval times and per-file license notes are recorded in
[`constants-sources/sources.lock.tsv`](constants-sources/sources.lock.tsv) and
[`constants-sources/SOURCES.md`](constants-sources/SOURCES.md). Both manifests, this
notice and the applicable license texts are included in the published jar.

The transformations are deliberately mechanical: registry records are mapped
to valid Java identifiers and scalar values, ranges and labels that cannot be
represented safely are skipped or documented, and no endorsement by any
upstream body is implied.

## Countries Dataset

The country tables are derived from the **Countries Dataset** by Brandon
Himpfen, distributed under the MIT License:

- https://github.com/brandonhimpfen/countries
- License text: `constants-sources/external/brandonhimpfen-countries/LICENSE.txt`
- Jar resource: `META-INF/licenses/countries-dataset-LICENSE.txt`

The upstream CSV snapshot is filtered to the country list declared by
`constants-sources/lists/country-codes.txt`; `alpha_2`, `alpha_3` and `numeric`
columns are mapped to constant names and values. Values are emitted as Java
`String` or `int` constants, with `strFormat=iso3` used for zero-padded numeric
strings.

## IANA protocol registries and root-zone data

Protocol parameter tables are derived from XML and CSV exports published by the
Internet Assigned Numbers Authority on the official IANA sites, including:

- TLS Parameters and TLS Extensions;
- DNS Parameters, DNSSEC algorithm numbers, DS digest types, DANE/TLSA, SSHFP,
  DNSKEY flags and NSEC3 parameters;
- QUIC, BOOTP/DHCP and SSH parameters;
- URI Schemes, Character Sets and Media Types;
- Service Name and Transport Protocol Port Number Registry;
- HTTP Status Codes;
- Language Subtag Registry (BCP 47);
- IANA Root Zone Database TLD list.

Exact registry identifiers and source URLs are recorded per profile and in the
source manifests. IANA protocol registry data is used as public registry data,
consistent with the [ICANN/IETF guidance on using IANA protocol parameter
data](https://www.icann.org/en/announcements/details/icann-and-ietf-publish-guidance-on-how-to-use-iana-protocol-parameter-data-10-11-2021-en).

The HTTP and TLS/DNS/QUIC/DHCP/SSH tables keep their original registry
meanings. Names are normalized for Java. Most reserved and unassigned labels
are filtered out by explicit profile rules; named historical or private-use
assignments that remain in a registry stay available as constants. Range-only
rows are skipped except where a profile maps them deliberately: the QUIC
frame-type table uses the lower-bound frame type for allocated ranges such as
ACK and STREAM. Port constants append the decimal port to the service name
because the same service name can be registered for several ports and
protocols. Language Subtag Registry private-use ranges are preserved as literal
range strings. No lookup tables or generated methods are added.

## IANA Time Zone Database

The complete time-zone identifier tables are derived from `zone.tab`,
`zone1970.tab`, `zonenow.tab`, `backward` and `etcetera` in the IANA tzdb.
Duplicates across those files are removed. The tzdb files are public domain as
described in the distributed LICENSE:

- License text: `constants-sources/external/iana/time-zones/LICENSE.txt`
- Jar resource: `META-INF/licenses/tzdb-LICENSE.txt`

## Unicode, CLDR and Emoji

Unicode script, block, category, numbering-system, calendar, unit, currency
fraction and emoji tables are derived from Unicode Character Database 16.0.0,
Emoji 16.0 and CLDR 49.0.0 (CLDR JSON) snapshots. Unicode data and CLDR data are
distributed under the Unicode License V3:

- Unicode license text: `constants-sources/external/unicode/LICENSE.txt`
- CLDR JSON license text: `constants-sources/external/cldr/LICENSE.txt`
- Jar resources: `META-INF/licenses/unicode-LICENSE.txt` and
  `META-INF/licenses/cldr-LICENSE.txt`

Only stable identifiers and numeric metadata are emitted. Localized display
strings in the CLDR data are not emitted; the English units file is used only
to enumerate unit identifiers.

The source snapshots are pinned by URL or commit and verified by SHA-256.
See [`constants-sources/SOURCES.md`](constants-sources/SOURCES.md) for every file and
its exact version/retrieval date.
