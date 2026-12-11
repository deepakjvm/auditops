package com.adjectus.auditops.common.util;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import org.springframework.data.jpa.domain.Specification;

/**
 * Shared utility for translating AG Grid filterModel payloads ("gridFilters")
 * into JPA Specifications and in-memory predicates.
 */
public final class AgGridFilterSupport {

  private AgGridFilterSupport() {}

  @FunctionalInterface
  public interface ColumnSpecHandler<T> {
    Predicate toPredicate(
        Root<T> root, CriteriaQuery<?> query, CriteriaBuilder cb, Condition condition);
  }

  @FunctionalInterface
  public interface SubqueryFactory<T, E> {
    Subquery<E> build(
        Root<T> root,
        CriteriaQuery<?> query,
        CriteriaBuilder cb,
        Function<Expression<String>, Predicate> textMatcher);
  }

  public record Condition(
      String filterType,
      String type,
      String filterText,
      Double numberFrom,
      Double numberTo,
      LocalDate dateFrom,
      LocalDate dateTo) {

    public boolean isBlankOp() {
      return "blank".equalsIgnoreCase(type);
    }

    public boolean isNotBlankOp() {
      return "notBlank".equalsIgnoreCase(type);
    }

    public boolean isNegatedOp() {
      return "notContains".equalsIgnoreCase(type) || "notEqual".equalsIgnoreCase(type);
    }

    public String positiveCounterpartType() {
      if ("notContains".equalsIgnoreCase(type)) return "contains";
      if ("notEqual".equalsIgnoreCase(type)) return "equals";
      return type;
    }

    public Condition withType(String nextType) {
      return new Condition(filterType, nextType, filterText, numberFrom, numberTo, dateFrom, dateTo);
    }

    public boolean isActive() {
      if (type == null || type.isBlank() || "empty".equalsIgnoreCase(type)) {
        return false;
      }
      if (isBlankOp() || isNotBlankOp() || resolveDatePreset(type) != null) {
        return true;
      }
      if ("inRange".equalsIgnoreCase(type)) {
        return (numberFrom != null && numberTo != null) || (dateFrom != null && dateTo != null);
      }
      return (filterText != null && !filterText.isEmpty())
          || numberFrom != null
          || dateFrom != null;
    }
  }

  public static Map<String, JsonNode> parseGridFilters(ObjectMapper mapper, String filterJson) {
    if (filterJson == null || filterJson.isBlank() || "{}".equals(filterJson.trim())) {
      return Collections.emptyMap();
    }
    try {
      JsonNode root = mapper.readTree(filterJson);
      return parseGridFilters(root);
    } catch (Exception ignored) {
      return Collections.emptyMap();
    }
  }

  public static Map<String, JsonNode> parseGridFilters(JsonNode rootNode) {
    if (rootNode == null || !rootNode.has("gridFilters")) {
      return Collections.emptyMap();
    }
    JsonNode gridFiltersNode = rootNode.get("gridFilters");
    if (gridFiltersNode == null || !gridFiltersNode.isObject()) {
      return Collections.emptyMap();
    }
    Map<String, JsonNode> result = new LinkedHashMap<>();
    for (Map.Entry<String, JsonNode> entry : gridFiltersNode.properties()) {
      if (entry.getValue() != null && entry.getValue().isObject()) {
        result.put(entry.getKey(), entry.getValue());
      }
    }
    return result;
  }

