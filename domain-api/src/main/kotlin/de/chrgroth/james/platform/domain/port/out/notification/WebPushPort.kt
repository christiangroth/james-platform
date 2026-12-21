package de.chrgroth.james.platform.domain.port.out.notification

import de.chrgroth.james.platform.domain.model.notification.PushDeliveryResult
import de.chrgroth.james.platform.domain.model.notification.PushMessage
import de.chrgroth.james.platform.domain.model.notification.PushSubscription
import de.chrgroth.james.platform.domain.model.notification.VapidKeys

interface WebPushPort {
  fun generateVapidKeys(): VapidKeys
  fun send(subscription: PushSubscription, message: PushMessage, keys: VapidKeys): PushDeliveryResult
}
