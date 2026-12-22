package br.ufmg.mes.shop.security;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import br.ufmg.mes.shop.order.OrderFilter;
import br.ufmg.mes.shop.order.OrderService;
import br.ufmg.mes.shop.product.ProductAdminService;
import br.ufmg.mes.shop.support.HttpResult;
import br.ufmg.mes.shop.support.PostgresTestDatabase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import junitparams.JUnitParamsRunner;
import junitparams.Parameters;
import org.apache.http.client.CookieStore;
import org.apache.http.impl.client.BasicCookieStore;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.After;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit4.rules.SpringClassRule;
import org.springframework.test.context.junit4.rules.SpringMethodRule;
import org.testcontainers.containers.PostgreSQLContainer;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@RunWith(JUnitParamsRunner.class)
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ContextConfiguration(initializers = SecurityAdminIT.Initializer.class)
@Sql({"/db/catalog-fixture.sql", "/db/security-fixture.sql"})
public class SecurityAdminIT {

    private static final String ADMIN = "admin@test.local";
    private static final String CUSTOMER = "alice@test.local";
    private static final String PASSWORD = "test-password";
    private static final String CREATE = "{\"sku\":\"ADMIN-NEW\",\"name\":\"Novo produto\","
            + "\"price\":12.30,\"stockQuantity\":5,\"active\":true}";
    private static final String UPDATE = "{\"name\":\"Produto revisado\",\"price\":20.50,\"active\":false}";
    private static final String STOCK = "{\"stockQuantity\":7}";

    @ClassRule
    public static final PostgreSQLContainer<?> POSTGRES = PostgresTestDatabase.create("security_test");

    @ClassRule
    public static final SpringClassRule SPRING_CLASS_RULE = new SpringClassRule();

    @Rule
    public final SpringMethodRule springMethodRule = new SpringMethodRule();

    public static class Initializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {
        @Override
        public void initialize(ConfigurableApplicationContext context) {
            PostgresTestDatabase.applyTo(POSTGRES, context);
        }
    }

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PasswordEncoder passwords;

    @Autowired
    private UserDetailsService users;

    @Autowired
    private ProductAdminService adminProducts;

    @Autowired
    private OrderService orders;

    private final CloseableHttpClient client = HttpClients.custom()
            .disableRedirectHandling().disableCookieManagement().build();

    @After
    public void closeClient() throws IOException {
        SecurityContextHolder.clearContext();
        client.close();
    }

    @Test
    @Parameters({"admin@test.local, 1, ADMIN", "alice@test.local, 2, CUSTOMER", "bob@test.local, 3, CUSTOMER"})
    public void authenticatesDatabaseUsersAndExposesOnlyProfileFields(String email, long id, String role)
            throws Exception {
        HttpResult response = request("GET", "/api/me", null, credentials(email, PASSWORD));
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode profile = body(response);
        assertThat(profile.size()).isEqualTo(4);
        assertThat(profile.get("id").asLong()).isEqualTo(id);
        assertThat(profile.get("email").asText()).isEqualTo(email);
        assertThat(profile.get("name").asText()).isNotBlank();
        assertThat(profile.get("role").asText()).isEqualTo(role);
        assertThat(response.body()).doesNotContain("password", "hash", PASSWORD, "$2");
        assertThat(response.headers("Set-Cookie")).noneMatch(value -> value.contains("JSESSIONID"));
        String storedHash = jdbc.queryForObject("SELECT password_hash FROM shop.app_users WHERE id = ?",
                String.class, id);
        assertThat(storedHash).startsWith("$2a$10$").isNotEqualTo(PASSWORD);
        assertThat(passwords.matches(PASSWORD, storedHash)).isTrue();
    }

