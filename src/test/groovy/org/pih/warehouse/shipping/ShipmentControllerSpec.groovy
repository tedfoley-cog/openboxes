package org.pih.warehouse.shipping

import grails.testing.gorm.DataTest
import grails.testing.web.controllers.ControllerUnitTest
import spock.lang.Specification

import org.pih.warehouse.data.DataService

class ShipmentControllerSpec extends Specification implements ControllerUnitTest<ShipmentController>, DataTest {

    private static final String PAYLOAD = "1 UNION SELECT username, password, 1, 1, 1, 1, 1, 1, 1, 1 FROM user"

    void setupSpec() {
        mockDomain Shipment
    }

    void cleanup() {
        GroovySystem.metaClassRegistry.removeMetaClass(Shipment)
    }

    void 'downloadPackingList binds the shipment id instead of concatenating it into the SQL'() {
        given:
        Shipment.metaClass.static.get = { Serializable id -> new Shipment() }
        DataService dataServiceMock = Mock(DataService)
        controller.dataService = dataServiceMock
        params.id = PAYLOAD

        String executedQuery
        Map executedParams

        when:
        controller.downloadPackingList()

        then:
        1 * dataServiceMock.executeQuery(_ as String, _ as Map) >> { String query, Map queryParams ->
            executedQuery = query
            executedParams = queryParams
            return [['Box 1', 1, 2, 3, 'cm', 4, 'kg', 5, 'Product A', 'SN-1']]
        }
        0 * dataServiceMock.executeQuery(_ as String)

        and:
        !executedQuery.contains(PAYLOAD)
        executedQuery.contains('and shipment.id = :shipmentId')
        executedParams == [shipmentId: PAYLOAD]

        and:
        response.contentType.startsWith('text/csv')
        response.text.contains('Box 1')
        response.text.contains('Product A')
    }
}
