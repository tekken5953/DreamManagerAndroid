package app.yourdreamandroid.domain.session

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
    Fail,
}
