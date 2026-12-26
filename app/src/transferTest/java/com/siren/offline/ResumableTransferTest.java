package com.siren.offline;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Proxy;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.Assert.*;

/** Same test on a host JVM and Android. Only the loopback fixture uses plain HTTP. */
public final class ResumableTransferTest {
    private static final String OLD = "\"v1\"", NEW = "\"v2\"";
    private static final int CUT = 16 * 1024;
    private static final byte[] DATA = bytes(1, 4 * CUT + 117);
    private static final byte[] REPLACEMENT = bytes(2, 3 * CUT + 37);
    private static final byte[] EMPTY = new byte[0];

    @Rule public final TemporaryFolder temp = new TemporaryFolder();
    private File part, validator;
    private ServerSocket server;
    private Thread peer;
    private volatile Throwable serverError;
    private volatile boolean throttled;
    private long available = 4 * DATA.length;
    private final List<Map<String, String>> requests = new CopyOnWriteArrayList<>();
    private final Queue<byte[]> replies = new ConcurrentLinkedQueue<>();

    private static byte[] bytes(long seed, int length) {
        byte[] data = new byte[length];
        new Random(seed).nextBytes(data);
        return data;
    }

    @Before public void start() throws IOException {
        part = new File(temp.getRoot(), "audio.part");
        validator = new File(temp.getRoot(), "audio.resume");
        server = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"));
        peer = new Thread(() -> {
            while (!server.isClosed()) {
                try (Socket connection = server.accept()) {
                    connection.setSoTimeout(5000);
                    BufferedReader reader = new BufferedReader(new InputStreamReader(
                            connection.getInputStream(), StandardCharsets.US_ASCII));
                    String requestLine = reader.readLine();
                    if (requestLine == null || !requestLine.startsWith("GET /audio "))
                        throw new AssertionError("Unexpected request: " + requestLine);
                    Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
                    String line;
                    while ((line = reader.readLine()) != null && !line.isEmpty()) {
                        int colon = line.indexOf(':');
                        headers.put(line.substring(0, colon), line.substring(colon + 1).trim());
                    }
                    requests.add(headers);
                    byte[] response = replies.poll();
                    if (response == null) throw new AssertionError("Unexpected extra HTTP request");
                    OutputStream output = connection.getOutputStream();
                    int chunk = throttled ? 2048 : response.length;
                    for (int i = 0; i < response.length; i += chunk) {
                        if (i > 0) Thread.sleep(24);
                        output.write(response, i, Math.min(chunk, response.length - i));
                        output.flush();
                    }
                    // Closing after a deliberately short body simulates a network cut.
                } catch (Throwable error) {
                    if (!server.isClosed()) serverError = error;
                    return;
                }
            }
        }, "siren-http-fixture");
        peer.setDaemon(true);
        peer.start();
    }

    @After public void stop() throws Exception {
        if (server != null) server.close();
        if (peer != null) {
            peer.join(6000);
            assertFalse("Loopback peer did not shut down", peer.isAlive());
        }
        if (serverError != null) throw new AssertionError("Loopback server failed", serverError);
        assertTrue("Expected HTTP requests missing", replies.isEmpty());
    }

    private void reply(int status, String tag, int length, String range, byte[] payload) {
        String headers = "HTTP/1.1 " + status + " Test\r\nConnection: close\r\n"
                + "Content-Length: " + length + "\r\n"
                + (tag == null ? "" : "ETag: " + tag + "\r\n")
                + (range == null ? "" : "Content-Range: " + range + "\r\n") + "\r\n";
        byte[] prefix = headers.getBytes(StandardCharsets.US_ASCII);
        byte[] response = Arrays.copyOf(prefix, prefix.length + payload.length);
        System.arraycopy(payload, 0, response, prefix.length, payload.length);
        replies.add(response);
    }

    private static String range(int start, int total) {
        return "bytes " + start + "-" + (total - 1) + "/" + total;
    }

    private void transfer() throws IOException {
        URL url = new URL("http", server.getInetAddress().getHostAddress(), server.getLocalPort(), "/audio");
        ResumableTransfer.download(() -> {
            HttpURLConnection request = (HttpURLConnection) url.openConnection(Proxy.NO_PROXY);
            request.setConnectTimeout(5000);
            request.setReadTimeout(5000);
            return request;
        }, part, validator, available, (written, total) -> assertTrue(written > 0 && written <= total));
    }

    private void expectCut() {
        try {
            transfer();
            fail("A short body must not complete the download");
        } catch (IOException expected) {
            // Android may throw on the short read. A JDK may return EOF instead.
            if (part.length() == 0) throw new AssertionError("Failed before any body bytes arrived", expected);
        }
    }

    private void interrupted(String tag) throws IOException {
        reply(200, tag, DATA.length, null, Arrays.copyOf(DATA, CUT));
        expectCut();
        assertArrayEquals(Arrays.copyOf(DATA, CUT), Files.readAllBytes(part.toPath()));
        assertRequest(0, 0);
    }

    private void assertRequest(int index, int offset) {
        Map<String, String> headers = requests.get(index);
        assertEquals("identity", headers.get("Accept-Encoding"));
        assertEquals(offset == 0 ? null : "bytes=" + offset + "-", headers.get("Range"));
        assertEquals(offset == 0 ? null : OLD, headers.get("If-Range"));
    }

