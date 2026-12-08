package com.adjectus.auditops.common.util;

import org.springframework.data.domain.Sort;
import tools.jackson.databind.ObjectMapper;

public class RaQueryParser {
  private static final ObjectMapper mapper = new ObjectMapper();

  public static long[] parseRange(String range) throws Exception {
    return mapper.readValue(range, long[].class);
  }

  public static String normalizeSortField(String field) {
    if (field == null || field.isBlank()) {
      return "id";
    }
    return switch (field.trim()) {
      case "receivedDate", "submittedAt", "billing.submittedAt", "billingRequest.submittedAt", "billing.receivedDate", "submitted_at" ->
          "billingRequest.submittedAt";
      case "lastInteractionDate", "lastInteractionAt", "billing.lastInteractionAt", "billingRequest.lastInteractionAt", "billing.lastInteractionDate", "last_interaction_at" ->
          "billingRequest.lastInteractionAt";
      case "approvedDate", "approvedAt", "billing.approvedAt", "billingRequest.approvedAt", "billing.approvedDate", "approved_at" ->
          "billingRequest.approvedAt";
      case "disputedDate", "disputedAt", "billing.disputedAt", "billingRequest.disputedAt", "disputed_at" ->
          "billingRequest.disputedAt";
      case "completedDate", "completed.date", "completed.approvedAt" -> "completed.approvedAt";
      case "completed.submittedAt" -> "completed.submittedAt";
      case "createdAt", "created_at", "dateAdded" -> "createdAt";
      case "scheduledDate", "auditDate" -> "auditDate";
      case "previousDate" -> "previousDate";
      case "newDate" -> "newDate";
      case "rescheduledAt" -> "rescheduledAt";
      case "rescheduledByName" -> "rescheduledByName";
      case "reason" -> "reason";
      case "store", "store.name" -> "store.name";
      case "city", "city.name", "store.city.name" -> "store.city.name";
      case "client", "client.name", "store.brand.client.name" -> "store.brand.client.name";
      case "brand", "brand.name", "store.brand.name" -> "store.brand.name";
      default -> field.trim();
    };
  }

  public static Sort parseSort(String sort) {
    if (sort == null || sort.isBlank()) {
      return Sort.by(Sort.Order.desc("id"));
    }
    try {
      String[] values = mapper.readValue(sort, String[].class);
      String field = normalizeSortField(values[0]);
      String direction = values.length > 1 ? values[1] : "DESC";

      Sort.Order order = direction.equalsIgnoreCase("ASC")
          ? Sort.Order.asc(field).nullsLast()
          : Sort.Order.desc(field).nullsLast();
      return Sort.by(order);
    } catch (Exception e) {
      return Sort.by(Sort.Order.desc("id"));
    }
  }

  public static Sort parseSort(String sort, String defaultField, String defaultDirection) {
    if (sort == null || sort.isBlank()) {
      String field = normalizeSortField(defaultField);
      Sort.Order order = "ASC".equalsIgnoreCase(defaultDirection)
          ? Sort.Order.asc(field).nullsLast()
          : Sort.Order.desc(field).nullsLast();
      return Sort.by(order);
    }
    return parseSort(sort);
  }

  public static String[] parseSort2(String sort) {
    try {
      return mapper.readValue(sort, String[].class);
    } catch (Exception e) {
      return new String[] {"id", "DESC"};
    }
  }

  public static java.util.List<Long> parseLongList(tools.jackson.databind.JsonNode node) {
    java.util.List<Long> list = new java.util.ArrayList<>();
    if (node == null || node.isNull()) return list;
    if (node.isArray()) {
      for (tools.jackson.databind.JsonNode item : node) {
        if (item.isNumber()) {
          list.add(item.asLong());
        } else if (item.isTextual() && !item.asText().isBlank()) {
          try {
            list.add(Long.parseLong(item.asText().trim()));
          } catch (NumberFormatException ignored) {
          }
        }
      }
    } else if (node.isNumber()) {
      list.add(node.asLong());
    } else if (node.isTextual() && !node.asText().isBlank()) {
      try {
        list.add(Long.parseLong(node.asText().trim()));
      } catch (NumberFormatException ignored) {
      }
    }
    return list;
  }
}
