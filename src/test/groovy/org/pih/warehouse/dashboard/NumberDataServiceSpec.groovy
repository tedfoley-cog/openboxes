package org.pih.warehouse.dashboard

import grails.testing.services.ServiceUnitTest
import grails.web.servlet.mvc.GrailsParameterMap
import org.springframework.mock.web.MockHttpServletRequest
import spock.lang.Specification

import org.pih.warehouse.data.DataService

class NumberDataServiceSpec extends Specification implements ServiceUnitTest<NumberDataService> {

    private static final String PAYLOAD = "x') OR ('1'='1"

    void 'getOpenPurchaseOrdersCount binds supplier ids instead of concatenating them into the SQL'() {
        given:
        DataService dataServiceMock = Mock(DataService)
        service.dataService = dataServiceMock

        and:
        MockHttpServletRequest request = new MockHttpServletRequest()
        request.addParameter('value', ['supplier-1', PAYLOAD] as String[])
        GrailsParameterMap params = new GrailsParameterMap(request)

        String executedQuery
        Map executedParams

        when:
        NumberData numberData = service.getOpenPurchaseOrdersCount(params)

        then:
        1 * dataServiceMock.executeQuery(_ as String, _ as Map) >> { String query, Map queryParams ->
            executedQuery = query
            executedParams = queryParams
            return [[openPurchaseOrdersCount: 0]]
        }
        0 * dataServiceMock.executeQuery(_ as String)

        and:
        !executedQuery.contains(PAYLOAD)
        executedQuery.contains('o.origin_id in (:supplierId0,:supplierId1)')
        executedParams == [supplierId0: 'supplier-1', supplierId1: PAYLOAD]
        numberData.number == 0
    }
}