  public static <T> Specification<T> toSpecification(
      Map<String, JsonNode> gridFilters, Function<String, ColumnSpecHandler<T>> resolver) {
    if (gridFilters == null || gridFilters.isEmpty()) {
      return (root, query, cb) -> null;
    }
    Specification<T> combined = (root, query, cb) -> null;
    for (Map.Entry<String, JsonNode> entry : gridFilters.entrySet()) {
      ColumnSpecHandler<T> handler = resolver.apply(entry.getKey());
      if (handler == null) {
        continue;
      }
      JsonNode modelNode = entry.getValue();
      if (modelNode == null || !modelNode.isObject()) {
        continue;
      }
      List<Condition> conditions = extractConditions(modelNode);
      if (conditions.isEmpty()) {
        continue;
      }
      boolean isOr = "OR".equalsIgnoreCase(modelNode.path("operator").asText("AND"));
      Specification<T> colSpec =
          (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            for (Condition c : conditions) {
              Predicate p = handler.toPredicate(root, query, cb, c);
              if (p != null) {
                predicates.add(p);
              }
            }
            if (predicates.isEmpty()) {
              return null;
            }
            if (predicates.size() == 1) {
              return predicates.get(0);
            }
            return isOr
                ? cb.or(predicates.toArray(new Predicate[0]))
                : cb.and(predicates.toArray(new Predicate[0]));
          };
      combined = combined.and(colSpec);
    }
    return combined;
  }

  public static <T> List<T> filterList(
      List<T> items,
      Map<String, JsonNode> gridFilters,
      Function<String, Function<T, Object>> valueExtractorResolver) {
    if (items == null || items.isEmpty() || gridFilters == null || gridFilters.isEmpty()) {
      return items;
    }
    List<Map.Entry<Function<T, Object>, JsonNode>> activeExtractors = new ArrayList<>();
    for (Map.Entry<String, JsonNode> entry : gridFilters.entrySet()) {
      Function<T, Object> extractor = valueExtractorResolver.apply(entry.getKey());
      if (extractor != null && entry.getValue() != null && entry.getValue().isObject()) {
        List<Condition> conds = extractConditions(entry.getValue());
        if (!conds.isEmpty()) {
          activeExtractors.add(Map.entry(extractor, entry.getValue()));
        }
      }
    }
    if (activeExtractors.isEmpty()) {
      return items;
    }
    return items.stream()
        .filter(
            item -> {
              for (Map.Entry<Function<T, Object>, JsonNode> filterEntry : activeExtractors) {
                Object val = filterEntry.getKey().apply(item);
                if (!matchesModel(val, filterEntry.getValue())) {
                  return false;
                }
              }
              return true;
            })
        .toList();
  }

  private static boolean matchesModel(Object value, JsonNode modelNode) {
    List<Condition> conditions = extractConditions(modelNode);
    if (conditions.isEmpty()) {
      return true;
    }
    boolean isOr = "OR".equalsIgnoreCase(modelNode.path("operator").asText("AND"));
    for (Condition c : conditions) {
      boolean matched = matchesCondition(value, c);
      if (isOr && matched) {
        return true;
      }
      if (!isOr && !matched) {
        return false;
      }
    }
    return !isOr;
  }

  private static boolean matchesCondition(Object value, Condition cond) {
    String filterType = inferFilterType(cond);
    return switch (filterType) {
      case "number" -> matchesNumber(value, cond);
      case "date" -> matchesDate(value, cond);
      default -> matchesText(value, cond);
    };
  }

  public static boolean matchesText(Object value, Condition cond) {
    String op = cond.type() != null ? cond.type().toLowerCase(Locale.ROOT) : "contains";
    String text = value == null ? "" : String.valueOf(value).trim();
    String normText = text.toLowerCase(Locale.ROOT);
    boolean isEmpty = text.isEmpty() || "-".equals(text) || "—".equals(text);

    if ("blank".equals(op)) {
      return isEmpty;
    }
    if ("notblank".equals(op)) {
      return !isEmpty;
    }
    String needle = cond.filterText() != null ? cond.filterText().trim().toLowerCase(Locale.ROOT) : "";
    return switch (op) {
      case "contains" -> normText.contains(needle);
      case "notcontains" -> !normText.contains(needle);
      case "equals" -> normText.equals(needle);
      case "notequal" -> !normText.equals(needle);
      case "startswith" -> normText.startsWith(needle);
      case "endswith" -> normText.endsWith(needle);
      default -> true;
    };
  }

