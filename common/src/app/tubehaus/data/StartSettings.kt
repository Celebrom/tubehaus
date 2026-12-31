package app.tubehaus.data

/**
 * TubeHaus+: what a new install, or a new person on this device, starts with. Not the defaults of [Settings] itself:
 * a saved file leaves out what is at its default, so changing those would change the settings people already have.
 */
fun startSettings(lang: String = "", region: String = "", dark: Int = 0) = Settings(
    lang = lang, region = region, dark = dark,
    corners = 0,
    compactList = true,
    hideMusicTab = true,
    autoplay = false,
    swipeGestures = false,
    nearby = true,
    aiSlop = true,
    serverPlayback = false,
)
