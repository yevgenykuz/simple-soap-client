package com.yevgenyk.simplesoapclient;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.xml.sax.SAXException;

import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.XPathExpressionException;
import java.io.File;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.NoSuchFileException;
import java.util.Locale;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static java.net.HttpURLConnection.HTTP_INTERNAL_ERROR;
import static org.junit.jupiter.api.Assertions.*;

/**
 * These tests mock a free SOAP service found @http://www.dneonline.com/calculator.asmx.
 */
class SimpleSoapClientImplTest {

    private WireMockServer wireMockServer;

    @AfterEach
    void tearDown() {
        if (wireMockServer != null) {
            wireMockServer.stop();
        }
    }

    @Test
    void sendSoapRequest() throws IOException, SimpleSoapClientException, ParserConfigurationException, SAXException,
            XPathExpressionException, XmlParsingException {
        wireMockServer = new WireMockServer();
        wireMockServer.start();
        stubFor(post("/calculator.asmx?op=Add")
                .willReturn(okTextXml(
                        "<?xml version=\"1.0\" encoding=\"utf-8\"?>" + System.lineSeparator() +
                                "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\" " +
                                "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" " +
                                "xmlns:xsd=\"http://www.w3.org/2001/XMLSchema\">" + System.lineSeparator() +
                                " <soap:Body>" + System.lineSeparator() +
                                "  <AddResponse xmlns=\"http://tempuri.org/\">" + System.lineSeparator() +
                                "   <AddResult>4</AddResult>" + System.lineSeparator() +
                                "  </AddResponse>" + System.lineSeparator() +
                                " </soap:Body>" + System.lineSeparator() +
                                "</soap:Envelope>")));
        SimpleSoapClient client = new SimpleSoapClientImpl("http://0.0.0.0:8080/calculator", "http://tempuri.org",
                "Add");
        String response = client.sendSoapRequest(new File("src/test/resources/requestExample.xml"));
        String actual = XmlUtilities.getTextContentOfXmlElement(XmlUtilities.xmlStringToDocument(response),
                "AddResult");
        assertEquals("4", actual);
    }

    @Test
    void sendSoapRequestNegativeInternalServerError() throws SimpleSoapClientException {
        wireMockServer = new WireMockServer();
        wireMockServer.start();
        stubFor(post("/calculator.asmx?op=Add1")
                .willReturn(aResponse()
                        .withStatus(HTTP_INTERNAL_ERROR)
                        .withHeader("Content-Type", "text/xml; charset=utf-8")
                        .withBody("<?xml version=\"1.0\" encoding=\"utf-8\"?>" + System.lineSeparator() +
                                "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\" " +
                                "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" " +
                                "xmlns:xsd=\"http://www.w3.org/2001/XMLSchema\">" + System.lineSeparator() +
                                " <soap:Body>" + System.lineSeparator() +
                                "  <soap:Fault>" + System.lineSeparator() +
                                "   <faultcode>" + System.lineSeparator() +
                                "    soap:Client" + System.lineSeparator() +
                                "   </faultcode>" + System.lineSeparator() +
                                "   <faultstring>" + System.lineSeparator() +
                                "    [truncated]System.Web.Services.Protocols.SoapException: " +
                                "Server did not recognize the value of HTTP Header SOAPAction: " +
                                "http://tempuri.org/Add1.\\r\\n   " +
                                "at System.Web.Services.Protocols.Soap11ServerProtocolHelper.RouteRequest()\\r\\n   " +
                                "at Syst" + System.lineSeparator() +
                                "   </faultstring>" + System.lineSeparator() +
                                "  <detail/>" + System.lineSeparator() +
                                "  </soap:Fault>" +
                                " </soap:Body>" + System.lineSeparator() +
                                "</soap:Envelope>")
                ));
        SimpleSoapClient client = new SimpleSoapClientImpl("http://0.0.0.0:8080/calculator", "http://tempuri.org",
                "Add1");
        SimpleSoapClientException simpleSoapClientException = assertThrows(SimpleSoapClientException.class,
                () -> client.sendSoapRequest(new File("src/test/resources/requestExample.xml")));
        assertTrue(simpleSoapClientException.getMessage()
                .contains("HTTP response was \"Server Error\". Server returned:"));
    }

    @Test
    void sendSoapRequestSucceedsOn2xxWhateverTheReasonPhrase() throws SimpleSoapClientException {
        wireMockServer = new WireMockServer();
        wireMockServer.start();
        stubFor(post("/calculator.asmx?op=Add")
                .willReturn(aResponse().withStatus(200).withStatusMessage("Fine")
                        .withHeader("Content-Type", "text/xml; charset=utf-8")
                        .withBody("<AddResult>4</AddResult>")));
        SimpleSoapClient client = new SimpleSoapClientImpl("http://0.0.0.0:8080/calculator", "http://tempuri.org",
                "Add");
        assertEquals("<AddResult>4</AddResult>",
                client.sendSoapRequest(new File("src/test/resources/requestExample.xml")));
    }