  private static boolean matchesNumber(Object value, Condition cond) {
    String op = cond.type() != null ? cond.type().toLowerCase(Locale.ROOT) : "equals";
    Double num = null;
    if (value instanceof Number n) {
      num = n.doubleValue();
    } else if (value != null) {
      try {
        num = Double.parseDouble(String.valueOf(value).trim());
      } catch (NumberFormatException ignored) {
      }
    }
    if ("blank".equals(op)) {
      return num == null;
    }
    if ("notblank".equals(op)) {
      return num != null;
    }
    if (cond.numberFrom() == null) {
      return true;
    }
    double target = cond.numberFrom();
    return switch (op) {
      case "equals" -> num != null && Double.compare(num, target) == 0;
      case "notequal" -> num == null || Double.compare(num, target) != 0;
      case "lessthan" -> num != null && num < target;
      case "lessthanorequal" -> num != null && num <= target;
      case "greaterthan" -> num != null && num > target;
      case "greaterthanorequal" -> num != null && num >= target;
      case "inrange" ->
          num != null && cond.numberTo() != null && num >= target && num <= cond.numberTo();
      default -> true;
    };
  }

  private static boolean matchesDate(Object value, Condition cond) {
    String op = cond.type() != null ? cond.type().toLowerCase(Locale.ROOT) : "equals";
    LocalDate date = parseLocalDateValue(value);
    if ("blank".equals(op)) {
      return date == null;
    }
    if ("notblank".equals(op)) {
      return date != null;
    }
    LocalDate[] preset = resolveDatePreset(cond.type());
    if (preset != null) {
      return date != null && !date.isBefore(preset[0]) && !date.isAfter(preset[1]);
    }
    LocalDate from = cond.dateFrom();
    if (from == null) {
      return true;
    }
    return switch (op) {
      case "equals" -> date != null && date.isEqual(from);
      case "notequal" -> date == null || !date.isEqual(from);
      case "lessthan" -> date != null && date.isBefore(from);
      case "lessthanorequal" -> date != null && !date.isAfter(from);
      case "greaterthan" -> date != null && date.isAfter(from);
      case "greaterthanorequal" -> date != null && !date.isBefore(from);
      case "inrange" ->
          date != null && cond.dateTo() != null && !date.isBefore(from) && !date.isAfter(cond.dateTo());
      default -> true;
    };
  }

  public static Predicate textPredicate(
      CriteriaBuilder cb, Expression<String> expr, Condition cond) {
    if (expr == null || cond == null) {
      return null;
    }
    String op = cond.type() != null ? cond.type().toLowerCase(Locale.ROOT) : "contains";
    if ("blank".equals(op)) {
      return cb.or(cb.isNull(expr), cb.equal(cb.trim(expr), ""));
    }
    if ("notblank".equals(op)) {
      return cb.and(cb.isNotNull(expr), cb.notEqual(cb.trim(expr), ""));
    }
    String needle = cond.filterText() != null ? cond.filterText().trim().toLowerCase(Locale.ROOT) : "";
    if (needle.isEmpty()) {
      return null;
    }
    Expression<String> lowerExpr = cb.lower(expr);
    String escaped = escapeLike(needle);
    return switch (op) {
      case "contains" -> cb.like(lowerExpr, "%" + escaped + "%", '\\');
      case "notcontains" -> cb.or(cb.isNull(expr), cb.notLike(lowerExpr, "%" + escaped + "%", '\\'));
      case "equals" -> cb.equal(cb.trim(lowerExpr), needle);
      case "notequal" -> cb.or(cb.isNull(expr), cb.notEqual(cb.trim(lowerExpr), needle));
      case "startswith" -> cb.like(lowerExpr, escaped + "%", '\\');
      case "endswith" -> cb.like(lowerExpr, "%" + escaped, '\\');
      default -> null;
    };
  }

