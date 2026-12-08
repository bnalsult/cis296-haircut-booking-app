package service;

import dao.ReminderDAO;
import email.EmailSender;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.DueReminder;

/**
 * Emails each customer a reminder about an hour before their appointment.
 *
 * Once started it checks every minute, so a reminder goes out between 59 and 60 minutes before the
 * appointment. Appointments booked less than an hour ahead are reminded at the next check. Each
 * appointment is reminded once; if its time changes (rescheduled) it is reminded again for the new time.
 * Customers without an email are skipped until one is added.
 * 
 * Gen-AI Usage:
 *    AI was used to create this class to integrate with the database and allow for sending email reminders to customers about their appointments.
 */
public class ReminderService {
    /** How long before the appointment the reminder is sent. */
    public static final int LEAD_MINUTES = 60;

    private static final Logger LOG = Logger.getLogger(ReminderService.class.getName());
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEEE, MMMM d 'at' h:mm a", Locale.US);
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.US);

    private final EmailSender sender;
    private final ReminderDAO dao;
    private final Duration pollInterval;
    private ScheduledExecutorService scheduler;

    public ReminderService(EmailSender sender) {
        this(sender, new ReminderDAO(), Duration.ofMinutes(1));
    }

    public ReminderService(EmailSender sender, ReminderDAO dao, Duration pollInterval) {
        this.sender = sender;
        this.dao = dao;
        this.pollInterval = pollInterval;
    }

    /** Starts checking in the background. Safe to leave running; the thread won't keep the app open. */
    public synchronized void start() {
        if (scheduler != null) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "reminder-service");
            thread.setDaemon(true);
            return thread;
        });
        scheduler.scheduleWithFixedDelay(() -> {
            try {
                sendDueReminders();
            } catch (Throwable t) { // an uncaught error would silently stop the schedule
                LOG.log(Level.SEVERE, "Reminder check failed", t);
            }
        }, 0, pollInterval.toMillis(), TimeUnit.MILLISECONDS);
    }

    public synchronized void stop() {
        if (scheduler == null) {
            return;
        }
        scheduler.shutdown();
        try {
            scheduler.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        scheduler = null;
    }

    public int sendDueReminders() throws SQLException {
        return sendDueReminders(LocalDateTime.now());
    }

    /** Sends every reminder that is due at {@code now}. Returns how many emails were sent. */
    public int sendDueReminders(LocalDateTime now) throws SQLException {
        int sent = 0;
        List<DueReminder> due = dao.findDue(now, LEAD_MINUTES);
        for (DueReminder reminder : due) {
            // Claim first so two checks running at once can't both send it.
            if (!dao.claim(reminder, now)) {
                continue;
            }
            try {
                sender.send(reminder.email(), subject(reminder), body(reminder, now));
                sent++;
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Could not send reminder for appointment " + reminder.appointmentId()
                        + "; will retry at the next check", e);
                dao.release(reminder.appointmentId());
            }
        }
        return sent;
    }

    // ---------- Message text ----------

    static String subject(DueReminder r) {
        return "Reminder: your appointment with " + singleLine(r.barberName()) + " at " + CLOCK.format(r.start());
    }

    static String body(DueReminder r, LocalDateTime now) {
        long minutes = Math.max(1, ChronoUnit.MINUTES.between(now, r.start()));
        String timing = minutes >= 55 ? "in about an hour" : "in about " + minutes + " minutes";

        StringBuilder body = new StringBuilder();
        body.append("Hi ").append(singleLine(r.customerName())).append(",\n\n")
            .append("This is a reminder that your appointment starts ").append(timing).append(".\n\n")
            .append("  Service: ").append(r.serviceTitle()).append(" (").append(r.durationMinutes()).append(" min)\n")
            .append("  Barber:  ").append(r.barberName()).append('\n')
            .append("  When:    ").append(WHEN.format(r.start())).append('\n')
            .append("  Price:   $").append(String.format(Locale.US, "%.2f", r.price())).append("\n\n")
            .append("Can't make it? Please cancel or reschedule in the app so someone else can have the slot.\n\n")
            .append("See you soon!\n");
        return body.toString();
    }

    private static String singleLine(String text) {
        return text.replaceAll("[\\r\\n]+", " ").trim();
    }
}
