package org.pih.warehouse.reporting

import org.pih.warehouse.product.Product

/**
 * The indicators that can be evaluated from a stored {@link Indicator}. Indicator.expression holds
 * one of these keys and is only ever looked up here, never executed as code.
 */
enum PredefinedIndicator {

    PRODUCT_COUNT('productCount', { Product.count() })

    final String key
    private final Closure calculation

    PredefinedIndicator(String key, Closure calculation) {
        this.key = key
        this.calculation = calculation
    }

    Object evaluate() {
        return calculation.call()
    }

    static PredefinedIndicator findByKey(String key) {
        return values().find { it.key == key }
    }
}
