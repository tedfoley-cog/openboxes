package org.pih.warehouse.product

import grails.testing.gorm.DataTest
import spock.lang.Ignore
import spock.lang.Shared
import spock.lang.Specification
import spock.lang.Unroll

import org.pih.warehouse.LocalizationUtil
import org.pih.warehouse.core.LocalizationService
import org.pih.warehouse.data.DataService
import org.pih.warehouse.product.Product
import org.pih.warehouse.product.ProductIdentifierService
import org.pih.warehouse.product.ProductService
import org.pih.warehouse.product.ProductType

@Unroll
class ProductServiceSpec extends Specification implements DataTest {

    @Shared
    ProductService service

    void setupSpec() {
        mockDomain Product
    }

    void setup() {
        service = new ProductService()
    }

    void 'getProducts returns the requested products'() {
        given:
        new Product(id: 1).save(validate: false)
        new Product(id: 2).save(validate: false)
        new Product(id: 3, active: false).save(validate: false)

        when:
        List<Product> products = service.getProducts(productIds as String[])

        then:
        products.size() == expectedNumProducts

        where:
        productIds      || expectedNumProducts
        null            || 0
        []              || 0
        ['2']           || 1
        ['3']           || 0
        ['1', '2', '3'] || 2
    }

    @Ignore('The executeQuery in ProductService.validateProductIdentifier cannot be stubbed easily. It should be moved to a static method in the Domain class.')
    void 'saveProduct can create a product'() {
        given:
        ProductType productType = new ProductType()
        String productCode = 'testcode'

        and: 'the following mocks'
        // Product.metaClass.static.executeQuery = {String query, List params -> return [0]}
        service.productIdentifierService = Stub(ProductIdentifierService) {
            generate(_ as Product) >> productCode
        }

        when:
        def returnedProduct = service.saveProduct(new Product(id: 1, productType: productType))

        then:
        returnedProduct != null
        // Verify other fields such as productCode
    }

    void 'searchProductDtos binds search terms instead of concatenating them into the SQL'() {
        given:
        String payload = "abc\\' OR 1=1 OR '"
        String[] terms = [payload, "aspirin"] as String[]

        and:
        GroovyMock(LocalizationUtil, global: true)
        LocalizationUtil.getLocalizationService() >> Stub(LocalizationService) {
            getCurrentLocale() >> Locale.ENGLISH
        }
        DataService dataServiceMock = Mock(DataService)
        service.dataService = dataServiceMock

        String executedQuery
        Map executedParams

        when:
        service.searchProductDtos(terms)

        then:
        1 * dataServiceMock.executeQuery(_ as String, _ as Map) >> { String query, Map queryParams ->
            executedQuery = query
            executedParams = queryParams
            return []
        }
        0 * dataServiceMock.executeQuery(_ as String)

        and:
        !executedQuery.contains(payload)
        !executedQuery.contains("'aspirin")
        executedQuery.contains('product.product_code = :exactTerm')
        executedQuery.contains('lower(product.name) like :termContains0')
        executedQuery.contains('lower(product.product_code) like :termPrefix1')
        executedParams.exactTerm == payload + " aspirin"
        executedParams.termPrefix0 == payload + "%"
        executedParams.termContains0 == "%" + payload + "%"
        executedParams.termPrefix1 == "aspirin%"
        executedParams.termContains1 == "%aspirin%"
        executedParams.locale == "en"
    }
}
