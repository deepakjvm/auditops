///usr/bin/env jbang "$0" "$@" ; exit $?
//DEPS org.postgresql:postgresql:42.7.14
//DEPS tools.jackson.core:jackson-databind:3.1.7
//JAVA 25

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Array;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import org.postgresql.util.PGobject;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Dynamically introspects PostgreSQL tables and columns via {@code information_schema}
 * (no hardcoded entity schemas) and exports all rows into {@code orig-data.json}.
 *
 * <p>Reads connection settings from environment variables first, falling back to
 * {@code server/.env.rds}. Supports SSH/SSM port-forwarding via {@code DB_HOST=127.0.0.1}
 * and {@code DB_PORT=<localPort>}.
 */
class ExportOrigData {
  private static final ObjectMapper MAPPER =
      JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();
  private static final Set<String> DEFAULT_EXCLUDED_TABLES = Set.of("flyway_schema_history");
  private static final Map<String, String> TABLE_KEY_ALIASES =
      Map.of("completed", "completeds", "cancelled", "cancelleds");

  public static void main(String... args) throws Exception {
    Path rootDir = findRootDir();
    CliOptions opts = CliOptions.parse(args, rootDir);
    if (opts.help()) {
      printUsage();
      return;
    }

    DbConfig cfg = DbConfig.resolve(opts.envFile());
    System.out.printf("Connecting to %s (user=%s, schema=%s)...%n", cfg.jdbcUrl(), cfg.username(), opts.schema());

    Properties props = new Properties();
    props.setProperty("user", cfg.username());
    props.setProperty("password", cfg.password());
    props.setProperty("connectTimeout", "10");
    props.setProperty("socketTimeout", "60");

    LinkedHashMap<String, List<Map<String, Object>>> payload = new LinkedHashMap<>();
    try (Connection conn = DriverManager.getConnection(cfg.jdbcUrl(), props)) {
      conn.setReadOnly(true);
      List<String> tables = discoverTables(conn, opts.schema(), opts.excludedTables());
      Map<String, Set<String>> dependencies = discoverFkDependencies(conn, opts.schema(), tables);
      List<String> orderedTables = topoSortTables(tables, dependencies);

      for (String table : orderedTables) {
        List<ColumnMeta> columns = discoverColumns(conn, opts.schema(), table);
        List<Map<String, Object>> rows = exportTable(conn, opts.schema(), table, columns);
        String jsonKey = toJsonTableKey(table);
        payload.put(jsonKey, rows);
        System.out.printf("Exported %-32s -> %-32s (%d rows, %d cols)%n", table, jsonKey, rows.size(), columns.size());
      }
    } catch (SQLException e) {
      System.err.println("Database error: " + e.getMessage());
      System.err.println(
          "Hint: If RDS is private (PubliclyAccessible=false), open an SSM/SSH tunnel and run with DB_HOST=127.0.0.1 DB_PORT=<port>.");
      System.err.println("      If RDS is paused, wake it first via: ./deploy-rds.py resume");
      System.exit(1);
    }

    Path parent = opts.outFile().toAbsolutePath().getParent();
    if (parent != null) {
      Files.createDirectories(parent);
    }
    MAPPER.writeValue(opts.outFile().toFile(), payload);
    System.out.printf("Wrote %d tables to %s%n", payload.size(), opts.outFile());
  }

