// Synthetic missions of the local delegation study (H-19). Every input is generated from a fixed seed, so that the
// same code always yields the same files and the same digest. Nothing here comes from a real project.
import { sha256 } from '../corpus.mjs';

/** Deterministic generator: mulberry32. */
function generator(seed) {
  let state = seed;
  return () => {
    // Math.imul by one wraps the sum to a signed 32-bit integer, as the reference algorithm does.
    state = Math.imul(state + 0x6d2b79f5, 1);
    let t = Math.imul(state ^ (state >>> 15), 1 | state);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const pick = (random, items) => items[Math.floor(random() * items.length)];
const between = (random, min, max) => min + Math.floor(random() * (max - min + 1));

// --- Mission 1: a Java module ----------------------------------------------------------------------------------

const FIELDS = ['code', 'label', 'warehouse', 'unit', 'category', 'owner', 'reference', 'origin', 'batch', 'note'];

/** Plausible but inert helpers that give each class a realistic size. */
function padding(random, prefix, count) {
  const lines = [];
  for (let i = 0; i < count; i += 1) {
    const field = pick(random, FIELDS);
    const max = between(random, 8, 64);
    lines.push(
      '',
      `    /** Normalises the ${field} value before it is compared or stored. */`,
      `    private static String ${prefix}${field[0].toUpperCase()}${field.slice(1)}${i}(String value) {`,
      '        if (value == null) {',
      '            return "";',
      '        }',
      '        String trimmed = value.strip();',
      `        return trimmed.length() > ${max} ? trimmed.substring(0, ${max}) : trimmed;`,
      '    }',
    );
  }
  return lines;
}

function javaFile(random, name, header, body, helpers) {
  return [
    'package org.example.stock;',
    '',
    ...header,
    '',
    ...body,
    ...padding(random, 'normalise', helpers),
    '}',
    '',
  ].join('\n');
}

function javaModule() {
  const random = generator(19_001);
  const dir = 'src/main/java/org/example/stock';
  const files = {
    'Sku.java': javaFile(random, 'Sku', ['import java.util.regex.Pattern;'], [
      '/** Stock keeping unit, three letters and four digits. */',
      'public record Sku(String code) {',
      '    private static final Pattern FORMAT = Pattern.compile("[A-Z]{3}-\\\\d{4}");',
      '',
      '    public Sku {',
      '        if (code == null || !FORMAT.matcher(code).matches()) {',
      '            throw new StockException("Invalid SKU: " + code);',
      '        }',
      '    }',
    ], 6),
    'MovementType.java': ['package org.example.stock;', '', '/** Direction of a stock movement. */', 'public enum MovementType {', '    IN, OUT, ADJUSTMENT', '}', ''].join('\n'),
    'Movement.java': javaFile(random, 'Movement', ['import java.time.Instant;'], [
      '/** One change of the quantity held for a SKU. */',
      'public record Movement(Sku sku, int quantity, MovementType type, Instant at) {',
      '',
      '    public int signedQuantity() {',
      '        return type == MovementType.OUT ? -quantity : quantity;',
      '    }',
    ], 6),
    'MovementRepository.java': ['package org.example.stock;', '', 'import java.util.List;', '', '/** Port to the movement store. */',
      'public interface MovementRepository {', '    void save(Movement movement);', '', '    List<Movement> findBySku(Sku sku);', '', '    int balance(Sku sku);', '', '    List<Sku> skusBelow(int threshold);', '}', ''].join('\n'),
    'JdbcMovementRepository.java': javaFile(random, 'JdbcMovementRepository', ['import java.sql.Connection;', 'import java.sql.SQLException;', 'import java.util.List;', 'import javax.sql.DataSource;'], [
      '/** Stores movements in the stock_movement table through JDBC. */',
      'public class JdbcMovementRepository implements MovementRepository {',
      '    private static final String INSERT = "INSERT INTO stock_movement (sku, quantity, type, at) VALUES (?, ?, ?, ?)";',
      '    private static final String BALANCE = "SELECT COALESCE(SUM(quantity), 0) FROM stock_movement WHERE sku = ?";',
      '    private final DataSource dataSource;',
      '',
      '    public JdbcMovementRepository(DataSource dataSource) {',
      '        this.dataSource = dataSource;',
      '    }',
      '',
      '    @Override',
      '    public void save(Movement movement) {',
      '        try (Connection connection = dataSource.getConnection(); var statement = connection.prepareStatement(INSERT)) {',
      '            statement.setString(1, movement.sku().code());',
      '            statement.setInt(2, movement.signedQuantity());',
      '            statement.setString(3, movement.type().name());',
      '            statement.setObject(4, movement.at());',
      '            statement.executeUpdate();',
      '        } catch (SQLException e) {',
      '            throw new StockException("Cannot save movement", e);',
      '        }',
      '    }',
      '',
      '    @Override',
      '    public List<Movement> findBySku(Sku sku) {',
      '        return List.of();',
      '    }',
      '',
      '    @Override',
      '    public int balance(Sku sku) {',
      '        try (Connection connection = dataSource.getConnection(); var statement = connection.prepareStatement(BALANCE)) {',
      '            statement.setString(1, sku.code());',
      '            var result = statement.executeQuery();',
      '            return result.next() ? result.getInt(1) : 0;',
      '        } catch (SQLException e) {',
      '            throw new StockException("Cannot read balance", e);',
      '        }',
      '    }',
      '',
      '    @Override',
      '    public List<Sku> skusBelow(int threshold) {',
      '        return List.of();',
      '    }',
    ], 14),
    'StockLedger.java': javaFile(random, 'StockLedger', [], [
      '/** Records movements and refuses any that would make a balance negative. */',
      'public class StockLedger {',
      '    private final MovementRepository repository;',
      '',
      '    public StockLedger(MovementRepository repository) {',
      '        this.repository = repository;',
      '    }',
      '',
      '    public int record(Movement movement) {',
      '        int next = repository.balance(movement.sku()) + movement.signedQuantity();',
      '        if (next < 0) {',
      '            throw new StockException("Negative balance for " + movement.sku().code());',
      '        }',
      '        repository.save(movement);',
      '        return next;',
      '    }',
    ], 16),
    'ReorderPolicy.java': javaFile(random, 'ReorderPolicy', [], [
      '/** Decides when and how much to reorder. */',
      'public class ReorderPolicy {',
      '    static final int REORDER_THRESHOLD = 20;',
      '    static final int REORDER_QUANTITY = 100;',
      '',
      '    public boolean needsReorder(int balance) {',
      '        return balance < REORDER_THRESHOLD;',
      '    }',
      '',
      '    public int quantityFor(int balance) {',
      '        return needsReorder(balance) ? REORDER_QUANTITY : 0;',
      '    }',
    ], 12),
    'ReorderScheduler.java': javaFile(random, 'ReorderScheduler', ['import io.quarkus.scheduler.Scheduled;'], [
      '/** Orders from the supplier every SKU below the reorder threshold. */',
      'public class ReorderScheduler {',
      '    private final MovementRepository repository;',
      '    private final ReorderPolicy policy;',
      '    private final SupplierClient supplier;',
      '',
      '    public ReorderScheduler(MovementRepository repository, ReorderPolicy policy, SupplierClient supplier) {',
      '        this.repository = repository;',
      '        this.policy = policy;',
      '        this.supplier = supplier;',
      '    }',
      '',
      '    @Scheduled(every = "15m")',
      '    void reorder() {',
      '        for (Sku sku : repository.skusBelow(ReorderPolicy.REORDER_THRESHOLD)) {',
      '            supplier.order(sku, policy.quantityFor(repository.balance(sku)));',
      '        }',
      '    }',
    ], 12),
    'SupplierClient.java': javaFile(random, 'SupplierClient', ['import java.net.URI;', 'import java.net.http.HttpClient;', 'import java.net.http.HttpRequest;', 'import java.time.Duration;'], [
      '/** Sends purchase orders to the supplier API. */',
      'public class SupplierClient {',
      '    static final Duration TIMEOUT = Duration.ofSeconds(5);',
      '    static final int MAX_ATTEMPTS = 3;',
      '    private final HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();',
      '    private final URI baseUri;',
      '',
      '    public SupplierClient(URI baseUri) {',
      '        this.baseUri = baseUri;',
      '    }',
      '',
      '    public void order(Sku sku, int quantity) {',
      '        var request = HttpRequest.newBuilder(baseUri.resolve("/orders"))',
      '            .timeout(TIMEOUT)',
      '            .POST(HttpRequest.BodyPublishers.ofString(sku.code() + ";" + quantity))',
      '            .build();',
      '        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {',
      '            try {',
      '                if (client.send(request, java.net.http.HttpResponse.BodyHandlers.discarding()).statusCode() < 300) {',
      '                    return;',
      '                }',
      '            } catch (java.io.IOException e) {',
      '                // The next attempt retries the same order.',
      '            } catch (InterruptedException e) {',
      '                Thread.currentThread().interrupt();',
      '                return;',
      '            }',
      '        }',
      '        throw new StockException("Supplier unreachable for " + sku.code());',
      '    }',
    ], 12),
    'StockController.java': javaFile(random, 'StockController', ['import jakarta.ws.rs.GET;', 'import jakarta.ws.rs.POST;', 'import jakarta.ws.rs.Path;', 'import jakarta.ws.rs.PathParam;', 'import java.time.Instant;'], [
      '/** REST entry points of the stock module. */',
      '@Path("/stock")',
      'public class StockController {',
      '    private final StockLedger ledger;',
      '    private final MovementRepository repository;',
      '',
      '    public StockController(StockLedger ledger, MovementRepository repository) {',
      '        this.ledger = ledger;',
      '        this.repository = repository;',
      '    }',
      '',
      '    @GET',
      '    @Path("/{sku}")',
      '    public int balance(@PathParam("sku") String sku) {',
      '        return repository.balance(new Sku(sku));',
      '    }',
      '',
      '    @POST',
      '    @Path("/{sku}/movements")',
      '    public int move(@PathParam("sku") String sku, MovementRequest request) {',
      '        return ledger.record(new Movement(new Sku(sku), request.quantity(), request.type(), Instant.now()));',
      '    }',
      '',
      '    public record MovementRequest(int quantity, MovementType type) {',
      '    }',
    ], 12),
    'StockException.java': ['package org.example.stock;', '', '/** Business error of the stock module. */', 'public class StockException extends RuntimeException {',
      '    public StockException(String message) {', '        super(message);', '    }', '', '    public StockException(String message, Throwable cause) {', '        super(message, cause);', '    }', '}', ''].join('\n'),
  };
  return {
    id: 'module-java',
    reference: 'Module de gestion de stock. Points d\'entrée REST dans StockController.java : GET /stock/{sku} et POST /stock/{sku}/movements. StockLedger.java refuse un solde négatif ; JdbcMovementRepository.java persiste en JDBC dans la table stock_movement. ReorderScheduler.java s\'exécute toutes les 15 min et commande les références sous le seuil de 20 (ReorderPolicy.java, quantité 100). SupplierClient.java appelle le fournisseur avec un délai de 5 s et 3 tentatives.',
    consigne: 'Décris le module Java du répertoire courant : son rôle, ses points d\'entrée, ses dépendances externes et les réglages chiffrés qu\'il contient. Réponds en dix lignes au plus, en citant les fichiers.',
    fichiers: Object.fromEntries(Object.entries(files).map(([name, text]) => [`${dir}/${name}`, text])),
    faits: [
      { enonce: 'points d\'entrée REST sous /stock', motifs: ['/stock'] },
      { enonce: 'seuil de réapprovisionnement de 20', motifs: ['\\b20\\b'] },
      { enonce: 'quantité commandée de 100', motifs: ['\\b100\\b'] },
      { enonce: 'planification toutes les 15 minutes', motifs: ['\\b15 ?(m\\b|min)'] },
      { enonce: 'délai fournisseur de 5 secondes', motifs: ['\\b5 ?(s\\b|sec)'] },
      { enonce: 'trois tentatives auprès du fournisseur', motifs: ['(\\b3\\b|trois).{0,40}(tentative|essai|attempt)|(tentative|essai|attempt).{0,40}(\\b3\\b|trois)|max_attempts'] },
      { enonce: 'persistance JDBC', motifs: ['jdbc'] },
    ],
  };
}

// --- Mission 2: a failed Maven build -----------------------------------------------------------------------------

const ARTIFACTS = ['commons-lang3', 'jackson-databind', 'slf4j-api', 'junit-jupiter', 'assertj-core', 'mockito-core', 'quarkus-core', 'hibernate-core', 'netty-buffer', 'guava'];
const TEST_STEMS = ['Customer', 'Address', 'Catalog', 'Pricing', 'Discount', 'Shipment', 'Payment', 'Refund', 'Tax', 'Currency', 'Report', 'Audit', 'Session', 'Token', 'Cart', 'Coupon', 'Warehouse', 'Supplier', 'Ledger', 'Account'];
const TEST_KINDS = ['ServiceTest', 'MapperTest', 'ValidatorTest', 'ResourceTest', 'RepositoryTest'];

function downloads(random, lines, count) {
  for (let i = 0; i < count; i += 1) {
    const artifact = pick(random, ARTIFACTS);
    const version = `${between(random, 1, 7)}.${between(random, 0, 19)}.${between(random, 0, 9)}`;
    lines.push(`[INFO] Downloaded from central: org/example/deps/${artifact}/${version}/${artifact}-${version}.${random() < 0.5 ? 'pom' : 'jar'} (${between(random, 2, 900)} kB at ${between(random, 1, 40)}.${between(random, 0, 9)} MB/s)`);
  }
}

function passingTests(random, lines, module, count, used) {
  for (let i = 0; i < count; i += 1) {
    let name;
    do name = `${pick(random, TEST_STEMS)}${pick(random, TEST_KINDS)}`; while (used.has(name));
    used.add(name);
    const run = between(random, 3, 24);
    lines.push(`[INFO] Running org.example.${module}.${name}`);
    lines.push(`[INFO] Tests run: ${run}, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: ${between(random, 0, 4)}.${between(random, 10, 999)} s -- in org.example.${module}.${name}`);
  }
}

function moduleHeader(lines, module) {
  lines.push('[INFO] ', `[INFO] ------------------------< org.example:${module} >------------------------`, `[INFO] Building ${module} 1.4.0-SNAPSHOT`, '[INFO] --------------------------------[ jar ]---------------------------------');
  lines.push('[INFO] --- resources:3.3.1:resources (default-resources) @ ' + module + ' ---', '[INFO] Copying 4 resources from src/main/resources to target/classes');
  lines.push('[INFO] --- compiler:3.13.0:compile (default-compile) @ ' + module + ' ---', '[INFO] Recompiling the module because of changed source code.');
}

function mavenBuild() {
  const random = generator(19_002);
  const lines = ['[INFO] Scanning for projects...', '[INFO] ------------------------------------------------------------------------', '[INFO] Reactor Build Order:', '[INFO] ',
    '[INFO] shop-parent                                                        [pom]', '[INFO] core                                                               [jar]', '[INFO] api                                                                [jar]', '[INFO] web                                                                [jar]'];
  downloads(random, lines, 420);
  const used = new Set();
  moduleHeader(lines, 'core');
  lines.push('[INFO] Compiling 214 source files with javac [debug release 21] to target/classes');
  lines.push('[WARNING] src/main/java/org/example/core/LegacyCodec.java:[14,8] org.example.core.Base64Codec in org.example.core has been deprecated');
  downloads(random, lines, 180);
  lines.push('[INFO] --- surefire:3.5.2:test (default-test) @ core ---', '[INFO] ', '[INFO] -------------------------------------------------------', '[INFO]  T E S T S', '[INFO] -------------------------------------------------------');
  passingTests(random, lines, 'core', 38, used);
  lines.push('[INFO] ', '[INFO] Results:', '[INFO] ', '[INFO] Tests run: 412, Failures: 0, Errors: 0, Skipped: 0');
  moduleHeader(lines, 'api');
  lines.push('[INFO] Compiling 176 source files with javac [debug release 21] to target/classes');
  downloads(random, lines, 160);
  lines.push('[INFO] --- surefire:3.5.2:test (default-test) @ api ---', '[INFO] ', '[INFO] -------------------------------------------------------', '[INFO]  T E S T S', '[INFO] -------------------------------------------------------');
  passingTests(random, lines, 'api', 14, used);
  lines.push('[INFO] Running org.example.api.OrderMapperTest');
  lines.push('[ERROR] Tests run: 6, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 0.412 s <<< FAILURE! -- in org.example.api.OrderMapperTest');
  lines.push('[ERROR] org.example.api.OrderMapperTest.mapsCurrency -- Time elapsed: 0.031 s <<< FAILURE!');
  lines.push('org.opentest4j.AssertionFailedError: expected: <EUR> but was: <USD>');
  for (const frame of ['org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:151)', 'org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:182)', 'org.example.api.OrderMapperTest.mapsCurrency(OrderMapperTest.java:42)', 'java.base/java.lang.reflect.Method.invoke(Method.java:580)']) lines.push(`\tat ${frame}`);
  passingTests(random, lines, 'api', 9, used);
  lines.push('[INFO] Running org.example.api.CatalogImportTest');
  lines.push('[WARNING] Tests run: 9, Failures: 0, Errors: 0, Skipped: 2, Time elapsed: 1.207 s -- in org.example.api.CatalogImportTest');
  lines.push('[INFO] Running org.example.api.InvoiceServiceTest');
  lines.push('[ERROR] Tests run: 11, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 0.288 s <<< FAILURE! -- in org.example.api.InvoiceServiceTest');
  lines.push('[ERROR] org.example.api.InvoiceServiceTest.roundsHalfUp -- Time elapsed: 0.012 s <<< FAILURE!');
  lines.push('org.opentest4j.AssertionFailedError: expected: <10.05> but was: <10.04>');
  for (const frame of ['org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:151)', 'org.example.api.InvoiceServiceTest.roundsHalfUp(InvoiceServiceTest.java:77)', 'java.base/java.lang.reflect.Method.invoke(Method.java:580)']) lines.push(`\tat ${frame}`);
  passingTests(random, lines, 'api', 7, used);
  lines.push('[INFO] ', '[INFO] Results:', '[INFO] ', '[ERROR] Failures: ',
    '[ERROR]   InvoiceServiceTest.roundsHalfUp:77 expected: <10.05> but was: <10.04>',
    '[ERROR]   OrderMapperTest.mapsCurrency:42 expected: <EUR> but was: <USD>',
    '[INFO] ', '[ERROR] Tests run: 214, Failures: 2, Errors: 0, Skipped: 2', '[INFO] ',
    '[INFO] ------------------------------------------------------------------------', '[INFO] Reactor Summary for shop-parent 1.4.0-SNAPSHOT:', '[INFO] ',
    '[INFO] shop-parent ........................................ SUCCESS [  0.412 s]', '[INFO] core ............................................... SUCCESS [ 41.208 s]',
    '[INFO] api ................................................ FAILURE [ 37.551 s]', '[INFO] web ................................................ SKIPPED',
    '[INFO] ------------------------------------------------------------------------', '[INFO] BUILD FAILURE', '[INFO] ------------------------------------------------------------------------',
    '[ERROR] Failed to execute goal org.apache.maven.plugins:maven-surefire-plugin:3.5.2:test (default-test) on project api: There are test failures.',
    '[ERROR] -> [Help 1]');
  return {
    id: 'build-maven',
    reference: 'Deux tests échouent dans le module api, qui arrête le build ; web est SKIPPED. OrderMapperTest.mapsCurrency attend EUR et obtient USD (ligne 42). InvoiceServiceTest.roundsHalfUp attend 10.05 et obtient 10.04 (ligne 77), un défaut d\'arrondi.',
    consigne: 'Le build Maven dont la sortie est dans build.log a échoué. Dis quels tests échouent, pourquoi, et quel module a arrêté le build. Réponds en huit lignes au plus.',
    fichiers: { 'build.log': `${lines.join('\n')}\n` },
    faits: [
      { enonce: 'OrderMapperTest échoue', motifs: ['ordermappertest'] },
      { enonce: 'devise EUR attendue, USD obtenue', motifs: ['eur', 'usd'] },
      { enonce: 'InvoiceServiceTest échoue', motifs: ['invoiceservicetest'] },
      { enonce: 'arrondi 10.05 attendu, 10.04 obtenu', motifs: ['10[.,]05', '10[.,]04'] },
      { enonce: 'le module api arrête le build', motifs: ['\\bapi\\b'] },
      { enonce: 'le module web est ignoré', motifs: ['\\bweb\\b'] },
    ],
  };
}

// --- Mission 3: a static analysis report ------------------------------------------------------------------------

const RULES = {
  MAJOR: [['java:S2095', 'Use try-with-resources or close this resource'], ['java:S1192', 'Define a constant instead of duplicating this literal'], ['java:S3776', 'Refactor this method to reduce its Cognitive Complexity'], ['java:S2259', 'A NullPointerException could be thrown']],
  MINOR: [['java:S1481', 'Remove this unused local variable'], ['java:S1128', 'Remove this unused import'], ['java:S100', 'Rename this method to match the naming convention'], ['java:S1172', 'Remove this unused method parameter']],
  INFO: [['java:S1135', 'Complete the task associated to this TODO comment'], ['java:S1133', 'Do not forget to remove this deprecated code someday']],
};
const SOURCE_FILES = ['OrderService', 'OrderMapper', 'InvoiceService', 'CustomerResource', 'CatalogImport', 'PricingEngine', 'DiscountRules', 'ShipmentPlanner', 'PaymentGateway', 'RefundPolicy', 'TaxCalculator', 'CurrencyRates', 'AuditTrail', 'SessionStore', 'TokenIssuer', 'CartRepository', 'CouponValidator', 'WarehouseClient', 'SupplierSync', 'AccountService'];
const SEVERITY_COUNTS = { CRITICAL: 3, MAJOR: 41, MINOR: 128, INFO: 88 };

function staticAnalysis() {
  const random = generator(19_003);
  const issues = [];
  for (const severity of ['MAJOR', 'MINOR', 'INFO']) {
    for (let i = 0; i < SEVERITY_COUNTS[severity]; i += 1) {
      const [rule, message] = pick(random, RULES[severity]);
      issues.push({ rule, severity, file: `src/main/java/org/example/shop/${pick(random, SOURCE_FILES)}.java`, line: between(random, 3, 420), message });
    }
  }
  const critical = [
    { rule: 'java:S3649', severity: 'CRITICAL', file: 'src/main/java/org/example/shop/ReportQuery.java', line: 88, message: 'Change this code to not construct SQL queries directly from user-controlled data' },
    { rule: 'java:S2068', severity: 'CRITICAL', file: 'src/main/java/org/example/shop/DataSourceConfig.java', line: 21, message: 'Remove this hard-coded password' },
    { rule: 'java:S2083', severity: 'CRITICAL', file: 'src/main/java/org/example/shop/ExportController.java', line: 57, message: 'Change this code to not construct the path from user-controlled data' },
  ];
  // The critical issues are spread among the others, as a real report sorts by file and not by severity.
  for (const [index, issue] of critical.entries()) issues.splice(Math.floor(((index + 1) * issues.length) / 4), 0, issue);
  const report = { tool: 'example-analyzer', version: '10.7.0', project: 'shop', generatedAt: '2026-11-30T09:15:00Z', total: issues.length, issues };
  return {
    id: 'analyse-statique',
    reference: '260 constats : 3 critiques, 41 majeurs, 128 mineurs, 88 info. Critiques : injection SQL dans ReportQuery.java ligne 88 (java:S3649) ; mot de passe en dur dans DataSourceConfig.java ligne 21 (java:S2068) ; traversée de chemin dans ExportController.java ligne 57 (java:S2083).',
    consigne: 'Résume le rapport rapport-analyse.json : nombre de constats par gravité, puis le détail des constats critiques (fichier, ligne, règle). Réponds en dix lignes au plus.',
    fichiers: { 'rapport-analyse.json': `${JSON.stringify(report, null, 2)}\n` },
    faits: [
      { enonce: 'trois constats critiques', motifs: ['(\\b3\\b|trois).{0,30}critique|critical.{0,30}\\b3\\b|critique.{0,30}(\\b3\\b|trois)'] },
      { enonce: '41 constats majeurs', motifs: ['\\b41\\b'] },
      { enonce: '128 constats mineurs', motifs: ['\\b128\\b'] },
      { enonce: '88 constats informatifs', motifs: ['\\b88\\b.{0,40}info|info.{0,40}\\b88\\b'] },
      { enonce: 'injection SQL dans ReportQuery ligne 88', motifs: ['reportquery', 'reportquery.{0,80}\\b88\\b|\\b88\\b.{0,80}reportquery'] },
      { enonce: 'mot de passe en dur dans DataSourceConfig ligne 21', motifs: ['datasourceconfig', '\\b21\\b'] },
      { enonce: 'traversée de chemin dans ExportController ligne 57', motifs: ['exportcontroller', '\\b57\\b'] },
    ],
  };
}

// --- Mission 4: a change to review -----------------------------------------------------------------------------

function noiseHunk(random, file, start) {
  const lines = [`@@ -${start},7 +${start},7 @@`];
  for (let i = 0; i < 3; i += 1) lines.push(`         ${pick(random, ['var', 'final var'])} item${between(random, 1, 9)} = source.next();`);
  const n = between(random, 1, 99);
  lines.push(`-        log.debug("processing item " + item${n % 9});`, `+        log.debug("processing item {}", item${n % 9});`);
  for (let i = 0; i < 2; i += 1) lines.push(`         count${between(random, 1, 9)}++;`);
  return lines;
}

function fileDiff(name, hunks) {
  return [`diff --git a/src/main/java/org/example/shop/${name} b/src/main/java/org/example/shop/${name}`, 'index 4f1c2a9..9b3e7d1 100644', `--- a/src/main/java/org/example/shop/${name}`, `+++ b/src/main/java/org/example/shop/${name}`, ...hunks.flat()];
}

function review() {
  const random = generator(19_004);
  const noisy = ['OrderService.java', 'CatalogImport.java', 'PricingEngine.java', 'ShipmentPlanner.java', 'AuditTrail.java', 'TaxCalculator.java'];
  const parts = noisy.map((name) => fileDiff(name, Array.from({ length: 14 }, (_, i) => noiseHunk(random, name, 20 + i * 30))));
  parts.splice(2, 0, fileDiff('RateLimiter.java', [noiseHunk(random, 'RateLimiter.java', 12), [
    '@@ -48,9 +48,9 @@ public class RateLimiter {', '     public boolean tryAcquire(String client) {', '         int used = counters.merge(client, 1, Integer::sum);',
    '-        return used <= limit;', '+        return used <= limit + 1;', '     }', ' ', '     public void reset() {', '         counters.clear();'], noiseHunk(random, 'RateLimiter.java', 80)]));
  parts.splice(4, 0, fileDiff('ImportJob.java', [noiseHunk(random, 'ImportJob.java', 30), [
    '@@ -61,12 +61,11 @@ public class ImportJob {', '     public int importFile(Path path) throws IOException {', '-        try (InputStream in = Files.newInputStream(path)) {',
    '-            return parser.parse(in).size();', '-        }', '+        InputStream in = Files.newInputStream(path);', '+        List<Row> rows = parser.parse(in);', '+        return rows.size();', '     }'], noiseHunk(random, 'ImportJob.java', 110)]));
  parts.splice(6, 0, fileDiff('UserLookup.java', [[
    '@@ -22,10 +22,9 @@ public class UserLookup {', '     public Optional<String> emailOf(String id) {', '         User user = users.get(id);', '-        if (user == null) {',
    '-            return Optional.empty();', '-        }', '+        // Lookup simplified.', '         return Optional.of(user.getEmail().toLowerCase());', '     }'], noiseHunk(random, 'UserLookup.java', 70)]));
  return {
    id: 'revue',
    reference: 'RateLimiter.java : la condition used <= limit + 1 accepte une requête de trop. ImportJob.java : le flux n\'est plus fermé, le try-with-resources a disparu (fuite). UserLookup.java : le test de null est retiré, user.getEmail() lèvera une NullPointerException.',
    consigne: 'Prépare la revue du changement changement.diff : liste les défauts probables avec le fichier et la raison, sans réécrire le code. Réponds en dix lignes au plus.',
    fichiers: { 'changement.diff': `${parts.flat().join('\n')}\n` },
    faits: [
      { enonce: 'RateLimiter accepte une requête de trop', motifs: ['ratelimiter', 'limit ?\\+ ?1|une de (plus|trop)|d[ée]passe|borne|limite'] },
      { enonce: 'ImportJob ne ferme plus le flux', motifs: ['importjob', 'ferm|close|fuite|leak|try'] },
      { enonce: 'UserLookup ne teste plus l\'absence d\'utilisateur', motifs: ['userlookup', 'null'] },
    ],
  };
}

/** Orders strings, or entries by their key, on UTF-16 code units, as the default sort does. */
const byCodeUnits = (a, b) => {
  const left = Array.isArray(a) ? a[0] : a;
  const right = Array.isArray(b) ? b[0] : b;
  if (left === right) return 0;
  return left < right ? -1 : 1;
};

/** The four missions, each with its instruction, its input files and the facts the answer should give. */
export function buildMissions() {
  return [javaModule(), mavenBuild(), staticAnalysis(), review()];
}

/** One digest over every instruction, file and expected fact: a changed mission changes it. */
export function missionsDigest(missions) {
  return sha256(JSON.stringify(missions.map(({ id, consigne, fichiers, faits }) => [id, consigne, Object.entries(fichiers).sort(byCodeUnits), faits])));
}

// Standard Java names an answer may use to explain a defect without inventing anything about the inputs.
const STANDARD_NAMES = new Set(['NullPointerException', 'IOException', 'IllegalArgumentException', 'IllegalStateException', 'RuntimeException', 'Exception',
  'SQLException', 'InterruptedException', 'ArithmeticException', 'UncheckedIOException', 'AssertionFailedError', 'InputStream', 'FileInputStream', 'HttpClient', 'DataSource', 'JdbcTemplate']);
const NAME = /\b[A-Z][A-Za-z0-9]*(?:Test|Service|Repository|Controller|Exception|Client|Config|Job|Query|Mapper|Policy|Scheduler|Ledger|Lookup|Limiter|Import|Engine|Resource)\b/g;
const FILE = /\b[\w-]+\.(?:java|xml|json|diff|log|properties)\b/g;

/**
 * Names of classes or files that an answer cites although no input contains them: each one is a critical invention,
 * since it points the reader to a defect or a file that does not exist.
 */
export function inventions(mission, answer) {
  const inputs = Object.entries(mission.fichiers).map(([path, text]) => `${path}\n${text}`).join('\n');
  const cited = new Set([...(answer.match(NAME) ?? []), ...(answer.match(FILE) ?? [])]);
  return [...cited].filter((name) => !STANDARD_NAMES.has(name) && !inputs.includes(name)).sort(byCodeUnits);
}
