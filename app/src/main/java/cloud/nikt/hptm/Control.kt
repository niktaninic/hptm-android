package cloud.nikt.hptm

import cloud.nikt.hptm.ride.Position
import cloud.nikt.hptm.ride.Ride
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** stan pozorowania wspólny dla ekranu i usługi (ten sam proces). */
object Control {
    data class State(
        val ride: Ride? = null,
        val running: Boolean = false,
        val paused: Boolean = false,
        val rate: Double = 1.0,
        val position: Position? = null,
        val error: String? = null,
        val finished: Boolean = false,
        /** połączenie z panelem (realtime) */
        val connected: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    // update() z kilku wątków naraz (usługa, odtwarzanie, realtime) - atomowo, inaczej da się zgubić np. pauzę
    internal fun update(f: (State) -> State) { _state.update(f) }
}
