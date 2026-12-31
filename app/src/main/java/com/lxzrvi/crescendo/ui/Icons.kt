package com.lxzrvi.crescendo.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Filled, rounded icons in the iOS manner, drawn for the app on a 24 grid. */
object Ios {
    val Home by lazy { filled("Home", "M10.6 2.9a2.2 2.2 0 0 1 2.8 0l7 5.8a2.4 2.4 0 0 1 .9 1.9V19a2.5 2.5 0 0 1-2.5 2.5h-3a1.3 1.3 0 0 1-1.3-1.3V16a1.5 1.5 0 0 0-1.5-1.5h-2A1.5 1.5 0 0 0 9.5 16v4.2a1.3 1.3 0 0 1-1.3 1.3h-3A2.5 2.5 0 0 1 2.7 19v-8.400a2.4 2.4 0 0 1 .9-1.9z") }
    val Library by lazy { filled("Library", "M7 2.5h10a1 1 0 0 1 0 2H7a1 1 0 0 1 0-2zM5 6h14a1 1 0 0 1 0 2H5a1 1 0 0 1 0-2zM5.5 9.500h13a3 3 0 0 1 3 3V18.500a3 3 0 0 1-3 3h-13a3 3 0 0 1-3-3v-6a3 3 0 0 1 3-3zM10.200 12.900v5.200a.6.600 0 0 0 .9.500l4.4-2.6a.6.600 0 0 0 0-1l-4.4-2.6a.6.600 0 0 0-.9.500z") }
    val Gear by lazy { filled("Gear", "M9.96 4.37L10.25 2.05Q10.39 1.83 11.10 1.74L12.90 1.74Q13.61 1.83 13.75 2.05L14.04 4.37Q14.89 5.02 15.95 5.16L15.95 5.16L17.79 3.73Q18.05 3.67 18.62 4.11L19.89 5.38Q20.33 5.95 20.27 6.21L18.84 8.05Q18.98 9.11 19.63 9.96L19.63 9.96L21.95 10.25Q22.17 10.39 22.26 11.10L22.26 12.90Q22.17 13.61 21.95 13.75L19.63 14.04Q18.98 14.89 18.84 15.95L18.84 15.95L20.27 17.79Q20.33 18.05 19.89 18.62L18.62 19.89Q18.05 20.33 17.79 20.27L15.95 18.84Q14.89 18.98 14.04 19.63L14.04 19.63L13.75 21.95Q13.61 22.17 12.90 22.26L11.10 22.26Q10.39 22.17 10.25 21.95L9.96 19.63Q9.11 18.98 8.05 18.84L8.05 18.84L6.21 20.27Q5.95 20.33 5.38 19.89L4.11 18.62Q3.67 18.05 3.73 17.79L5.16 15.95Q5.02 14.89 4.37 14.04L4.37 14.04L2.05 13.75Q1.83 13.61 1.74 12.90L1.74 11.10Q1.83 10.39 2.05 10.25L4.37 9.96Q5.02 9.11 5.16 8.05L5.16 8.05L3.73 6.21Q3.67 5.95 4.11 5.38L5.38 4.11Q5.95 3.67 6.21 3.73L8.05 5.16Q9.11 5.02 9.96 4.37ZM8.6 12a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0-6.8 0z") }
    val Search by lazy { filled("Search", "M10.500 2.500a8 8 0 1 0 0 16a8 8 0 1 0 0-16zM10.500 5.500a5 5 0 1 1 0 10a5 5 0 1 1 0-10z M15.300 17.4l2.1-2.1 3.8 3.8a1.5 1.5 0 0 1-2.1 2.1z") }
    val Heart by lazy { filled("Heart", "M12 21c-.4 0-.8-.1-1.100-.4C5.5 16.400 2.500 13.200 2.500 9.100 2.500 6.100 4.800 3.800 7.6 3.800c1.800 0 3.400.9 4.4 2.4 1-1.5 2.600-2.400 4.400-2.400 2.800 0 5.100 2.3 5.100 5.3 0 4.1-3 7.300-8.400 11.5-.3.3-.7.400-1.100.4z") }
    val User by lazy { filled("User", "M12 3a4.6 4.6 0 1 0 0 9.200a4.6 4.6 0 1 0 0-9.200zM12 13.500c4.700 0 8.500 2.600 8.500 5.800 0 1.100-.9 1.700-2 1.700h-13c-1.100 0-2-.6-2-1.700 0-3.200 3.800-5.800 8.500-5.800z") }
    val Plus by lazy { filled("Plus", "M10.500 4.500a1.500 1.500 0 0 1 3 0v6h6a1.500 1.500 0 0 1 0 3h-6v6a1.500 1.500 0 0 1-3 0v-6h-6a1.500 1.500 0 0 1 0-3h6z") }
    val Discover by lazy { filled("Discover", "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20zM12 4.800a7.2 7.2 0 1 1 0 14.400a7.2 7.2 0 1 1 0-14.400z M16.300 7.700l-2.500 6.100-6.100 2.500 2.500-6.100z") }
    val Menu by lazy { bold("Menu", "M4 7h16M4 12h16M4 17h16", 2.2f) }
    val Pause by lazy { filled("Pause", "M6.500 5h3.500v14H6.500z M14 5h3.500v14H14z") }
    val Muted by lazy { bold("Muted", "M11 5L6 9H3v6h3l5 4z M22 9l-6 6M16 9l6 6", 2f) }
    val Bookmark by lazy { bold("Bookmark", "M6 4h12v17l-6-4-6 4z", 2f) }
    val BookmarkFill by lazy { filled("BookmarkFill", "M5 3h14v19l-7-4.700-7 4.700z") }
    val HeartLine by lazy { bold("HeartLine", "M12 20s-8.500-5-8.500-11A4.500 4.500 0 0 1 12 6.500 4.500 4.500 0 0 1 20.500 9c0 6-8.500 11-8.500 11z", 2f) }
    val Rotate by lazy { bold("Rotate", "M4 10a8 8 0 0 1 14-4l2 2M20 4v4h-4M20 14a8 8 0 0 1-14 4l-2-2M4 20v-4h4", 2.1f) }
    val Minimize by lazy { bold("Minimize", "M9 4v5H4M15 4v5h5M9 20v-5H4M15 20v-5h5", 2.2f) }
    val Close by lazy { filled("Close", "M5 7.100A1.500 1.500 0 0 1 7.100 5L12 9.900 16.900 5A1.500 1.500 0 0 1 19 7.100L14.100 12 19 16.900A1.500 1.500 0 0 1 16.900 19L12 14.100 7.100 19A1.500 1.500 0 0 1 5 16.900L9.900 12z") }
    val Clock by lazy { filled("Clock", "M12 2.500a9.5 9.5 0 1 0 0 19a9.5 9.5 0 1 0 0-19zM11 7a1 1 0 0 1 2 0v4.600l3 1.8a1 1 0 0 1-1 1.700l-3.500-2.100a1 1 0 0 1-.5-.85z") }
    val Moon by lazy { filled("Moon", "M11.500 2.600a.8.800 0 0 1 .7 1.200 7.500 7.500 0 0 0 10 10.3.800.800 0 0 1 1.100.9A11 11 0 0 1 12.700 22C7 22 2.500 17.500 2.500 12c0-4.800 3.600-8.800 8.200-9.400z") }
    val Trash by lazy { filled("Trash", "M9 3.500A1.500 1.500 0 0 1 10.500 2h3A1.500 1.500 0 0 1 15 3.500V4h4.500a1.200 1.200 0 0 1 0 2.400h-15a1.200 1.200 0 0 1 0-2.400H9zM5.700 8h12.600l-.8 11.700A2.500 2.500 0 0 1 15 22H9a2.500 2.500 0 0 1-2.500-2.300z") }
    val Play by lazy { filled("Play", "M7 4.800c0-1.300 1.4-2 2.500-1.400l10.6 6.900c1 .7 1 2.700 0 3.400L9.500 20.600C8.400 21.300 7 20.500 7 19.200z") }
    val Download by lazy { filled("Download", "M12 2.500a9.5 9.5 0 1 0 0 19a9.5 9.5 0 1 0 0-19zM10.900 7a1.100 1.100 0 0 1 2.200 0v6.300l2-2a1.100 1.100 0 0 1 1.55 1.55l-3.85 3.850a1.100 1.100 0 0 1-1.55 0L7.350 12.850a1.100 1.100 0 0 1 1.55-1.550l2 2z") }
    val Info by lazy { filled("Info", "M12 2.500a9.5 9.5 0 1 0 0 19a9.5 9.5 0 1 0 0-19zM12 6.500a1.4 1.4 0 1 1 0 2.800a1.4 1.4 0 1 1 0-2.800zM10.800 11.7a1.200 1.200 0 0 1 2.400 0v5a1.200 1.200 0 0 1-2.400 0z") }
    val Note by lazy { filled("Note", "M19.500 3.900v11.8c0 1.800-1.600 3.100-3.400 3.100s-3-1.1-3-2.6 1.500-2.800 3.300-2.800c.4 0 .8.1 1.100.2V7.600l-7.500 1.600v8.9c0 1.800-1.6 3.100-3.400 3.100s-3-1.1-3-2.6 1.500-2.800 3.3-2.8c.4 0 .8.1 1.1.2V6.600c0-.8.5-1.400 1.3-1.6l8.4-1.9c1-.2 1.8.4 1.8 1.3z") }
    val History by lazy { filled("History", "M12 2.500a9.5 9.5 0 1 1-9.5 9.5 1.200 1.200 0 0 1 2.400 0A7.100 7.100 0 1 0 7.300 6.700l1.2 1.200a.6.600 0 0 1-.42 1H3.600a.6.600 0 0 1-.6-.6V3.820a.6.600 0 0 1 1-.42L5.600 5A9.500 9.500 0 0 1 12 2.500zM11 7.500a1 1 0 0 1 2 0v4.100l2.800 1.700a1 1 0 0 1-1 1.700l-3.3-2a1 1 0 0 1-.5-.85z") }
    val Accessibility by lazy { filled("Accessibility", "M12 1.8a2.2 2.2 0 1 0 0 4.4a2.2 2.2 0 1 0 0-4.4zM4.7 6.9c2.3.8 4.8 1.2 7.3 1.2s5-.4 7.3-1.2a1.3 1.3 0 0 1 .8 2.5L15 11v2.5l2 6.6a1.3 1.3 0 0 1-2.5.8L12.5 15h-1l-2 5.9a1.3 1.3 0 0 1-2.5-.8l2-6.6V11L3.9 9.4a1.3 1.3 0 0 1 .8-2.5z") }
    val Bell by lazy { filled("Bell", "M12 2.5a6.5 6.5 0 0 1 6.5 6.5c0 3.5.8 5.3 1.9 6.6.7.9.1 2.2-1 2.2H4.6c-1.1 0-1.7-1.3-1-2.2 1.1-1.3 1.9-3.1 1.9-6.6A6.5 6.5 0 0 1 12 2.5zM9.3 19.3h5.4a2.7 2.7 0 0 1-5.4 0z") }
    val CircleCheck by lazy { filled("CircleCheck", "M12 2.5a9.5 9.5 0 1 0 0 19a9.5 9.5 0 1 0 0-19zM16.2 8.2a1.1 1.1 0 0 1 1.6 1.6l-6.4 6.4a1.1 1.1 0 0 1-1.6 0l-2.9-2.9a1.1 1.1 0 0 1 1.6-1.6l2.1 2.1z") }
    val CirclePlay by lazy { filled("CirclePlay", "M12 2.5a9.5 9.5 0 1 0 0 19a9.5 9.5 0 1 0 0-19zM9.5 8.6c0-.8.8-1.2 1.5-.8l5.3 3.4c.6.4.6 1.2 0 1.6L11 16.2c-.7.4-1.5 0-1.5-.8z") }
    val Cloud by lazy { filled("Cloud", "M7 19.5a5 5 0 0 1-.8-9.9 6 6 0 0 1 11.6-1.1A5.5 5.5 0 0 1 17 19.5z") }
    val Copy by lazy { filled("Copy", "M10 7h8a2.5 2.5 0 0 1 2.5 2.5v9A2.5 2.5 0 0 1 18 21h-8a2.5 2.5 0 0 1-2.5-2.5v-9A2.5 2.5 0 0 1 10 7zM6 3h8a2.5 2.5 0 0 1 2.4 1.8H10a4.7 4.7 0 0 0-4.7 4.7v7.9a2.5 2.5 0 0 1-1.8-2.4V5.500A2.5 2.5 0 0 1 6 3z") }
    val Disc by lazy { filled("Disc", "M12 2.5a9.5 9.5 0 1 0 0 19a9.5 9.5 0 1 0 0-19zM8.6 12a3.4 3.4 0 1 0 6.8 0a3.4 3.4 0 1 0-6.8 0zM10.8 12a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0-2.4 0z") }
    val ExternalLink by lazy { filled("ExternalLink", "M5 6h4.5a1.2 1.2 0 0 1 0 2.4H5.4v10.2h10.2v-4.1a1.2 1.2 0 0 1 2.4 0V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2zM13 3h7a1 1 0 0 1 1 1v7a1.2 1.2 0 0 1-2.4 0V7.1l-6.1 6.1a1.2 1.2 0 0 1-1.7-1.7l6.1-6.1H13a1.2 1.2 0 0 1 0-2.4z") }
    val Folder by lazy { filled("Folder", "M4.5 4h4.7l2.5 2.5h7.8A2.5 2.5 0 0 1 22 9v8.5a2.5 2.5 0 0 1-2.5 2.5h-15A2.5 2.5 0 0 1 2 17.5v-11A2.5 2.5 0 0 1 4.5 4z") }
    val HardDrive by lazy { filled("HardDrive", "M6.5 4h11l3.3 8.3H3.2zM4.5 14h15a3 3 0 0 1 0 6h-15a3 3 0 0 1 0-6zM17 15.8a1.2 1.2 0 1 0 0 2.4a1.2 1.2 0 1 0 0-2.4z") }
    val Picture by lazy { filled("Picture", "M5.5 3.5h13a3 3 0 0 1 3 3v11a3 3 0 0 1-3 3h-13a3 3 0 0 1-3-3v-11a3 3 0 0 1 3-3zM8.5 7a1.8 1.8 0 1 0 0 3.6a1.8 1.8 0 1 0 0-3.6zM5 17.8h14l-4.5-6-3.5 4.5-2.2-2.7z") }
    val PicturePlus by lazy { filled("PicturePlus", "M5.5 3.5h13a3 3 0 0 1 3 3v11a3 3 0 0 1-3 3h-13a3 3 0 0 1-3-3v-11a3 3 0 0 1 3-3zM10.8 7.5h2.4v3.3h3.3v2.4h-3.3v3.3h-2.4v-3.3H7.5v-2.4h3.3z") }
    val ListMusic by lazy { filled("ListMusic", "M4 4h16a1.2 1.2 0 0 1 0 2.4H4a1.2 1.2 0 0 1 0-2.4zM4 10h9a1.2 1.2 0 0 1 0 2.4H4a1.2 1.2 0 0 1 0-2.4zM4 16h7a1.2 1.2 0 0 1 0 2.4H4a1.2 1.2 0 0 1 0-2.4zM20.5 10.5v7.2a3 3 0 1 1-2-2.8v-4.4a1 1 0 0 1 2 0z") }
    val ListPlus by lazy { filled("ListPlus", "M4 4h16a1.2 1.2 0 0 1 0 2.4H4a1.2 1.2 0 0 1 0-2.4zM4 10h8a1.2 1.2 0 0 1 0 2.4H4a1.2 1.2 0 0 1 0-2.4zM4 16h8a1.2 1.2 0 0 1 0 2.4H4a1.2 1.2 0 0 1 0-2.4zM16.800 11h2.4v3.3h3.3v2.4h-3.3V20h-2.4v-3.3h-3.3v-2.4h3.3z") }
    val ListEnd by lazy { filled("ListEnd", "M4 4h16a1.2 1.2 0 0 1 0 2.4H4a1.2 1.2 0 0 1 0-2.4zM4 10h8a1.2 1.2 0 0 1 0 2.4H4a1.2 1.2 0 0 1 0-2.4zM4 16h8a1.2 1.2 0 0 1 0 2.4H4a1.2 1.2 0 0 1 0-2.4zM16.800 10h2.4v7h2.6L18 21.5 14.2 17h2.6z") }
    val ListStart by lazy { filled("ListStart", "M4 4h16a1.2 1.2 0 0 1 0 2.4H4a1.2 1.2 0 0 1 0-2.4zM4 10h8a1.2 1.2 0 0 1 0 2.4H4a1.2 1.2 0 0 1 0-2.4zM4 16h8a1.2 1.2 0 0 1 0 2.4H4a1.2 1.2 0 0 1 0-2.4zM18 9.500l3.800 4.500h-2.6v7h-2.4v-7h-2.6z") }
    val Lock by lazy { filled("Lock", "M12 2a5 5 0 0 1 5 5v3h.5a2.5 2.5 0 0 1 2.5 2.5V19a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 19v-6.5A2.5 2.5 0 0 1 6.500 10H7V7a5 5 0 0 1 5-5zM12 4.300a2.7 2.7 0 0 0-2.7 2.7v3h5.4V7A2.7 2.7 0 0 0 12 4.300z") }
    val Mail by lazy { filled("Mail", "M4.5 5h15c.6 0 1.1.2 1.5.5l-8.1 6.2a1.5 1.5 0 0 1-1.8 0L3 5.500c.4-.3.9-.5 1.5-.5zM2 7.300l8 6.1a3.2 3.2 0 0 0 4 0l8-6.1v9.2a2.5 2.5 0 0 1-2.5 2.5h-15A2.5 2.5 0 0 1 2 16.500z") }
    val Shield by lazy { filled("Shield", "M12 2l8 3v6.5c0 5-3.4 8.8-8 10.5-4.6-1.7-8-5.5-8-10.5V5z") }
    val Sparkles by lazy { filled("Sparkles", "M10 3c.8 5 2.5 6.700 7.500 7.500-5 .8-6.700 2.5-7.500 7.500-.8-5-2.5-6.700-7.500-7.500C7.500 9.700 9.200 8 10 3zM18.500 14.500c.4 2.1 1.1 2.800 3.2 3.2-2.1.4-2.8 1.1-3.2 3.200-.4-2.1-1.1-2.8-3.2-3.200 2.1-.4 2.8-1.1 3.2-3.200z") }
    val ThumbsDown by lazy { filled("ThumbsDown", "M7 3h9.5a3 3 0 0 1 2.9 2.4l1.5 7.5a2.5 2.5 0 0 1-2.5 3h-3.9l.8 3.5c.3 1.5-.6 2.6-1.9 2.6-.7 0-1.3-.4-1.6-1L8.500 14.500H7zM3.8 3H5.400v11.500H3.800A1.3 1.3 0 0 1 2.5 13.200V4.300A1.3 1.3 0 0 1 3.8 3z") }
    val Timer by lazy { filled("Timer", "M9.5 1.5h5a1 1 0 0 1 0 2h-5a1 1 0 0 1 0-2zM12 5a8.5 8.5 0 1 0 0 17a8.5 8.5 0 1 0 0-17zM11 8.5a1 1 0 0 1 2 0v5a1 1 0 0 1-2 0z") }
    val ArrowUpRight by lazy { bold("ArrowUpRight", "M7 17L17 7M9 7H17V15", 2.4f) }
    val ArrowLeft by lazy { bold("ArrowLeft", "M20 12H4.5M11 5.5L4.5 12L11 18.5", 2.6f) }
    val ArrowRight by lazy { bold("ArrowRight", "M4 12H19.5M13 5.5L19.5 12L13 18.5", 2.6f) }
    val ChevronLeft by lazy { bold("ChevronLeft", "M15 5L8 12L15 19", 2.8f) }
    val ChevronRight by lazy { bold("ChevronRight", "M9 5L16 12L9 19", 2.8f) }
    val ChevronDown by lazy { bold("ChevronDown", "M5 9L12 16L19 9", 2.8f) }
    val Check by lazy { bold("Check", "M4.5 12.5L10 18L19.5 6.5", 2.8f) }
    val Globe by lazy { bold("Globe", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0zM3 12H21M12 3C8.5 7 8.5 17 12 21M12 3C15.5 7 15.5 17 12 21", 2.0f) }
    val Maximize by lazy { bold("Maximize", "M14 4H20V10M20 4L13.5 10.5M10 20H4V14M4 20L10.5 13.5", 2.4f) }
    val Radio by lazy { bold("Radio", "M12 11.2a.8.8 0 1 0 .1 0zM8 8a5.6 5.6 0 0 0 0 8M16 8a5.6 5.6 0 0 1 0 8M5 5a10 10 0 0 0 0 14M19 5a10 10 0 0 1 0 14", 2.3f) }
    val Share by lazy { bold("Share", "M12 14.5V3.5M8 7L12 3L16 7M8 10H6.5C5.6 10 5 10.6 5 11.5V19C5 19.9 5.6 20.5 6.5 20.5H17.5C18.4 20.5 19 19.9 19 19V11.5C19 10.6 18.4 10 17.5 10H16", 2.3f) }
    val Shuffle by lazy { bold("Shuffle", "M3 17H6C10 17 13 7 17 7H20M3 7H6C10 7 13 17 17 17H20M18 4L21 7L18 10M18 14L21 17L18 20", 2.4f) }
    val Unlink by lazy { bold("Unlink", "M10 14L7.5 16.5A2.8 2.8 0 0 1 3.5 12.5L6 10M14 10L16.5 7.5A2.8 2.8 0 0 1 20.5 11.5L18 14M4 4L20 20", 2.4f) }
    val Wifi by lazy { bold("Wifi", "M2.5 9a14 14 0 0 1 19 0M6 13a9 9 0 0 1 12 0M9.5 16.6a4 4 0 0 1 5 0M12 20.2h.01", 2.6f) }
    val Speaker by lazy {
        ImageVector.Builder("Speaker", 24.dp, 24.dp, 24f, 24f)
            .addPath(PathParser().parsePathString("M11 4.5c.8-.7 2-.1 2 .9v13.2c0 1-1.2 1.6-2 .9L6.5 15.5H4A1.5 1.5 0 0 1 2.5 14v-4A1.5 1.5 0 0 1 4 8.5h2.5z").toNodes(), fill = SolidColor(Color.Black))
            .addPath(PathParser().parsePathString("M16 8.8Q18.3 12 16 15.2M18.8 6Q23 12 18.8 18").toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round)
            .build()
    }

    private fun bold(name: String, data: String, width: Float): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .addPath(
                PathParser().parsePathString(data).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            .build()

    private fun filled(name: String, data: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .addPath(PathParser().parsePathString(data).toNodes(), PathFillType.EvenOdd, fill = SolidColor(Color.Black))
            .build()
}
