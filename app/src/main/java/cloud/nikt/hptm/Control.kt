package cloud.nikt.hptm

import cloud.nikt.hptm.ride.Position
import cloud.nikt.hptm.ride.Ride
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** mock state shared by the screen and the service (same process). */
object Control {
    data class State(
        val ride: Ride? = null,
        val running: Boolean = false,
        val paused: Boolean = false,
        val rate: Double = 1.0,
        val position: Position? = null,
        val error: String? = null,
        val finished: Boolean = false,
        /** connected to the panel (realtime) */
        val connected: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    // update() from several threads at once (service, playback, realtime) - atomic, otherwise e.g. a pause can get lost
    internal fun update(f: (State) -> State) { _state.update(f) }
}
