package org.pih.warehouse.reporting

import grails.testing.gorm.DomainUnitTest
import spock.lang.Specification
import spock.lang.Unroll

class IndicatorSpec extends Specification implements DomainUnitTest<Indicator> {

    @Unroll
    void "expression '#expression' is rejected because it is not a predefined indicator key"() {
        when:
        Indicator indicator = new Indicator(name: "indicator", description: "description", expression: expression)

        then:
        !indicator.validate(['expression'])
        indicator.errors['expression']

        where:
        expression << [
                "Runtime.getRuntime().exec('id')",
                "import org.pih.warehouse.product.Product; return Product.list().size()",
                "productCount; System.exit(0)",
                "",
                null,
        ]
    }

    void "expression holding a predefined indicator key is accepted"() {
        when:
        Indicator indicator = new Indicator(name: "indicator", description: "description", expression: "productCount")

        then:
        indicator.validate(['expression'])
    }
}
