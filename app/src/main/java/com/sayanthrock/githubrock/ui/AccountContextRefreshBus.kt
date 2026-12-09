package com.sayanthrock.githubrock.ui

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Process-local event used to refresh the existing navigation state after an account/org switch. */
object AccountContextRefreshBus {
    private val _events = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val events = _events.asSharedFlow()

    fun requestRefresh() {
        _events.tryEmit(Unit)
    }

    private val _guestEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val guestEvents = _guestEvents.asSharedFlow()
    fun requestGuest() { _guestEvents.tryEmit(Unit) }

    private val _connectedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val connectedEvents = _connectedEvents.asSharedFlow()
    fun requestConnected() { _connectedEvents.tryEmit(Unit) }

    private val _gitLabLoginEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val gitLabLoginEvents = _gitLabLoginEvents.asSharedFlow()
    fun requestGitLabLogin() { _gitLabLoginEvents.tryEmit(Unit) }
}
