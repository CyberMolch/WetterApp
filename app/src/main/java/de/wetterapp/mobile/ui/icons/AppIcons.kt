package de.wetterapp.mobile.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Eigene Linien-Icons (24×24, 1,8 px Strich) im Stil der Vorlage.
 * Werden über Icon(tint = …) eingefärbt.
 */
object AppIcons {
    private fun icon(name: String, stroke: List<String>, fill: List<String> = emptyList(), width: Float = 1.8f): ImageVector {
        val b = ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        stroke.forEach {
            b.addPath(
                pathData = addPathNodes(it),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        fill.forEach { b.addPath(pathData = addPathNodes(it), fill = SolidColor(Color.White)) }
        return b.build()
    }

    val Pin = icon(
        "pin", emptyList(),
        fill = listOf("M12,2C7.9,2 4.6,5.2 4.6,9.3c0,5.3 6.1,11.6 6.6,12.1a1.1,1.1 0,0 0,1.6 0c0.5,-0.5 6.6,-6.8 6.6,-12.1C19.4,5.2 16.1,2 12,2zM12,12.2a2.9,2.9 0,1 1,0 -5.8a2.9,2.9 0,0 1,0 5.8z"),
    )
    val ChevronDown = icon("chevronDown", listOf("M6,9l6,6l6,-6"), width = 2f)
    val ChevronRight = icon("chevronRight", listOf("M9,6l6,6l-6,6"), width = 2f)
    val ChevronUp = icon("chevronUp", listOf("M6,15l6,-6l6,6"), width = 2f)
    val ArrowRight = icon("arrowRight", listOf("M5,12h14", "M13,6l6,6l-6,6"))
    val ArrowBack = icon("arrowBack", listOf("M19,12H5", "M11,6l-6,6l6,6"), width = 2f)
    val TriangleDown = icon("triDown", emptyList(), fill = listOf("M6,9h12l-6,7z"))
    val Search = icon("search", listOf("M10.8,10.8m-6.8,0a6.8,6.8 0,1 0,13.6 0a6.8,6.8 0,1 0,-13.6 0", "M15.8,15.8L21,21"), width = 2f)
    val Bell = icon(
        "bell",
        listOf("M6,16V11a6,6 0,0 1,12 0v5l1.6,2H4.4z", "M10,20.5a2,2 0,0 0,4 0"),
    )
    val Clock = icon("clock", listOf("M12,12m-9,0a9,9 0,1 0,18 0a9,9 0,1 0,-18 0", "M12,7v5l3.2,2"))
    val Calendar = icon(
        "calendar",
        listOf("M4,5.5h16v15H4z", "M4,9.5h16", "M8,3v4", "M16,3v4"),
        fill = listOf("M7,12h2v2H7z", "M11,12h2v2h-2z", "M15,12h2v2h-2z", "M7,16h2v2H7z", "M11,16h2v2h-2z", "M15,16h2v2h-2z"),
        width = 1.6f,
    )
    val Broadcast = icon(
        "broadcast",
        listOf("M8.2,8.2a5.4,5.4 0,0 0,0 7.6", "M15.8,8.2a5.4,5.4 0,0 1,0 7.6", "M5.4,5.4a9.4,9.4 0,0 0,0 13.2", "M18.6,5.4a9.4,9.4 0,0 1,0 13.2"),
        fill = listOf("M12,12m-1.8,0a1.8,1.8 0,1 0,3.6 0a1.8,1.8 0,1 0,-3.6 0"),
    )
    val Snowflake = icon(
        "snowflake",
        listOf(
            "M12,2.5v19", "M3.8,7.25l16.4,9.5", "M3.8,16.75l16.4,-9.5",
            "M9.6,4.2L12,6.4l2.4,-2.2", "M9.6,19.8L12,17.6l2.4,2.2",
            "M4.4,10.4l3.1,0.9l-0.8,-3.1", "M19.6,13.6l-3.1,-0.9l0.8,3.1",
            "M4.4,13.6l3.1,-0.9l-0.8,3.1", "M19.6,10.4l-3.1,0.9l0.8,-3.1",
        ),
        width = 1.6f,
    )
    val Tulip = icon(
        "tulip",
        listOf("M12,13v8.5", "M12,21c-3,0 -5.5,-2 -6,-5c2.8,0 5,1.6 6,4", "M12,21c3,0 5.5,-2 6,-5c-2.8,0 -5,1.6 -6,4"),
        fill = listOf("M12,13.2c-3.2,0 -5.2,-2.4 -5.2,-5.6V3.2l2.6,2.3L12,2.4l2.6,3.1l2.6,-2.3v4.4C17.2,10.8 15.2,13.2 12,13.2z"),
    )
    val Radar = icon(
        "radar",
        listOf(
            "M12,12m-9,0a9,9 0,1 0,18 0a9,9 0,1 0,-18 0", "M12,12m-5,0a5,5 0,1 0,10 0a5,5 0,1 0,-10 0",
            "M12,12L18.4,5.6",
        ),
        fill = listOf("M12,12m-1.5,0a1.5,1.5 0,1 0,3 0a1.5,1.5 0,1 0,-3 0"),
    )
    val Menu = icon("menu", listOf("M4,7h16", "M4,12h16", "M4,17h16"), width = 2f)
    val Wind = icon(
        "wind",
        listOf("M3,8.5h10.5a2.5,2.5 0,1 0,-2.5 -2.5", "M3,12.5h15a3,3 0,1 1,-3 3", "M3,16.5h7"),
    )
    val Drop = icon("drop", emptyList(), fill = listOf("M12,2.8C12,2.8 5.5,10.2 5.5,14.6a6.5,6.5 0,0 0,13 0C18.5,10.2 12,2.8 12,2.8z"))
    val Leaf = icon(
        "leaf", listOf("M5,19c3,-5 7,-8 12,-10"),
        fill = listOf("M20.5,3.5c0,0 -10.5,-0.5 -14,4.5c-2.6,3.7 -1.9,8 -0.9,10.4c2.4,1 6.8,1.6 10.3,-1.1C20.4,14 20.5,3.5 20.5,3.5z"),
    )
    val Umbrella = icon(
        "umbrella", listOf("M12,12v6.5a2,2 0,0 1,-4 0"),
        fill = listOf("M12,2.5C6.8,2.5 3,6.3 2.5,11.5c1.4,-1.3 3.2,-1.3 4.6,0c1.4,-1.3 3.4,-1.3 4.9,0c1.5,-1.3 3.5,-1.3 4.9,0c1.4,-1.3 3.2,-1.3 4.6,0C21,6.3 17.2,2.5 12,2.5z"),
    )
    val Play = icon("play", emptyList(), fill = listOf("M8,5.2v13.6a0.8,0.8 0,0 0,1.2 0.7l10.6,-6.8a0.8,0.8 0,0 0,0 -1.4L9.2,4.5A0.8,0.8 0,0 0,8 5.2z"))
    val Pause = icon("pause", emptyList(), fill = listOf("M6.5,4.5h3.8v15H6.5z", "M13.7,4.5h3.8v15h-3.8z"))
    val Close = icon("close", listOf("M6,6l12,12", "M18,6L6,18"), width = 2f)
    val Plus = icon("plus", listOf("M12,5v14", "M5,12h14"), width = 2f)
    val Star = icon("star", listOf("M12,3.2l2.7,5.6l6.1,0.8l-4.5,4.2l1.1,6.1L12,17l-5.4,2.9l1.1,-6.1L3.2,9.6l6.1,-0.8z"))
    val StarFilled = icon("starFilled", emptyList(), fill = listOf("M12,3.2l2.7,5.6l6.1,0.8l-4.5,4.2l1.1,6.1L12,17l-5.4,2.9l1.1,-6.1L3.2,9.6l6.1,-0.8z"))
    val Trash = icon("trash", listOf("M4,7h16", "M9,7V4.5h6V7", "M6.5,7l1,13h9l1,-13", "M10,11v5.5", "M14,11v5.5"))
    val MyLocation = icon(
        "myLocation",
        listOf("M12,12m-6.5,0a6.5,6.5 0,1 0,13 0a6.5,6.5 0,1 0,-13 0", "M12,2.5v3", "M12,18.5v3", "M2.5,12h3", "M18.5,12h3"),
        fill = listOf("M12,12m-2.5,0a2.5,2.5 0,1 0,5 0a2.5,2.5 0,1 0,-5 0"),
    )
    val Layers = icon("layers", listOf("M12,3l9,5l-9,5l-9,-5z", "M3,12.5l9,5l9,-5", "M3,16.5l9,5l9,-5"))
    val Fullscreen = icon("fullscreen", listOf("M4,9V4h5", "M15,4h5v5", "M20,15v5h-5", "M9,20H4v-5"), width = 2f)
    val FullscreenExit = icon("fullscreenExit", listOf("M9,4v5H4", "M20,9h-5V4", "M15,20v-5h5", "M4,15h5v5"), width = 2f)
    val Refresh = icon("refresh", listOf("M20,12a8,8 0,1 1,-2.3 -5.7", "M20,4v5h-5"), width = 2f)
    val Settings = icon(
        "settings",
        listOf(
            "M12,12m-3,0a3,3 0,1 0,6 0a3,3 0,1 0,-6 0",
            "M19.4,13.5l1.6,1.2l-2,3.4l-1.9,-0.7a7.6,7.6 0,0 1,-2.2 1.3L14.6,20.5h-4l-0.3,-2a7.6,7.6 0,0 1,-2.2 -1.3l-1.9,0.7l-2,-3.4l1.6,-1.2a7.4,7.4 0,0 1,0 -2.6L4.2,9.5l2,-3.4l1.9,0.7a7.6,7.6 0,0 1,2.2 -1.3L10.6,3.5h4l0.3,2a7.6,7.6 0,0 1,2.2 1.3l1.9,-0.7l2,3.4l-1.6,1.2a7.4,7.4 0,0 1,0 2.8z",
        ),
        width = 1.6f,
    )
    val Info = icon("info", listOf("M12,12m-9,0a9,9 0,1 0,18 0a9,9 0,1 0,-18 0", "M12,11v5.5"), fill = listOf("M12,7.6m-1.1,0a1.1,1.1 0,1 0,2.2 0a1.1,1.1 0,1 0,-2.2 0"))
    val Warning = icon("warning", listOf("M12,3.5L21.5,20H2.5z", "M12,9.5v5"), fill = listOf("M12,17.3m-1,0a1,1 0,1 0,2 0a1,1 0,1 0,-2 0"))
    val Sun = icon(
        "sun",
        listOf("M12,12m-4,0a4,4 0,1 0,8 0a4,4 0,1 0,-8 0", "M12,2.5v2", "M12,19.5v2", "M2.5,12h2", "M19.5,12h2", "M5.3,5.3l1.4,1.4", "M17.3,17.3l1.4,1.4", "M5.3,18.7l1.4,-1.4", "M17.3,6.7l1.4,-1.4"),
    )
    val Moon = icon("moon", emptyList(), fill = listOf("M20.5,14.6A8.5,8.5 0,0 1,9.4 3.5a8.5,8.5 0,1 0,11.1 11.1z"))
    val Air = icon("air", listOf("M3,9h11a3,3 0,1 0,-3 -3", "M3,15h15a3,3 0,1 1,-3 3"))
    val Forecast = icon("forecast", listOf("M4,19V5", "M4,19h16", "M7,15l4,-5l3,3l5,-6"))
    val Shield = icon("shield", listOf("M12,3l8,3v6c0,4.5 -3.4,8 -8,9c-4.6,-1 -8,-4.5 -8,-9V6z", "M9,12l2.2,2.2L15.5,10"))
    val Document = icon("document", listOf("M6,3h8l4,4v14H6z", "M14,3v4h4", "M9,12h6", "M9,16h6"))
    val Sort = icon("sort", listOf("M8,4v16", "M4.5,7.5L8,4l3.5,3.5", "M16,20V4", "M12.5,16.5L16,20l3.5,-3.5"))
    val Thermometer = icon(
        "thermometer", listOf("M10,14.2V5a2,2 0,1 1,4 0v9.2a4,4 0,1 1,-4 0z", "M16.5,6h2.5", "M16.5,9h2", "M16.5,12h2.5"),
        fill = listOf("M12,17.2m-1.8,0a1.8,1.8 0,1 0,3.6 0a1.8,1.8 0,1 0,-3.6 0", "M11.3,10h1.4v6h-1.4z"),
    )
    val Person = icon(
        "person",
        listOf(
            "M12,12m-9.2,0a9.2,9.2 0,1 0,18.4 0a9.2,9.2 0,1 0,-18.4 0",
            "M12,9.6m-3.2,0a3.2,3.2 0,1 0,6.4 0a3.2,3.2 0,1 0,-6.4 0",
            "M6.3,18.6c1.3,-2.3 3.3,-3.5 5.7,-3.5s4.4,1.2 5.7,3.5",
        ),
    )
    val PollenDots = icon(
        "pollen", emptyList(),
        fill = listOf(
            "M9,12m-3.4,0a3.4,3.4 0,1 0,6.8 0a3.4,3.4 0,1 0,-6.8 0",
            "M16.2,8.2m-2.4,0a2.4,2.4 0,1 0,4.8 0a2.4,2.4 0,1 0,-4.8 0",
            "M15.6,16.4m-2.8,0a2.8,2.8 0,1 0,5.6 0a2.8,2.8 0,1 0,-5.6 0",
            "M19.8,12.4m-1.3,0a1.3,1.3 0,1 0,2.6 0a1.3,1.3 0,1 0,-2.6 0",
            "M7.4,5.6m-1.3,0a1.3,1.3 0,1 0,2.6 0a1.3,1.3 0,1 0,-2.6 0",
            "M7.8,19.2m-1.2,0a1.2,1.2 0,1 0,2.4 0a1.2,1.2 0,1 0,-2.4 0",
        ),
    )
    val Sprout = icon(
        "sprout",
        listOf("M12,21v-8.5", "M12,12.5C12,8.5 9.2,6.2 4.5,6.2C4.5,10.2 7.4,12.5 12,12.5z", "M12,10.5C12,6.8 14.6,4.5 19.5,4.5C19.5,8.4 16.8,10.5 12,10.5z"),
    )
    val ArrowUp = icon("arrowUp", listOf("M12,20V5", "M6,11l6,-6l6,6"), width = 2.2f)
    val Mountain = icon("mountain", listOf("M2.5,20L9.5,7l4,7l2.5,-4l5.5,10z"))
}
