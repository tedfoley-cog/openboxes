package org.pih.warehouse.api

import grails.testing.gorm.DataTest
import grails.testing.services.ServiceUnitTest
import org.apache.http.auth.AuthenticationException
import org.grails.web.json.JSONObject
import org.pih.warehouse.core.LocationRole
import org.pih.warehouse.core.LocationType
import org.pih.warehouse.core.LocationTypeCode
import org.pih.warehouse.core.Person
import org.pih.warehouse.core.Role
import org.pih.warehouse.core.User
import spock.lang.Specification

class GenericApiServiceSpec extends Specification implements ServiceUnitTest<GenericApiService>, DataTest {

    User existingUser

    void setupSpec() {
        mockDomains(LocationType, Person, User, Role, LocationRole)
    }

    void setup() {
        existingUser = new User(username: 'victim', firstName: 'Victim', lastName: 'User')
        existingUser.password = 'stored-hash'
        existingUser.save(validate: false, flush: true)
    }

    void "should create and update an allowlisted resource"() {
        when:
        LocationType created = service.createObject('locationType', new JSONObject([name: 'ZZ Type', locationTypeCode: 'INTERNAL']))
        service.updateObject('locationType', created.id, new JSONObject([description: 'renamed']))

        then:
        created.id
        created.locationTypeCode == LocationTypeCode.INTERNAL
        created.description == 'renamed'
    }

    void "should not allow creating a #resource through the generic API"() {
        when:
        service.createObject(resource, new JSONObject([username: 'attacker', firstName: 'A', lastName: 'B', name: 'X']))

        then:
        thrown(AuthenticationException)
        User.findByUsername('attacker') == null

        where:
        resource << ['user', 'role', 'locationRole', 'person']
    }

    void "should not allow updating a user directly or through the person resource"() {
        when:
        service.updateObject(resource, existingUser.id, new JSONObject([firstName: 'Hijacked', username: 'attacker']))

        then:
        thrown(AuthenticationException)
        existingUser.firstName == 'Victim'
        existingUser.username == 'victim'

        where:
        resource << ['user', 'person']
    }

    void "should not allow reading or deleting users"() {
        when:
        service.getObject('user', existingUser.id)

        then:
        thrown(AuthenticationException)

        when:
        service.deleteObject('user', existingUser.id)

        then:
        thrown(AuthenticationException)
        User.get(existingUser.id)
    }

    void "should reject nested objects that carry more than an id"() {
        given:
        LocationType locationType = service.createObject('locationType', new JSONObject([name: 'ZZ Type', locationTypeCode: 'INTERNAL']))

        when:
        service.updateObject('locationType', locationType.id, new JSONObject([
                description: 'renamed',
                createdBy  : [id: existingUser.id, password: 'attacker-secret'],
        ]))

        then:
        thrown(IllegalArgumentException)
        locationType.description == null
        existingUser.password == 'stored-hash'
    }
}
