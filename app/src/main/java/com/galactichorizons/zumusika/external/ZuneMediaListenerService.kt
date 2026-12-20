package com.galactichorizons.zumusika.external

import android.service.notification.NotificationListenerService

/**
 * Component token required by Android's [android.media.session.MediaSessionManager.getActiveSessions].
 *
 * Privacy guarantee: this service intentionally overrides NO notification-reading callbacks
 * and never inspects, stores, or transmits personal notifications, messages, or OTPs.
 */
class ZuneMediaListenerService : NotificationListenerService()
