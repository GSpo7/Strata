package dev.cluvex.strata.core.api

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object ApiPermissionBroker {

    class Pending {
        val latch = CountDownLatch(1)
        @Volatile
        var allow: Boolean = false
        @Volatile
        var remember: Boolean = false
    }

    private val pending = ConcurrentHashMap<String, Pending>()

    fun create(id: String): Pending {
        val request = Pending()
        pending[id] = request
        return request
    }

    fun resolve(id: String, allow: Boolean, remember: Boolean) {
        val request = pending.remove(id) ?: return
        request.allow = allow
        request.remember = remember
        request.latch.countDown()
    }

    fun cancel(id: String) {
        resolve(id, allow = false, remember = false)
    }

    fun await(id: String, request: Pending, timeoutSeconds: Long): Pair<Boolean, Boolean> {
        val completed = request.latch.await(timeoutSeconds, TimeUnit.SECONDS)
        pending.remove(id)
        if (!completed) return false to false
        return request.allow to request.remember
    }
}
