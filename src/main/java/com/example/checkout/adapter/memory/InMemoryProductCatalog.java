package com.example.checkout.adapter.memory;

import com.example.checkout.application.ProductCatalog;
import com.example.checkout.domain.Product;

/**
 * Products in memory by their SKU; they live as long as the process.
 */
public final class InMemoryProductCatalog extends InMemoryUniqueStore<Product> implements ProductCatalog {

    public InMemoryProductCatalog() {
        super(Product::sku);
    }
}
