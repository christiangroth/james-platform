package de.chrgroth.james.platform.domain.user

import de.chrgroth.james.platform.domain.port.out.dashboard.PersonalDashboardRepositoryPort
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.chrgroth.james.platform.domain.error.DomainError
import de.chrgroth.james.platform.domain.error.UserAdminError
import de.chrgroth.james.platform.domain.model.notification.NotificationContent
import de.chrgroth.james.platform.domain.model.notification.NotificationType
import de.chrgroth.james.platform.domain.model.user.User
import de.chrgroth.james.platform.domain.model.user.UserId
import de.chrgroth.james.platform.domain.model.user.UserRole
import de.chrgroth.james.platform.domain.model.user.Username
import de.chrgroth.james.platform.domain.notification.UserNotificationService
import de.chrgroth.james.platform.domain.outbox.DomainOutboxEvent
import de.chrgroth.james.platform.domain.port.`in`.user.AdminUserManagementPort
import de.chrgroth.james.platform.domain.port.out.app.AppDataRepositoryPort
import de.chrgroth.james.platform.domain.port.out.app.InstalledAppRepositoryPort
import de.chrgroth.james.platform.domain.port.out.infra.OutboxPort
import de.chrgroth.james.platform.domain.port.out.readmodel.AggregationRepositoryPort
import de.chrgroth.james.platform.domain.port.out.user.ApiTokenRepositoryPort
import de.chrgroth.james.platform.domain.port.out.user.UserRepositoryPort
import jakarta.enterprise.context.ApplicationScoped
import mu.KLogging
import java.time.Instant
import java.util.UUID

