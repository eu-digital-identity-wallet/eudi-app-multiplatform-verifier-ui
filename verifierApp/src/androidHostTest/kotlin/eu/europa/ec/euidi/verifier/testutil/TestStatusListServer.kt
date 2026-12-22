/*
 * Copyright (c) 2026 European Commission
 *
 * Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
 * Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
 * except in compliance with the Licence.
 *
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/software/page/eupl
 *
 * Unless required by applicable law or agreed to in writing, software distributed under
 * the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF
 * ANY KIND, either express or implied. See the Licence for the specific language
 * governing permissions and limitations under the Licence.
 */

package eu.europa.ec.euidi.verifier.testutil

import eu.europa.ec.euidi.verifier.core.extension.encodeToBase64String
import org.multipaz.asn1.ASN1Integer
import org.multipaz.crypto.Algorithm
import org.multipaz.crypto.Crypto
import org.multipaz.crypto.EcCurve
import org.multipaz.crypto.X500Name
import org.multipaz.crypto.X509Cert
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.zip.DeflaterOutputStream
import kotlin.concurrent.thread
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

private const val STATUS_LIST_ISSUER_NAME = "CN=Test Status List Issuer"

/**
 * A server on this machine with the status lists of the documents of a test.
 *
 * The list at [revokedUri] is signed by the issuer with [certificate] and says that the first
 * document in it is revoked. The server never answers a request for [silentUri].
 * It stops when it is closed.
 */
internal class TestStatusListServer : AutoCloseable {

    private val issuerKey = Crypto.createEcPrivateKey(EcCurve.P256)

    private val serverSocket = ServerSocket(0, 0, InetAddress.getLoopbackAddress())

    private val openSockets = CopyOnWriteArrayList<Socket>()

    private val baseUri = "http://${serverSocket.inetAddress.hostAddress}:${serverSocket.localPort}"

    val revokedUri = "$baseUri/revoked"

    val silentUri = "$baseUri/silent"

    val certificate: X509Cert = Clock.System.now().let { now ->
        X509Cert.Builder(
            publicKey = issuerKey.publicKey,
            signingKey = issuerKey,
            signatureAlgorithm = Algorithm.ES256,
            serialNumber = ASN1Integer(1),
            subject = X500Name.fromName(STATUS_LIST_ISSUER_NAME),
            issuer = X500Name.fromName(STATUS_LIST_ISSUER_NAME),
            validFrom = now - 1.days,
            validUntil = now + 1.days
        ).includeSubjectKeyIdentifier().build()
    }

    init {
        thread(isDaemon = true) {
            while (!serverSocket.isClosed) {
                runCatching { serverSocket.accept() }.onSuccess { socket -> answer(socket) }
            }
        }
    }

    override fun close() {
        serverSocket.close()
        openSockets.forEach { it.close() }
    }

    private fun answer(socket: Socket) {
        openSockets += socket
        val requestLine = socket.getInputStream().bufferedReader().readLine().orEmpty()
        if (requestLine.contains("/revoked")) {
            val token = signedStatusList()
            socket.getOutputStream().write(
                listOf(
                    "HTTP/1.1 200 OK",
                    "Content-Type: application/statuslist+jwt",
                    "Content-Length: ${token.length}",
                    "Connection: close",
                    "",
                    token
                ).joinToString(separator = "\r\n").encodeToByteArray()
            )
            socket.close()
        }
    }

    private fun signedStatusList(): String {
        val certificateBase64 = certificate.encodedCertificate.encodeToBase64String(urlSafe = false)
        val header = """{"alg":"ES256","typ":"statuslist+jwt","x5c":["$certificateBase64"]}"""
        val statuses = ByteArrayOutputStream().also { output ->
            DeflaterOutputStream(output).use { it.write(byteArrayOf(1)) }
        }.toByteArray().encodeToBase64String(withPadding = false)
        val issuedAt = Clock.System.now().epochSeconds
        val payload = """{"sub":"$revokedUri","iat":$issuedAt,""" +
                """"status_list":{"bits":1,"lst":"$statuses"}}"""
        val content = listOf(header, payload)
            .joinToString(separator = ".") { it.encodeToByteArray().encodeToBase64String(withPadding = false) }
        val signature = Crypto.sign(issuerKey, Algorithm.ES256, content.encodeToByteArray())

        return "$content.${signature.toCoseEncoded().encodeToBase64String(withPadding = false)}"
    }
}
