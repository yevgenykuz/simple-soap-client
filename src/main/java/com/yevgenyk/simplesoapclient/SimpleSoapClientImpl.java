package com.yevgenyk.simplesoapclient;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * {@code SimpleSoapClientImpl} is an implementation of {@code SimpleSoapClient}.
 * <p>
 * A client sends each SOAP request by:
 * <ol>
 * <li>Opening an HTTP connection to the provided URL</li>
 * <li>Setting the relevant headers (HTTP POST and SOAP headers)</li>
 * <li>Sending the request</li>
 * <li>Closing the HTTP connection</li>
 * </ol>
 * <p>
 * Each request uses its own HTTP connection, so a single client instance can be shared between threads.
 */
public class SimpleSoapClientImpl implements SimpleSoapClient {

    /**
     * Default connect timeout in milliseconds, used by the constructor that doesn't take timeouts.
     */
    public static final int DEFAULT_CONNECT_TIMEOUT_MILLIS = 30_000;

    /**
     * Default read timeout in milliseconds, used by the constructor that doesn't take timeouts. Zero means no limit,
     * which keeps the behavior of earlier versions for slow SOAP operations.
     */
    public static final int DEFAULT_READ_TIMEOUT_MILLIS = 0;

    private final String urlString;
    private final String namespaceUri;
    private final String wsOperation;
    private final int connectTimeoutMillis;
    private final int readTimeoutMillis;

    /**
     * Creates an instance of {@code SimpleSoapClientImpl}. Each client holds an SOAP URL and a namespace URI to send
     * SOAP requests and get responses.
     * <p>
     * Uses {@link #DEFAULT_CONNECT_TIMEOUT_MILLIS} and {@link #DEFAULT_READ_TIMEOUT_MILLIS}.
     *
     * @param serviceUrl
     *         URL to a WS service - "http://www.dneonline.com/calculator" for example
     * @param namespaceUri
     *         Namespace URI for XML mapping as represented in WSDL - "http://tempuri.org" for example
     * @param wsOperation
     *         WS operation as represented in WSDL - "Add" for example
     * @throws SimpleSoapClientException
     *         If one of the parameters is empty or null
     */
    public SimpleSoapClientImpl(String serviceUrl, String namespaceUri, String wsOperation)
            throws SimpleSoapClientException {
        this(serviceUrl, namespaceUri, wsOperation, DEFAULT_CONNECT_TIMEOUT_MILLIS, DEFAULT_READ_TIMEOUT_MILLIS);
    }

    /**
     * Creates an instance of {@code SimpleSoapClientImpl} with explicit HTTP timeouts.
     *
     * @param serviceUrl
     *         URL to a WS service - "http://www.dneonline.com/calculator" for example
     * @param namespaceUri
     *         Namespace URI for XML mapping as represented in WSDL - "http://tempuri.org" for example
     * @param wsOperation
     *         WS operation as represented in WSDL - "Add" for example
     * @param connectTimeoutMillis
     *         Timeout for opening the connection, in milliseconds. Zero means no limit
     * @param readTimeoutMillis
     *         Timeout for reading the response, in milliseconds. Zero means no limit
     * @throws SimpleSoapClientException
     *         If one of the string parameters is empty or null, or if a timeout is negative
     */
    public SimpleSoapClientImpl(String serviceUrl, String namespaceUri, String wsOperation, int connectTimeoutMillis,
                                int readTimeoutMillis) throws SimpleSoapClientException {
        this.urlString = serviceUrl;
        this.namespaceUri = namespaceUri;
        this.wsOperation = wsOperation;
        this.connectTimeoutMillis = connectTimeoutMillis;
        this.readTimeoutMillis = readTimeoutMillis;
        checkConnectionParameters();
    }

    @Override
    public String sendSoapRequest(File requestXml) throws SimpleSoapClientException {
        HttpURLConnection connection = null;
        try {
            byte[] requestBody = Files.readAllBytes(requestXml.toPath());
            connection = openConnection();
            try (OutputStream requestStream = connection.getOutputStream()) {
                requestStream.write(requestBody);
                requestStream.flush();
            }
            int responseCode = connection.getResponseCode();
            Charset charset = charsetOf(connection.getContentType());
            if (responseCode < 200 || responseCode >= 300) {
                String responseMessage = connection.getResponseMessage();
                String status = responseMessage == null || responseMessage.isEmpty()
                        ? String.valueOf(responseCode) : responseMessage;
                String errorBody;
                try (InputStream errorStream = connection.getErrorStream()) {
                    errorBody = errorStream == null ? "" : readFully(errorStream, charset);
                }
                throw new SimpleSoapClientException(
                        String.format("HTTP response was \"%s\". Server returned:\n\"%s\"", status, errorBody));
            }
            try (InputStream responseStream = connection.getInputStream()) {
                return readFully(responseStream, charset);
            }
        } catch (IOException e) {
            throw new SimpleSoapClientException("Couldn't send SOAP request", e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private HttpURLConnection openConnection() throws IOException {
        URL url = URI.create(String.format("%s.asmx?op=%s", urlString, wsOperation)).toURL();
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(connectTimeoutMillis);
        connection.setReadTimeout(readTimeoutMillis);
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "text/xml; charset=utf-8");
        connection.setRequestProperty("SOAPAction", String.format("%s/%s", namespaceUri, wsOperation));
        connection.setDoOutput(true);
        return connection;
    }

    /**
     * Gets the charset named in a {@code Content-Type} header value, UTF-8 if there is none or it is unknown.
     */
    static Charset charsetOf(String contentType) {
        if (contentType != null) {
            for (String parameter : contentType.split(";")) {
                String trimmed = parameter.trim();
                if (trimmed.regionMatches(true, 0, "charset=", 0, "charset=".length())) {
                    String name = trimmed.substring("charset=".length()).trim().replace("\"", "");
                    try {
                        return Charset.forName(name);
                    } catch (IllegalArgumentException e) { // illegal or unsupported charset name
                        return StandardCharsets.UTF_8;
                    }
                }
            }
        }
        return StandardCharsets.UTF_8;
    }

    private static String readFully(InputStream stream, Charset charset) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int read;
        while ((read = stream.read(chunk)) != -1) {
            buffer.write(chunk, 0, read);
        }
        return new String(buffer.toByteArray(), charset);
    }

    private void checkConnectionParameters() throws SimpleSoapClientException {
        if (urlString == null || urlString.isEmpty()) {
            throw new SimpleSoapClientException("URL is required to open an HTTP connection");
        }
        if (namespaceUri == null || namespaceUri.isEmpty()) {
            throw new SimpleSoapClientException("Namespace URI is required to send SOAP requests");
        }
        if (wsOperation == null || wsOperation.isEmpty()) {
            throw new SimpleSoapClientException("WS operation is required to open an HTTP connection");
        }
        if (connectTimeoutMillis < 0 || readTimeoutMillis < 0) {
            throw new SimpleSoapClientException("Timeouts must not be negative");
        }
    }
}
