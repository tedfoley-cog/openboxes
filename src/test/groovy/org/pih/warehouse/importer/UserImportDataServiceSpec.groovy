package org.pih.warehouse.importer

import grails.testing.gorm.DataTest
import grails.testing.services.ServiceUnitTest
import grails.validation.ValidationException
import org.pih.warehouse.auth.AuthService
import org.pih.warehouse.core.Location
import org.pih.warehouse.core.LocationRole
import org.pih.warehouse.core.Role
import org.pih.warehouse.core.RoleType
import org.pih.warehouse.core.User
import org.pih.warehouse.core.UserService
import org.pih.warehouse.core.localization.MessageLocalizer
import spock.lang.Specification

class UserImportDataServiceSpec extends Specification implements ServiceUnitTest<UserImportDataService>, DataTest {

    // Legacy unsalted hash of the old static import password, "password"
    static final String STATIC_DEFAULT_PASSWORD_HASH = 'W6ph5Mm5Pz8GgiULbPgzG37mj9g='

    Role adminRole
    Role browserRole
    User admin
    User manager
    User superuser

    void setupSpec() {
        mockDomains(Location, LocationRole, Role, User)
    }

    void setup() {
        adminRole = new Role(roleType: RoleType.ROLE_ADMIN, name: 'Admin').save(validate: false)
        browserRole = new Role(roleType: RoleType.ROLE_BROWSER, name: 'Browser').save(validate: false)
        Role managerRole = new Role(roleType: RoleType.ROLE_MANAGER, name: 'Manager').save(validate: false)
        Role superuserRole = new Role(roleType: RoleType.ROLE_SUPERUSER, name: 'Superuser').save(validate: false)

        admin = createUser('admin', adminRole)
        manager = createUser('manager', managerRole)
        superuser = createUser('superuser', superuserRole)

        UserService userService = new UserService()
        userService.authService = Stub(AuthService) { getCurrentLocation() >> null }
        userService.messageLocalizer = Stub(MessageLocalizer) {
            localize(_ as String, _) >> { String code, Object[] args -> code }
            localize(_ as String) >> { String code -> code }
        }
        service.userService = userService
    }

    void cleanup() {
        new AuthService().setCurrentUser(null)
    }

    private static User createUser(String username, Role role) {
        User user = new User(username: username, firstName: username, lastName: 'User', email: "${username}@example.com")
        user.password = 'stored-hash'
        user.addToRoles(role)
        return user.save(validate: false, flush: true)
    }

    private void importAs(User requestingUser, Map row) {
        new AuthService().setCurrentUser(requestingUser)
        service.importData(new ImportDataCommand(data: [row]))
    }

    void "should not let a manager grant the admin role through an import"() {
        when:
        importAs(manager, [username: 'new.user', firstName: 'New', lastName: 'User', email: 'new@example.com', defaultRoles: 'ROLE_ADMIN'])

        then:
        thrown(ValidationException)
        !User.findByUsername('new.user')?.roles?.contains(adminRole)
    }

    void "should not let a manager modify an admin through an import"() {
        when:
        importAs(manager, [username: 'admin', firstName: 'Hijacked', lastName: 'User', email: 'attacker@example.com', defaultRoles: 'ROLE_ADMIN'])

        then:
        thrown(ValidationException)
        admin.email == 'admin@example.com'
    }

    void "should create imported users inactive, without the static default password, ignoring non-importable columns"() {
        when:
        importAs(manager, [username: 'new.user', firstName: 'New', lastName: 'User', email: 'new@example.com', defaultRoles: 'ROLE_BROWSER',
                           active: 'true', password: 'chosen-secret', lastLoginDate: new Date(0)])
        User imported = User.findByUsername('new.user')

        then:
        imported
        imported.roles == [browserRole] as Set
        !imported.active
        imported.password != STATIC_DEFAULT_PASSWORD_HASH
        imported.password != 'chosen-secret'
        imported.lastLoginDate == null
    }

    void "should let a superuser import an admin"() {
        when:
        importAs(superuser, [username: 'new.admin', firstName: 'New', lastName: 'Admin', email: 'new.admin@example.com', defaultRoles: 'ROLE_ADMIN'])

        then:
        User.findByUsername('new.admin').roles == [adminRole] as Set
    }
}
