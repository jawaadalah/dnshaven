package id.dnshaven.app;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import javax.net.ssl.SSLSocket;

/** DNS-over-TLS (RFC 7858) transport — pure Java, desktop-testable.
 *  Wire format: 2-byte big-endian length prefix + DNS message.
 *  One persistent connection, queries serialized, responses matched by ID. */
public final class DotTransport {
    private DotTransport() {}

    public interface Connector {
        /** Return a handshaken TLS socket to host:port (Android impl protect()s it first). */
        SSLSocket connect(String host, String ipOrNull, int port) throws IOException;
    }

    public static byte[] frame(byte[] msg) {
        byte[] out = new byte[msg.length + 2];
        out[0] = (byte) (msg.length >> 8);
        out[1] = (byte) msg.length;
        System.arraycopy(msg, 0, out, 2, msg.length);
        return out;
    }

    public static byte[] readMessage(InputStream in) throws IOException {
        byte[] lenBuf = readFully(in, 2);
        if (lenBuf == null) return null;
        int len = ((lenBuf[0] & 0xFF) << 8) | (lenBuf[1] & 0xFF);
        if (len < 12 || len > 65535) throw new IOException("bad DoT frame length " + len);
        return readFully(in, len);
    }

    private static byte[] readFully(InputStream in, int n) throws IOException {
        byte[] buf = new byte[n];
        int got = 0;
        while (got < n) {
            int r = in.read(buf, got, n - got);
            if (r < 0) return null;
            got += r;
        }
        return buf;
    }

    /** A persistent DoT session to one provider. Thread-safe (serialized). */
    public static final class Session {
        private final Connector connector;
        private final String host;
        private final String ip;
        private SSLSocket socket;
        private InputStream in;
        private OutputStream out;

        public Session(Connector connector, String host, String ipOrNull) {
            this.connector = connector;
            this.host = host;
            this.ip = ipOrNull;
        }

        public synchronized byte[] query(byte[] msg) throws IOException {
            try {
                if (socket == null) open();
                out.write(frame(msg));
                out.flush();
                int wantId = DnsCore.u16(msg, 0);
                for (int tries = 0; tries < 4; tries++) {
                    byte[] resp = readMessage(in);
                    if (resp == null) throw new IOException("DoT connection closed");
                    if (DnsCore.u16(resp, 0) == wantId) return resp;
                    // mismatched (stale) response — discard and keep reading
                }
                throw new IOException("DoT response ID mismatch");
            } catch (IOException e) {
                close();
                throw e;
            }
        }

        private void open() throws IOException {
            socket = connector.connect(host, ip, 853);
            socket.setSoTimeout(4000);
            in = socket.getInputStream();
            out = socket.getOutputStream();
        }

        public synchronized void close() {
            try { if (socket != null) socket.close(); } catch (Exception ignored) { }
            socket = null; in = null; out = null;
        }
    }
}
