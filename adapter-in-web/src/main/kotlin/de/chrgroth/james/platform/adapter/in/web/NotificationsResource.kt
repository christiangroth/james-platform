package de.chrgroth.james.platform.adapter.`in`.web

import de.chrgroth.james.platform.adapter.`in`.web.i18n.NotificationMessages
import de.chrgroth.james.platform.domain.error.DomainError
import de.chrgroth.james.platform.domain.error.NotificationError
import de.chrgroth.james.platform.domain.model.notification.NotificationType
import de.chrgroth.james.platform.domain.model.notification.UserNotification
import de.chrgroth.james.platform.domain.model.notification.UserNotificationId
import de.chrgroth.james.platform.domain.model.user.Username
import de.chrgroth.james.platform.domain.port.`in`.notification.PushSettingsPort
import de.chrgroth.james.platform.domain.port.`in`.notification.UserNotificationPort
import de.chrgroth.james.platform.domain.port.out.notification.NotificationTextPort
import arrow.core.Either
import io.quarkus.qute.TemplateInstance
import io.quarkus.security.Authenticated
import io.quarkus.security.identity.SecurityIdentity
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import jakarta.ws.rs.Consumes
import jakarta.ws.rs.GET
import jakarta.ws.rs.POST
import jakarta.ws.rs.PUT
import jakarta.ws.rs.Path
import jakarta.ws.rs.PathParam
import jakarta.ws.rs.Produces
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import java.net.URI
import java.time.Instant

/** Notification inbox and push settings of the logged-in user. Mutating AJAX calls send the `X-CSRF-Token` header if the layout provides a `csrf-token` meta tag. */
@Path("/ui/notifications")
@ApplicationScoped
@Authenticated
@Suppress("Unused", "TooManyFunctions")
class NotificationsResource {

  @Inject
  private lateinit var navLabels: NavLabels

  @Inject
  private lateinit var securityIdentity: SecurityIdentity

  @Inject
  private lateinit var notifications: UserNotificationPort

  @Inject
  private lateinit var pushSettings: PushSettingsPort

  @Inject
  private lateinit var messages: NotificationMessages

  @Inject
  private lateinit var texts: NotificationTextPort

  @Inject
  private lateinit var templateGlobals: AppTemplateGlobals

  @GET
  @Produces(MediaType.TEXT_HTML)
  fun page(): TemplateInstance {
    val username = currentUser()
    val settings = pushSettings.getSettings(username)
    val language = templateGlobals.currentLanguage().code
    val rows = notifications.listRecent(username).map { it.toRow(language) }
    val types = NotificationType.entries.filter { it.configurable }.map { PushTypeRow(it.name, typeLabel(it), settings.isPushEnabled(it)) }
    val devices = pushSettings.listSubscriptions(username).sortedBy { it.createdAt }.map { PushDeviceRow(it.endpoint, it.deviceLabel, it.language, it.createdAt) }
    return UiTemplates.notifications(rows, types, devices).data("nav", UserNav.toMore(navLabels.ui().uiNavMore()))
  }

  @GET
  @Path("/unread-count")
  @Produces(MediaType.APPLICATION_JSON)
  fun unreadCount(): Response = Response.ok(mapOf("count" to notifications.countUnread(currentUser()))).build()

  /** Target of a tapped notification (inbox row or push): marks it as read and redirects to its link. */
  @GET
  @Path("/{id}/open")
  fun open(@PathParam("id") id: String): Response {
    val username = currentUser()
    val notification = notifications.listRecent(username).firstOrNull { it.id.value == id }
    if (notification != null && !notification.read) notifications.markRead(username, notification.id)
    val target = notification?.link?.takeIf { it.startsWith("/") && !it.startsWith("//") } ?: NOTIFICATIONS_PATH
    return Response.seeOther(URI.create(target)).build()
  }

  @POST
  @Path("/{id}/read")
  @Produces(MediaType.APPLICATION_JSON)
  fun markRead(@PathParam("id") id: String): Response = notifications.markRead(currentUser(), UserNotificationId(id)).toResponse()

  @POST
  @Path("/read-all")
  @Produces(MediaType.APPLICATION_JSON)
  fun markAllRead(): Response {
    notifications.markAllRead(currentUser())
    return ok()
  }

  @GET
  @Path("/push/public-key")
  @Produces(MediaType.APPLICATION_JSON)
  fun publicKey(): Response = pushSettings.getPublicKey().fold(ifLeft = { errorResponse(it) }, ifRight = { Response.ok(mapOf("publicKey" to it)).build() })

