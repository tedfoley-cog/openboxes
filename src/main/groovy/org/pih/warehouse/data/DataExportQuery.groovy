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

/**
 * The fixed set of custom data exports. Exports are selected by key and only
 * ever run the SQL defined here; any value they need (e.g. the current
 * location) is bound as a named parameter, never concatenated.
 */
enum DataExportQuery {

    PRODUCTS("products", "Products", false, """
        SELECT product.product_code AS productCode, product.name AS name, category.name AS category,
               product.unit_of_measure AS unitOfMeasure, product.active AS active
        FROM product
        LEFT JOIN category ON category.id = product.category_id
        ORDER BY product.product_code
    """),
    LOTS("lots", "Lots and expiration dates", false, """
        SELECT product.product_code AS productCode, product.name AS productName,
               inventory_item.lot_number AS lotNumber, inventory_item.expiration_date AS expirationDate
        FROM inventory_item
        JOIN product ON product.id = inventory_item.product_id
        ORDER BY product.product_code, inventory_item.lot_number
    """),
    BIN_LOCATIONS("binLocations", "Bin locations (current location)", true, """
        SELECT location.name AS name, location.location_number AS locationNumber, location.active AS active
        FROM location
        WHERE location.parent_location_id = :locationId
        ORDER BY location.name
    """)

    final String key
    final String label
    final boolean locationScoped
    final String query

    DataExportQuery(String key, String label, boolean locationScoped, String query) {
        this.key = key
        this.label = label
        this.locationScoped = locationScoped
        this.query = query
    }

    static DataExportQuery findByKey(String key) {
        return values().find { it.key == key }
    }
}
