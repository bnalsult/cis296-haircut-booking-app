package email;

import java.util.logging.Logger;

/** Stand-in used when no SMTP server is configured: logs the email instead of sending it. */
public class ConsoleEmailSender implements EmailSender {
    private static final Logger LOG = Logger.getLogger(ConsoleEmailSender.class.getName());

    @Override
    public void send(String toAddress, String subject, String body) {
        LOG.info("SMTP is not configured, so this email was NOT sent.\nTo: " + toAddress
                + "\nSubject: " + subject + "\n\n" + body);
    }
}
