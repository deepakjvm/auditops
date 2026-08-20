package com.adjectus.silver.util;

import org.springframework.data.domain.Sort;

import tools.jackson.databind.ObjectMapper;

public class RaQueryParser {
  private static final ObjectMapper mapper = new ObjectMapper();

  public static long[] parseRange(String range) throws Exception {
    return mapper.readValue(range, long[].class);
  }

  public static Sort parseSort(String sort) {
    String[] values = mapper.readValue(sort, String[].class);

    String field = values[0];
    String direction = values[1];

    return direction.equalsIgnoreCase("DESC")
        ? Sort.by(field).descending()
        : Sort.by(field).ascending();
  }
}