    @Test
    void sendSoapRequestNegativeErrorWithoutBody() throws SimpleSoapClientException {
        wireMockServer = new WireMockServer();
        wireMockServer.start();
        stubFor(post("/calculator.asmx?op=Add").willReturn(aResponse().withStatus(HTTP_INTERNAL_ERROR)));
        SimpleSoapClient client = new SimpleSoapClientImpl("http://0.0.0.0:8080/calculator", "http://tempuri.org",
                "Add");
        SimpleSoapClientException simpleSoapClientException = assertThrows(SimpleSoapClientException.class,
                () -> client.sendSoapRequest(new File("src/test/resources/requestExample.xml")));
        assertTrue(simpleSoapClientException.getMessage().startsWith("HTTP response was \""));
    }

    @Test
    void sendSoapRequestDecodesResponseWithCharsetFromContentType() throws SimpleSoapClientException {
        wireMockServer = new WireMockServer();
        wireMockServer.start();
        String body = "<r>café</r>\r\n<r>naïve</r>";
        stubFor(post("/calculator.asmx?op=Add")
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "text/xml; charset=ISO-8859-1")
                        .withBody(body.getBytes(StandardCharsets.ISO_8859_1))));
        SimpleSoapClient client = new SimpleSoapClientImpl("http://0.0.0.0:8080/calculator", "http://tempuri.org",
                "Add");
        // Decoded with the declared charset, line endings untouched
        assertEquals(body, client.sendSoapRequest(new File("src/test/resources/requestExample.xml")));
    }

    @Test
    void sendSoapRequestDecodesResponseAsUtf8ByDefault() throws SimpleSoapClientException {
        wireMockServer = new WireMockServer();
        wireMockServer.start();
        String body = "<r>שלום café</r>";
        stubFor(post("/calculator.asmx?op=Add")
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "text/xml")
                        .withBody(body.getBytes(StandardCharsets.UTF_8))));
        SimpleSoapClient client = new SimpleSoapClientImpl("http://0.0.0.0:8080/calculator", "http://tempuri.org",
                "Add");
        assertEquals(body, client.sendSoapRequest(new File("src/test/resources/requestExample.xml")));
    }

    @Test
    void sendSoapRequestNegativeReadTimeout() throws SimpleSoapClientException {
        wireMockServer = new WireMockServer();
        wireMockServer.start();
        stubFor(post("/calculator.asmx?op=Add")
                .willReturn(okTextXml("<AddResult>4</AddResult>").withFixedDelay(2000)));
        SimpleSoapClient client = new SimpleSoapClientImpl("http://0.0.0.0:8080/calculator", "http://tempuri.org",
                "Add", 1000, 200);
        SimpleSoapClientException simpleSoapClientException = assertThrows(SimpleSoapClientException.class,
                () -> client.sendSoapRequest(new File("src/test/resources/requestExample.xml")));
        assertInstanceOf(SocketTimeoutException.class, simpleSoapClientException.getCause());
    }

    @Test
    void sendSoapRequestNegativeNon2xxWithoutErrorStream() throws SimpleSoapClientException {
        wireMockServer = new WireMockServer();
        wireMockServer.start();
        // HttpURLConnection has no error stream for status codes below 400
        stubFor(post("/calculator.asmx?op=Add").willReturn(aResponse().withStatus(304)));
        SimpleSoapClient client = new SimpleSoapClientImpl("http://0.0.0.0:8080/calculator", "http://tempuri.org",
                "Add");
        SimpleSoapClientException simpleSoapClientException = assertThrows(SimpleSoapClientException.class,
                () -> client.sendSoapRequest(new File("src/test/resources/requestExample.xml")));
        assertEquals("HTTP response was \"Not Modified\". Server returned:\n\"\"",
                simpleSoapClientException.getMessage());
    }

    @Test
    void sendSoapRequestNegativeErrorWithoutReasonPhrase() throws Exception {
        // A raw server, since WireMock always sends a reason phrase
        try (ServerSocket serverSocket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread server = new Thread(() -> {
                try (Socket socket = serverSocket.accept()) {
                    BufferedReader reader = new BufferedReader(
                            new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
                    String line;
                    int contentLength = 0;
                    while ((line = reader.readLine()) != null && !line.isEmpty()) {
                        if (line.toLowerCase(Locale.ROOT).startsWith("content-length:")) {
                            contentLength = Integer.parseInt(line.substring("content-length:".length()).trim());
                        }
                    }
                    for (int i = 0; i < contentLength; i++) {
                        reader.read();
                    }
                    OutputStream out = socket.getOutputStream();
                    out.write("HTTP/1.1 500\r\nContent-Length: 5\r\nConnection: close\r\n\r\nfault"
                            .getBytes(StandardCharsets.US_ASCII));
                    out.flush();
                } catch (IOException ignored) {
                    // the assertion below fails if the response wasn't sent
                }
            });
            server.start();
            SimpleSoapClient client = new SimpleSoapClientImpl(
                    "http://127.0.0.1:" + serverSocket.getLocalPort() + "/calculator", "http://tempuri.org", "Add");
            SimpleSoapClientException simpleSoapClientException = assertThrows(SimpleSoapClientException.class,
                    () -> client.sendSoapRequest(new File("src/test/resources/requestExample.xml")));
            server.join(5000);
            assertEquals("HTTP response was \"500\". Server returned:\n\"fault\"",
                    simpleSoapClientException.getMessage());
        }
    }

    @Test
    void sendSoapRequestNegativeRequestFileMissing() throws SimpleSoapClientException {
        SimpleSoapClient client = new SimpleSoapClientImpl("http://0.0.0.0:8080/calculator", "http://tempuri.org",
                "Add");
        SimpleSoapClientException simpleSoapClientException = assertThrows(SimpleSoapClientException.class,
                () -> client.sendSoapRequest(new File("src/test/resources/noSuchRequest.xml")));
        assertEquals("Couldn't send SOAP request", simpleSoapClientException.getMessage());
        assertInstanceOf(NoSuchFileException.class, simpleSoapClientException.getCause());
    }

    @Test
    void sendSoapRequestNegativeNullParameters() {
        assertEquals("URL is required to open an HTTP connection", assertThrows(SimpleSoapClientException.class,
                () -> new SimpleSoapClientImpl(null, "http://tempuri.org", "Add")).getMessage());
        assertEquals("Namespace URI is required to send SOAP requests", assertThrows(SimpleSoapClientException.class,
                () -> new SimpleSoapClientImpl("http://www.dneonline.com/calculator", null, "Add")).getMessage());
        assertEquals("WS operation is required to open an HTTP connection",
                assertThrows(SimpleSoapClientException.class,
                        () -> new SimpleSoapClientImpl("http://www.dneonline.com/calculator", "http://tempuri.org",
                                null)).getMessage());
    }

    @Test
    void sendSoapRequestNegativeReadTimeoutIsNegative() {
        SimpleSoapClientException simpleSoapClientException = assertThrows(SimpleSoapClientException.class,
                () -> new SimpleSoapClientImpl("http://www.dneonline.com/calculator", "http://tempuri.org", "Add",
                        0, -1));
        assertEquals("Timeouts must not be negative", simpleSoapClientException.getMessage());
    }

    @Test
    void sendSoapRequestNegativeTimeoutIsNegative() {
        SimpleSoapClientException simpleSoapClientException = assertThrows(SimpleSoapClientException.class,
                () -> new SimpleSoapClientImpl("http://www.dneonline.com/calculator", "http://tempuri.org", "Add",
                        -1, 0));
        assertEquals("Timeouts must not be negative", simpleSoapClientException.getMessage());
    }

    @Test
    void charsetOf() {
        assertEquals(StandardCharsets.UTF_8, SimpleSoapClientImpl.charsetOf(null));
        assertEquals(StandardCharsets.UTF_8, SimpleSoapClientImpl.charsetOf("text/xml"));
        assertEquals(StandardCharsets.UTF_8, SimpleSoapClientImpl.charsetOf("text/xml; charset=no-such-charset"));
        assertEquals(StandardCharsets.UTF_16, SimpleSoapClientImpl.charsetOf("text/xml; CharSet=\"UTF-16\""));
        assertEquals(StandardCharsets.ISO_8859_1,
                SimpleSoapClientImpl.charsetOf("application/soap+xml; action=x; charset=iso-8859-1"));
    }

    @Test
    void sendSoapRequestNegativeNoUrlString() {
        SimpleSoapClientException simpleSoapClientException = assertThrows(SimpleSoapClientException.class,
                () -> new SimpleSoapClientImpl("", "http://tempuri.org", "Add"));
        assertEquals("URL is required to open an HTTP connection", simpleSoapClientException.getMessage());
    }

    @Test
    void sendSoapRequestNegativeNoNamespaceUriString() {
        SimpleSoapClientException simpleSoapClientException = assertThrows(SimpleSoapClientException.class,
                () -> new SimpleSoapClientImpl("http://www.dneonline.com/calculator", "", "Add"));
        assertEquals("Namespace URI is required to send SOAP requests", simpleSoapClientException.getMessage());
    }

    @Test
    void sendSoapRequestNegativeNoWsOperationString() {
        SimpleSoapClientException simpleSoapClientException = assertThrows(SimpleSoapClientException.class,
                () -> new SimpleSoapClientImpl("http://www.dneonline.com/calculator", "http://tempuri.org", ""));
        assertEquals("WS operation is required to open an HTTP connection", simpleSoapClientException.getMessage());
    }

    @Test
    void sendSoapRequestNegativeUnreachableServiceUrl() throws SimpleSoapClientException {
        SimpleSoapClientImpl client =
                new SimpleSoapClientImpl("http://0.0.0.0:8080/calculator", "http://tempuri.org", "Add");
        SimpleSoapClientException simpleSoapClientException = assertThrows(SimpleSoapClientException.class,
                () -> client.sendSoapRequest(new File("src/test/resources/requestExample.xml")));
        assertEquals("Couldn't send SOAP request", simpleSoapClientException.getMessage());
    }
}
