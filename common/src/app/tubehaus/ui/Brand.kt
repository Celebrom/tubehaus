package app.tubehaus.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * TubeHaus+ goes by Celevision. Its name is drawn: a C with a play triangle in its opening, then "elevision" as the
 * outlines of Lexend (SIL Open Font License). Units: capitals are 70 high, the dots of the i reach 9.2 above.
 */
internal const val BRAND = "Celevision"

internal object BrandMark {
    const val H = 70f
    const val C_W = 64.4f
    const val W = 496.11f
    const val TOP = 9.2f
    /** the whole name's height, from the dots to a hair under the line */
    const val FULL = H + TOP + 1f

    fun path(d: String): Path = PathParser().parsePathString(d).toPath()

    val c by lazy { path("M64.4 0 L16.8 0 A16.8 16.8 0 0 0 0 16.8 L0 53.2 A16.8 16.8 0 0 0 16.8 70 L64.4 70 L50.2 55.8 L16.8 55.8 A2.6 2.6 0 0 1 14.2 53.2 L14.2 16.8 A2.6 2.6 0 0 1 16.8 14.2 L50.2 14.2 Z M44.54 26.72 Q44.54 24.12 46.78 25.45 L60.64 33.67 Q62.88 35 60.64 36.33 L46.78 44.55 Q44.54 45.88 44.54 43.28 Z") }
    val letters by lazy { listOf(
        "M93.71 71Q85.11 71 78.66 67.5Q72.21 64 68.66 57.9Q65.11 51.8 65.11 43.9Q65.11 37.7 67.11 32.6Q69.11 27.5 72.71 23.75Q76.31 20 81.26 17.95Q86.21 15.9 92.01 15.9Q97.41 15.9 102.01 17.9Q106.61 19.9 109.96 23.45Q113.31 27 115.11 31.85Q116.91 36.7 116.71 42.3L116.61 46.7H74.11L71.81 38H104.91L103.31 39.8V37.6Q103.11 34.9 101.56 32.75Q100.01 30.6 97.61 29.35Q95.21 28.1 92.21 28.1Q87.81 28.1 84.76 29.8Q81.71 31.5 80.11 34.8Q78.51 38.1 78.51 42.8Q78.51 47.6 80.56 51.1Q82.61 54.6 86.36 56.55Q90.11 58.5 95.21 58.5Q98.71 58.5 101.61 57.4Q104.51 56.3 107.81 53.6L114.61 63.1Q111.71 65.7 108.21 67.45Q104.71 69.2 101.01 70.1Q97.31 71 93.71 71Z",
        "M127.31 70V-4H141.51V70Z",
        "M181.01 71Q172.41 71 165.96 67.5Q159.51 64 155.96 57.9Q152.41 51.8 152.41 43.9Q152.41 37.7 154.41 32.6Q156.41 27.5 160.01 23.75Q163.61 20 168.56 17.95Q173.51 15.9 179.31 15.9Q184.71 15.9 189.31 17.9Q193.91 19.9 197.26 23.45Q200.61 27 202.41 31.85Q204.21 36.7 204.01 42.3L203.91 46.7H161.41L159.11 38H192.21L190.61 39.8V37.6Q190.41 34.9 188.86 32.75Q187.31 30.6 184.91 29.35Q182.51 28.1 179.51 28.1Q175.11 28.1 172.06 29.8Q169.01 31.5 167.41 34.8Q165.81 38.1 165.81 42.8Q165.81 47.6 167.86 51.1Q169.91 54.6 173.66 56.55Q177.41 58.5 182.51 58.5Q186.01 58.5 188.91 57.4Q191.81 56.3 195.11 53.6L201.91 63.1Q199.01 65.7 195.51 67.45Q192.01 69.2 188.31 70.1Q184.61 71 181.01 71Z",
        "M231.11 70 208.91 17.1H224.51L238.61 56.6L235.31 57.2L250.11 17.1H265.31L242.01 70Z",
        "M275.21 70V17.1H289.41V70ZM282.21 6.3Q278.11 6.3 275.81 4.25Q273.51 2.2 273.51 -1.5Q273.51 -4.9 275.86 -7.05Q278.21 -9.2 282.21 -9.2Q286.31 -9.2 288.61 -7.15Q290.91 -5.1 290.91 -1.5Q290.91 1.9 288.56 4.1Q286.21 6.3 282.21 6.3Z",
        "M322.41 71Q315.01 71 309.26 68.55Q303.51 66.1 300.01 61.8L308.91 54.2Q311.91 57.5 315.71 58.95Q319.51 60.4 323.31 60.4Q324.81 60.4 326.06 60.05Q327.31 59.7 328.21 59.05Q329.11 58.4 329.56 57.45Q330.01 56.5 330.01 55.4Q330.01 53.2 328.21 52Q327.21 51.4 325.11 50.65Q323.01 49.9 319.71 49Q314.61 47.7 311.06 45.95Q307.51 44.2 305.41 42Q303.61 39.9 302.66 37.45Q301.71 35 301.71 32Q301.71 28.4 303.31 25.45Q304.91 22.5 307.76 20.4Q310.61 18.3 314.31 17.15Q318.01 16 322.11 16Q326.21 16 330.11 17Q334.01 18 337.36 19.85Q340.71 21.7 343.21 24.2L335.61 32.6Q333.81 30.9 331.56 29.5Q329.31 28.1 326.91 27.3Q324.51 26.5 322.61 26.5Q320.91 26.5 319.56 26.8Q318.21 27.1 317.31 27.75Q316.41 28.4 315.96 29.3Q315.51 30.2 315.51 31.3Q315.51 32.4 316.06 33.4Q316.61 34.4 317.61 35.1Q318.71 35.7 320.86 36.5Q323.01 37.3 326.71 38.3Q331.51 39.6 334.86 41.2Q338.21 42.8 340.21 44.9Q341.91 46.7 342.71 49Q343.51 51.3 343.51 54.1Q343.51 59 340.76 62.8Q338.01 66.6 333.21 68.8Q328.41 71 322.41 71Z",
        "M354.81 70V17.1H369.01V70ZM361.81 6.3Q357.71 6.3 355.41 4.25Q353.11 2.2 353.11 -1.5Q353.11 -4.9 355.46 -7.05Q357.81 -9.2 361.81 -9.2Q365.91 -9.2 368.21 -7.15Q370.51 -5.1 370.51 -1.5Q370.51 1.9 368.16 4.1Q365.81 6.3 361.81 6.3Z",
        "M408.81 71Q400.71 71 394.36 67.45Q388.01 63.9 384.36 57.7Q380.71 51.5 380.71 43.5Q380.71 35.5 384.36 29.3Q388.01 23.1 394.36 19.55Q400.71 16 408.81 16Q416.81 16 423.16 19.55Q429.51 23.1 433.11 29.3Q436.71 35.5 436.71 43.5Q436.71 51.5 433.11 57.7Q429.51 63.9 423.16 67.45Q416.81 71 408.81 71ZM408.81 58.6Q412.71 58.6 415.81 56.65Q418.91 54.7 420.66 51.25Q422.41 47.8 422.31 43.5Q422.41 39.1 420.66 35.65Q418.91 32.2 415.81 30.25Q412.71 28.3 408.81 28.3Q404.81 28.3 401.71 30.3Q398.61 32.3 396.81 35.7Q395.01 39.1 395.11 43.5Q395.01 47.8 396.81 51.25Q398.61 54.7 401.71 56.65Q404.81 58.6 408.81 58.6Z",
        "M447.51 70V17.1H461.11L461.51 27.9L458.71 29.1Q459.81 25.5 462.66 22.55Q465.51 19.6 469.51 17.8Q473.51 16 477.91 16Q483.91 16 487.96 18.4Q492.01 20.8 494.06 25.65Q496.11 30.5 496.11 37.6V70H481.91V38.7Q481.91 35.1 480.91 32.7Q479.91 30.3 477.86 29.2Q475.81 28.1 472.81 28.2Q470.41 28.2 468.36 28.95Q466.31 29.7 464.86 31.1Q463.41 32.5 462.56 34.3Q461.71 36.1 461.71 38.2V70H454.71Q452.41 70 450.61 70Q448.81 70 447.51 70Z",
    ).map(::path) }
}

