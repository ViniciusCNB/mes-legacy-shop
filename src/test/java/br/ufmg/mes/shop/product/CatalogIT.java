package br.ufmg.mes.shop.product;

import java.math.BigDecimal;
import java.net.URI;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import javax.validation.ConstraintViolationException;

import br.ufmg.mes.shop.ShopApplication;
import com.fasterxml.jackson.databind.JsonNode;
import junitparams.JUnitParamsRunner;
import junitparams.Parameters;
import org.hibernate.tool.schema.spi.SchemaManagementException;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.ConfigFileApplicationContextInitializer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.RequestEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit4.rules.SpringClassRule;
import org.springframework.test.context.junit4.rules.SpringMethodRule;
import org.testcontainers.containers.PostgreSQLContainer;
import br.ufmg.mes.shop.support.PostgresTestDatabase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@RunWith(JUnitParamsRunner.class)
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ContextConfiguration(initializers = CatalogIT.Initializer.class)
@Sql("/db/catalog-fixture.sql")
public class CatalogIT {

    @ClassRule
    public static final PostgreSQLContainer<?> POSTGRES = PostgresTestDatabase.create("catalog_test");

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

    @Autowired
    private TestRestTemplate http;

    @Autowired
    private ProductRepository products;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    public void listsOnlyActiveProductsInStableOrderWithDefaultPagination() {
        JsonNode page = get("/api/products");
        assertThat(page.size()).isEqualTo(5);
        assertThat(page.get("page").asInt()).isZero();
        assertThat(page.get("size").asInt()).isEqualTo(20);
        assertThat(page.get("totalElements").asLong()).isEqualTo(3);
        assertThat(page.get("totalPages").asInt()).isEqualTo(1);
        assertThat(page.findValuesAsText("id")).containsExactly("10", "30", "40");
        assertThat(page.findValuesAsText("sku")).doesNotContain("HIDDEN-20");
    }

    @Test
    public void paginatesWithoutCountingInactiveProductsAndPreservesTotalsBeyondLastPage() {
        JsonNode first = get("/api/products?page=0&size=2");
        JsonNode second = get("/api/products?page=1&size=2");
        JsonNode beyond = get("/api/products?page=2&size=2");
        assertThat(first.findValuesAsText("id")).containsExactly("10", "30");
        assertThat(second.findValuesAsText("id")).containsExactly("40");
        assertThat(second.at("/content/0/stockQuantity").asInt()).isZero();
        assertThat(second.get("page").asInt()).isEqualTo(1);
        assertThat(second.get("size").asInt()).isEqualTo(2);
        assertThat(beyond.get("content")).isEmpty();
        for (JsonNode page : new JsonNode[] {first, second, beyond}) {
            assertThat(page.get("totalElements").asLong()).isEqualTo(3);
            assertThat(page.get("totalPages").asInt()).isEqualTo(2);
        }
    }

    @Test
    public void returnsAnEmptyPageWhenThereAreNoActiveProducts() {
        jdbc.update("UPDATE shop.products SET active = false");
        JsonNode page = get("/api/products");
        assertThat(page.get("content")).isEmpty();
        assertThat(page.get("totalElements").asLong()).isZero();
        assertThat(page.get("totalPages").asInt()).isZero();
    }

    @Test
    public void returnsOnlyThePublicProductFields() {
        JsonNode product = get("/api/products/10");
        assertThat(product.size()).isEqualTo(6);
        assertThat(product.get("id").asLong()).isEqualTo(10);
        assertThat(product.get("sku").asText()).isEqualTo("CATALOG-10");
        assertThat(product.get("name").asText()).isEqualTo("Primeiro produto");
        assertThat(product.get("price").decimalValue()).isEqualByComparingTo("19.90");
        assertThat(product.get("stockQuantity").asInt()).isEqualTo(12);
        assertThat(product.get("description").isNull()).isTrue();
    }

