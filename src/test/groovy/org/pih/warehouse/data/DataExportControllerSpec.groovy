package org.pih.warehouse.data

import grails.testing.gorm.DataTest
import grails.testing.web.controllers.ControllerUnitTest
import spock.lang.Specification

import org.pih.warehouse.core.Document
import org.pih.warehouse.core.DocumentCode
import org.pih.warehouse.core.DocumentType

/**
 * Custom data exports must only ever run the predefined queries in
 * DataExportQuery, never SQL read from a stored document.
 */
class DataExportControllerSpec extends Specification implements ControllerUnitTest<DataExportController>, DataTest {

    DataService dataService = Mock(DataService)

    void setupSpec() {
        mockDomains(Document, DocumentType)
    }

    void setup() {
        controller.dataService = dataService
    }

    void "render does not execute the contents of a stored document as SQL"() {
        given:
        DocumentType dataExportType = new DocumentType(name: "Data Export", documentCode: DocumentCode.DATA_EXPORT)
                .save(failOnError: true, validate: false)
        Document document = new Document(
                name: "attacker-export",
                filename: "export.csv",
                fileContents: "SELECT username, password FROM `user`".bytes,
                contentType: "text/csv",
                documentType: dataExportType,
        ).save(failOnError: true, validate: false)
        controller.params.id = document.id
        controller.params.format = "csv"

        when:
        controller.render()

        then:
        0 * dataService.executeQuery(*_)
        0 * dataService.generateCsv(_)
        response.status == 404
    }

    void "render runs the predefined query selected by key"() {
        given:
        controller.params.id = "products"

        when:
        controller.render()

        then:
        1 * dataService.executeQuery(DataExportQuery.PRODUCTS.query) >> [[productCode: "AB12", name: "Ibuprofen"]]
        response.status == 200
        response.json[0].productCode == "AB12"
    }

    void "render binds the current location as a query parameter for location scoped exports"() {
        given:
        controller.params.id = "binLocations"
        controller.params.format = "csv"
        session.warehouse = [id: "loc-1"]

        when:
        controller.render()

        then:
        1 * dataService.executeQuery(DataExportQuery.BIN_LOCATIONS.query, [locationId: "loc-1"]) >> [[name: "A-01"]]
        1 * dataService.generateCsv([[name: "A-01"]]) >> "name\nA-01\n"
        response.status == 200
        response.contentType.startsWith("text/csv")
        response.header("Content-disposition") == "attachment; filename=\"binLocations.csv\""
    }

    void "render rejects location scoped exports without a current location"() {
        given:
        controller.params.id = "binLocations"

        when:
        controller.render()

        then:
        0 * dataService.executeQuery(*_)
        response.status == 400
    }

    void "predefined exports have unique keys and only read data"() {
        expect:
        DataExportQuery.values()*.key.unique().size() == DataExportQuery.values().size()
        DataExportQuery.values().every { it.query.trim().toUpperCase().startsWith("SELECT") && !it.query.contains(";") }
    }
}