  public static <T, E> Predicate collectionTextSubqueryPredicate(
      Root<T> root,
      CriteriaQuery<?> query,
      CriteriaBuilder cb,
      Condition cond,
      SubqueryFactory<T, E> factory) {
    if (cond == null) {
      return null;
    }
    if (cond.isBlankOp()) {
      Subquery<E> sub = factory.build(root, query, cb, expr -> cb.and(cb.isNotNull(expr), cb.notEqual(cb.trim(expr), "")));
      return cb.not(cb.exists(sub));
    }
    if (cond.isNotBlankOp()) {
      Subquery<E> sub = factory.build(root, query, cb, expr -> cb.and(cb.isNotNull(expr), cb.notEqual(cb.trim(expr), "")));
      return cb.exists(sub);
    }
    if (cond.isNegatedOp()) {
      Condition positiveCond = cond.withType(cond.positiveCounterpartType());
      Subquery<E> sub = factory.build(root, query, cb, expr -> textPredicate(cb, expr, positiveCond));
      return cb.not(cb.exists(sub));
    }
    Subquery<E> sub = factory.build(root, query, cb, expr -> textPredicate(cb, expr, cond));
    return cb.exists(sub);
  }

  public static Predicate numberPredicate(
      CriteriaBuilder cb, Expression<? extends Number> expr, Condition cond) {
    if (expr == null || cond == null) {
      return null;
    }
    String op = cond.type() != null ? cond.type().toLowerCase(Locale.ROOT) : "equals";
    if ("blank".equals(op)) {
      return cb.isNull(expr);
    }
    if ("notblank".equals(op)) {
      return cb.isNotNull(expr);
    }
    if (cond.numberFrom() == null) {
      return null;
    }
    Expression<Double> numExpr = expr.as(Double.class);
    Double from = cond.numberFrom();
    Double to = cond.numberTo();
    return switch (op) {
      case "equals" -> cb.equal(numExpr, from);
      case "notequal" -> cb.or(cb.isNull(expr), cb.notEqual(numExpr, from));
      case "lessthan" -> cb.lessThan(numExpr, from);
      case "lessthanorequal" -> cb.lessThanOrEqualTo(numExpr, from);
      case "greaterthan" -> cb.greaterThan(numExpr, from);
      case "greaterthanorequal" -> cb.greaterThanOrEqualTo(numExpr, from);
      case "inrange" -> {
        if (to == null) {
          yield null;
        }
        yield cb.and(cb.greaterThanOrEqualTo(numExpr, from), cb.lessThanOrEqualTo(numExpr, to));
      }
      default -> null;
    };
  }

  public static Predicate longNumberPredicate(
      CriteriaBuilder cb, Expression<Long> expr, Condition cond) {
    if (expr == null || cond == null) {
      return null;
    }
    String op = cond.type() != null ? cond.type().toLowerCase(Locale.ROOT) : "equals";
    if ("blank".equals(op)) {
      return cb.isNull(expr);
    }
    if ("notblank".equals(op)) {
      return cb.isNotNull(expr);
    }
    if (cond.numberFrom() == null) {
      return null;
    }
    double fromVal = cond.numberFrom();
    return switch (op) {
      case "equals" ->
          Math.floor(fromVal) != fromVal
              ? cb.disjunction()
              : cb.equal(expr, (long) fromVal);
      case "notequal" ->
          Math.floor(fromVal) != fromVal
              ? cb.conjunction()
              : cb.or(cb.isNull(expr), cb.notEqual(expr, (long) fromVal));
      case "lessthan" -> cb.lessThan(expr, (long) Math.ceil(fromVal));
      case "lessthanorequal" -> cb.lessThanOrEqualTo(expr, (long) Math.floor(fromVal));
      case "greaterthan" -> cb.greaterThan(expr, (long) Math.floor(fromVal));
      case "greaterthanorequal" -> cb.greaterThanOrEqualTo(expr, (long) Math.ceil(fromVal));
      case "inrange" -> {
        if (cond.numberTo() == null) {
          yield null;
        }
        long lo = (long) Math.ceil(fromVal);
        long hi = (long) Math.floor(cond.numberTo());
        if (lo > hi) {
          yield cb.disjunction();
        }
        yield cb.between(expr, lo, hi);
      }
      default -> null;
    };
  }