    @Test
    public void persistsAndPublishesDescriptionsAsText() {
        String description = String.join("", Collections.nCopies(400, "Ação\n"));
        Product product = new Product("DESCRIBED", "Produto descrito", BigDecimal.ONE, 1, true);
        product.setDescription(description);
        long id = products.saveAndFlush(product).getId();

        assertThat(description).hasSize(2000);
        assertThat(products.findById(id).get().getDescription()).isEqualTo(description);
        assertThat(get("/api/products/" + id).get("description").asText()).isEqualTo(description);
        assertThat(jdbc.queryForObject("SELECT description FROM shop.products WHERE id = ?", String.class, id))
                .isEqualTo(description);
        assertThat(get("/api/products").get("content").findValuesAsText("description")).contains(description);
    }

    @Test
    @Parameters({"0", "2001"})
    public void enforcesTheDescriptionLengthInTheEntityAndInTheDatabase(int length) {
        String description = String.join("", Collections.nCopies(length, "d"));
        Product product = new Product("DESCRIBED", "Produto", BigDecimal.ONE, 0, true);
        product.setDescription(description);
        assertThatThrownBy(() -> products.saveAndFlush(product)).isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE shop.products SET description = ? WHERE id = 10", description))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("products_description_length");
    }

    @Test
    public void identifiesEveryResponseHandledByTheApi() {
        Set<String> ids = new HashSet<>();
        for (String path : new String[] {"/api/products", "/api/products/10", "/api/products/999", "/api/products/abc"}) {
            ids.add(requestId(http.getForEntity(path, String.class)));
        }
        ResponseEntity<String> notAcceptable = http.exchange(
                RequestEntity.get(URI.create("/api/products")).accept(MediaType.APPLICATION_PDF).build(), String.class);
        assertThat(notAcceptable.getStatusCode()).isEqualTo(HttpStatus.NOT_ACCEPTABLE);
        ids.add(requestId(notAcceptable));
        assertThat(ids).hasSize(5);
    }

    private static String requestId(ResponseEntity<String> response) {
        assertThat(response.getHeaders().get("X-Request-Id")).hasSize(1);
        String id = response.getHeaders().getFirst("X-Request-Id");
        assertThat(id).matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");
        return id;
    }

    @Test
    @Parameters({"20", "999"})
    public void doesNotDistinguishInactiveFromMissingProducts(long id) {
        ResponseEntity<JsonNode> response = http.getForEntity("/api/products/" + id, JsonNode.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().size()).isEqualTo(2);
        assertThat(response.getBody().get("code").asText()).isEqualTo("PRODUCT_NOT_FOUND");
        assertThat(response.getBody().get("message").asText()).isEqualTo("Produto não encontrado");
    }

