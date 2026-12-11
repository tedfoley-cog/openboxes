/**
 * Copyright (c) 2012 Partners In Health.  All rights reserved.
 * The use and distribution terms for this software are covered by the
 * Eclipse Public License 1.0 (http://opensource.org/licenses/eclipse-1.0.php)
 * which can be found in the file epl-v10.html at the root of this distribution.
 * By using this software in any fashion, you are agreeing to be bound by
 * the terms of this license.
 * You must not remove this notice, or any other, from this software.
 **/
package org.pih.warehouse.importer

import grails.gorm.transactions.Transactional
import grails.validation.ValidationException
import grails.web.databinding.DataBindingUtils
import org.pih.warehouse.auth.AuthService
import org.pih.warehouse.core.Role
import org.pih.warehouse.core.User
import org.pih.warehouse.core.UserService
import org.springframework.validation.BeanPropertyBindingResult

@Transactional
class UserImportDataService implements ImportDataService {

    /**
     * The only user fields an import may set. Roles go through
     * UserService.checkCanAddOrRemoveRoles; password and activation are never imported.
     */
    static final List<String> IMPORTABLE_FIELDS = ['username', 'firstName', 'lastName', 'email']

    UserService userService

    @Override
    void validateData(ImportDataCommand command) {
        log.info "Validate data " + command.filename

        command.data.eachWithIndex { params, index ->

            if (!params.username) {
                throw new IllegalArgumentException("Row ${index + 1}: username is required")
            }

            User user = bindUser(params)

            log.info "User: ${user}"
            if (!user.validate()) {
                user.errors.each { BeanPropertyBindingResult error ->
                    command.errors.reject("${index + 1}: username = ${user.username} ${error.getFieldError()}")
                }
            }
            user.discard()

            // Implicitly validates the default roles
            Role[] defaultRoles = userService.extractDefaultRoles(params.defaultRoles)
        }
    }

    @Override
    void importData(ImportDataCommand command) {
        log.info "Import data " + command.filename

        User requestingUser = AuthService.currentUser
        command.data.eachWithIndex { params, index ->
            User existingUser = User.findByUsername(params.username)
            if (existingUser && !userService.canManageUser(requestingUser, existingUser)) {
                existingUser.errors.reject('user.errors.cannotModifyUser.message', [requestingUser?.username, existingUser.username] as Object[],
                        "User ${requestingUser?.username} does not have permission to modify user ${existingUser.username}")
                throw new ValidationException("Row ${index + 1}: cannot modify user ${existingUser.username}", existingUser.errors)
            }
            User user = bindUser(params)
            Role[] defaultRoles = userService.extractDefaultRoles(params.defaultRoles)
            log.info "user ${user.username} default role ${defaultRoles}"
            userService.checkCanAddOrRemoveRoles(requestingUser, user, user.roles, defaultRoles as List)

            // Clear existing roles
            user?.roles?.toArray().each { Role role ->
                user.removeFromRoles(role)
            }

            // Add default roles to user
            defaultRoles.each { Role defaultRole ->
                log.info "user ${user.username} default role ${defaultRole}"
                if (!user?.roles?.contains(defaultRole)) {
                    user.addToRoles(defaultRole)
                }
            }
            user.save(failOnError: true)
        }
    }

    User bindUser(Map params) {
        User user = User.findByUsername(params.username)
        if (!user) {
            user = new User()
            // Imported accounts start inactive and locked: '!' never appears in a
            // password hash, so no password matches until an administrator sets one.
            user.active = false
            user.password = "!" + UUID.randomUUID()
        }
        DataBindingUtils.bindObjectToInstance(user, params, IMPORTABLE_FIELDS, [], null)
        return user
    }
}