  public static Predicate localDatePredicate(
      CriteriaBuilder cb, Expression<LocalDate> expr, Condition cond) {
    if (expr == null || cond == null) {
      return null;
    }
    String op = cond.type() != null ? cond.type().toLowerCase(Locale.ROOT) : "equals";
    if ("blank".equals(op)) {
      return cb.isNull(expr);
    }
    if ("notblank".equals(op)) {
      return cb.isNotNull(expr);
    }
    LocalDate[] preset = resolveDatePreset(cond.type());
    if (preset != null) {
      return cb.and(
          cb.greaterThanOrEqualTo(expr, preset[0]), cb.lessThanOrEqualTo(expr, preset[1]));
    }
    LocalDate from = cond.dateFrom();
    LocalDate to = cond.dateTo();
    if (from == null) {
      return null;
    }
    return switch (op) {
      case "equals" -> cb.equal(expr, from);
      case "notequal" -> cb.or(cb.isNull(expr), cb.notEqual(expr, from));
      case "lessthan" -> cb.lessThan(expr, from);
      case "lessthanorequal" -> cb.lessThanOrEqualTo(expr, from);
      case "greaterthan" -> cb.greaterThan(expr, from);
      case "greaterthanorequal" -> cb.greaterThanOrEqualTo(expr, from);
      case "inrange" -> {
        if (to == null) {
          yield null;
        }
        yield cb.and(cb.greaterThanOrEqualTo(expr, from), cb.lessThanOrEqualTo(expr, to));
      }
      default -> null;
    };
  }

  public static Predicate localDateTimePredicate(
      CriteriaBuilder cb, Expression<LocalDateTime> expr, Condition cond) {
    if (expr == null || cond == null) {
      return null;
    }
    String op = cond.type() != null ? cond.type().toLowerCase(Locale.ROOT) : "equals";
    if ("blank".equals(op)) {
      return cb.isNull(expr);
    }
    if ("notblank".equals(op)) {
      return cb.isNotNull(expr);
    }
    LocalDate[] preset = resolveDatePreset(cond.type());
    if (preset != null) {
      return cb.and(
          cb.greaterThanOrEqualTo(expr, preset[0].atStartOfDay()),
          cb.lessThan(expr, preset[1].plusDays(1).atStartOfDay()));
    }
    LocalDate from = cond.dateFrom();
    LocalDate to = cond.dateTo();
    if (from == null) {
      return null;
    }
    return switch (op) {
      case "equals" ->
          cb.and(
              cb.greaterThanOrEqualTo(expr, from.atStartOfDay()),
              cb.lessThan(expr, from.plusDays(1).atStartOfDay()));
      case "notequal" ->
          cb.or(
              cb.isNull(expr),
              cb.lessThan(expr, from.atStartOfDay()),
              cb.greaterThanOrEqualTo(expr, from.plusDays(1).atStartOfDay()));
      case "lessthan" -> cb.lessThan(expr, from.atStartOfDay());
      case "lessthanorequal" -> cb.lessThan(expr, from.plusDays(1).atStartOfDay());
      case "greaterthan" -> cb.greaterThanOrEqualTo(expr, from.plusDays(1).atStartOfDay());
      case "greaterthanorequal" -> cb.greaterThanOrEqualTo(expr, from.atStartOfDay());
      case "inrange" -> {
        if (to == null) {
          yield null;
        }
        yield cb.and(
            cb.greaterThanOrEqualTo(expr, from.atStartOfDay()),
            cb.lessThan(expr, to.plusDays(1).atStartOfDay()));
      }
      default -> null;
    };
  }

  public static Predicate booleanLabelPredicate(
      CriteriaBuilder cb,
      Expression<Boolean> expr,
      Condition cond,
      String trueLabel,
      String falseLabel) {
    if (expr == null || cond == null) {
      return null;
    }
    if (cond.isBlankOp()) {
      return cb.isNull(expr);
    }
    if (cond.isNotBlankOp()) {
      return cb.isNotNull(expr);
    }
    boolean matchesTrue = matchesText(trueLabel, cond);
    boolean matchesFalse = matchesText(falseLabel, cond);
    if (matchesTrue && matchesFalse) {
      return cb.conjunction();
    }
    if (matchesTrue) {
      return cb.isTrue(expr);
    }
    if (matchesFalse) {
      return cb.or(cb.isFalse(expr), cb.isNull(expr));
    }
    return cb.disjunction();
  }