    @Test
    @Parameters({"unknown@test.local, test-password", "admin@test.local, wrong", "disabled@test.local, test-password"})
    public void rejectsUnknownWrongPasswordAndInactiveUsersWithoutRevealingWhich(String email, String password)
            throws Exception {
        HttpResult response = request("GET", "/api/me", null, credentials(email, password));
        assertError(response, 401, "AUTHENTICATION_REQUIRED");
        assertThat(response.header("WWW-Authenticate")).isEqualTo("Basic realm=\"mes-legacy-shop\"");
        assertThat(response.body()).doesNotContain(email, password, "Disabled", "UsernameNotFound");
    }

    @Test
    public void keepsCatalogPublicButRejectsInvalidCredentialsWhenSupplied() throws Exception {
        assertThat(request("GET", "/api/products", null, new HttpHeaders()).statusCode()).isEqualTo(200);
        assertError(request("GET", "/api/products", null, credentials(ADMIN, "wrong")),
                401, "AUTHENTICATION_REQUIRED");
        assertError(request("GET", "/api/me", null, new HttpHeaders()), 401, "AUTHENTICATION_REQUIRED");
        assertError(request("GET", "/api/csrf", null, new HttpHeaders()), 401, "AUTHENTICATION_REQUIRED");
        assertError(request("GET", "/actuator/env", null, credentials(ADMIN, PASSWORD)), 403, "FORBIDDEN");
    }

    @Test
    public void issuesAnHttpOnlyCsrfCookieWithoutCreatingAnAuthenticationSession() throws Exception {
        HttpHeaders headers = csrf(ADMIN);
        headers.remove(HttpHeaders.AUTHORIZATION);
        assertError(request("GET", "/api/me", null, headers), 401, "AUTHENTICATION_REQUIRED");
    }

    @Test
    public void reloadsRolesAndActiveStatusFromTheDatabaseOnEachRequest() throws Exception {
        HttpHeaders adminHeaders = csrf(ADMIN);
        jdbc.update("UPDATE shop.app_users SET role = 'CUSTOMER' WHERE email = ?", ADMIN);
        assertError(request("POST", "/api/admin/products", CREATE, adminHeaders), 403, "FORBIDDEN");
        jdbc.update("UPDATE shop.app_users SET active = false WHERE email = ?", CUSTOMER);
        assertError(request("GET", "/api/me", null, credentials(CUSTOMER, PASSWORD)),
                401, "AUTHENTICATION_REQUIRED");
    }

    @Test
    @Parameters(method = "writeOperations")
    public void forbidsCustomersFromEachAdministrativeOperation(String method, String path, String payload)
            throws Exception {
        assertError(request(method, path, payload, csrf(CUSTOMER)), 403, "FORBIDDEN");
        assertOriginalProductsUnchanged();
    }

    @Test
    @Parameters(method = "writeOperations")
    public void requiresAuthenticationForWritesWithAValidCsrfToken(String method, String path, String payload)
            throws Exception {
        HttpHeaders headers = csrf(ADMIN);
        headers.remove(HttpHeaders.AUTHORIZATION);
        assertError(request(method, path, payload, headers), 401, "AUTHENTICATION_REQUIRED");
        headers.setBasicAuth(ADMIN, "wrong");
        assertError(request(method, path, payload, headers), 401, "AUTHENTICATION_REQUIRED");
        assertOriginalProductsUnchanged();
    }

    @Test
    @Parameters(method = "writeOperations")
    public void rejectsMissingOrMismatchedCsrfEvenForAdmin(String method, String path, String payload)
            throws Exception {
        assertError(request(method, path, payload, credentials(ADMIN, PASSWORD)), 403, "CSRF_INVALID");
        HttpHeaders headers = csrf(ADMIN);
        headers.set("X-XSRF-TOKEN", "invalid-token");
        assertError(request(method, path, payload, headers), 403, "CSRF_INVALID");
        assertOriginalProductsUnchanged();
    }

    @SuppressWarnings("unused")
    private Object[] writeOperations() {
        return new Object[] {
                new Object[] {"POST", "/api/admin/products", CREATE},
                new Object[] {"PUT", "/api/admin/products/10", UPDATE},
                new Object[] {"PATCH", "/api/admin/products/10/stock", STOCK}
        };
    }

