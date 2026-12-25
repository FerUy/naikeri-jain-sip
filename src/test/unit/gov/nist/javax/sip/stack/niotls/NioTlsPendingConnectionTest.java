package test.unit.gov.nist.javax.sip.stack.niotls;

import gov.nist.javax.sip.SipStackImpl;
import gov.nist.javax.sip.stack.NioTcpMessageChannel;
import gov.nist.javax.sip.stack.NioTlsMessageProcessor;
import junit.framework.TestCase;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Messages sent while a nonblocking TLS connection is still being opened must all arrive, in order, on one connection. */
public class NioTlsPendingConnectionTest extends TestCase {
    private static final String PASSWORD = "passphrase";
    private static final int ROUNDS = 10;
    private static final int MESSAGES = 5;

    public void testBurstWhileConnecting() throws Exception {
        // Whether the connection is still pending depends on timing, so repeat with fresh connections
        for (int round = 0; round < ROUNDS; round++) {
            sendBurst(round);
        }
    }

    private void sendBurst(int round) throws Exception {
        InetAddress address = InetAddress.getByName("127.0.0.1");
        File keys = new File(getClass().getResource("testkeys").toURI());
        try (Peer peer = new Peer(address, keys)) {
            SipStackImpl stack = new SipStackImpl(stackProperties(address, keys));
            NioTlsMessageProcessor processor = new NioTlsMessageProcessor(address, stack, 0);
            processor.start();
            try {
                int port = peer.server.getLocalPort();
                NioTcpMessageChannel channel = (NioTcpMessageChannel) processor.createMessageChannel(address, port);
                List<String> expected = new ArrayList<String>();
                for (int i = 0; i < MESSAGES; i++) {
                    String message = "message-" + i;
                    expected.add(message);
                    channel.sendMessage((message + "\r\n").getBytes("US-ASCII"), address, port, true);
                }
                List<String> received = new ArrayList<String>();
                String line;
                while (received.size() < MESSAGES && (line = peer.lines.poll(5, TimeUnit.SECONDS)) != null) {
                    received.add(line);
                }
                assertEquals("Round " + round, expected, received);
                assertEquals("Round " + round + ": connections opened", 1, peer.connections.get());
            } finally {
                processor.stop();
                stack.stop();
            }
        }
    }

    private static Properties stackProperties(InetAddress address, File keys) {
        Properties properties = new Properties();
        properties.setProperty("javax.sip.STACK_NAME", "nio-tls-" + UUID.randomUUID());
        properties.setProperty("javax.sip.IP_ADDRESS", address.getHostAddress());
        properties.setProperty("gov.nist.javax.sip.NIO_BLOCKING_MODE", "NONBLOCKING");
        properties.setProperty("gov.nist.javax.sip.TRACE_LEVEL", "0");
        properties.setProperty("gov.nist.javax.sip.TLS_CLIENT_AUTH_TYPE", "DisabledAll");
        properties.setProperty("gov.nist.javax.sip.TLS_CLIENT_PROTOCOLS", "TLSv1.2");
        properties.setProperty("gov.nist.javax.sip.ENABLED_CIPHER_SUITES", "TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256");
        properties.setProperty("javax.net.ssl.keyStore", keys.getPath());
        properties.setProperty("javax.net.ssl.keyStorePassword", PASSWORD);
        properties.setProperty("javax.net.ssl.keyStoreType", "PKCS12");
        properties.setProperty("javax.net.ssl.trustStore", keys.getPath());
        properties.setProperty("javax.net.ssl.trustStorePassword", PASSWORD);
        properties.setProperty("javax.net.ssl.trustStoreType", "PKCS12");
        return properties;
    }

    /** Plain JSSE server that collects the lines it receives. */
    private static final class Peer implements AutoCloseable {
        final ServerSocket server;
        final AtomicInteger connections = new AtomicInteger();
        final BlockingQueue<String> lines = new LinkedBlockingQueue<String>();

        Peer(InetAddress address, File keys) throws Exception {
            KeyStore store = KeyStore.getInstance("PKCS12");
            try (InputStream in = new FileInputStream(keys)) {
                store.load(in, PASSWORD.toCharArray());
            }
            KeyManagerFactory factory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            factory.init(store, PASSWORD.toCharArray());
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(factory.getKeyManagers(), null, null);
            server = context.getServerSocketFactory().createServerSocket(0, 8, address);
            daemon(new Runnable() {
                public void run() {
                    accept();
                }
            });
        }

        private void accept() {
            try {
                while (true) {
                    final Socket socket = server.accept();
                    connections.incrementAndGet();
                    daemon(new Runnable() {
                        public void run() {
                            read(socket);
                        }
                    });
                }
            } catch (IOException e) {
                // server closed
            }
        }

        private void read(Socket socket) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), "US-ASCII"))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    lines.add(line);
                }
            } catch (IOException e) {
                // a failed handshake shows up as missing lines
            }
        }

        private static void daemon(Runnable task) {
            Thread thread = new Thread(task, "tls-test-peer");
            thread.setDaemon(true);
            thread.start();
        }

        public void close() throws IOException {
            server.close();
        }
    }
}
