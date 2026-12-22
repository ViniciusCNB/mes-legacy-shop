package br.ufmg.mes.shop.product;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlAttribute;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlType;

@XmlRootElement(name = "catalog")
@XmlAccessorType(XmlAccessType.FIELD)
public class CatalogExport {

    @XmlElement(name = "product")
    private List<Item> products = new ArrayList<>();

    protected CatalogExport() {
    }

    public CatalogExport(List<Item> products) {
        this.products = products;
    }

    public List<Item> getProducts() {
        return products;
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(name = "product", propOrder = {"sku", "name", "description", "price", "stockQuantity", "active"})
    public static class Item {

        // Characters that XML 1.0 cannot represent, even escaped.
        private static final String INVALID_XML = "[^\\t\\n\\r\\x20-\\uD7FF\\uE000-\\uFFFD\\x{10000}-\\x{10FFFF}]";

        @XmlAttribute
        private Long id;
        private String sku;
        private String name;
        private String description;
        private BigDecimal price;
        private int stockQuantity;
        private boolean active;

        protected Item() {
        }

        public Item(Product product) {
            this.id = product.getId();
            this.sku = text(product.getSku());
            this.name = text(product.getName());
            this.description = text(product.getDescription());
            this.price = product.getPrice();
            this.stockQuantity = product.getStockQuantity();
            this.active = product.isActive();
        }

        private static String text(String value) {
            return value == null ? null : value.replaceAll(INVALID_XML, "");
        }
    }
}