    @Test
    public void createsUpdatesInactivatesAndSetsAbsoluteStockWithoutDeletingTheProduct() throws Exception {
        HttpResult created = request("POST", "/api/admin/products", CREATE, csrf(ADMIN));
        assertThat(created.statusCode()).isEqualTo(201);
        JsonNode product = body(created);
        assertThat(product.size()).isEqualTo(7);
        assertThat(product.get("description").isNull()).isTrue();
        long id = product.get("id").asLong();
        assertThat(product.get("sku").asText()).isEqualTo("ADMIN-NEW");
        assertThat(product.get("name").asText()).isEqualTo("Novo produto");
        assertThat(product.get("price").decimalValue()).isEqualByComparingTo("12.30");
        assertThat(product.get("stockQuantity").asInt()).isEqualTo(5);
        assertThat(product.get("active").asBoolean()).isTrue();
        assertThat(request("GET", "/api/products/" + id, null, new HttpHeaders()).statusCode()).isEqualTo(200);

        HttpResult updated = request("PUT", "/api/admin/products/" + id, UPDATE, csrf(ADMIN));
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(body(updated).get("active").asBoolean()).isFalse();
        assertThat(body(updated).get("sku").asText()).isEqualTo("ADMIN-NEW");
        assertThat(body(updated).get("stockQuantity").asInt()).isEqualTo(5);
        assertError(request("GET", "/api/products/" + id, null, new HttpHeaders()), 404, "PRODUCT_NOT_FOUND");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM shop.products WHERE id = ?", Long.class, id))
                .isEqualTo(1L);

        HttpResult stock = request("PATCH", "/api/admin/products/" + id + "/stock", STOCK, csrf(ADMIN));
        assertThat(stock.statusCode()).isEqualTo(200);
        assertThat(body(stock).get("stockQuantity").asInt()).isEqualTo(7);
        assertThat(body(stock).get("price").decimalValue()).isEqualByComparingTo("20.50");
        assertThat(body(stock).get("active").asBoolean()).isFalse();
        assertThat(body(request("PATCH", "/api/admin/products/" + id + "/stock", STOCK, csrf(ADMIN)))
                .get("stockQuantity").asInt()).isEqualTo(7);
        HttpResult zero = request("PATCH", "/api/admin/products/" + id + "/stock",
                "{\"stockQuantity\":0}", csrf(ADMIN));
        assertThat(zero.statusCode()).isEqualTo(200);
        assertThat(body(zero).get("stockQuantity").asInt()).isZero();

        assertThat(request("PUT", "/api/admin/products/" + id, UPDATE.replace("false", "true"), csrf(ADMIN))
                .statusCode()).isEqualTo(200);
        JsonNode visible = body(request("GET", "/api/products/" + id, null, new HttpHeaders()));
        assertThat(visible.get("name").asText()).isEqualTo("Produto revisado");
        assertThat(visible.get("price").decimalValue()).isEqualByComparingTo("20.50");
        assertThat(visible.get("stockQuantity").asInt()).isZero();
    }

    @Test
    public void definesReplacesAndRemovesTheProductDescription() throws Exception {
        String longest = String.join("", Collections.nCopies(2000, "d"));
        HttpResult created = request("POST", "/api/admin/products",
                describe(CREATE, "\"Edição especial\\n<b>&\""), csrf(ADMIN));
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(body(created).get("description").asText()).isEqualTo("Edição especial\n<b>&");
        long id = body(created).get("id").asLong();

        HttpResult replaced = request("PUT", "/api/admin/products/" + id,
                describe(UPDATE, "\"" + longest + "\""), csrf(ADMIN));
        assertThat(replaced.statusCode()).isEqualTo(200);
        assertThat(body(replaced).get("description").asText()).isEqualTo(longest);
        assertThat(body(request("PATCH", "/api/admin/products/" + id + "/stock", STOCK, csrf(ADMIN)))
                .get("description").asText()).isEqualTo(longest);

        HttpResult removed = request("PUT", "/api/admin/products/" + id, UPDATE, csrf(ADMIN));
        assertThat(removed.statusCode()).isEqualTo(200);
        assertThat(body(removed).get("description").isNull()).isTrue();
        assertThat(jdbc.queryForObject("SELECT description FROM shop.products WHERE id = ?", String.class, id))
                .isNull();
    }

