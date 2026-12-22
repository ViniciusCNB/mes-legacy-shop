package br.ufmg.mes.shop.product;

import java.util.List;
import java.util.stream.Collectors;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@PreAuthorize("hasRole('ADMIN')")
public class ProductAdminService {

    private final ProductRepository products;

    public ProductAdminService(ProductRepository products) {
        this.products = products;
    }

    public AdminProductResponse create(CreateProductRequest request) {
        Product product = new Product(request.getSku(), request.getName(), request.getPrice().setScale(2),
                request.getStockQuantity(), request.getActive());
        product.setDescription(request.getDescription());
        try {
            return new AdminProductResponse(products.saveAndFlush(product));
        } catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException
                        && "products_sku_unique".equals(((ConstraintViolationException) cause).getConstraintName())) {
                    throw new SkuAlreadyExistsException();
                }
            }
            throw exception;
        }
    }

    public AdminProductResponse update(long id, UpdateProductRequest request) {
        Product product = findForUpdate(id);
        product.updateDetails(request.getName(), request.getPrice().setScale(2), request.getActive());
        product.setDescription(request.getDescription());
        products.flush();
        return new AdminProductResponse(product);
    }

    public AdminProductResponse setStock(long id, StockUpdateRequest request) {
        Product product = findForUpdate(id);
        product.setStockQuantity(request.getStockQuantity());
        products.flush();
        return new AdminProductResponse(product);
    }

    @Transactional(readOnly = true)
    public CatalogExport export() {
        List<CatalogExport.Item> items = products.findAll(Sort.by("id").ascending()).stream()
                .map(CatalogExport.Item::new).collect(Collectors.toList());
        return new CatalogExport(items);
    }

    private Product findForUpdate(long id) {
        return products.findByIdForUpdate(id).orElseThrow(ProductNotFoundException::new);
    }
}
