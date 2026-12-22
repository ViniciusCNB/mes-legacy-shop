ALTER TABLE shop.products
    ADD COLUMN description TEXT,
    ADD CONSTRAINT products_description_length CHECK (char_length(description) BETWEEN 1 AND 2000);