    @Test public void insufficientSpaceRetainsCheckpointForNextAttempt() throws IOException {
        interrupted(OLD);
        available = DATA.length - CUT - 1;
        reply(206, OLD, DATA.length - CUT, range(CUT, DATA.length), EMPTY);
        try {
            transfer();
            fail("Space limit was ignored");
        } catch (IOException expected) {
            assertEquals(CUT, part.length());
            assertTrue(validator.isFile());
        }
        available++;
        reply(206, OLD, DATA.length - CUT, range(CUT, DATA.length), Arrays.copyOfRange(DATA, CUT, DATA.length));
        transfer();
        assertRequest(1, CUT);
        assertRequest(2, CUT);
        assertArrayEquals(DATA, Files.readAllBytes(part.toPath()));
    }

    @Test public void throttledTransferSurvivesTwoDisconnects() throws IOException {
        throttled = true;
        twoDisconnectsResumeOnlyMissingBytes();
    }

    @Test public void twoDisconnectsResumeOnlyMissingBytes() throws IOException {
        interrupted(OLD);
        reply(206, OLD, DATA.length - CUT, range(CUT, DATA.length), Arrays.copyOfRange(DATA, CUT, 2 * CUT));
        expectCut();
        assertRequest(1, CUT);
        assertEquals(2 * CUT, part.length());
        reply(206, OLD, DATA.length - 2 * CUT, range(2 * CUT, DATA.length),
                Arrays.copyOfRange(DATA, 2 * CUT, DATA.length));
        transfer();
        assertRequest(2, 2 * CUT);
        assertArrayEquals(DATA, Files.readAllBytes(part.toPath()));
    }

    @Test public void ignoredRangeReplacesOldPrefixAndTruncatesTail() throws IOException {
        interrupted(OLD);
        byte[] smaller = Arrays.copyOf(REPLACEMENT, CUT / 2);
        reply(200, NEW, smaller.length, null, smaller);
        transfer();
        assertRequest(1, CUT);
        assertArrayEquals(smaller, Files.readAllBytes(part.toPath()));
    }

    private void verifyFreshFallback() throws IOException {
        reply(200, NEW, REPLACEMENT.length, null, REPLACEMENT);
        transfer();
        assertRequest(1, CUT);
        assertRequest(2, 0);
        assertArrayEquals(REPLACEMENT, Files.readAllBytes(part.toPath()));
    }

    @Test public void changedTagCannotSpliceTwoRepresentations() throws IOException {
        interrupted(OLD);
        reply(206, NEW, DATA.length - CUT, range(CUT, DATA.length), EMPTY);
        verifyFreshFallback();
    }

    @Test public void changedTotalWithReusedTagRequiresFreshBody() throws IOException {
        interrupted(OLD);
        reply(206, OLD, REPLACEMENT.length - CUT, range(CUT, REPLACEMENT.length), EMPTY);
        verifyFreshFallback();
    }

    @Test public void wrongRangeStartRequiresFreshBody() throws IOException {
        interrupted(OLD);
        reply(206, OLD, DATA.length - CUT + 1, range(CUT - 1, DATA.length), EMPTY);
        verifyFreshFallback();
    }

    @Test public void unsatisfiableRangeRestartsFromZero() throws IOException {
        interrupted(OLD);
        reply(416, null, 0, "bytes */" + REPLACEMENT.length, EMPTY);
        verifyFreshFallback();
    }

    @Test public void expiredUrlDuringFallbackStillRequestsRefresh() throws IOException {
        interrupted(OLD);
        reply(416, null, 0, null, EMPTY);
        reply(403, null, 0, null, EMPTY);
        try {
            transfer();
            fail("The caller must refresh the expired URL");
        } catch (ResumableTransfer.ExpiredSource expected) {
            assertFalse(validator.exists());
        }
        reply(200, NEW, REPLACEMENT.length, null, REPLACEMENT);
        transfer();
        assertRequest(3, 0);
        assertArrayEquals(REPLACEMENT, Files.readAllBytes(part.toPath()));
    }

    @Test public void weakTagNeverEnablesRanges() throws IOException {
        interrupted("W/" + OLD);
        assertFalse(validator.exists());
        reply(200, NEW, REPLACEMENT.length, null, REPLACEMENT);
        transfer();
        assertRequest(1, 0);
        assertArrayEquals(REPLACEMENT, Files.readAllBytes(part.toPath()));
    }

    @Test public void corruptCheckpointIsNeverSentAsAHeader() throws IOException {
        interrupted(OLD);
        Files.write(validator.toPath(), "\"broken\r\nheader\"".getBytes(StandardCharsets.UTF_8));
        reply(200, NEW, REPLACEMENT.length, null, REPLACEMENT);
        transfer();
        assertRequest(1, 0);
        assertArrayEquals(REPLACEMENT, Files.readAllBytes(part.toPath()));
    }

    @Test public void acceptsLegacyStrongETagCheckpoint() throws IOException {
        Files.write(part.toPath(), Arrays.copyOf(DATA, CUT));
        Files.write(validator.toPath(), OLD.getBytes(StandardCharsets.UTF_8));
        reply(206, OLD, DATA.length - CUT, range(CUT, DATA.length), Arrays.copyOfRange(DATA, CUT, DATA.length));
        transfer();
        assertRequest(0, CUT);
        assertArrayEquals(DATA, Files.readAllBytes(part.toPath()));
    }
}