  private static List<Condition> extractConditions(JsonNode modelNode) {
    List<Condition> out = new ArrayList<>();
    if (modelNode.has("conditions") && modelNode.get("conditions").isArray()) {
      for (JsonNode child : modelNode.get("conditions")) {
        Condition parsed = parseCondition(child);
        if (parsed != null && parsed.isActive()) {
          out.add(parsed);
        }
      }
      return out;
    }
    if (modelNode.has("condition1") || modelNode.has("condition2")) {
      Condition c1 = parseCondition(modelNode.get("condition1"));
      Condition c2 = parseCondition(modelNode.get("condition2"));
      if (c1 != null && c1.isActive()) {
        out.add(c1);
      }
      if (c2 != null && c2.isActive()) {
        out.add(c2);
      }
      return out;
    }
    Condition single = parseCondition(modelNode);
    if (single != null && single.isActive()) {
      out.add(single);
    }
    return out;
  }

  private static Condition parseCondition(JsonNode node) {
    if (node == null || !node.isObject()) {
      return null;
    }
    String filterType =
        hasNonNull(node, "filterType")
            ? node.get("filterType").asText().trim().toLowerCase(Locale.ROOT)
            : null;
    String type = hasNonNull(node, "type") ? node.get("type").asText().trim() : null;

    String filterText = null;
    Double numFrom = null;
    Double numTo = null;
    if (hasNonNull(node, "filter")) {
      JsonNode f = node.get("filter");
      if (f.isNumber()) {
        numFrom = f.asDouble();
        filterText = f.asText();
      } else {
        filterText = f.asText();
        try {
          numFrom = Double.parseDouble(filterText.trim());
        } catch (NumberFormatException ignored) {
        }
      }
    }
    if (hasNonNull(node, "filterTo")) {
      JsonNode ft = node.get("filterTo");
      if (ft.isNumber()) {
        numTo = ft.asDouble();
      } else {
        try {
          numTo = Double.parseDouble(ft.asText().trim());
        } catch (NumberFormatException ignored) {
        }
      }
    }

    LocalDate dateFrom =
        hasNonNull(node, "dateFrom") ? parseLocalDateValue(node.get("dateFrom").asText()) : null;
    LocalDate dateTo =
        hasNonNull(node, "dateTo") ? parseLocalDateValue(node.get("dateTo").asText()) : null;

    return new Condition(filterType, type, filterText, numFrom, numTo, dateFrom, dateTo);
  }

  private static boolean hasNonNull(JsonNode node, String field) {
    return node != null && node.has(field) && !node.get(field).isNull();
  }

  private static String inferFilterType(Condition cond) {
    if (cond.filterType() != null && !cond.filterType().isBlank()) {
      return cond.filterType();
    }
    if (cond.dateFrom() != null
        || cond.dateTo() != null
        || resolveDatePreset(cond.type()) != null) {
      return "date";
    }
    if (cond.numberFrom() != null || "inRange".equalsIgnoreCase(cond.type())) {
      return "number";
    }
    return "text";
  }

  private static LocalDate parseLocalDateValue(Object raw) {
    if (raw == null) {
      return null;
    }
    if (raw instanceof LocalDate ld) {
      return ld;
    }
    if (raw instanceof LocalDateTime ldt) {
      return ldt.toLocalDate();
    }
    String str = String.valueOf(raw).trim();
    if (str.isEmpty()) {
      return null;
    }
    if (str.length() >= 10) {
      try {
        return LocalDate.parse(str.substring(0, 10));
      } catch (DateTimeParseException ignored) {
      }
    }
    try {
      return LocalDateTime.parse(str).toLocalDate();
    } catch (DateTimeParseException ignored) {
      return null;
    }
  }

