package app.sleepmanager.domain.session

internal enum class PlaybackStatus { ACTIVE, INACTIVE, UNAVAILABLE }

enum class SessionState {
    Ready,
    Recording,
    Paused,
    Stopping,
    Completed,
    Error;

    val canStart: Boolean
        get() = this == Ready || this == Completed || this == Error
}

enum class SessionEvent {
    Start,
    Pause,
    Resume,
    Stop,
    Complete,
    DismissResult,
    Fail,
}
