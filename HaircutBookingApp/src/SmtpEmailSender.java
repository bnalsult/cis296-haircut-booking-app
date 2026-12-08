package email;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import model.Emails;

/**
 * Sends email over SMTP using only the JDK (no extra libraries needed).
 * Supports implicit TLS (usually port 465), STARTTLS (usually port 587), and no encryption
 * (only for a local test server; credentials are refused without encryption).
 * Server certificates and host names are verified.
 * 
 * Gen-AI Usage:
 *    AI was used to create this class to integrate with the database and allow for sending email reminders to customers about their appointments.
 */
public class SmtpEmailSender implements EmailSender {

    public enum Security { NONE, SSL, STARTTLS }

    private static final int TIMEOUT_MS = 15_000;
    private static final String CRLF = "\r\n";

    private final String host;
    private final int port;
    private final Security security;
    private final String username;
    private final String password;
    private final String from;

    /** username and password may both be null for a server that needs no login. */
    public SmtpEmailSender(String host, int port, Security security, String username, String password, String from) {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("SMTP host is required");
        }
        if (!Emails.isValid(from)) {
            throw new IllegalArgumentException("A valid 'from' address is required");
        }
        boolean hasLogin = username != null && !username.isEmpty();
        if (hasLogin != (password != null && !password.isEmpty())) {
            throw new IllegalArgumentException("Provide both a username and a password, or neither");
        }
        if (hasLogin && security == Security.NONE) {
            throw new IllegalArgumentException("Refusing to send an SMTP password without encryption");
        }
        this.host = host.trim();
        this.port = port;
        this.security = security;
        this.username = hasLogin ? username : null;
        this.password = hasLogin ? password : null;
        this.from = from.trim();
    }

    @Override
    public void send(String toAddress, String subject, String body) throws IOException {
        if (!Emails.isValid(toAddress)) {
            throw new IllegalArgumentException("Invalid recipient address");
        }
        requireNoLineBreaks(subject, "subject");
        String to = toAddress.trim();

        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, port), TIMEOUT_MS);
            socket.setSoTimeout(TIMEOUT_MS);
            if (security == Security.SSL) {
                socket = startTls(socket);
            }

            Wire wire = new Wire(socket);
            wire.expect(wire.readReply(), 220);
            wire.command("EHLO localhost", 250);

            if (security == Security.STARTTLS) {
                wire.command("STARTTLS", 220);
                socket = startTls(socket);
                wire = new Wire(socket);
                wire.command("EHLO localhost", 250);
            }

            if (username != null) {
                wire.command("AUTH LOGIN", 334);
                wire.command(b64(username), 334);
                wire.command(b64(password), 235);
            }

            wire.command("MAIL FROM:<" + from + ">", 250);
            wire.command("RCPT TO:<" + to + ">", 250, 251);
            wire.command("DATA", 354);
            wire.write(buildMessage(to, subject, body) + CRLF + "." + CRLF);
            wire.expect(wire.readReply(), 250);

            try {
                wire.command("QUIT", 221);
            } catch (IOException ignored) {
                // the message has been accepted; a messy goodbye doesn't matter
            }
        } finally {
            socket.close();
        }
    }

    // ---------- Message ----------

    private String buildMessage(String to, String subject, String body) {
        String domain = from.substring(from.indexOf('@') + 1);
        String encodedBody = Base64.getMimeEncoder(76, CRLF.getBytes(StandardCharsets.US_ASCII))
                .encodeToString(body.getBytes(StandardCharsets.UTF_8));
        return "Date: " + DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now()) + CRLF
                + "From: <" + from + ">" + CRLF
                + "To: <" + to + ">" + CRLF
                + "Subject: " + encodeHeader(subject) + CRLF
                + "Message-ID: <" + UUID.randomUUID() + "@" + domain + ">" + CRLF
                + "MIME-Version: 1.0" + CRLF
                + "Content-Type: text/plain; charset=UTF-8" + CRLF
                + "Content-Transfer-Encoding: base64" + CRLF
                + CRLF
                + encodedBody;
    }

    /** Plain ASCII subjects go through as-is; anything else becomes RFC 2047 encoded words. */
    static String encodeHeader(String text) {
        if (text.chars().allMatch(c -> c >= 32 && c < 127)) {
            return text;
        }
        StringBuilder out = new StringBuilder();
        StringBuilder chunk = new StringBuilder();
        int chunkBytes = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            String ch = new String(Character.toChars(cp));
            int bytes = ch.getBytes(StandardCharsets.UTF_8).length;
            if (chunkBytes + bytes > 42) { // keeps each encoded word under the 75-character limit
                appendWord(out, chunk);
                chunk.setLength(0);
                chunkBytes = 0;
            }
            chunk.append(ch);
            chunkBytes += bytes;
            i += Character.charCount(cp);
        }
        appendWord(out, chunk);
        return out.toString();
    }

    private static void appendWord(StringBuilder out, StringBuilder chunk) {
        if (chunk.length() == 0) {
            return;
        }
        if (out.length() > 0) {
            out.append(' ');
        }
        out.append("=?UTF-8?B?")
           .append(Base64.getEncoder().encodeToString(chunk.toString().getBytes(StandardCharsets.UTF_8)))
           .append("?=");
    }

    private static void requireNoLineBreaks(String value, String what) {
        if (value == null || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) {
            throw new IllegalArgumentException("Invalid " + what + " (line breaks are not allowed)");
        }
    }

    private static String b64(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    // ---------- TLS ----------

    /** Wraps an open socket in TLS, checking the certificate against the host name. */
    private SSLSocket startTls(Socket plain) throws IOException {
        try {
            SSLSocket ssl = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                    .createSocket(plain, host, port, true);
            SSLParameters params = ssl.getSSLParameters();
            params.setEndpointIdentificationAlgorithm("HTTPS");
            ssl.setSSLParameters(params);
            ssl.startHandshake();
            return ssl;
        } catch (IOException e) {
            plain.close();
            throw e;
        }
    }

    // ---------- Protocol plumbing ----------

    private static final class Wire {
        private final BufferedReader in;
        private final BufferedWriter out;

        Wire(Socket socket) throws IOException {
            this.in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            this.out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
        }

        void write(String text) throws IOException {
            out.write(text);
            out.flush();
        }

        void command(String line, int... okCodes) throws IOException {
            write(line + CRLF);
            expect(readReply(), okCodes);
        }

        /** Reads one (possibly multi-line) reply and returns its text, starting with the 3-digit code. */
        String readReply() throws IOException {
            StringBuilder reply = new StringBuilder();
            String line;
            do {
                line = in.readLine();
                if (line == null) {
                    throw new IOException("SMTP server closed the connection unexpectedly");
                }
                if (line.length() < 3 || !Character.isDigit(line.charAt(0))) {
                    throw new IOException("Unexpected SMTP reply: " + line);
                }
                reply.append(line).append('\n');
            } while (line.length() > 3 && line.charAt(3) == '-');
            return reply.toString().trim();
        }

        void expect(String reply, int... okCodes) throws IOException {
            int code;
            try {
                code = Integer.parseInt(reply.substring(0, 3));
            } catch (NumberFormatException e) {
                throw new IOException("Unexpected SMTP reply: " + reply);
            }
            for (int ok : okCodes) {
                if (code == ok) {
                    return;
                }
            }
            throw new IOException("SMTP server rejected the request: " + reply);
        }
    }
}