  @POST
  @Path("/push/subscriptions")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  fun subscribe(request: SubscribeRequest): Response =
    pushSettings.subscribe(currentUser(), request.endpoint, request.p256dh, request.auth, request.deviceLabel, templateGlobals.currentLanguage().code).toResponse()

  @POST
  @Path("/push/subscriptions/remove")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  fun unsubscribe(request: UnsubscribeRequest): Response {
    pushSettings.unsubscribe(currentUser(), request.endpoint)
    return ok()
  }

  @PUT
  @Path("/push/types/{type}")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  fun setPushEnabled(@PathParam("type") type: String, request: SetPushEnabledRequest): Response {
    val notificationType = NotificationType.entries.firstOrNull { it.name == type } ?: return errorResponse(NotificationError.NOT_CONFIGURABLE)
    return pushSettings.setPushEnabled(currentUser(), notificationType, request.enabled).toResponse()
  }

  @POST
  @Path("/push/test")
  @Produces(MediaType.APPLICATION_JSON)
  fun sendTest(): Response = pushSettings.sendTest(currentUser()).fold(
    ifLeft = { errorResponse(it) },
    ifRight = { result ->
      val message = if (result.devices == 0) messages.notificationPushTestNoDevices() else messages.notificationPushTestResult(result.delivered, result.devices)
      Response.ok(mapOf("status" to "ok", "devices" to result.devices, "delivered" to result.delivered, "message" to message)).build()
    },
  )

  private fun currentUser() = Username(securityIdentity.principal.name)

  private fun typeLabel(type: NotificationType): String = when (type) {
    NotificationType.PASSWORD_CHANGED_BY_ADMIN -> messages.notificationTypePasswordChangedByAdmin()
    NotificationType.IMPORT_FAILED -> messages.notificationTypeImportFailed()
    NotificationType.IMPORT_COMPLETED -> messages.notificationTypeImportCompleted()
    NotificationType.TEST -> messages.notificationTypeTest()
  }

  private fun icon(type: NotificationType): String = when (type) {
    NotificationType.PASSWORD_CHANGED_BY_ADMIN -> "bi-key"
    NotificationType.IMPORT_FAILED -> "bi-exclamation-triangle"
    NotificationType.IMPORT_COMPLETED -> "bi-cloud-download"
    NotificationType.TEST -> "bi-bell"
  }

  private fun UserNotification.toRow(language: String): NotificationRow {
    val text = texts.render(type, params, language)
    return NotificationRow(id.value, text.title, text.body, icon(type), createdAt, read)
  }

  private fun Either<DomainError, Unit>.toResponse(): Response = fold(ifLeft = { errorResponse(it) }, ifRight = { ok() })

  private fun ok(): Response = Response.ok(mapOf("status" to "ok")).build()

  private fun errorResponse(error: DomainError): Response = when (error) {
    NotificationError.NOTIFICATION_NOT_FOUND -> status(Response.Status.NOT_FOUND, messages.notificationNotFoundError())
    NotificationError.USER_NOT_FOUND -> status(Response.Status.NOT_FOUND, messages.notificationUserNotFoundError())
    NotificationError.INVALID_SUBSCRIPTION -> status(Response.Status.BAD_REQUEST, messages.notificationPushInvalidSubscriptionError())
    NotificationError.NOT_CONFIGURABLE -> status(Response.Status.BAD_REQUEST, messages.notificationPushNotConfigurableError())
    NotificationError.VAPID_KEYS_UNAVAILABLE -> status(Response.Status.INTERNAL_SERVER_ERROR, messages.notificationPushKeysUnavailableError())
    else -> status(Response.Status.INTERNAL_SERVER_ERROR, error.code)
  }

  private fun status(status: Response.Status, message: String): Response = Response.status(status).entity(mapOf("error" to message)).build()

  data class SubscribeRequest(val endpoint: String = "", val p256dh: String = "", val auth: String = "", val deviceLabel: String = "")
  data class UnsubscribeRequest(val endpoint: String = "")
  data class SetPushEnabledRequest(val enabled: Boolean = false)

  data class NotificationRow(val id: String, val title: String, val body: String, val icon: String, val createdAt: Instant, val read: Boolean)
  data class PushTypeRow(val name: String, val label: String, val enabled: Boolean)
  data class PushDeviceRow(val endpoint: String, val label: String, val language: String, val createdAt: Instant)

  companion object {
    private const val NOTIFICATIONS_PATH = "/ui/notifications"
  }
}
