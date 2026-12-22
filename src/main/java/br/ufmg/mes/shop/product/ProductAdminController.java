package br.ufmg.mes.shop.product;

import javax.validation.Valid;
import javax.validation.constraints.Positive;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/products")
public class ProductAdminController {

    private final ProductAdminService products;

    public ProductAdminController(ProductAdminService products) {
        this.products = products;
    }

    @GetMapping(path = "/export", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<CatalogExport> export() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"catalog.xml\"")
                .body(products.export());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminProductResponse create(@Valid @RequestBody CreateProductRequest request) {
        return products.create(request);
    }

    @PutMapping("/{id}")
    public AdminProductResponse update(
            @PathVariable("id") @Positive(message = "deve ser positivo") Long id,
            @Valid @RequestBody UpdateProductRequest request) {
        return products.update(id, request);
    }

    @PatchMapping("/{id}/stock")
    public AdminProductResponse setStock(
            @PathVariable("id") @Positive(message = "deve ser positivo") Long id,
            @Valid @RequestBody StockUpdateRequest request) {
        return products.setStock(id, request);
    }
}
