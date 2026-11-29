package com.tunturo.app.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

/**
 * Les racines livrees avec l'application pour les fonds dont Android 12 ne connait pas l'autorite : ce sont
 * bien celles du magasin Mozilla (empreintes), encore valides, et la configuration reseau les donne a ces
 * hotes-la seulement.
 */
class BundledRootCertificatesTest {
    private val resources = File("src/main/res")

    private fun certificate(name: String): X509Certificate =
        File(resources, "raw/$name.pem").inputStream().use {
            CertificateFactory.getInstance("X.509").generateCertificate(it) as X509Certificate
        }

    private fun sha256(certificate: X509Certificate): String =
        MessageDigest.getInstance("SHA-256").digest(certificate.encoded).joinToString("") { "%02X".format(it) }

    @Test fun `Telia Root CA v2 est la racine du magasin Mozilla`() {
        val telia = certificate("telia_root_ca_v2")
        assertEquals("242B69742FCB1E5B2ABF98898B94572187544E5B4D9911786573621F6A74B82C", sha256(telia))
        assertTrue(telia.subjectX500Principal.name.contains("CN=Telia Root CA v2"))
        telia.checkValidity()
    }

    @Test fun `Certum Trusted Root CA est la racine du magasin Mozilla`() {
        val certum = certificate("certum_trusted_root_ca")
        assertEquals("FE76965738557 73E37A95E7AD4D9CC96C30157C15D31765BA9B15704E1AE78FD".replace(" ", ""), sha256(certum))
        assertTrue(certum.subjectX500Principal.name.contains("CN=Certum Trusted Root CA"))
        certum.checkValidity()
    }

    @Test fun `ces racines ne valent que pour les hotes de Finlande et de Pologne`() {
        val config = File(resources, "xml/network_security_config.xml").readText()
        val block = config.substringAfter("<domain-config>\n        <domain includeSubdomains=\"true\">maanmittauslaitos.fi")
        listOf("geoportal.gov.pl", "@raw/telia_root_ca_v2", "@raw/certum_trusted_root_ca", "src=\"system\"")
            .forEach { assertTrue(it, block.substringBefore("</domain-config>").contains(it)) }
        // Hors de ce bloc, aucune autre ancre de confiance.
        assertEquals(1, Regex("<trust-anchors>").findAll(config).count())
    }
}
