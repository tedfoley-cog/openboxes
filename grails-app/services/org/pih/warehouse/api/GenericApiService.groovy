/**
 * Copyright (c) 2012 Partners In Health.  All rights reserved.
 * The use and distribution terms for this software are covered by the
 * Eclipse Public License 1.0 (http://opensource.org/licenses/eclipse-1.0.php)
 * which can be found in the file epl-v10.html at the root of this distribution.
 * By using this software in any fashion, you are agreeing to be bound by
 * the terms of this license.
 * You must not remove this notice, or any other, from this software.
 **/
package org.pih.warehouse.api

import grails.core.GrailsApplication
import grails.core.GrailsDomainClass
import grails.gorm.transactions.Transactional
import grails.validation.ValidationException
import grails.web.databinding.DataBindingUtils
import org.apache.http.auth.AuthenticationException
import org.grails.web.json.JSONArray
import org.grails.web.json.JSONObject
import org.hibernate.ObjectNotFoundException
import org.hibernate.SessionFactory
import org.hibernate.criterion.Criterion
import org.hibernate.criterion.Restrictions

@Transactional
class GenericApiService {

    /**
     * Authentication/authorization domains are never exposed through the generic API.
     */
    static final List<String> RESTRICTED_RESOURCES = ['User', 'Role', 'LocationRole']

    /**
     * Domains that can never be written through the generic API, even if listed in
     * openboxes.api.generic.writableResources: credentials and roles (Person rows
     * may be Users), translations, and stored dashboard expressions or SQL documents.
     */
    static final List<String> NON_WRITABLE_RESOURCES = RESTRICTED_RESOURCES + ['Person', 'Localization', 'Indicator', 'Document', 'DocumentType']

    SessionFactory sessionFactory
    GrailsApplication grailsApplication

    GrailsDomainClass getDomainClassByName(String className) {
        GrailsDomainClass grailsDomainClass = grailsApplication.domainClasses.find {
            it.clazz.simpleName == className
        }
        if (!grailsDomainClass) {
            throw new IllegalAccessException("Unable to locate domain ${className}")
        }
        return grailsDomainClass
    }

    Class getDomainClass(String resourceName) {
        def className = resourceName.capitalize()
        def domainClass = getDomainClassByName(className)
        if (!domainClass) {
            throw new IllegalAccessException("No domain class ${className} could be found")
        }
        if (domainClass.clazz.simpleName in RESTRICTED_RESOURCES) {
            throw new AuthenticationException("Resource ${resourceName} is not available through the generic API")
        }
        return domainClass.clazz
    }

    Class getWritableDomainClass(String resourceName) {
        Class domainClass = getDomainClass(resourceName)
        List<String> writableResources = grailsApplication.config.getProperty('openboxes.api.generic.writableResources', List, [])
        boolean allowed = writableResources.any { it.toString().capitalize() == domainClass.simpleName }
        if (!allowed || domainClass.simpleName in NON_WRITABLE_RESOURCES) {
            throw new AuthenticationException("Resource ${resourceName} cannot be modified through the generic API")
        }
        return domainClass
    }

    /**
     * Binds a JSON body onto a domain object. Associations may only be referenced by
     * id: a nested object with any other field would otherwise be bound onto the
     * associated record (e.g. {"requisition": {"id": "1", "name": "x"}} edits the requisition).
     */
    void bindJson(Object domainObject, JSONObject jsonObject) {
        jsonObject.each { key, value ->
            Collection items = value instanceof Collection ? value : [value]
            if (items.any { it instanceof Map && !(it.keySet() - ['id']).isEmpty() }) {
                throw new IllegalArgumentException("Association ${key} can only be referenced by id")
            }
        }
        DataBindingUtils.bindObjectToInstance(domainObject, jsonObject, null, ['id', 'version'], null)
    }

    List getList(String resourceName, Map params) {
        Class domainClass = getDomainClass(resourceName)
        List list = domainClass.list(params)
        return list
    }

    Object getObject(String resourceName, String id) {
        def domainClass = getDomainClass(resourceName)
        Object domainObject = domainClass.get(id)
        if (!domainObject) {
            throw new ObjectNotFoundException(id, domainClass.simpleName)
        }
        return domainObject
    }

    Object createObject(String resourceName, JSONObject jsonObject) {
        log.debug "Create object " + jsonObject.class + ": " + jsonObject
        def domainClass = getWritableDomainClass(resourceName)

        def domainObject
        if (jsonObject.id) {
            domainObject = getObject(resourceName, jsonObject.id)
        } else {
            domainObject = domainClass.newInstance()
        }
        bindJson(domainObject, jsonObject)
        if (domainObject.hasErrors() || !domainObject.save()) {
            throw new ValidationException("Cannot create product due to validation errors", domainObject.errors)
        }
        return domainObject
    }

    Object createObjects(String resourceName, JSONArray jsonArray) {
        log.debug "Create objects " + jsonArray.class + ": " + jsonArray
        def domainObjects = []
        jsonArray.each { JSONObject jsonObject ->
            domainObjects << createObject(resourceName, jsonObject)
        }
        return domainObjects
    }

    Object updateObject(String resourceName, String id, JSONObject jsonObject) {
        log.debug "Update " + jsonObject
        getWritableDomainClass(resourceName)
        def domainObject = getObject(resourceName, id)
        bindJson(domainObject, jsonObject)
        if (domainObject.hasErrors() || !domainObject.save()) {
            throw new ValidationException("Cannot create product due to validation errors", domainObject.errors)
        }
        return domainObject
    }

    boolean deleteObject(String resourceName, String id) {
        log.debug "Delete " + id
        getWritableDomainClass(resourceName)
        def domainObject = getObject(resourceName, id)
        return domainObject.delete()
    }

    def searchObjects(String resourceName, JSONObject jsonObject, Map params) {
        Class domainClass = getDomainClass(resourceName)
        def session = sessionFactory.currentSession
        def criteria = session.createCriteria(domainClass)
        jsonObject.searchAttributes.each { attr ->
            Criterion criterion = buildCriterion(attr.property, attr.operator, attr.value)
            criteria.add(criterion)
        }
        return criteria.list()
    }

    Criterion buildCriterion(String propertyName, String operator, String value) {
        if (!propertyName || !value) {
            throw new IllegalArgumentException("Property and value are required in order to perform searches")
        }

        // Default operator should be eq
        operator = operator ?: "eq"

        switch (operator) {

            case "eq":
                Restrictions.eq(propertyName, value)
                break
            case "like":
                Restrictions.like(propertyName, value)
                break
            case "ilike":
                Restrictions.ilike(propertyName, value)
                break
            default:
                throw new UnsupportedOperationException("Operator ${operator} is not supported at this time")
        }
    }
}
