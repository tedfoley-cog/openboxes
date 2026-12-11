package org.pih.warehouse.user

import grails.testing.gorm.DataTest
import grails.testing.web.controllers.ControllerUnitTest
import org.pih.warehouse.PasswordCodec
import org.pih.warehouse.core.Location
import org.pih.warehouse.core.LocationRole
import org.pih.warehouse.core.Role
import org.pih.warehouse.core.RoleType
import org.pih.warehouse.core.User
import org.pih.warehouse.core.UserService
import spock.lang.Specification

class AuthControllerSignupSpec extends Specification implements ControllerUnitTest<AuthController>, DataTest {

    void setupSpec() {
        mockDomains(Location, LocationRole, Role, User)
    }

    void setup() {
        controller.userService = Mock(UserService)
        Expando messages = new Expando()
        messages.message = { args -> 'message' }
        controller.metaClass.warehouse = messages
    }

    void "should only bind signup fields and hash the password with a salt"() {
        given:
        Role superuserRole = new Role(roleType: RoleType.ROLE_SUPERUSER, name: 'Superuser').save(validate: false)
        request.method = 'POST'
        params.firstName = 'New'
        params.lastName = 'User'
        params.email = 'new.user@example.com'
        params.password = 'signup-secret'
        params.passwordConfirm = 'signup-secret'
        params.roles = superuserRole.id
        params.lastLoginDate = '2020-01-01'

        when:
        controller.handleSignup()
        User user = User.findByUsername('new.user@example.com')

        then:
        user
        !user.roles
        !user.active
        user.lastLoginDate == null
        user.password.startsWith('pbkdf2_sha256$')
        PasswordCodec.matches('signup-secret', user.password)
    }

    void "should reject a signup whose password confirmation does not match"() {
        given:
        request.method = 'POST'
        params.firstName = 'New'
        params.lastName = 'User'
        params.email = 'new.user@example.com'
        params.password = 'signup-secret'
        params.passwordConfirm = 'different-secret'

        when:
        controller.handleSignup()

        then:
        User.findByUsername('new.user@example.com') == null
        response.redirectedUrl == '/auth/signup'
    }
}
