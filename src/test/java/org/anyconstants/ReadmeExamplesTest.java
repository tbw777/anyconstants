package org.anyconstants;

import org.anyconstants.charset.CharsetUnicodeConstants;
import org.anyconstants.currency.CurrencyFractionConstants;
import org.anyconstants.dns.DnsResourceRecordTypeConstants;
import org.anyconstants.dns.DnsResponseCodeConstants;
import org.anyconstants.dns.DnssecAlgorithmConstants;
import org.anyconstants.file.FileSizeConstants;
import org.anyconstants.http.contenttype.HttpContentTypeParameterConstants;
import org.anyconstants.http.header.HttpHeaderConstants;
import org.anyconstants.http.status.HttpStatusServerErrorConstants;
import org.anyconstants.jvm.LauncherFlags;
import org.anyconstants.locale.Bcp47LanguageSubtagConstants;
import org.anyconstants.locale.Bcp47RegionSubtagConstants;
import org.anyconstants.locale.Bcp47ScriptSubtagConstants;
import org.anyconstants.math.MeasurementUnitConstants;
import org.anyconstants.mime.MimeApplicationConstants;
import org.anyconstants.network.ServiceNameTcpPortConstants;
import org.anyconstants.quic.QuicFrameTypeConstants;
import org.anyconstants.sql.SqlStateConstants;
import org.anyconstants.ssh.SshEncryptionAlgorithmConstants;
import org.anyconstants.time.CalendarSystemConstants;
import org.anyconstants.time.TimeZoneRegistryConstants;
import org.anyconstants.tls.TlsAlpnProtocolIdConstants;
import org.anyconstants.tls.TlsCipherSuiteConstants;
import org.anyconstants.tls.TlsExtensionTypeConstants;
import org.anyconstants.unicode.UnicodeBlockConstants;
import org.anyconstants.unicode.UnicodeEmojiConstants;
import org.anyconstants.unicode.UnicodeGeneralCategoryConstants;
import org.anyconstants.unicode.UnicodeScriptConstants;
import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.Assert.assertEquals;

/**
 * Compiles the API names used in the README examples against the generated
 * constants and checks their documented values.
 */
public class ReadmeExamplesTest {
    @Test
    public void documentationExamplesCompileAndHaveExpectedValues() {
        String contentType = MimeApplicationConstants.APPLICATION_PROBLEM_JSON
                + "; " + HttpContentTypeParameterConstants.CHARSET
                + "=" + CharsetUnicodeConstants.UTF_8;
        assertEquals("application/problem+json; charset=UTF-8", contentType);

        Map<String, String> headers = new LinkedHashMap<String, String>();
        headers.put(HttpHeaderConstants.CONTENT_TYPE, contentType);
        headers.put(HttpHeaderConstants.ACCEPT, MimeApplicationConstants.APPLICATION_JSON);
        assertEquals("Content-Type", HttpHeaderConstants.CONTENT_TYPE);
        assertEquals(503, HttpStatusServerErrorConstants.SERVICE_UNAVAILABLE);
        assertEquals("503", HttpStatusServerErrorConstants.SERVICE_UNAVAILABLE_STR);

        assertEquals(443, ServiceNameTcpPortConstants.HTTPS_443);
        assertEquals("h2", TlsAlpnProtocolIdConstants.HTTP_2_OVER_TLS);
        assertEquals(0, TlsExtensionTypeConstants.SERVER_NAME);
        assertEquals(4865, TlsCipherSuiteConstants.TLS_AES_128_GCM_SHA256);
        assertEquals("aead", classifyCipherSuite(
                TlsCipherSuiteConstants.TLS_CHACHA20_POLY1305_SHA256));
        assertEquals("other", classifyCipherSuite(0));

        assertEquals(65, DnsResourceRecordTypeConstants.HTTPS);
        assertEquals(3, DnsResponseCodeConstants.NXDOMAIN);
        assertEquals(15, DnssecAlgorithmConstants.ED25519);
        assertEquals(8L, QuicFrameTypeConstants.STREAM);
        assertEquals("aes128-ctr", SshEncryptionAlgorithmConstants.AES128_CTR);

        Locale locale = Locale.forLanguageTag(
                Bcp47LanguageSubtagConstants.EN + "-"
                        + Bcp47ScriptSubtagConstants.LATN + "-"
                        + Bcp47RegionSubtagConstants.REGION_US);
        assertEquals("en", locale.getLanguage());
        assertEquals("Latn", locale.getScript());
        assertEquals("US", locale.getCountry());
        assertEquals("Europe/Paris", TimeZoneRegistryConstants.EUROPE_PARIS);
        assertEquals("islamic-civil", CalendarSystemConstants.ISLAMIC_CIVIL);
        assertEquals(3, CurrencyFractionConstants.KWD_DIGITS);

        assertEquals(0, UnicodeBlockConstants.BASIC_LATIN_START);
        assertEquals(127, UnicodeBlockConstants.BASIC_LATIN_END);
        assertEquals("0x7f", UnicodeBlockConstants.BASIC_LATIN_END_STR);
        assertEquals("Latn", UnicodeScriptConstants.LATIN);
        assertEquals("Lu", UnicodeGeneralCategoryConstants.UPPERCASE_LETTER);
        assertEquals("\uD83D\uDE00", UnicodeEmojiConstants.EMOJI_GRINNING_FACE);
        assertEquals("length-meter", MeasurementUnitConstants.LENGTH_METER);

        assertEquals("42601", SqlStateConstants.SYNTAX_ERROR);
        assertEquals(67108864L, 64 * FileSizeConstants.BYTES_PER_MIB);
        List<String> jvmArgs = Arrays.asList(
                LauncherFlags.XMS + "128m",
                LauncherFlags.XMX + "512m");
        assertEquals(Arrays.asList("-Xms128m", "-Xmx512m"), jvmArgs);
        assertEquals("application/json", headers.get("Accept"));
    }

    private static String classifyCipherSuite(int cipherSuite) {
        switch (cipherSuite) {
            case TlsCipherSuiteConstants.TLS_AES_128_GCM_SHA256:
            case TlsCipherSuiteConstants.TLS_AES_256_GCM_SHA384:
            case TlsCipherSuiteConstants.TLS_CHACHA20_POLY1305_SHA256:
                return "aead";
            default:
                return "other";
        }
    }
}
