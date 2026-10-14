package com.adjectus.auditops.config.seed;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.datafaker.Faker;
import org.springframework.stereotype.Component;
import com.adjectus.auditops.audit.Audit;
import com.adjectus.auditops.billing.BillingItem;
import com.adjectus.auditops.billing.BillingRequest;
import com.adjectus.auditops.billing.BillingRequestRepository;
import com.adjectus.auditops.internalauditor.InternalAuditor;

@Component
public class BillingSeeder {
  private final BillingRequestRepository billingRequestRepo;
  private final Faker faker = new Faker(Locale.of("en", "IN"), new Random(42));

  public BillingSeeder(BillingRequestRepository billingRequestRepository) {
    this.billingRequestRepo = billingRequestRepository;
  }

  public List<BillingRequest> seed(List<Audit> completedAudits, List<InternalAuditor> internalAuditors) {
    List<BillingRequest> billingRequests = new ArrayList<>();

    // Seed billing requests for ~150 completed audits
    int targetCount = Math.min(150, completedAudits.size());

    for (int i = 0; i < targetCount; i++) {
      Audit audit = completedAudits.get(i);
      BillingRequest br = new BillingRequest();
      br.setAudit(audit);
      br.setCreatedAt(LocalDateTime.now().minusDays((i % 10) + 1));
      br.setSubmittedAt(br.getCreatedAt().plusHours(2));

      if (audit.getCompleted() != null && audit.getCompleted().getInternalAuditor() != null) {
        br.setInternalAuditor(audit.getCompleted().getInternalAuditor());
      } else if (internalAuditors != null && !internalAuditors.isEmpty()) {
        br.setInternalAuditor(internalAuditors.get(i % internalAuditors.size()));
      }

      if (audit.getProforma() != null && audit.getProforma().getProjectManager() != null) {
        br.setProjectManager(audit.getProforma().getProjectManager());
      }

      boolean isDisputed = (i % 6 == 1) || (i % 6 == 2) || (audit.getId() != null && audit.getId() == 839L);
      if (isDisputed) {
        br.setStatus("DISPUTED");
        br.setDisputeStatus((i % 2 == 0) ? "SENT_TO_AUDITOR" : "RESPONDED_BY_AUDITOR");
        br.setDisputedAt(br.getSubmittedAt().plusHours(12));
        if ("RESPONDED_BY_AUDITOR".equals(br.getDisputeStatus())) {
          br.setLastInteractionAt(br.getDisputedAt().plusHours(6));
        } else {
          br.setLastInteractionAt(br.getDisputedAt());
        }
        br.setRejectionReason(
            faker
                .options()
                .option(
                    "Receipt amounts differ from claim and unverified ride receipt attached. Please review flagged bills.",
                    "GST invoice missing for hotel stay and travel bill amount exceeds ticket fare. Please revise.",
                    "Food allowance exceeds policy limits and travel ticket shows lower amount. Please adjust."));
      } else if (i % 3 == 0) {
        br.setStatus("APPROVED");
        br.setApprovedAt(br.getSubmittedAt().plusDays(1));
        br.setLastInteractionAt(br.getApprovedAt());
      } else {
        br.setStatus("PENDING_APPROVAL");
        br.setLastInteractionAt(br.getSubmittedAt());
      }

      br.setNotes(
          faker
              .options()
              .option(
                  "Outstation audit travel and stay expenses. All original tickets and invoices attached.",
                  "Bus and auto expenses for city audit, along with overnight hotel stay.",
                  "Train tickets and Rapido commute for store stock verification.",
                  "Travel via train + local Rapido; accommodation at Oyo near store location."));

      List<BillingItem> items = new ArrayList<>();
      int travelAmt = 0;
      int stayAmt = 0;
      int otherAmt = 0;

      // 1. Travel item
      BillingItem travelItem = new BillingItem();
      travelItem.setBillingRequest(br);
      travelItem.setCategory("TRAVEL");
      String travelMode = faker.options().option("TRAIN", "BUS", "RAPIDO", "OWN_TRANSPORT", "AUTO");
      travelItem.setExpenseType(travelMode);
      int tAmount = faker.number().numberBetween(650, 2200);
      travelItem.setAmount(tAmount);
      travelItem.setOriginalAmount(tAmount);
      travelItem.setBillDate(LocalDate.now().minusDays((i % 15) + 2));
      travelItem.setBillNumber(travelMode + "-" + faker.number().numberBetween(100000, 999999));
      travelItem.setDescription(travelMode + " travel for audit trip to " + (audit.getStore() != null && audit.getStore().getCity() != null ? audit.getStore().getCity().getName() : "destination"));
      travelItem.setFileUrl("http://127.0.0.1:9000/proforma-invoices/sign-offs/sample-sign-off-" + ((i % 10) + 1) + ".pdf");
      travelItem.setFileName("receipt-" + travelMode.toLowerCase() + ".pdf");
      travelItem.setCreatedAt(br.getCreatedAt());

      if (isDisputed) {
        int verifiedAmt = Math.max(350, tAmount - 350);
        travelItem.setPmStatus("AMOUNT_DISPUTED");
        travelItem.setPmAmount(verifiedAmt);
        travelItem.setPmNotes("Claimed ₹" + tAmount + ", but ticket shows fare ₹" + verifiedAmt + " (seat reservation addon not reimbursable).");
        if ("RESPONDED_BY_AUDITOR".equals(br.getDisputeStatus())) {
          travelItem.setAuditorNotes("Updated fare receipt provided; ticket fare adjusted to ₹" + verifiedAmt + ".");
        }
      } else {
        travelItem.setPmStatus(null);
      }

      items.add(travelItem);
      travelAmt += tAmount;

      // 2. Accommodation item (for 80% of audits)
      if (i % 5 != 0) {
        BillingItem stayItem = new BillingItem();
        stayItem.setBillingRequest(br);
        stayItem.setCategory("ACCOMMODATION");
        String stayType = faker.options().option("OYO", "HOTEL", "PRIVATE_SEARCH", "GUEST_HOUSE");
        stayItem.setExpenseType(stayType);
        int sAmount = faker.number().numberBetween(800, 3000);
        stayItem.setAmount(sAmount);
        stayItem.setOriginalAmount(sAmount);
        stayItem.setBillDate(LocalDate.now().minusDays((i % 15) + 2));
        stayItem.setBillNumber(stayType + "-INV-" + faker.number().numberBetween(1000, 9999));
        stayItem.setDescription(stayType + " room stay near store location for physical inventory");
        stayItem.setFileUrl("http://127.0.0.1:9000/proforma-invoices/sign-offs/sample-sign-off-" + (((i + 1) % 10) + 1) + ".pdf");
        stayItem.setFileName("stay-invoice-" + stayType.toLowerCase() + ".pdf");
        stayItem.setCreatedAt(br.getCreatedAt());
        stayItem.setPmStatus(null);
        items.add(stayItem);
        stayAmt += sAmount;
      }

      // 3. Local commute / Rapido (for 60% of audits)
      if (i % 3 != 0) {
        BillingItem localCommute = new BillingItem();
        localCommute.setBillingRequest(br);
        localCommute.setCategory("TRAVEL");
        localCommute.setExpenseType("RAPIDO");
        int rAmount = faker.number().numberBetween(80, 250);
        localCommute.setAmount(rAmount);
        localCommute.setOriginalAmount(rAmount);
        localCommute.setBillDate(LocalDate.now().minusDays((i % 15) + 1));
        localCommute.setBillNumber("RAPIDO-" + faker.number().numberBetween(20000, 99999));
        localCommute.setDescription("Rapido bike taxi between station/hotel and client store");
        localCommute.setFileUrl("http://127.0.0.1:9000/proforma-invoices/sign-offs/sample-sign-off-" + (((i + 2) % 10) + 1) + ".pdf");
        localCommute.setFileName("rapido-ride-receipt.pdf");
        localCommute.setCreatedAt(br.getCreatedAt());

        if (isDisputed) {
          localCommute.setPmStatus("INVALID");
          localCommute.setPmAmount(0);
          localCommute.setPmNotes("Ride receipt missing date and transaction ID. Please attach valid app screenshot or accept invalidation.");
        } else {
          localCommute.setPmStatus(null);
        }

        items.add(localCommute);
        travelAmt += rAmount;
      }

      // 4. Other/Food item
      if (i % 2 == 0) {
        BillingItem foodItem = new BillingItem();
        foodItem.setBillingRequest(br);
        foodItem.setCategory("OTHER");
        foodItem.setExpenseType("FOOD");
        int fAmount = faker.number().numberBetween(150, 450);
        foodItem.setAmount(fAmount);
        foodItem.setOriginalAmount(fAmount);
        foodItem.setBillDate(LocalDate.now().minusDays((i % 15) + 1));
        foodItem.setBillNumber("FOOD-" + faker.number().numberBetween(100, 999));
        foodItem.setDescription("Daily meal allowance during store audit execution");
        foodItem.setFileUrl("http://127.0.0.1:9000/proforma-invoices/sign-offs/sample-sign-off-" + (((i + 3) % 10) + 1) + ".pdf");
        foodItem.setFileName("food-bill.pdf");
        foodItem.setCreatedAt(br.getCreatedAt());
        foodItem.setPmStatus(null);
        items.add(foodItem);
        otherAmt += fAmount;
      }

      // 5. Seed a discarded item for dispute history in some disputed audits
      if (isDisputed && i % 2 == 1) {
        BillingItem discardedItem = new BillingItem();
        discardedItem.setBillingRequest(br);
        discardedItem.setCategory("OTHER");
        discardedItem.setExpenseType("FOOD");
        discardedItem.setAmount(320);
        discardedItem.setOriginalAmount(320);
        discardedItem.setPmStatus("INVALID");
        discardedItem.setPmAmount(0);
        discardedItem.setPmNotes("Personal snacks & beverage not reimbursable under audit travel policy.");
        discardedItem.setAuditorNotes("Accepted invalidation. Removed from claim.");
        discardedItem.setIsDiscarded(true);
        discardedItem.setBillDate(LocalDate.now().minusDays((i % 15) + 3));
        discardedItem.setBillNumber("CAFE-" + faker.number().numberBetween(100, 999));
        discardedItem.setDescription("Airport cafe receipt");
        discardedItem.setFileUrl("http://127.0.0.1:9000/proforma-invoices/sign-offs/sample-sign-off-1.pdf");
        discardedItem.setFileName("cafe-receipt.pdf");
        discardedItem.setCreatedAt(br.getCreatedAt().minusDays(1));
        items.add(discardedItem);
      }

      br.setItems(items);
      br.setTravelAmount(travelAmt);
      br.setAccommodationAmount(stayAmt);
      br.setOtherAmount(otherAmt);
      br.setTotalAmount(travelAmt + stayAmt + otherAmt);

      billingRequests.add(br);
    }

    return billingRequestRepo.saveAll(billingRequests);
  }
}