  private static List<String> discoverTables(
      Connection conn, String schema, Set<String> excludedTables) throws SQLException {
    String sql =
        """
        SELECT table_name
        FROM information_schema.tables
        WHERE table_schema = ?
          AND table_type = 'BASE TABLE'
        ORDER BY table_name
        """;
    List<String> tables = new ArrayList<>();
    try (PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setString(1, schema);
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          String table = rs.getString(1);
          if (!excludedTables.contains(table.toLowerCase(Locale.ROOT))) {
            tables.add(table);
          }
        }
      }
    }
    return tables;
  }

  private static Map<String, Set<String>> discoverFkDependencies(
      Connection conn, String schema, List<String> tables) throws SQLException {
    Set<String> tableSet = new HashSet<>(tables);
    Map<String, Set<String>> deps = new HashMap<>();
    for (String table : tables) {
      deps.put(table, new LinkedHashSet<>());
    }

    String sql =
        """
        SELECT tc.table_name AS child_table,
               ccu.table_name AS parent_table
        FROM information_schema.table_constraints tc
        JOIN information_schema.constraint_column_usage ccu
          ON tc.constraint_name = ccu.constraint_name
         AND tc.table_schema = ccu.table_schema
        WHERE tc.constraint_type = 'FOREIGN KEY'
          AND tc.table_schema = ?
        """;
    try (PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setString(1, schema);
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          String child = rs.getString("child_table");
          String parent = rs.getString("parent_table");
          if (tableSet.contains(child) && tableSet.contains(parent) && !child.equals(parent)) {
            deps.get(child).add(parent);
          }
        }
      }
    }
    return deps;
  }

  /** Orders parent tables before referencing child tables (deterministic tie-breaking). */
  private static List<String> topoSortTables(
      List<String> tables, Map<String, Set<String>> deps) {
    Map<String, Integer> inDegree = new HashMap<>();
    Map<String, List<String>> children = new HashMap<>();
    for (String table : tables) {
      inDegree.put(table, deps.get(table).size());
      children.put(table, new ArrayList<>());
    }
    for (Map.Entry<String, Set<String>> entry : deps.entrySet()) {
      String child = entry.getKey();
      for (String parent : entry.getValue()) {
        children.get(parent).add(child);
      }
    }

    TreeSet<String> ready = new TreeSet<>();
    for (String table : tables) {
      if (inDegree.get(table) == 0) {
        ready.add(table);
      }
    }

    List<String> ordered = new ArrayList<>(tables.size());
    Set<String> placed = new HashSet<>();
    while (ordered.size() < tables.size()) {
      if (ready.isEmpty()) {
        // Break any circular FK cleanly by picking the lowest unplaced table name.
        for (String table : tables) {
          if (!placed.contains(table)) {
            ready.add(table);
            break;
          }
        }
      }
      String next = ready.pollFirst();
      ordered.add(next);
      placed.add(next);
      for (String child : children.get(next)) {
        if (placed.contains(child)) {
          continue;
        }
        int remaining = inDegree.get(child) - 1;
        inDegree.put(child, remaining);
        if (remaining <= 0) {
          ready.add(child);
        }
      }
    }
    return ordered;
  }

  private static List<ColumnMeta> discoverColumns(Connection conn, String schema, String table)
      throws SQLException {
    String sql =
        """
        SELECT column_name, data_type, udt_name
        FROM information_schema.columns
        WHERE table_schema = ?
          AND table_name = ?
        ORDER BY ordinal_position
        """;
    List<ColumnMeta> columns = new ArrayList<>();
    try (PreparedStatement ps = conn.prepareStatement(sql)) {
      ps.setString(1, schema);
      ps.setString(2, table);
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          columns.add(
              new ColumnMeta(
                  rs.getString("column_name"),
                  rs.getString("data_type"),
                  rs.getString("udt_name")));
        }
      }
    }
    return columns;
  }

  private static List<Map<String, Object>> exportTable(
      Connection conn, String schema, String table, List<ColumnMeta> columns) throws SQLException {
    boolean hasId = columns.stream().anyMatch(c -> "id".equals(c.name()));
    StringBuilder selectCols = new StringBuilder();
    for (int i = 0; i < columns.size(); i++) {
      if (i > 0) {
        selectCols.append(", ");
      }
      selectCols.append(quoteIdent(columns.get(i).name()));
    }

    String query =
        "SELECT "
            + selectCols
            + " FROM "
            + quoteIdent(schema)
            + "."
            + quoteIdent(table)
            + (hasId ? " ORDER BY \"id\" ASC" : "");

    List<Map<String, Object>> rows = new ArrayList<>();
    try (Statement st = conn.createStatement()) {
      st.setFetchSize(500);
      try (ResultSet rs = st.executeQuery(query)) {
        while (rs.next()) {
          LinkedHashMap<String, Object> row = new LinkedHashMap<>();
          for (int i = 0; i < columns.size(); i++) {
            ColumnMeta col = columns.get(i);
            row.put(snakeToCamel(col.name()), toJsonValue(rs, i + 1, col));
          }
          rows.add(row);
        }
      }
    }
    return rows;
  }

  private static Object toJsonValue(ResultSet rs, int idx, ColumnMeta col) throws SQLException {
    Object raw = rs.getObject(idx);
    if (raw == null) {
      return null;
    }

    String dataType = col.dataType().toLowerCase(Locale.ROOT);
    if ("date".equals(dataType)) {
      LocalDate ld = rs.getObject(idx, LocalDate.class);
      return ld != null ? ld.toString() : null;
    }
    if (dataType.startsWith("timestamp with time zone")) {
      OffsetDateTime odt = rs.getObject(idx, OffsetDateTime.class);
      return odt != null ? odt.toLocalDateTime().toString() : null;
    }
    if (dataType.startsWith("timestamp")) {
      LocalDateTime ldt = rs.getObject(idx, LocalDateTime.class);
      return ldt != null ? ldt.toString() : null;
    }
    if (dataType.startsWith("time")) {
      LocalTime lt = rs.getObject(idx, LocalTime.class);
      return lt != null ? lt.toString() : null;
    }
    if (raw instanceof BigDecimal bd) {
      return bd.scale() <= 0 || bd.stripTrailingZeros().scale() <= 0
          ? bd.toBigIntegerExact()
          : bd;
    }
    if (raw instanceof Double d && Double.isFinite(d) && d == Math.rint(d)
        && Math.abs(d) <= 9_007_199_254_740_991.0d) {
      return (long) d.doubleValue();
    }
    if (raw instanceof PGobject pg) {
      return pg.getValue();
    }
    if (raw instanceof Array arr) {
      return arr.getArray();
    }
    return raw;
  }

  private static String toJsonTableKey(String tableName) {
    String alias = TABLE_KEY_ALIASES.get(tableName.toLowerCase(Locale.ROOT));
    return alias != null ? alias : snakeToCamel(tableName);
  }

  private static String snakeToCamel(String name) {
    StringBuilder out = new StringBuilder(name.length());
    boolean upperNext = false;
    for (int i = 0; i < name.length(); i++) {
      char c = name.charAt(i);
      if (c == '_') {
        upperNext = out.length() > 0;
      } else if (upperNext) {
        out.append(Character.toUpperCase(c));
        upperNext = false;
      } else {
        out.append(c);
      }
    }
    return out.toString();
  }

  private static String quoteIdent(String ident) {
    return "\"" + ident.replace("\"", "\"\"") + "\"";
  }

  private static Path findRootDir() {
    Path cwd = Path.of("").toAbsolutePath().normalize();
    while (cwd != null) {
      if (Files.exists(cwd.resolve("server").resolve("src").resolve("main").resolve("resources").resolve("data"))) {
        return cwd;
      }
      cwd = cwd.getParent();
    }
    throw new IllegalStateException("Could not locate project root containing server/src/main/resources/data");
  }

  private static void printUsage() {
    System.out.println("Usage: ./export-orig-data.java [options]");
    System.out.println();
    System.out.println("Options:");
    System.out.println("  --out <path>        Output JSON path (default: server/src/main/resources/data/orig-data.json)");
    System.out.println("  --env-file <path>   RDS env file path (default: server/.env.rds if present)");
    System.out.println("  --schema <name>     PostgreSQL schema to introspect (default: public)");
    System.out.println("  --exclude <list>    Comma-separated extra tables to skip");
    System.out.println("  -h, --help          Show this help message");
    System.out.println();
    System.out.println("Env overrides (take precedence over --env-file):");
    System.out.println("  DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD, DB_SSLMODE, SPRING_DATASOURCE_URL");
  }

  private record ColumnMeta(String name, String dataType, String udtName) {}

  private record CliOptions(
      Path outFile, Path envFile, String schema, Set<String> excludedTables, boolean help) {
    static CliOptions parse(String[] args, Path rootDir) {
      Path outFile =
          rootDir
              .resolve("server")
              .resolve("src")
              .resolve("main")
              .resolve("resources")
              .resolve("data")
              .resolve("orig-data.json");
      Path envFile = rootDir.resolve("server").resolve(".env.rds");
      String schema = "public";
      Set<String> excluded = new HashSet<>(DEFAULT_EXCLUDED_TABLES);
      boolean help = false;

      ArrayDeque<String> queue = new ArrayDeque<>(List.of(args));
      while (!queue.isEmpty()) {
        String arg = queue.poll();
        switch (arg) {
          case "-h", "--help" -> help = true;
          case "--out" -> outFile = Path.of(requireNext(queue, arg));
          case "--env-file" -> envFile = Path.of(requireNext(queue, arg));
          case "--schema" -> schema = requireNext(queue, arg);
          case "--exclude" -> {
            for (String item : requireNext(queue, arg).split(",")) {
              String trimmed = item.trim().toLowerCase(Locale.ROOT);
              if (!trimmed.isEmpty()) {
                excluded.add(trimmed);
              }
            }
          }
          default -> throw new IllegalArgumentException("Unknown option: " + arg);
        }
      }
      return new CliOptions(outFile, envFile, schema, excluded, help);
    }

    private static String requireNext(ArrayDeque<String> queue, String flag) {
      if (queue.isEmpty()) {
        throw new IllegalArgumentException("Missing value after " + flag);
      }
      return queue.poll();
    }
  }

  private record DbConfig(String jdbcUrl, String username, String password) {
    static DbConfig resolve(Path envFile) throws IOException {
      Map<String, String> fileEnv = loadEnvFile(envFile);
      String host = pick("DB_HOST", fileEnv, "localhost");
      String port = pick("DB_PORT", fileEnv, "5432");
      String dbName = pick("DB_NAME", fileEnv, "adjectus_production");
      String username = pick("DB_USERNAME", fileEnv, "deepak");
      String password = pick("DB_PASSWORD", fileEnv, "");

      boolean hasExplicitHostOrPort =
          hasEnv("DB_HOST") || hasEnv("DB_PORT") || hasEnv("DB_NAME");
      String springUrl = hasExplicitHostOrPort ? "" : pick("SPRING_DATASOURCE_URL", fileEnv, "");

      boolean localHost = "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host);
      String sslMode = pick("DB_SSLMODE", fileEnv, localHost ? "prefer" : "require");

      String jdbcUrl;
      if (!springUrl.isBlank()) {
        jdbcUrl =
            springUrl.contains("sslmode=")
                ? springUrl
                : springUrl + (springUrl.contains("?") ? "&" : "?") + "sslmode=" + sslMode;
      } else {
        jdbcUrl =
            String.format("jdbc:postgresql://%s:%s/%s?sslmode=%s", host, port, dbName, sslMode);
      }
      return new DbConfig(jdbcUrl, username, password);
    }

    private static boolean hasEnv(String key) {
      String val = System.getenv(key);
      return val != null && !val.isBlank();
    }

    private static String pick(String key, Map<String, String> fileEnv, String fallback) {
      String envVal = System.getenv(key);
      if (envVal != null && (!envVal.isEmpty() || "DB_PASSWORD".equals(key))) {
        return envVal;
      }
      String fileVal = fileEnv.get(key);
      return fileVal != null && (!fileVal.isEmpty() || "DB_PASSWORD".equals(key))
          ? fileVal
          : fallback;
    }

    private static Map<String, String> loadEnvFile(Path envFile) throws IOException {
      Map<String, String> map = new HashMap<>();
      if (envFile == null || !Files.exists(envFile)) {
        return map;
      }
      for (String rawLine : Files.readAllLines(envFile)) {
        String line = rawLine.trim();
        if (line.isEmpty() || line.startsWith("#") || !line.contains("=")) {
          continue;
        }
        int eq = line.indexOf('=');
        String key = line.substring(0, eq).trim();
        String val = line.substring(eq + 1).trim();
        if (val.length() >= 2
            && ((val.startsWith("\"") && val.endsWith("\""))
                || (val.startsWith("'") && val.endsWith("'")))) {
          val = val.substring(1, val.length() - 1);
        }
        map.put(key, val);
      }
      return map;
    }
  }
}
