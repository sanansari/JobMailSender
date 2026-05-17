package com.example.demo.service;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Base64;
import java.util.Collections;
import java.util.Properties;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.example.dto.EmailRequest;
import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import jakarta.activation.DataHandler;
import jakarta.activation.DataSource;
import jakarta.activation.FileDataSource;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.GmailScopes;
import com.google.api.services.gmail.model.Draft;
import com.google.api.services.gmail.model.Message;

@Service
public class GmailDraftService {

    private static final String APPLICATION_NAME = "Job Mail Sender";
    private static final GsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();
    private static final String TOKENS_DIRECTORY_PATH = "tokens";

    @Value("${app.gmail.sender}")
    private String senderEmail;

    // -------------------------------------------------------
    // Runs ONCE — opens browser for Google login, stores token
    // After first run, token is saved in tokens/ folder
    // -------------------------------------------------------
    private Credential getCredentials(NetHttpTransport httpTransport) throws Exception {

        InputStream in = GmailDraftService.class.getResourceAsStream("/credentials.json");

        if (in == null) {
            throw new FileNotFoundException(
                "credentials.json not found in src/main/resources. " +
                "Download it from Google Cloud Console."
            );
        }

        GoogleClientSecrets clientSecrets =
                GoogleClientSecrets.load(JSON_FACTORY, new InputStreamReader(in));

        GoogleAuthorizationCodeFlow flow =
                new GoogleAuthorizationCodeFlow.Builder(
                        httpTransport,
                        JSON_FACTORY,
                        clientSecrets,
                        // GMAIL_COMPOSE = can only create drafts/send, cannot read your emails
                        Collections.singleton(GmailScopes.GMAIL_COMPOSE))
                        .setDataStoreFactory(
                                new FileDataStoreFactory(new File(TOKENS_DIRECTORY_PATH)))
                        .setAccessType("offline")
                        .build();

        LocalServerReceiver receiver =
                new LocalServerReceiver.Builder().setPort(8888).build();

        // Opens browser on first run only — subsequent calls use stored token
        return new AuthorizationCodeInstalledApp(flow, receiver).authorize("user");
    }

    public String createDraft(EmailRequest request) {

        // Validate resume file first
        File resumeFile = new File(request.getResumePath());

        if (!resumeFile.exists()) {
            return "Failed: Resume not found at → " + request.getResumePath();
        }

        if (!resumeFile.getName().toLowerCase().endsWith(".pdf")) {
            return "Failed: Only PDF resumes are supported.";
        }

        // Validate email list
        if (request.getToEmails() == null || request.getToEmails().isEmpty()) {
            return "Failed: No recipient emails provided.";
        }

        try {

            NetHttpTransport httpTransport = GoogleNetHttpTransport.newTrustedTransport();

            Gmail gmailService = new Gmail.Builder(
                    httpTransport,
                    JSON_FACTORY,
                    getCredentials(httpTransport))
                    .setApplicationName(APPLICATION_NAME)
                    .build();

            int successCount = 0;
            int failCount = 0;
            StringBuilder result = new StringBuilder();

            // ✅ Loop through each email — create one draft per recipient
            for (String toEmail : request.getToEmails()) {

                try {

                    MimeMessage email = buildEmail(request, resumeFile, toEmail);

                    ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                    email.writeTo(buffer);
                    String encodedEmail = Base64.getUrlEncoder()
                            .encodeToString(buffer.toByteArray());

                    Message message = new Message();
                    message.setRaw(encodedEmail);

                    Draft draft = new Draft();
                    draft.setMessage(message);

                    gmailService.users()
                            .drafts()
                            .create("me", draft)
                            .execute();

                    result.append("✅ Draft created for: ").append(toEmail).append("\n");
                    successCount++;

                } catch (Exception e) {
                    result.append("❌ Failed for: ").append(toEmail)
                          .append(" → ").append(e.getMessage()).append("\n");
                    failCount++;
                }
            }

            result.append("\nTotal: ")
                  .append(successCount).append(" drafts created, ")
                  .append(failCount).append(" failed.");

            return result.toString();

        } catch (Exception e) {
            e.printStackTrace();
            return "❌ Failed to initialize Gmail service: " + e.getMessage();
        }
    }

    private MimeMessage buildEmail(EmailRequest request, 
            File resumeFile, 
            String toEmail) throws Exception {

Session session = Session.getDefaultInstance(new Properties(), null);
MimeMessage email = new MimeMessage(session);

email.setFrom(new InternetAddress(senderEmail));
email.addRecipient(
jakarta.mail.Message.RecipientType.TO,
new InternetAddress(toEmail)   // ✅ uses individual email
);
email.setSubject(request.getSubject());

MimeBodyPart textPart = new MimeBodyPart();
textPart.setText(request.getBody());

MimeBodyPart attachmentPart = new MimeBodyPart();
DataSource source = new FileDataSource(resumeFile);
attachmentPart.setDataHandler(new DataHandler(source));
attachmentPart.setFileName("Resume.pdf");

MimeMultipart multipart = new MimeMultipart();
multipart.addBodyPart(textPart);
multipart.addBodyPart(attachmentPart);

email.setContent(multipart);

return email;
}
}