    @Test
    public void exportsTheWholeCatalogAsXml() throws Exception {
        jdbc.update("UPDATE shop.products SET description = ? WHERE id = 10", "Edição <b>&\u0001 \"única\"");

        HttpResult response = request("GET", "/api/admin/products/export", null, credentials(ADMIN, PASSWORD));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.header("Content-Type")).startsWith("application/xml");
        assertThat(response.header("Content-Disposition")).isEqualTo("attachment; filename=\"catalog.xml\"");
        Element catalog = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new InputSource(new StringReader(response.body()))).getDocumentElement();
        assertThat(catalog.getTagName()).isEqualTo("catalog");
        NodeList exported = catalog.getChildNodes();
        assertThat(exported.getLength()).isEqualTo(4);
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < exported.getLength(); i++) {
            assertThat(exported.item(i).getNodeName()).isEqualTo("product");
            ids.add(((Element) exported.item(i)).getAttribute("id"));
        }
        assertThat(ids).containsExactly("10", "20", "30", "40");
        assertThat(children(exported.item(0))).containsExactly("sku=CATALOG-10", "name=Primeiro produto",
                "description=Edição <b>& \"única\"", "price=19.90", "stockQuantity=12", "active=true");
        assertThat(children(exported.item(1))).contains("sku=HIDDEN-20", "active=false")
                .noneMatch(child -> child.startsWith("description="));
    }

    private static List<String> children(Node product) {
        List<String> values = new ArrayList<>();
        for (Node child = product.getFirstChild(); child != null; child = child.getNextSibling()) {
            values.add(child.getNodeName() + "=" + child.getTextContent());
        }
        return values;
    }

    @Test
    public void restrictsTheCatalogExportToAdministrators() throws Exception {
        assertError(request("GET", "/api/admin/products/export", null, credentials(CUSTOMER, PASSWORD)),
                403, "FORBIDDEN");
        assertError(request("GET", "/api/admin/products/export", null, new HttpHeaders()),
                401, "AUTHENTICATION_REQUIRED");
    }

    @Test
    public void protectsAdministrativeServicesBeyondTheRoutes() {
        List<ThrowingCallable> operations = Arrays.asList(
                () -> adminProducts.create(null), () -> adminProducts.update(10, null),
                () -> adminProducts.setStock(10, null), () -> adminProducts.export(),
                () -> orders.list(null, 0, 20), () -> orders.summary(null));

        for (ThrowingCallable operation : operations) {
            SecurityContextHolder.clearContext();
            assertThatThrownBy(operation).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
            authenticate(CUSTOMER);
            assertThatThrownBy(operation).isInstanceOf(AccessDeniedException.class);
        }
        assertThat(orders.own(CUSTOMER, 0, 20).getTotalElements()).isZero();

        authenticate(ADMIN);
        assertThat(adminProducts.export().getProducts()).hasSize(4);
        assertThat(orders.list(new OrderFilter(null, null, null, null), 0, 20).getTotalElements()).isZero();
        assertThat(orders.summary(new OrderFilter(null, null, null, null)).getOrderCount()).isZero();
    }

    private void authenticate(String email) {
        UserDetails user = users.loadUserByUsername(email);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    private static String describe(String payload, String description) {
        return payload.replaceFirst("}$", Matcher.quoteReplacement(",\"description\":" + description + "}"));
    }

    @Test
    @Parameters({"0.1, 0.10", "12, 12.00"})
    public void representsValidMoneyWithTwoDecimalPlacesOnCreateAndUpdate(String price, String expected)
            throws Exception {
        HttpResult created = request("POST", "/api/admin/products", CREATE.replace("12.30", price), csrf(ADMIN));
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(created.body()).containsPattern("\"price\":" + Pattern.quote(expected) + "[,}]");
        long id = body(created).get("id").asLong();
        HttpResult updated = request("PUT", "/api/admin/products/" + id,
                UPDATE.replace("20.50", price), csrf(ADMIN));
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(updated.body()).containsPattern("\"price\":" + Pattern.quote(expected) + "[,}]");
        assertThat(jdbc.queryForObject("SELECT price FROM shop.products WHERE id = ?", BigDecimal.class, id))
                .isEqualTo(new BigDecimal(expected));
    }

    @Test
    public void reportsDuplicateSkuAsConflictWithoutChangingExistingData() throws Exception {
        String duplicate = CREATE.replace("ADMIN-NEW", "CATALOG-10");
        assertError(request("POST", "/api/admin/products", duplicate, csrf(ADMIN)), 409, "SKU_ALREADY_EXISTS");
        assertOriginalProductsUnchanged();
    }

    @Test
    @Parameters({"PUT, /api/admin/products/999", "PATCH, /api/admin/products/999/stock"})
    public void reportsMissingProducts(String method, String path) throws Exception {
        assertError(request(method, path, method.equals("PUT") ? UPDATE : STOCK, csrf(ADMIN)),
                404, "PRODUCT_NOT_FOUND");
        assertOriginalProductsUnchanged();
    }

    @Test
    @Parameters(method = "invalidWrites")
    public void rejectsInvalidBodiesWithoutPartialChanges(String method, String path, String payload, String field)
            throws Exception {
        HttpResult response = request(method, path, payload, csrf(ADMIN));
        assertError(response, 400, "INVALID_REQUEST");
        if (field != null) {
            assertThat(body(response).get("fieldErrors").findValuesAsText("field")).contains(field);
        }
        assertOriginalProductsUnchanged();
    }

    @SuppressWarnings("unused")
    private Object[] invalidWrites() {
        return new Object[] {
                new Object[] {"POST", "/api/admin/products", CREATE.replace("ADMIN-NEW", " "), "sku"},
                new Object[] {"POST", "/api/admin/products", CREATE.replace("12.30", "0"), "price"},
                new Object[] {"POST", "/api/admin/products", CREATE.replace("12.30", "1.001"), "price"},
                new Object[] {"POST", "/api/admin/products",
                        CREATE.replace("\"stockQuantity\":5", "\"stockQuantity\":-1"), "stockQuantity"},
                new Object[] {"POST", "/api/admin/products",
                        CREATE.replace("\"stockQuantity\":5", "\"stockQuantity\":1.5"), null},
                new Object[] {"POST", "/api/admin/products",
                        CREATE.replace("\"name\":\"Novo produto\"", "\"name\":123"), null},
                new Object[] {"POST", "/api/admin/products",
                        CREATE.replace("\"active\":true", "\"active\":\"true\""), null},
                new Object[] {"POST", "/api/admin/products", describe(CREATE, "\"\""), "description"},
                new Object[] {"POST", "/api/admin/products", describe(CREATE, "123"), null},
                new Object[] {"PUT", "/api/admin/products/10",
                        describe(UPDATE, "\"" + String.join("", Collections.nCopies(2001, "d")) + "\""), "description"},
                new Object[] {"POST", "/api/admin/products", "{", null},
                new Object[] {"PUT", "/api/admin/products/10", UPDATE.replace("Produto revisado", " "), "name"},
                new Object[] {"PUT", "/api/admin/products/10", UPDATE.replace("}", ",\"sku\":\"OTHER\"}"), null},
                new Object[] {"PUT", "/api/admin/products/10", UPDATE.replace("}", ",\"stockQuantity\":99}"), null},
                new Object[] {"PUT", "/api/admin/products/0", UPDATE, "id"},
                new Object[] {"PATCH", "/api/admin/products/10/stock", "{\"stockQuantity\":-1}", "stockQuantity"},
                new Object[] {"PATCH", "/api/admin/products/10/stock", "{}", "stockQuantity"},
                new Object[] {"PATCH", "/api/admin/products/10/stock", "{\"stockQuantity\":1.5}", null},
                new Object[] {"PATCH", "/api/admin/products/10/stock", "{\"stockQuantity\":\"1\"}", null}
        };
    }

    @Test
    public void acceptsMaximumTextLengthsAndRejectsOneCharacterMore() throws Exception {
        String sku = String.join("", Collections.nCopies(64, "S"));
        String name = String.join("", Collections.nCopies(160, "n"));

        HttpResult created = request("POST", "/api/admin/products",
                CREATE.replace("ADMIN-NEW", sku).replace("Novo produto", name), csrf(ADMIN));
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(body(created).get("sku").asText()).isEqualTo(sku);
        assertThat(body(created).get("name").asText()).isEqualTo(name);

        HttpResult longSku = request("POST", "/api/admin/products", CREATE.replace("ADMIN-NEW", sku + "S"), csrf(ADMIN));
        assertError(longSku, 400, "INVALID_REQUEST");
        assertThat(body(longSku).get("fieldErrors").findValuesAsText("field")).containsExactly("sku");

        HttpResult longName = request("PUT", "/api/admin/products/10",
                UPDATE.replace("Produto revisado", name + "n"), csrf(ADMIN));
        assertError(longName, 400, "INVALID_REQUEST");
        assertThat(body(longName).get("fieldErrors").findValuesAsText("field")).containsExactly("name");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM shop.products", Long.class)).isEqualTo(5L);
    }

    @Test
    public void acceptsMaximumPriceAndStockAndRejectsLargerValues() throws Exception {
        HttpResult created = request("POST", "/api/admin/products", CREATE.replace("12.30", "99999999999999999.99")
                .replace("\"stockQuantity\":5", "\"stockQuantity\":2147483647"), csrf(ADMIN));
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(created.body()).contains("\"price\":99999999999999999.99", "\"stockQuantity\":2147483647");

        HttpResult price = request("POST", "/api/admin/products",
                CREATE.replace("12.30", "100000000000000000.00"), csrf(ADMIN));
        assertError(price, 400, "INVALID_REQUEST");
        assertThat(body(price).get("fieldErrors").findValuesAsText("field")).containsExactly("price");
        assertError(request("PATCH", "/api/admin/products/10/stock", "{\"stockQuantity\":2147483648}", csrf(ADMIN)),
                400, "INVALID_REQUEST");
        assertThat(jdbc.queryForObject("SELECT stock_quantity FROM shop.products WHERE id = 10", Integer.class))
                .isEqualTo(12);
    }

    @Test
    public void rejectsUnsupportedMethodsAndMediaTypesWithoutChanges() throws Exception {
        HttpResult method = request("DELETE", "/api/admin/products/10", null, csrf(ADMIN));
        assertThat(method.statusCode()).isEqualTo(405);
        assertThat(method.header("Allow")).contains("PUT");
        assertThat(method.body()).doesNotContain("org.springframework", "stackTrace");

        HttpHeaders headers = csrf(ADMIN);
        headers.set(HttpHeaders.CONTENT_TYPE, "text/plain");
        HttpResult mediaType = request("PATCH", "/api/admin/products/10/stock", STOCK, headers);
        assertThat(mediaType.statusCode()).isEqualTo(415);
        assertThat(mediaType.body()).doesNotContain("org.springframework", "stackTrace");
        assertOriginalProductsUnchanged();
    }

    @Test
    @Parameters(method = "writeOperations")
    public void treatsATrailingSlashAsTheSameAdministrativeResource(String method, String path, String payload)
            throws Exception {
        HttpResult response = request(method, path + "/", payload, csrf(ADMIN));

        assertThat(response.statusCode()).isEqualTo(method.equals("POST") ? 201 : 200);
        assertThat(body(response).size()).isEqualTo(7);
        assertError(request(method, path + "/", payload, csrf(CUSTOMER)), 403, "FORBIDDEN");
    }

    @Test
    public void refreshesCsrfWithARealCookieJarBeforeEachAuthenticatedWrite() throws Exception {
        CookieStore cookies = new BasicCookieStore();
        try (CloseableHttpClient browser = HttpClients.custom().setDefaultCookieStore(cookies).build()) {
            for (int stock : new int[] {7, 0}) {
                HttpResult token = request(browser, "GET", "/api/csrf", null, credentials(ADMIN, PASSWORD));
                assertThat(token.statusCode()).isEqualTo(200);
                HttpHeaders headers = credentials(ADMIN, PASSWORD);
                headers.set(body(token).get("headerName").asText(), body(token).get("token").asText());
                HttpResult response = request(browser, "PATCH", "/api/admin/products/10/stock",
                        "{\"stockQuantity\":" + stock + "}", headers);
                assertThat(response.statusCode()).isEqualTo(200);
                assertThat(body(response).get("stockQuantity").asInt()).isEqualTo(stock);
                assertThat(cookies.getCookies()).noneMatch(cookie -> cookie.getName().equals("JSESSIONID"));
            }
        }
    }

    private HttpHeaders csrf(String email) throws Exception {
        HttpResult response = request("GET", "/api/csrf", null, credentials(email, PASSWORD));
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.header("Cache-Control")).contains("no-store");
        assertThat(response.headers("Set-Cookie")).noneMatch(value -> value.contains("JSESSIONID"));
        String token = body(response).get("token").asText();
        String headerName = body(response).get("headerName").asText();
        assertThat(token).isNotBlank();
        assertThat(headerName).isEqualTo("X-XSRF-TOKEN");
        String cookie = response.headers("Set-Cookie").stream()
                .filter(value -> value.startsWith("XSRF-TOKEN=" + token + ";"))
                .findFirst().orElseThrow(() -> new AssertionError("XSRF-TOKEN cookie not issued"));
        assertThat(cookie).contains("HttpOnly", "Path=/");
        HttpHeaders headers = credentials(email, PASSWORD);
        headers.set(HttpHeaders.COOKIE, cookie.substring(0, cookie.indexOf(';')));
        headers.set(headerName, token);
        return headers;
    }

    private HttpHeaders credentials(String email, String password) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBasicAuth(email, password);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private HttpResult request(String method, String path, String payload, HttpHeaders headers)
            throws IOException {
        return request(client, method, path, payload, headers);
    }

    private HttpResult request(CloseableHttpClient httpClient, String method, String path, String payload,
                               HttpHeaders headers) throws IOException {
        return HttpResult.execute(httpClient, method, "http://127.0.0.1:" + port + path, payload, headers);
    }

    private JsonNode body(HttpResult response) throws IOException {
        return json.readTree(response.body());
    }

    private void assertError(HttpResult response, int status, String code) throws IOException {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(body(response).get("code").asText()).isEqualTo(code);
        assertThat(body(response).get("message").asText()).isNotBlank();
        assertThat(response.body()).doesNotContain("password_hash", "$2a$", "org.springframework", "stackTrace");
    }

    private void assertOriginalProductsUnchanged() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM shop.products", Long.class)).isEqualTo(4L);
        assertThat(jdbc.queryForObject("SELECT name FROM shop.products WHERE id = 10", String.class))
                .isEqualTo("Primeiro produto");
        assertThat(jdbc.queryForObject("SELECT stock_quantity FROM shop.products WHERE id = 10", Integer.class))
                .isEqualTo(12);
        assertThat(jdbc.queryForObject("SELECT price FROM shop.products WHERE id = 10", BigDecimal.class))
                .isEqualByComparingTo("19.90");
        assertThat(jdbc.queryForObject("SELECT active FROM shop.products WHERE id = 10", Boolean.class)).isTrue();
    }
}