/** the name's two colours: bright on a dark page, deeper on a light one so it stays readable */
@Composable
internal fun brandColors(): List<Color> =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) listOf(Color(0xFF3DF0D0), Color(0xFF1FA6E8)) else listOf(Color(0xFF0C9C88), Color(0xFF1767CC))

/** draws in the name's own units: 0,0 is the C's top left corner */
internal fun DrawScope.inBrand(scale: Float, x: Float = 0f, y: Float = 0f, block: DrawScope.() -> Unit) =
    withTransform({ translate(x, y); scale(scale, scale, pivot = Offset.Zero) }, block)

internal fun wordBrush(colors: List<Color>) = Brush.linearGradient(colors, Offset.Zero, Offset(BrandMark.W, BrandMark.H / 2))

/** the whole name; the modifier gives its height and width (BrandMark.W : BrandMark.FULL) */
@Composable
internal fun BrandWord(modifier: Modifier = Modifier) {
    val colors = brandColors()
    val brush = remember(colors) { wordBrush(colors) }
    Canvas(modifier.semantics { contentDescription = BRAND }) {
        val s = minOf(size.width / BrandMark.W, size.height / BrandMark.FULL)
        inBrand(s, y = BrandMark.TOP * s) {
            drawPath(BrandMark.c, brush)
            BrandMark.letters.forEach { drawPath(it, brush) }
        }
    }
}

// what is said of the project itself (who makes it, its designs, its Discord) keeps the name TubeHaus
private val OWN_NAME = Regex("TubeHaus 1\\.5|GitHub|Ko-fi|Support TubeHaus|Discord")

/** [shown], the translation of [key], with this app's name in it */
internal fun branded(key: String, shown: String): String =
    if (("TubeHaus" !in shown && "튜브하우스" !in shown) || OWN_NAME.containsMatchIn(key)) shown
    else shown.replace("TubeHaus+", BRAND).replace("TubeHaus", BRAND).replace("튜브하우스", BRAND)
