package org.pih.warehouse.api.spec.product

import org.springframework.beans.factory.annotation.Autowired
import spock.lang.Shared

import org.pih.warehouse.api.client.product.ProductApiWrapper
import org.pih.warehouse.api.spec.base.ApiSpec
import org.pih.warehouse.common.domain.builder.product.ProductTestBuilder
import org.pih.warehouse.product.Product

/**
 * Test the product search (typeahead) endpoint.
 */
class ProductApiSearchSpec extends ApiSpec {

    @Autowired
    ProductApiWrapper productApiWrapper

    @Shared
    Product searchableProduct

    void setupData() {
        searchableProduct = new ProductTestBuilder()
                .name("Searchable${randomUtil.randomStringFieldValue('name')}")
                .category(rootCategory)
                .build(true)
    }

    void 'search should return the product matching the search term'() {
        when:
        List<String> productIds = productApiWrapper.api.search(searchableProduct.name, responseSpecUtil.OK_RESPONSE_SPEC)
                .jsonPath()
                .getList("data.id", String)

        then:
        productIds == [searchableProduct.id]
    }

    void 'search should treat SQL injection payloads in the search term as literal text'() {
        given: 'a backslash-quote payload that broke out of the previously escaped string literal'
        String payload = "zzqNoMatch\\'OR'1'LIKE'1"

        when:
        List<String> productIds = productApiWrapper.api.search(payload, responseSpecUtil.OK_RESPONSE_SPEC)
                .jsonPath()
                .getList("data.id", String)

        then:
        productIds.isEmpty()
    }
}
