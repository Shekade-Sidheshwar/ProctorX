package com.proctorx.util;

import com.proctorx.dao.EmailLogDAO;
import com.proctorx.model.Exam;
import com.proctorx.model.Result;
import com.proctorx.model.User;

import javax.activation.DataHandler;
import javax.activation.DataSource;
import javax.activation.FileDataSource;
import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Multipart;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class EmailUtil {
    private static final String CONFIG_FILE = "config.properties";
    private static final EmailLogDAO EMAIL_LOG_DAO = new EmailLogDAO();

    private EmailUtil() {
    }

    public static Properties loadConfig() {
        Properties config = new Properties();
        try (InputStream classpath = EmailUtil.class.getClassLoader().getResourceAsStream(CONFIG_FILE)) {
            if (classpath != null) {
                config.load(classpath);
                return config;
            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        try (InputStream file = new FileInputStream(CONFIG_FILE)) {
            config.load(file);
        } catch (IOException e) {
            e.printStackTrace();
        }
        return config;
    }

    public static void sendEmail(String to, String subject, String htmlBody) throws MessagingException {
        MimeMessage message = createMessage(to, subject);
        message.setContent(htmlBody, "text/html; charset=UTF-8");
        Transport.send(message);
    }

    public static void sendResultEmail(User student, Exam exam, Result result) {
        String status = result.isPassed() ? "PASS" : "FAIL";
        try {
            String html = """
                    <div style="font-family:Arial,sans-serif;color:#0f172a;line-height:1.5">
                      <h2 style="margin:0 0 12px">ProctorX Result Published</h2>
                      <p>Hello %s,</p>
                      <p>Your result for <strong>%s</strong> is ready.</p>
                      <table style="border-collapse:collapse;margin-top:12px">
                        <tr><td style="padding:6px 14px 6px 0">Score</td><td style="padding:6px 0"><strong>%.2f / %d</strong></td></tr>
                        <tr><td style="padding:6px 14px 6px 0">Pass marks</td><td style="padding:6px 0">%d</td></tr>
                        <tr><td style="padding:6px 14px 6px 0">Result</td><td style="padding:6px 0"><strong>%s</strong></td></tr>
                      </table>
                    </div>
                    """.formatted(escape(student.getName()), escape(exam.getTitle()), result.getScore(),
                    exam.getTotalMarks(), exam.getPassMarks(), status);
            sendEmail(student.getEmail(), "Result for " + exam.getTitle(), html);
            EMAIL_LOG_DAO.log(student.getId(), "RESULT", "SENT", result.getAttemptId());
        } catch (Exception e) {
            EMAIL_LOG_DAO.log(student.getId(), "RESULT", "FAILED", result.getAttemptId());
            e.printStackTrace();
        }
    }

    public static void sendCertificateEmail(User student, Exam exam, String pdfPath) {
        sendCertificateEmail(student, exam, pdfPath, null);
    }

    public static void sendCertificateEmail(User student, Exam exam, String pdfPath, Integer attemptId) {
        try {
            MimeMessage message = createMessage(student.getEmail(), "Certificate for " + exam.getTitle());

            MimeBodyPart htmlPart = new MimeBodyPart();
            htmlPart.setContent("""
                    <div style="font-family:Arial,sans-serif;color:#0f172a;line-height:1.5">
                      <h2 style="margin:0 0 12px">Your ProctorX Certificate</h2>
                      <p>Hello %s,</p>
                      <p>Congratulations on passing <strong>%s</strong>. Your certificate is attached.</p>
                    </div>
                    """.formatted(escape(student.getName()), escape(exam.getTitle())), "text/html; charset=UTF-8");

            MimeBodyPart attachmentPart = new MimeBodyPart();
            DataSource source = new FileDataSource(pdfPath);
            attachmentPart.setDataHandler(new DataHandler(source));
            attachmentPart.setFileName("certificate-" + resultSafeName(exam.getTitle()) + ".pdf");

            Multipart multipart = new MimeMultipart();
            multipart.addBodyPart(htmlPart);
            multipart.addBodyPart(attachmentPart);
            message.setContent(multipart);

            Transport.send(message);
            EMAIL_LOG_DAO.log(student.getId(), "CERTIFICATE", "SENT", attemptId);
        } catch (Exception e) {
            EMAIL_LOG_DAO.log(student.getId(), "CERTIFICATE", "FAILED", attemptId);
            e.printStackTrace();
        }
    }

    private static MimeMessage createMessage(String to, String subject) throws MessagingException {
        Properties config = loadConfig();
        String host = config.getProperty("smtp.host", "").trim();
        String port = config.getProperty("smtp.port", "587").trim();
        String user = config.getProperty("smtp.user", "").trim();
        String password = config.getProperty("smtp.password", "");
        boolean ssl = Boolean.parseBoolean(config.getProperty("smtp.ssl", "false"));

        Properties props = new Properties();
        props.put("mail.smtp.host", host);
        props.put("mail.smtp.port", port);
        props.put("mail.smtp.auth", Boolean.toString(!user.isEmpty()));
        props.put("mail.smtp.starttls.enable", Boolean.toString(!ssl));
        props.put("mail.smtp.ssl.enable", Boolean.toString(ssl));
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");

        Session session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return user.isEmpty() ? null : new PasswordAuthentication(user, password);
            }
        });
        MimeMessage message = new MimeMessage(session);
        message.setFrom(new InternetAddress(user.isEmpty() ? "no-reply@proctorx.local" : user));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to, false));
        message.setSubject(subject, "UTF-8");
        return message;
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String resultSafeName(String value) {
        return value == null ? "exam" : value.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }
}
