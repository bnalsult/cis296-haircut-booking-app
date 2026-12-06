package email;

import java.io.IOException;

/** Sends one plain-text email. */
public interface EmailSender {
    void send(String toAddress, String subject, String body) throws IOException;
}
