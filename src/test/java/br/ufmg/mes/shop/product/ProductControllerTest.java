package br.ufmg.mes.shop.product;

import java.math.BigDecimal;
import java.util.Collections;

import br.ufmg.mes.shop.security.ApiSecurityHandlers;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyZeroInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(SpringRunner.class)
@WebMvcTest(ProductController.class)
@Import(ApiSecurityHandlers.class)
public class ProductControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private ProductService products;

    // Required by the security configuration; the catalog is public and no user is simulated.
    @MockBean
    private UserDetailsService users;

    @Test
    public void appliesTheDefaultPaginationAndWritesTheEnvelope() throws Exception {
        when(products.list(0, 20)).thenReturn(new ProductPageResponse(new PageImpl<>(
                Collections.singletonList(new ProductResponse(product())), PageRequest.of(0, 20), 1)));

        mvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(content().json("{\"content\":[{\"id\":10,\"sku\":\"MUG\",\"name\":\"Caneca\","
                        + "\"description\":\"Porcelana\",\"price\":19.90,\"stockQuantity\":5}],"
                        + "\"page\":0,\"size\":20,\"totalElements\":1,\"totalPages\":1}", true));
        verifyZeroInteractions(users);
    }

    @Test
    public void forwardsTheRequestedPageAndSize() throws Exception {
        when(products.list(3, 7)).thenReturn(new ProductPageResponse(new PageImpl<>(
                Collections.<ProductResponse>emptyList(), PageRequest.of(3, 7), 0)));

        mvc.perform(get("/api/products").param("page", "3").param("size", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.page").value(3))
                .andExpect(jsonPath("$.size").value(7));
        verify(products).list(3, 7);
    }

    @Test
    public void rejectsInvalidParametersWithoutCallingTheService() throws Exception {
        mvc.perform(get("/api/products").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("size"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("deve estar entre 1 e 100"));
        mvc.perform(get("/api/products/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("id"));
        verifyZeroInteractions(products);
    }

    @Test
    public void translatesAMissingProduct() throws Exception {
        when(products.find(99)).thenThrow(new ProductNotFoundException());

        mvc.perform(get("/api/products/99"))
                .andExpect(status().isNotFound())
                .andExpect(content().json(
                        "{\"code\":\"PRODUCT_NOT_FOUND\",\"message\":\"Produto não encontrado\"}", true));
    }

    private static Product product() {
        Product product = new Product("MUG", "Caneca", new BigDecimal("19.90"), 5, true);
        product.setDescription("Porcelana");
        ReflectionTestUtils.setField(product, "id", 10L);
        return product;
    }
}
