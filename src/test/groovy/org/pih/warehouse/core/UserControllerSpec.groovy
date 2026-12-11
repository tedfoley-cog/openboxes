package org.pih.warehouse.core

import grails.testing.gorm.DataTest
import grails.testing.web.controllers.ControllerUnitTest
import org.pih.warehouse.PasswordCodec
import org.pih.warehouse.user.UserController
import spock.lang.Specification

class UserControllerSpec extends Specification implements ControllerUnitTest<UserController>, DataTest {
    def stubMessager = new Expando()

    Class[] getDomainClassesToMock() {
        [User]
    }

    void setup() {
        mockCodec(PasswordCodec)
        controller.userService = Spy(UserService)

        // several controller actions read session.user.id
        User currentUser = new User(username: "asd",
            firstName: "Asd",
            lastName: "Qwe")
        currentUser.updatePassword("test123", "test123")
        session.user = currentUser.save(flush: true)
    }

    void "test redirecting from index action"() {
        when:
        controller.index()

        then:
        response.redirectedUrl == '/user/list'
    }
    void "test redirect action"() {
        when:
        controller.redirect()

        then:
        response.redirectedUrl == '/user/edit'
    }

    void "test create user"() {
        when:
        controller.params.username = "Test"
        controller.params.password = "Password123"
        controller.create()

        then:
        view == '/common/react'
    }

    void "test saving an invalid user"() {
        when:
        request.method = "POST"
        controller.save()

        then:
        response.redirectedUrl == '/user/create'
        flash.message != null
    }

    void "test saving a valid user"() {
        when:
        stubMessager.message = { args -> return "success" }
        controller.metaClass.warehouse = stubMessager
        controller.params.username = "Test"
        controller.params.firstName = "John"
        controller.params.lastName = "Doe"
        controller.params.password = "Password123"
        controller.params.passwordConfirm = "Password123"
        request.method = "POST"
        controller.save()

        then:
        response.redirectedUrl.startsWith('/user/edit/')
        flash.message != null
        User.count() == 2
    }

    void "test saving a user binds only allowlisted fields and salts the password"() {
        when:
        stubMessager.message = { args -> return "success" }
        controller.metaClass.warehouse = stubMessager
        controller.params.username = "Salted"
        controller.params.firstName = "John"
        controller.params.lastName = "Doe"
        controller.params.password = "Password123"
        controller.params.passwordConfirm = "Password123"
        controller.params.active = "true"
        controller.params.lastLoginDate = "2020-01-01"
        request.method = "POST"
        controller.save()
        User saved = User.findByUsername("Salted")

        then:
        saved
        !saved.active
        saved.lastLoginDate == null
        saved.password.startsWith('pbkdf2_sha256$')
        PasswordCodec.matches("Password123", saved.password)
    }

    void "test list renders the React app shell"() {
        when:
        controller.list()

        then:
        view == '/common/react'
    }
}
