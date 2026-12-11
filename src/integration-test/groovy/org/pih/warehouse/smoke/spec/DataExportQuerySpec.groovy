package org.pih.warehouse.smoke.spec

import spock.lang.Unroll

import org.pih.warehouse.data.DataExportQuery
import org.pih.warehouse.data.DataService
import org.pih.warehouse.smoke.spec.base.SmokeSpec

/**
 * Runs every predefined custom data export against the real schema.
 */
class DataExportQuerySpec extends SmokeSpec {

    DataService dataService

    @Unroll
    void "predefined data export #exportQuery.key runs against the schema"() {
        when:
        List rows = exportQuery.locationScoped ?
                dataService.executeQuery(exportQuery.query, [locationId: "unknown-location"]) :
                dataService.executeQuery(exportQuery.query)

        then:
        rows != null

        where:
        exportQuery << DataExportQuery.values()
    }
}
