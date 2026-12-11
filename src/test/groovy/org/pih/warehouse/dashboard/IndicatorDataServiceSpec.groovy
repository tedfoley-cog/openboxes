package org.pih.warehouse.dashboard

import grails.testing.gorm.DataTest
import grails.testing.services.ServiceUnitTest
import grails.web.servlet.mvc.GrailsParameterMap
import org.springframework.mock.web.MockHttpServletRequest
import spock.lang.Specification

import org.pih.warehouse.core.Location
import org.pih.warehouse.data.DataService

class IndicatorDataServiceSpec extends Specification implements ServiceUnitTest<IndicatorDataService>, DataTest {

    private static final String PAYLOAD = "x' OR '1'='1"

    DataService dataServiceMock
    List<String> executedQueries = []
    List<Map> executedParams = []

    void setupSpec() {
        mockDomain Location
    }

    void setup() {
        dataServiceMock = Mock(DataService)
        service.dataService = dataServiceMock
    }

    private static GrailsParameterMap categoryFilterParams(List<String> values) {
        MockHttpServletRequest request = new MockHttpServletRequest()
        request.addParameter('listFiltersSelected', 'category')
        request.addParameter('value', values as String[])
        return new GrailsParameterMap(request)
    }

    private static Location location() {
        Location location = new Location()
        location.id = 'origin-1'
        return location
    }

    void 'getFillRate binds category filter values instead of concatenating them into the SQL'() {
        given:
        GrailsParameterMap params = categoryFilterParams(['cat-1', PAYLOAD])
        params.querySize = '1'

        when:
        service.getFillRate(location(), null, params)

        then:
        3 * dataServiceMock.executeQuery(_ as String, _ as Map) >> { String query, Map queryParams ->
            executedQueries << query
            executedParams << queryParams
            return []
        }
        0 * dataServiceMock.executeQuery(_ as String)

        and:
        executedQueries.every { !it.contains(PAYLOAD) && it.contains('c.id = :categoryId0') && it.contains('c.id = :categoryId1') }
        executedParams.every { it.categoryId0 == 'cat-1' && it.categoryId1 == PAYLOAD }
    }

    void 'getFillRateSnapshot binds category filter values instead of concatenating them into the SQL'() {
        given:
        GrailsParameterMap params = categoryFilterParams([PAYLOAD])

        when:
        service.getFillRateSnapshot(location(), params)

        then:
        12 * dataServiceMock.executeQuery(_ as String, _ as Map) >> { String query, Map queryParams ->
            executedQueries << query
            executedParams << queryParams
            return []
        }

        and:
        executedQueries.every { !it.contains(PAYLOAD) && it.contains('c.id = :categoryId0') }
        executedParams.every { it.categoryId0 == PAYLOAD }
    }
}