    @Test
    @Parameters({
            "/api/products?page=-1, page",
            "/api/products?page=1000001, page",
            "/api/products?size=0, size",
            "/api/products?size=101, size",
            "/api/products?page=abc, page",
            "/api/products?size=2147483648, size",
            "/api/products/0, id",
            "/api/products/-1, id",
            "/api/products/abc, id",
            "/api/products/9223372036854775808, id"
    })
    public void rejectsInvalidParametersWithTheDocumentedError(String path, String field) {
        ResponseEntity<JsonNode> response = http.getForEntity(path, JsonNode.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        JsonNode error = response.getBody();
        assertThat(error.size()).isEqualTo(3);
        assertThat(error.get("code").asText()).isEqualTo("INVALID_REQUEST");
        assertThat(error.get("message").asText()).isEqualTo("Parâmetros inválidos");
        assertThat(error.get("fieldErrors").size()).isEqualTo(1);
        assertThat(error.at("/fieldErrors/0/field").asText()).isEqualTo(field);
        assertThat(error.at("/fieldErrors/0/message").asText()).isNotBlank();
    }

    @Test
    public void persistsMoneyExactlyAndGeneratesAnId() {
        BigDecimal price = new BigDecimal("12345678901234567.89");
        Product saved = products.saveAndFlush(new Product("PRECISE-PRICE", "Valor exato", price, 2, true));
        Product reloaded = products.findById(saved.getId()).get();
        assertThat(saved.getId()).isGreaterThan(0L);
        assertThat(reloaded.getPrice()).isEqualTo(price);
        assertThat(reloaded.getPrice().scale()).isEqualTo(2);
        assertThat(get("/api/products/" + saved.getId()).get("sku").asText()).isEqualTo("PRECISE-PRICE");
    }

    @Test
    @Parameters(method = "invalidProducts")
    public void validatesProductsBeforePersisting(final Product product) {
        assertThatThrownBy(() -> products.saveAndFlush(product))
                .isInstanceOf(ConstraintViolationException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM shop.products", Long.class)).isEqualTo(4L);
    }

    @SuppressWarnings("unused")
    private Object[] invalidProducts() {
        return new Object[] {
                new Object[] {new Product("", "Produto", BigDecimal.ONE, 0, true)},
                new Object[] {new Product("\t", "Produto", BigDecimal.ONE, 0, true)},
                new Object[] {new Product(String.join("", Collections.nCopies(65, "X")), "Produto",
                        BigDecimal.ONE, 0, true)},
                new Object[] {new Product("INVALID", " ", BigDecimal.ONE, 0, true)},
                new Object[] {new Product("INVALID", "Produto", null, 0, true)},
                new Object[] {new Product("INVALID", "Produto", BigDecimal.ZERO, 0, true)},
                new Object[] {new Product("INVALID", "Produto", new BigDecimal("1.001"), 0, true)},
                new Object[] {new Product("INVALID", "Produto", new BigDecimal("100000000000000000.00"), 0, true)},
                new Object[] {new Product("INVALID", "Produto", BigDecimal.ONE, -1, true)}
        };
    }

    @Test
    @Parameters(method = "constraintViolations")
    public void enforcesDatabaseConstraintsEvenWhenBypassingJpa(final String sku, final String name,
                                                               final BigDecimal price, final int stock,
                                                               String constraint) {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO shop.products (sku, name, price, stock_quantity, active) VALUES (?, ?, ?, ?, ?)",
                sku, name, price, stock, true))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM shop.products", Long.class)).isEqualTo(4L);
    }

    @SuppressWarnings("unused")
    private Object[] constraintViolations() {
        return new Object[] {
                new Object[] {"NEW-SKU", "Produto", new BigDecimal("0.00"), 1, "products_price_positive"},
                new Object[] {"NEW-SKU", "Produto", new BigDecimal("1.00"), -1, "products_stock_nonnegative"},
                new Object[] {"CATALOG-10", "Produto", new BigDecimal("1.00"), 1, "products_sku_unique"},
                new Object[] {"\t", "Produto", new BigDecimal("1.00"), 1, "products_sku_not_blank"},
                new Object[] {"NEW-SKU", "   ", new BigDecimal("1.00"), 1, "products_name_not_blank"}
        };
    }

    @Test
    public void refusesToStartWithAColumnMissingFromTheMappedSchema() {
        jdbc.execute("CREATE SCHEMA validation_probe");
        jdbc.execute("CREATE TABLE validation_probe.products (id BIGINT PRIMARY KEY)");
        jdbc.execute("CREATE TABLE validation_probe.app_users (LIKE shop.app_users INCLUDING ALL)");
        jdbc.execute("CREATE TABLE validation_probe.purchase_orders (LIKE shop.purchase_orders INCLUDING ALL)");
        jdbc.execute("CREATE TABLE validation_probe.order_items (LIKE shop.order_items INCLUDING ALL)");
        try {
            new WebApplicationContextRunner()
                    .withInitializer(new ConfigFileApplicationContextInitializer())
                    .withUserConfiguration(ShopApplication.class)
                    .withPropertyValues(
                            "spring.profiles.active=test",
                            "spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                            "spring.datasource.username=" + POSTGRES.getUsername(),
                            "spring.datasource.password=" + POSTGRES.getPassword(),
                            "spring.jpa.properties.hibernate.default_schema=validation_probe")
                    .run(context -> {
                        assertThat(context).hasFailed();
                        assertThat(context.getStartupFailure())
                                .hasRootCauseInstanceOf(SchemaManagementException.class)
                                .hasStackTraceContaining("Schema-validation: missing column");
                    });
        } finally {
            jdbc.execute("DROP SCHEMA validation_probe CASCADE");
        }
    }

    private JsonNode get(String path) {
        ResponseEntity<JsonNode> response = http.getForEntity(path, JsonNode.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        return response.getBody();
    }
}
