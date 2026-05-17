package com.example.demo.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.service.GmailDraftService;
import com.example.dto.EmailRequest;

@RestController
@RequestMapping("/email")
public class MailController {

    @Autowired
    private GmailDraftService gmailDraftService;

    @PostMapping("/draft")
    public String createDraft(@RequestBody EmailRequest request) {
        return gmailDraftService.createDraft(request);
    }
}