package com.adjectus.auditops.config.seed;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.notification.Notification;
import com.adjectus.auditops.notification.NotificationRepository;

@Component
@RequiredArgsConstructor
public class NotificationSeeder {
  private final NotificationRepository repo;

  public List<Notification> seed() {
    return seed("pm3@example.com");
  }

  public List<Notification> seed(String pmEmail) {
    List<Notification> list = new ArrayList<>();
    LocalDateTime now = LocalDateTime.now();

    // 1. PM Notifications (ROLE_PROJECT_MANAGER)
    Notification pm1 = new Notification();
    pm1.setRecipientRole("ROLE_PROJECT_MANAGER");
    pm1.setRecipientEmail(pmEmail);
    pm1.setTitle("New Billing Claim Submitted");
    pm1.setMessage("Auditor submitted an outstation travel and stay billing claim of ₹3,450 for review.");
    pm1.setType("BILLING");
    pm1.setLink("/audits/billing");
    pm1.setIsRead(false);
    pm1.setCreatedAt(now.minusMinutes(18));
    list.add(pm1);

    Notification pm2 = new Notification();
    pm2.setRecipientRole("ROLE_PROJECT_MANAGER");
    pm2.setRecipientEmail(pmEmail);
    pm2.setTitle("Disputed Claim Responded");
    pm2.setMessage("Auditor updated revised fare tickets for audit #839. Ready for final review.");
    pm2.setType("BILLING");
    pm2.setLink("/audits/billing?tab=disputed");
    pm2.setIsRead(false);
    pm2.setCreatedAt(now.minusHours(2));
    list.add(pm2);

    Notification pm3 = new Notification();
    pm3.setRecipientRole("ROLE_PROJECT_MANAGER");
    pm3.setRecipientEmail(pmEmail);
    pm3.setTitle("Upcoming Audits Alert");
    pm3.setMessage("5 audits are scheduled within the next 48 hours. Please verify auditor assignments.");
    pm3.setType("WARNING");
    pm3.setLink("/audits/unassigned");
    pm3.setIsRead(false);
    pm3.setCreatedAt(now.minusHours(5));
    list.add(pm3);

    Notification pm4 = new Notification();
    pm4.setRecipientRole("ROLE_PROJECT_MANAGER");
    pm4.setRecipientEmail(pmEmail);
    pm4.setTitle("Audit Completed");
    pm4.setMessage("Store D-Mart Electronic City stock count has been signed off and completed.");
    pm4.setType("SUCCESS");
    pm4.setLink("/audits/completed-billing");
    pm4.setIsRead(true);
    pm4.setCreatedAt(now.minusDays(1));
    pm4.setReadAt(now.minusHours(20));
    list.add(pm4);

    Notification pm5 = new Notification();
    pm5.setRecipientRole("ROLE_PROJECT_MANAGER");
    pm5.setRecipientEmail(pmEmail);
    pm5.setTitle("Proforma Invoice Processed");
    pm5.setMessage("Proforma invoice for Tata Croma has been verified with 12 stores.");
    pm5.setType("INFO");
    pm5.setLink("/proformas");
    pm5.setIsRead(true);
    pm5.setCreatedAt(now.minusDays(2));
    pm5.setReadAt(now.minusDays(1));
    list.add(pm5);

    // 2. Auditor Notifications (ROLE_AUDITOR)
    Notification aud1 = new Notification();
    aud1.setRecipientRole("ROLE_AUDITOR");
    aud1.setTitle("Dispute Returned for Revision");
    aud1.setMessage("Project Manager requested revised ticket receipts on your claim. Please update amounts.");
    aud1.setType("BILLING");
    aud1.setLink("/auditor/billing?tab=disputed");
    aud1.setIsRead(false);
    aud1.setCreatedAt(now.minusHours(3));
    list.add(aud1);

    Notification aud2 = new Notification();
    aud2.setRecipientRole("ROLE_AUDITOR");
    aud2.setTitle("Physical Audit Due Today");
    aud2.setMessage("Physical inventory audit is scheduled for today at More Supermarket Koramangala.");
    aud2.setType("AUDIT");
    aud2.setLink("/auditor/due");
    aud2.setIsRead(false);
    aud2.setCreatedAt(now.minusHours(6));
    list.add(aud2);

    Notification aud3 = new Notification();
    aud3.setRecipientRole("ROLE_AUDITOR");
    aud3.setTitle("Billing Claim Approved");
    aud3.setMessage("Your travel reimbursement claim of ₹2,100 for Spencers Hypermarket was approved.");
    aud3.setType("SUCCESS");
    aud3.setLink("/auditor/completed");
    aud3.setIsRead(true);
    aud3.setCreatedAt(now.minusDays(1));
    aud3.setReadAt(now.minusHours(14));
    list.add(aud3);

    return repo.saveAll(list);
  }
}