@ApplicationScoped
@Suppress("Unused")
class AdminUserManagementService(
  private val userRepository: UserRepositoryPort,
  private val installedAppRepository: InstalledAppRepositoryPort,
  private val appDataRepository: AppDataRepositoryPort,
  private val aggregationRepository: AggregationRepositoryPort,
  private val outbox: OutboxPort,
  private val apiTokenRepository: ApiTokenRepositoryPort,
  private val notifications: UserNotificationService,
  private val personalDashboards: PersonalDashboardRepositoryPort,
) : AdminUserManagementPort {

  override fun listUsers(): List<User> = userRepository.findAll()

  override fun createUser(username: String, password: String, callingUsername: String): Either<DomainError, User> {
    if (username.isBlank() || password.isBlank()) {
      logger.warn { "Create user failed: blank input from $callingUsername" }
      return UserAdminError.BLANK_INPUT.left()
    }
    if (userRepository.findByUsername(Username(username)) != null) {
      logger.warn { "Create user failed: username already exists: $username" }
      return UserAdminError.USERNAME_ALREADY_EXISTS.left()
    }
    val user = User(
      id = UserId(UUID.randomUUID().toString()),
      username = Username(username),
      passwordHash = LoginService.hashPassword(password),
      roles = setOf(UserRole.USER),
      createdAt = Instant.now(),
      active = true,
    )
    userRepository.save(user)
    logger.info { "User created: $username by $callingUsername" }
    return user.right()
  }

  override fun activateUser(username: String): Either<DomainError, User> {
    val user = userRepository.findByUsername(Username(username)) ?: run {
      logger.warn { "Activate user failed: user not found: $username" }
      return UserAdminError.USER_NOT_FOUND.left()
    }
    val updatedUser = user.copy(active = true)
    userRepository.save(updatedUser)
    logger.info { "User activated: $username" }
    return updatedUser.right()
  }

  override fun deactivateUser(username: String, callingUsername: String): Either<DomainError, User> {
    if (username == callingUsername) {
      logger.warn { "Deactivate user failed: cannot deactivate self: $username" }
      return UserAdminError.CANNOT_DEACTIVATE_SELF.left()
    }
    val user = userRepository.findByUsername(Username(username)) ?: run {
      logger.warn { "Deactivate user failed: user not found: $username" }
      return UserAdminError.USER_NOT_FOUND.left()
    }
    val updatedUser = user.copy(active = false)
    userRepository.save(updatedUser)
    logger.info { "User deactivated: $username by $callingUsername" }
    return updatedUser.right()
  }

  override fun setPassword(username: String, newPassword: String): Either<DomainError, User> {
    if (newPassword.isBlank()) {
      logger.warn { "Set password failed: blank input for $username" }
      return UserAdminError.BLANK_INPUT.left()
    }
    val user = userRepository.findByUsername(Username(username)) ?: run {
      logger.warn { "Set password failed: user not found: $username" }
      return UserAdminError.USER_NOT_FOUND.left()
    }
    val updatedUser = user.copy(passwordHash = LoginService.hashPassword(newPassword))
    userRepository.save(updatedUser)
    logger.info { "Password set for user: $username" }
    notifications.publish(user.id, NotificationContent(NotificationType.PASSWORD_CHANGED_BY_ADMIN, "/ui/profile"))
    return updatedUser.right()
  }

  override fun deleteUser(username: String, callingUsername: String): Either<DomainError, Unit> {
    if (username == callingUsername) {
      logger.warn { "Delete user failed: cannot delete self: $username" }
      return UserAdminError.CANNOT_DELETE_SELF.left()
    }
    val user = userRepository.findByUsername(Username(username)) ?: run {
      logger.warn { "Delete user failed: user not found: $username" }
      return UserAdminError.USER_NOT_FOUND.left()
    }
    outbox.enqueue(DomainOutboxEvent.DeleteUser(userId = user.id.value, username = user.username.value))
    logger.info { "Delete user enqueued: $username by $callingUsername" }
    return Unit.right()
  }

  override fun handle(event: DomainOutboxEvent.DeleteUser): Either<DomainError, Unit> {
    val user = userRepository.findById(UserId(event.userId)) ?: run {
      logger.info { "Delete user handler: user already gone, treating as already processed: ${event.username}" }
      return Unit.right()
    }
    installedAppRepository.findAllByUserId(user.id.value).forEach { installedApp ->
      appDataRepository.deleteAllByInstalledAppId(installedApp.id)
      aggregationRepository.deleteAllByInstalledAppId(installedApp.id)
      installedAppRepository.delete(installedApp.id)
    }
    apiTokenRepository.deleteAllByUserId(user.id)
    notifications.deleteAllOfUser(user.id)
    personalDashboards.deleteByUserId(event.username)
    userRepository.delete(user.id)
    logger.info { "User deleted: ${event.username}" }
    return Unit.right()
  }

  override fun setRoles(username: String, roles: Set<UserRole>, callingUsername: String): Either<DomainError, User> {
    if (roles.isEmpty()) {
      logger.warn { "Set roles failed: blank input for $username" }
      return UserAdminError.BLANK_INPUT.left()
    }
    if (username == callingUsername && !roles.contains(UserRole.ADMIN)) {
      logger.warn { "Set roles failed: cannot remove own admin role: $username" }
      return UserAdminError.CANNOT_REMOVE_OWN_ADMIN_ROLE.left()
    }
    val user = userRepository.findByUsername(Username(username)) ?: run {
      logger.warn { "Set roles failed: user not found: $username" }
      return UserAdminError.USER_NOT_FOUND.left()
    }
    if (roles.contains(UserRole.ADMIN) && !user.roles.contains(UserRole.ADMIN)) {
      val hasExistingAdmin = userRepository.findAll().any { it.roles.contains(UserRole.ADMIN) }
      if (hasExistingAdmin) {
        logger.warn { "Set roles failed: single admin violation for $username" }
        return UserAdminError.SINGLE_ADMIN_VIOLATION.left()
      }
    }
    val updatedUser = user.copy(roles = roles)
    userRepository.save(updatedUser)
    logger.info { "Roles set for user: $username to $roles by $callingUsername" }
    return updatedUser.right()
  }

  companion object : KLogging()
}
