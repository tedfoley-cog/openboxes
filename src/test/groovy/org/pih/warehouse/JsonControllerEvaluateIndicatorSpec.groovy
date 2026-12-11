package org.pih.warehouse

import grails.testing.gorm.DataTest
import grails.testing.web.controllers.ControllerUnitTest
import spock.lang.Specification

import org.pih.warehouse.product.Product
import org.pih.warehouse.reporting.Indicator

class JsonControllerEvaluateIndicatorSpec extends Specification implements ControllerUnitTest<JsonController>, DataTest {

    static final String MARKER_PROPERTY = "openboxes.test.indicatorExpressionExecuted"

    void setupSpec() {
        mockDomains(Indicator, Product)
    }

    void setup() {
        // Stand-in for the grails-web-console consoleService: a controller that still
        // has a consoleService property gets it autowired and will execute the script.
        defineBeans {
            consoleService(GroovyShellConsoleService)
        }
        System.clearProperty(MARKER_PROPERTY)
    }

    void cleanup() {
        System.clearProperty(MARKER_PROPERTY)
    }

    void "evaluateIndicator does not execute Groovy stored in Indicator.expression"() {
        given:
        Indicator indicator = new Indicator(
                name: "malicious",
                description: "planted before expressions were validated",
                expression: "System.setProperty('${MARKER_PROPERTY}', 'yes'); 'executed'"
        ).save(validate: false, flush: true, failOnError: true)
        params.id = indicator.id

        when:
        controller.evaluateIndicator()

        then:
        System.getProperty(MARKER_PROPERTY) == null
        response.text == "error"
    }

    void "evaluateIndicator computes a predefined indicator by key"() {
        given:
        2.times { new Product(name: "product ${it}").save(validate: false, flush: true) }
        Indicator indicator = new Indicator(name: "products", description: "number of products", expression: "productCount")
                .save(flush: true, failOnError: true)
        params.id = indicator.id

        when:
        controller.evaluateIndicator()

        then:
        response.text == "2"
    }

    void "evaluateIndicator renders an error for an unknown indicator"() {
        given:
        params.id = "does-not-exist"

        when:
        controller.evaluateIndicator()

        then:
        response.text == "error"
    }
}

class GroovyShellConsoleService {
    Map eval(String code, boolean autoImportDomains, def request) {
        [result: new GroovyShell().evaluate(code)]
    }
}
