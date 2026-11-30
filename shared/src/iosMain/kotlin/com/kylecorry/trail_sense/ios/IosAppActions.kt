package com.kylecorry.trail_sense.ios

import com.kylecorry.trail_sense.shared.navigation.Route
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

private val routes = Channel<Route>(Channel.CONFLATED)
internal val iosRoutes = routes.receiveAsFlow()

fun openBacktrack() {
    routes.trySend(Route.Paths)
}

internal fun openBeaconDetails(id: Long) {
    routes.trySend(Route.BeaconDetails(id))
}
