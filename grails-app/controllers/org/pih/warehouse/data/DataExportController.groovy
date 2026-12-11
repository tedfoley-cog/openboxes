/**
* Copyright (c) 2012 Partners In Health.  All rights reserved.
* The use and distribution terms for this software are covered by the
* Eclipse Public License 1.0 (http://opensource.org/licenses/eclipse-1.0.php)
* which can be found in the file epl-v10.html at the root of this distribution.
* By using this software in any fashion, you are agreeing to be bound by
* the terms of this license.
* You must not remove this notice, or any other, from this software.
**/
package org.pih.warehouse.data

import grails.converters.JSON
import org.springframework.http.HttpStatus

class DataExportController {

    def dataService
    def index() {
        render(view: "/common/react")
    }

    def render() {
        DataExportQuery exportQuery = DataExportQuery.findByKey(params.id)
        if (!exportQuery) {
            response.status = HttpStatus.NOT_FOUND.value()
            render([errorCode: HttpStatus.NOT_FOUND.value(), errorMessage: "Unknown data export ${params.id}"] as JSON)
            return
        }
        String locationId = session.warehouse?.id
        if (exportQuery.locationScoped && !locationId) {
            response.status = HttpStatus.BAD_REQUEST.value()
            render([errorCode: HttpStatus.BAD_REQUEST.value(), errorMessage: "A current location is required for data export ${exportQuery.key}"] as JSON)
            return
        }
        List data = exportQuery.locationScoped ?
                dataService.executeQuery(exportQuery.query, [locationId: locationId]) :
                dataService.executeQuery(exportQuery.query)
        if (params.format == "csv") {
            String csv = dataService.generateCsv(data)
            response.setHeader("Content-disposition", "attachment; filename=\"${exportQuery.key}.csv\"")
            render(contentType: "text/csv", text: csv.toString(), encoding: "UTF-8")
            return
        }
        render data as JSON
    }

}