  public static LocalDate[] resolveDatePreset(String type) {
    if (type == null || type.isBlank()) {
      return null;
    }
    LocalDate today = LocalDate.now();
    return switch (type) {
      case "today" -> new LocalDate[] {today, today};
      case "yesterday" -> new LocalDate[] {today.minusDays(1), today.minusDays(1)};
      case "tomorrow" -> new LocalDate[] {today.plusDays(1), today.plusDays(1)};
      case "thisWeek" -> {
        LocalDate start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        yield new LocalDate[] {start, start.plusDays(6)};
      }
      case "lastWeek" -> {
        LocalDate start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1);
        yield new LocalDate[] {start, start.plusDays(6)};
      }
      case "nextWeek" -> {
        LocalDate start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(1);
        yield new LocalDate[] {start, start.plusDays(6)};
      }
      case "thisMonth" ->
          new LocalDate[] {today.withDayOfMonth(1), today.with(TemporalAdjusters.lastDayOfMonth())};
      case "lastMonth" -> {
        LocalDate m = today.minusMonths(1);
        yield new LocalDate[] {m.withDayOfMonth(1), m.with(TemporalAdjusters.lastDayOfMonth())};
      }
      case "nextMonth" -> {
        LocalDate m = today.plusMonths(1);
        yield new LocalDate[] {m.withDayOfMonth(1), m.with(TemporalAdjusters.lastDayOfMonth())};
      }
      case "thisQuarter" -> quarterBounds(today);
      case "lastQuarter" -> quarterBounds(today.minusMonths(3));
      case "nextQuarter" -> quarterBounds(today.plusMonths(3));
      case "thisYear" -> new LocalDate[] {today.withDayOfYear(1), today.with(TemporalAdjusters.lastDayOfYear())};
      case "lastYear" -> {
        LocalDate y = today.minusYears(1);
        yield new LocalDate[] {y.withDayOfYear(1), y.with(TemporalAdjusters.lastDayOfYear())};
      }
      case "nextYear" -> {
        LocalDate y = today.plusYears(1);
        yield new LocalDate[] {y.withDayOfYear(1), y.with(TemporalAdjusters.lastDayOfYear())};
      }
      case "yearToDate" -> new LocalDate[] {today.withDayOfYear(1), today};
      case "last7Days" -> new LocalDate[] {today.minusDays(7), today};
      case "last30Days" -> new LocalDate[] {today.minusDays(30), today};
      case "last90Days" -> new LocalDate[] {today.minusDays(90), today};
      case "last6Months" -> new LocalDate[] {today.minusMonths(6), today};
      case "last12Months" -> new LocalDate[] {today.minusMonths(12), today};
      case "last24Months" -> new LocalDate[] {today.minusMonths(24), today};
      default -> null;
    };
  }

  private static LocalDate[] quarterBounds(LocalDate ref) {
    int firstMonthOfQuarter = ((ref.getMonthValue() - 1) / 3) * 3 + 1;
    LocalDate start = LocalDate.of(ref.getYear(), firstMonthOfQuarter, 1);
    LocalDate end = start.plusMonths(2).with(TemporalAdjusters.lastDayOfMonth());
    return new LocalDate[] {start, end};
  }

  private static String escapeLike(String input) {
    return input.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  @SuppressWarnings("unchecked")
  public static <T> void applyOrderByNullsLast(
      Root<T> root,
      jakarta.persistence.criteria.CriteriaQuery<?> query,
      CriteriaBuilder cb,
      Expression<?> sortExpr,
      boolean ascending) {
    if (query == null
        || sortExpr == null
        || Long.class.equals(query.getResultType())
        || long.class.equals(query.getResultType())) {
      return;
    }
    Expression<?> effectiveExpr =
        String.class.equals(sortExpr.getJavaType())
            ? cb.lower((Expression<String>) sortExpr)
            : sortExpr;
    Expression<Integer> nullRank =
        cb.<Integer>selectCase().when(cb.isNull(sortExpr), 1).otherwise(0);
    jakarta.persistence.criteria.Order nullOrder = cb.asc(nullRank);
    jakarta.persistence.criteria.Order valueOrder =
        ascending ? cb.asc(effectiveExpr) : cb.desc(effectiveExpr);
    if (sortExpr.equals(root.get("id"))) {
      query.orderBy(valueOrder);
    } else {
      query.orderBy(nullOrder, valueOrder, cb.desc(root.get("id")));
    }
  }

  public static String safeTrim(String s) {
    return Objects.toString(s, "").trim();
  }
}
