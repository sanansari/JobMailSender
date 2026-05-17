package com.example.dto;

import java.util.List;

public class EmailRequest {

    private List<String> toEmails;  // ✅ List instead of single email
    private String subject;
    private String body;
    private String resumePath;

    public List<String> getToEmails() { return toEmails; }
    public void setToEmails(List<String> toEmails) { this.toEmails = toEmails; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    public String getResumePath() { return resumePath; }
    public void setResumePath(String resumePath) { this.resumePath = resumePath; }
}