package com.lxzrvi.crescendo.ui.intro

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.toPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOGO = "M970.7 565.7C960.9 566.4 946.8 568.9 935.4 571.1C924.6 573.2 914.9 575.5 904 578.6C891.8 582 878.7 586.2 865.7 591.2C852 596.5 836.6 603.3 823.8 609.7C812.3 615.5 803 620.8 792.1 627.7C779.7 635.4 765.7 645 753.5 654.4C741.6 663.6 730.2 673.3 719.6 683.5C709.2 693.4 699.6 703.7 690.2 714.6C680.6 725.8 670.8 738.1 662.5 749.9C654.8 760.8 648.4 771.1 641.9 782.5C635.2 794.2 628.5 807 622.9 819.2C617.6 830.8 613.4 841.3 609 853.8C604.1 867.8 598.9 884.8 595.4 899.4C592.2 912.6 590.1 925.1 588.3 937.3C586.6 948.6 585.5 958.4 584.7 970.1C583.9 983.6 583.4 998.7 583.9 1013.7C584.4 1029.5 586.1 1047.4 588.1 1062.4C589.9 1075.3 591.9 1086.1 594.8 1098.3C597.9 1111.5 601.6 1125.4 606.2 1138.9C610.9 1152.9 616.6 1167.4 622.6 1180.7C628.3 1193.3 634.6 1205.4 641 1216.7C647 1227.2 653 1236.8 659.6 1246.4C666.3 1256.2 672.9 1265.1 680.9 1274.9C690 1286 700.7 1298.5 711.7 1309.4C722.7 1320.5 735.4 1331.5 746.8 1340.8C757 1349.1 765.9 1355.7 776.7 1363C788.7 1371 803.8 1380.2 815.9 1386.7C825.8 1392.1 833.1 1395.6 843.7 1400.1C857.1 1405.9 875.8 1413.2 890.1 1417.9C902 1421.8 911 1424.2 923.4 1426.9C938.4 1430.2 961.7 1434.7 974.2 1435.3C981.3 1435.7 986.2 1435.2 991.1 1434.3C995 1433.6 998.3 1432.7 1001.4 1431.3C1004.2 1430 1006.7 1428.6 1008.9 1426.6C1011.3 1424.5 1013.6 1421.6 1015.3 1418.5C1017.1 1415.4 1018.4 1411.8 1019.2 1408.1C1020.1 1404.3 1020.6 1400 1020.4 1396.2C1020.3 1392.4 1019.5 1388.8 1018.4 1385.2C1017.2 1381.5 1015.5 1377.6 1013.5 1374.4C1011.5 1371.4 1009.1 1368.8 1006.6 1366.7C1004.3 1364.8 1002 1363.4 999.2 1362.1C996 1360.6 993.3 1359.7 988.4 1358.4C978.6 1355.8 957.1 1353.3 943.2 1350.2C931.2 1347.5 920.4 1344.5 910 1341.1C900.3 1338 892.2 1334.9 882.7 1330.8C871.8 1326.2 859.8 1320.5 848.5 1314.2C836.7 1307.7 824.1 1299.8 813.5 1292.3C804.1 1285.7 796.5 1279.6 787.8 1272C777.9 1263.4 766.6 1252.8 757.5 1243C749.2 1234.1 741.9 1225.1 735 1215.9C728.4 1207.2 722.5 1198.7 716.7 1189.4C710.7 1179.5 705 1169.8 699.4 1158.3C692.9 1144.7 685.9 1128.5 680.7 1112.8C675.5 1096.8 671.2 1080.6 668.2 1063.4C664.9 1044.9 662.7 1022.7 662.3 1005.2C661.9 990.9 663.2 978.2 664.3 966C665.3 955.4 666.5 946.4 668.4 936.2C670.5 925.1 673.4 912.8 676.5 901.9C679.4 891.7 682.6 882.3 686.2 872.8C689.7 863.6 693.3 855.1 697.9 845.7C703.1 835 710 822.3 716.3 812.1C721.9 802.9 727.1 795.3 733.4 786.9C740.2 777.8 747.8 768.4 755.8 759.6C763.9 750.6 773.2 741.5 781.9 733.6C789.8 726.4 796.2 720.8 805.7 713.9C818.4 704.6 837.5 692.3 852.2 684.2C864.6 677.4 875.9 672.3 887.7 667.6C898.8 663 907.6 659.9 921 656.1C940.6 650.7 981.2 645.2 994.7 640.3C1000.2 638.2 1002.8 636.6 1005.8 634.4C1008.3 632.5 1010 630.9 1011.8 628.3C1014.2 625 1016.8 619.6 1018.3 615.4C1019.5 611.7 1020.2 608.3 1020.4 604.5C1020.6 600.4 1020.1 595.6 1019.1 591.6C1018.1 587.7 1016.4 583.8 1014.3 580.7C1012.4 577.7 1010.1 575.1 1007.5 573C1004.9 571 1002 569.4 999 568.2C995.7 567 992.4 566.2 988.3 565.7C983.2 565.1 977.6 565.2 970.7 565.7ZM1053 676.9C1047.7 678.1 1041.7 680.2 1037.9 683.5C1034.6 686.4 1032.2 690.3 1031 694.7C1029.7 699.8 1030.5 708.1 1031.5 712.3C1032.1 714.9 1032.9 716.4 1034.1 718.2C1035.5 720.2 1037 722 1039.4 723.9C1043.1 726.7 1048.1 729.4 1055.3 732.2C1068.6 737.5 1097.2 742.2 1114.9 748.8C1129.9 754.4 1144.2 761.8 1155.2 767.9C1163.1 772.3 1168.5 775.9 1175.1 780.6C1182.2 785.6 1189.2 791 1196.2 797.1C1203.7 803.5 1211.7 811.1 1218.5 818.4C1224.7 825.1 1229.6 830.8 1235.5 838.9C1243.1 849.4 1253 864.6 1259.5 876.6C1265 886.8 1268.6 895 1272.6 905.9C1277.2 918.9 1282 935.4 1284.8 949.5C1287.4 962.3 1288.8 973.8 1289.3 987C1290 1001.8 1289.3 1019.6 1287.7 1033.9C1286.3 1046.3 1284.1 1056.7 1281 1068.1C1277.8 1080.1 1273.2 1093.4 1268.7 1104.2C1264.9 1113.5 1260.7 1121.6 1256.4 1129.5C1252.4 1136.7 1248.5 1143.1 1244 1149.7C1239.4 1156.6 1234.4 1163.3 1229 1169.9C1223.5 1176.7 1217.5 1183.5 1211.3 1189.7C1205.2 1195.8 1199.2 1201.2 1192.2 1206.9C1184.6 1213.1 1176.8 1219.3 1167.2 1225.4C1155.4 1232.9 1138 1241.9 1126 1247.3C1117.2 1251.2 1111.7 1253.1 1102.3 1256.1C1089 1260.4 1065 1264 1053.3 1269C1046.1 1272.1 1040.6 1275.7 1036.9 1279.2C1034.5 1281.6 1033.2 1283.9 1032.1 1286.5C1031.1 1289 1030.6 1291.7 1030.4 1294.5C1030.1 1297.5 1030.2 1301 1030.8 1303.9C1031.4 1306.7 1032.3 1309.5 1033.7 1311.7C1035.1 1313.9 1037 1315.8 1039 1317.4C1041 1319 1042.8 1320.4 1045.8 1321.4C1050.7 1323 1059.2 1324.1 1066.1 1324C1073.3 1323.9 1079.8 1322.5 1088 1320.8C1099.1 1318.5 1115 1314.1 1126.3 1310.4C1135.4 1307.4 1142.1 1304.8 1150.7 1301C1160.9 1296.5 1172.6 1290.8 1183 1284.8C1193.4 1278.9 1203.4 1272.4 1213.1 1265.4C1222.9 1258.3 1231.7 1251.4 1241.2 1242.6C1252.4 1232.3 1265.7 1218 1275.3 1206.5C1283.4 1196.8 1289.9 1187.5 1295.8 1178.6C1301 1170.7 1304.8 1164.5 1309.4 1155.8C1315 1145.1 1322.1 1129.7 1326.6 1118.6C1330 1110 1332 1104.4 1334.6 1095.1C1338.4 1081.7 1343.5 1059.8 1345.7 1045.7C1347.3 1035.4 1347.7 1028.2 1348.1 1018.5C1348.6 1007.6 1348.6 994.5 1348.1 983.4C1347.7 973.4 1347.1 964.7 1345.7 955C1344.3 944.8 1342.1 933.8 1339.6 923.6C1337.2 913.7 1334.5 904.1 1331.2 894.5C1327.8 884.6 1324.4 875.7 1319.4 865.1C1313.1 851.8 1303.9 834.4 1295.5 821.3C1288 809.7 1279.5 799.1 1272.1 790.1C1266.1 782.8 1261.2 777.4 1254.9 771C1248 764 1239.7 756.5 1232.3 750.1C1225.4 744.3 1218.6 739.1 1211.9 734.2C1205.6 729.6 1200.3 725.9 1193 721.5C1183.9 715.9 1171.8 709.2 1160.9 704C1150.2 698.9 1138.9 694.4 1128.2 690.7C1118.4 687.2 1109 684.5 1099.3 682.1C1089.5 679.7 1078.3 677 1069.8 676.3C1063.4 675.8 1058.3 675.7 1053 676.9Z"
private const val C_PATH = "M190 122C178 93 160 78 131 78C81 78 48 128 48 190C48 246 82 280 133 280"
private val REST = listOf(
    "M133 280C192 280 230 245 247 195C253 178 257 165 260 156C263 170 275 173 297 175C320 177 326 190 322 209C318 228 309 245 309 260C309 274 322 281 342 281C365 281 390 275 412 266",
    "M412 266C445 251 466 223 466 196C466 179 453 169 436 169C413 169 398 194 398 224C398 259 421 282 455 282C493 282 518 260 538 228C552 205 566 180 573 157C580 185 620 207 620 244C620 269 603 282 582 282C570 282 560 279 551 274C568 286 590 291 615 291C660 291 692 265 708 225",
    "M797 184C786 174 773 169 758 169C727 169 708 195 708 227C708 262 732 281 768 281C801 281 832 274 860 263C893 249 914 222 914 196C914 179 902 169 885 169C862 169 846 194 846 224C846 259 871 282 906 282C950 282 993 262 1007 208",
    "M1014 168C1008 205 1000 245 995 282",
    "M1004 225C1011 187 1036 169 1063 169C1086 169 1095 185 1092 206C1090 222 1086 238 1086 253C1086 272 1095 281 1111 281C1145 281 1179 237 1190 206",
    "M1262 180C1254 172 1245 169 1234 169C1205 169 1185 201 1185 236C1185 264 1200 281 1222 281C1246 281 1261 262 1266 235L1302 61",
    "M1266 235C1261 265 1274 281 1299 281C1332 281 1360 236 1374 206",
    "M1427 169C1395 169 1367 201 1367 237C1367 264 1387 281 1414 281C1448 281 1470 249 1470 213C1470 187 1453 169 1427 169C1452 169 1464 181 1484 181C1500 181 1512 174 1521 165",
)

private const val G = 240
private const val SG = G / 300f
private const val H = G / 2f
private const val N = 96
private const val HOLD = .02f
// The morph runs between these two animation times; its outlines are built before playback.
private const val MORPH_START = .3f + .04f * 2.05f
private const val MORPH_END = .3f + .62f * 2.05f
private const val MORPH_STEPS = 150
private const val PI_F = PI.toFloat()
private val Ink = Color.White
private val Bg = Color.Black

private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

private fun lengthOf(path: Path): Float = PathMeasure().apply { setPath(path, false) }.length

private fun clamp(v: Float) = v.coerceIn(0f, 1f)
private fun smooth(x: Float): Float {
    val v = clamp(x)
    return v * v * v * (v * (v * 6 - 15) + 10)
}
private fun easeInOutSine(v: Float) = -(cos(PI_F * clamp(v)) - 1) / 2
private fun easeInOutCubic(x: Float): Float {
    val v = clamp(x)
    return if (v < .5f) 4 * v * v * v else 1 - (-2 * v + 2).pow(3) / 2
}

/** One animation frame. */
private class Frame(
    val t: Float = 0f,
    val e: Float = 0f,
    val mor: Float = 0f,
    val w: Float = 0f,
    val tip: Offset = Offset.Zero,
    val goo: Path? = null,
)

/** Distance-field "goo" that morphs the logo into the letter C. */
private class GooEngine {
    private val logoField: FloatArray
    private val cq = FloatArray((N + 1) * 2)
    private val field = FloatArray(G * G)
    private val tmp = FloatArray(G * G)
    private val mix = FloatArray(G * G)
    private val next = IntArray(2 * G * G) { -1 }
    private val starts = IntArray(2 * G * G)
    private val dropX = FloatArray(N + 1)
    private val dropY = FloatArray(N + 1)
    private val dropR = FloatArray(N + 1)

    init {
        // The mark has two arcs; each is its own closed outline.
        val rings = LOGO.split('Z').filter { it.isNotBlank() }.map { outline ->
            val logo = PathMeasure().apply { setPath(parse(outline + "Z"), false) }
            val count = 400
            val ring = FloatArray(count * 2)
            for (i in 0 until count) {
                val p = logo.getPosition(logo.length * i / count)
                ring[i * 2] = (p.x - 966f) * .34f * SG + H
                ring[i * 2 + 1] = (p.y - 1000.5f) * .34f * SG + H
            }
            ring
        }
        logoField = sdf(rings)

        val c = PathMeasure().apply { setPath(parse(C_PATH), false) }
        for (i in 0..N) {
            val p = c.getPosition(c.length * i / N)
            cq[i * 2] = (p.x - 147f) * SG + H
            cq[i * 2 + 1] = (p.y - 179f) * SG + H
        }
    }

    private fun sdf(rings: List<FloatArray>): FloatArray {
        val f = FloatArray(G * G)
        for (y in 0 until G) for (x in 0 until G) {
            var m = 1e9f
            var inside = false
            for (poly in rings) {
                val n = poly.size / 2
                for (i in 0 until n) {
                    val j = (i + 1) % n
                    val ax = poly[i * 2]
                    val ay = poly[i * 2 + 1]
                    val dx = poly[j * 2] - ax
                    val dy = poly[j * 2 + 1] - ay
                    val len = dx * dx + dy * dy
                    val k = clamp(((x - ax) * dx + (y - ay) * dy) / (if (len == 0f) 1f else len))
                    val u = x - ax - k * dx
                    val v = y - ay - k * dy
                    val d = u * u + v * v
                    if (d < m) m = d
                    if ((ay > y) != (poly[j * 2 + 1] > y) && x < ax + dx * (y - ay) / dy) inside = !inside
                }
            }
            f[y * G + x] = if (inside) -sqrt(m) else sqrt(m)
        }
        return f
    }

    private fun at(x: Float, y: Float): Float {
        val u = x.coerceIn(0f, G - 1.001f)
        val v = y.coerceIn(0f, G - 1.001f)
        val i = u.toInt()
        val j = v.toInt()
        val f = u - i
        val g = v - j
        val n = j * G + i
        val a = logoField
        return (a[n] * (1 - f) + a[n + 1] * f) * (1 - g) + (a[n + G] * (1 - f) + a[n + G + 1] * f) * g
    }

    private fun blur(r: Int) {
        val inv = 1f / (2 * r + 1)
        repeat(4) { pass ->
            val step = if (pass % 2 == 0) 1 else G
            val line = if (pass % 2 == 0) G else 1
            for (j in 0 until G) {
                val o = j * line
                var sum = 0f
                for (k in -r..r) sum += field[o + max(0, k) * step]
                for (i in 0 until G) {
                    tmp[o + i * step] = sum * inv
                    sum += field[o + min(G - 1, i + r + 1) * step] - field[o + max(0, i - r) * step]
                }
            }
            tmp.copyInto(field)
        }
    }

    /** Returns the outline and the offset of the C's end point, used by the first tail stroke. */
    fun goo(m: Float, turn: Float): Pair<Path, Offset> {
        val p = smooth(m / .5f)
        val q = easeInOutCubic((m - .22f) / .78f)
        val slim = smooth((m - .28f) / .42f)
        val lock = smooth((m - .78f) / .22f)

        for (i in 0..N) {
            val u = i.toFloat() / N
            val bl = cos(u * 3 * PI_F).pow(2)
            val ang = turn - PI_F / 2 - 1.5f * PI_F * u
            val rs = ((73f + 28.7f * bl) * (1 - p) + 84f * p) * SG
            val w = ((18f + 28f * bl.pow(1.5f)) * (1 - p) + 29f * p) * SG
            val x0 = H + rs * cos(ang)
            val y0 = H + rs * sin(ang)
            val rad = w + (17.5f * SG - w) * q
            val e = clamp((u - .8f) / .2f) * slim
            val rFinal = rad + (17.5f * SG - rad) * e
            val cx = cq[i * 2]
            val cy = cq[i * 2 + 1]
            dropX[i] = (x0 + (cx - x0) * q) * (1 - lock) + cx * lock
            dropY[i] = (y0 + (cy - y0) * q) * (1 - lock) + cy * lock
            dropR[i] = rFinal * (1 - lock) + 17.5f * SG * lock
        }

        val tip = Offset(
            (dropX[N] - cq[N * 2]) / SG * (1 - lock),
            (dropY[N] - cq[N * 2 + 1]) / SG * (1 - lock),
        )
        field.fill(20f * SG)

        for (i in 0 until N) {
            val ax = dropX[i]
            val ay = dropY[i]
            val ar = dropR[i]
            val bx = dropX[i + 1]
            val by = dropY[i + 1]
            val br = dropR[i + 1]
            val dx = bx - ax
            val dy = by - ay
            val len2 = dx * dx + dy * dy + 1e-9f
            val pad = max(ar, br) + 14 * SG
            val y0 = max(0, (min(ay, by) - pad).toInt())
            val y1 = min(G, ceil(max(ay, by) + pad).toInt())
            val x0 = max(0, (min(ax, bx) - pad).toInt())
            val x1 = min(G, ceil(max(ax, bx) + pad).toInt())
            for (y in y0 until y1) for (x in x0 until x1) {
                val k = clamp(((x - ax) * dx + (y - ay) * dy) / len2)
                val ex = x - ax - k * dx
                val ey = y - ay - k * dy
                val v = sqrt(ex * ex + ey * ey) - ar - (br - ar) * k
                val idx = y * G + x
                if (v < field[idx]) field[idx] = v
            }
        }

        if (m < .78f) {
            val rf = 9 * SG * max(0f, sin(PI_F * m / .78f)).pow(.7f) * (1 - lock)
            val r = rf.roundToInt()
            if (r > 0) blur(r)
        }

        val g = smooth(m / .28f)
        val co = cos(turn)
        val sn = sin(turn)
        for (i in 0 until G * G) {
            val dx = (i % G) - H
            val dy = (i / G) - H
            val a = at(co * dx + sn * dy + H, co * dy - sn * dx + H)
            mix[i] = a + (field[i] - a) * g
        }
        return contour() to tip
    }

    /** Marching squares: turns the distance field into a smooth vector outline. */
    private fun contour(): Path {
        var n = 0
        val id = IntArray(4)
        for (y in 0 until G - 1) for (x in 0 until G - 1) {
            val i = y * G + x
            val a = mix[i]
            val b = mix[i + 1]
            val c = mix[i + G + 1]
            val d = mix[i + G]
            val m = (if (a < 0) 1 else 0) or (if (b < 0) 2 else 0) or
                (if (c < 0) 4 else 0) or (if (d < 0) 8 else 0)
            if (m == 0 || m == 15) continue
            val seg = when (m) {
                5 -> if (a + b + c + d < 0) SADDLE_5_IN else SADDLE_5_OUT
                10 -> if (a + b + c + d < 0) SADDLE_10_IN else SADDLE_10_OUT
                else -> CASES[m]
            }
            id[0] = 2 * i
            id[1] = 2 * (i + 1) + 1
            id[2] = 2 * (i + G)
            id[3] = 2 * i + 1
            var k = 0
            while (k < seg.size) {
                next[id[seg[k]]] = id[seg[k + 1]]
                starts[n++] = id[seg[k]]
                k += 2
            }
        }

        val path = Path().apply { fillType = PathFillType.EvenOdd }
        var xs = FloatArray(4096)
        var ys = FloatArray(4096)
        for (s in 0 until n) {
            var e = starts[s]
            var m = 0
            while (next[e] >= 0) {
                val i = e shr 1
                val vertical = e and 1 == 1
                val step = if (vertical) G else 1
                val t = mix[i] / (mix[i] - mix[i + step])
                val gx = i % G + (if (vertical) 0f else t)
                val gy = i / G + (if (vertical) t else 0f)
                if (m == xs.size) {
                    xs = xs.copyOf(m * 2)
                    ys = ys.copyOf(m * 2)
                }
                xs[m] = 147f + (gx - H) / SG
                ys[m] = 179f + (gy - H) / SG
                m++
                val following = next[e]
                next[e] = -1
                e = following
            }
            if (m < 3) continue
            path.moveTo((xs[m - 1] + xs[0]) / 2, (ys[m - 1] + ys[0]) / 2)
            for (k in 0 until m) {
                val j = (k + 1) % m
                path.quadraticTo(xs[k], ys[k], (xs[k] + xs[j]) / 2, (ys[k] + ys[j]) / 2)
            }
            path.close()
        }
        return path
    }

    private companion object {
        // Cell edges: 0 top, 1 right, 2 bottom, 3 left.
        val CASES = arrayOf(
            intArrayOf(), intArrayOf(3, 0), intArrayOf(0, 1), intArrayOf(3, 1),
            intArrayOf(1, 2), intArrayOf(), intArrayOf(0, 2), intArrayOf(3, 2),
            intArrayOf(2, 3), intArrayOf(2, 0), intArrayOf(), intArrayOf(2, 1),
            intArrayOf(1, 3), intArrayOf(1, 0), intArrayOf(0, 3), intArrayOf(),
        )
        val SADDLE_5_IN = intArrayOf(3, 2, 1, 0)
        val SADDLE_5_OUT = intArrayOf(3, 0, 1, 2)
        val SADDLE_10_IN = intArrayOf(0, 3, 2, 1)
        val SADDLE_10_OUT = intArrayOf(0, 1, 2, 3)
    }
}

// All morph outlines, built once per process so playback does no heavy work.
private val morphFrames: List<Pair<Path, Offset>> by lazy {
    val engine = GooEngine()
    List(MORPH_STEPS) { i ->
        val t = MORPH_START + (MORPH_END - MORPH_START) * i / (MORPH_STEPS - 1)
        val k = clamp((t - .3f) / 2.05f)
        engine.goo(smooth((k - .04f) / .58f), PI_F / 4 * easeInOutCubic(k / .56f))
    }
}

/**
 * Logo → "Crescendo" wordmark intro (white on pitch black).
 * [onFinished] fires once the animation has played (plus a short hold).
 */
@Composable
fun CrescendoIntro(
    modifier: Modifier = Modifier.fillMaxSize(),
    onFinished: (() -> Unit)? = null,
) {
    // Plays only once; after that (for example after rotation) the finished wordmark is shown.
    var played by rememberSaveable { mutableStateOf(false) }
    var frame by remember {
        mutableStateOf(if (played) Frame(t = 10f, e = 1f, mor = 1f, w = 1f) else Frame())
    }
    val finished by rememberUpdatedState(onFinished)

    val logoPath = remember { parse(LOGO) }
    val cPath = remember { parse(C_PATH) }
    val restPaths = remember { REST.map(::parse) }
    val lengths = remember { restPaths.map(::lengthOf) }
    val total = remember { lengths.sum() }
    val firstNodes = remember { PathParser().parsePathString(REST[0]).toNodes() }

    LaunchedEffect(Unit) {
        if (played) {
            finished?.invoke()
            return@LaunchedEffect
        }
        // The logo stays on screen while the outlines are prepared.
        val morph = withContext(Dispatchers.Default) { morphFrames }
        var last = withFrameNanos { it }
        var clock = 0f
        while (true) {
            val now = withFrameNanos { it }
            /* the still mark passes quickly, the writing at an easy pace; a late frame never makes the pen leap */
            val step = ((now - last) / 1e9f).coerceAtMost(.034f)
            last = now
            clock += step * if (clock < MORPH_START) 1.6f else .92f
            val t = max(0f, clock - HOLD)
            val k = clamp((t - .3f) / 2.05f)
            val e = easeInOutCubic((t - .3f) / 2.6f)
            val mor = smooth((k - .04f) / .58f)
            val w = easeInOutSine((t - 1.25f) / 2.15f)

            frame = if (t > 0f && mor < 1f) {
                val position = (t - MORPH_START) / (MORPH_END - MORPH_START)
                val (path, tip) = morph[(clamp(position) * (MORPH_STEPS - 1)).roundToInt()]
                Frame(t, e, mor, w, tip, path)
            } else {
                Frame(t, e, mor, w)
            }
            if (w >= 1f && e >= 1f) break
        }
        played = true
        delay(40)
        finished?.invoke()
    }

    /* three dots blink while the mark waits, then melt away as the writing starts */
    val waiting by animateFloatAsState(if (frame.t == 0f) 1f else 0f, tween(420), label = "dots")
    Box(modifier.background(Bg)) {
    Canvas(Modifier.fillMaxSize()) {
        val f = frame
        val s = min(size.width / 1650f, size.height / 400f)
        val anchorX = 147f + (1568f / 2 - 147f) * f.e
        val anchorY = 179f + (359f / 2 - 179f) * f.e

        fun stroke(effect: PathEffect? = null) =
            Stroke(width = 35f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect)

        withTransform({
            translate(size.width / 2 - anchorX * s, size.height / 2 - anchorY * s)
            scale(s, s, Offset.Zero)
        }) {
            if (f.t == 0f) {
                withTransform({
                    translate(147f, 179f)
                    scale(.34f, .34f, Offset.Zero)
                    translate(-966f, -1000.5f)
                }) { drawPath(logoPath, Ink) }
            } else {
                val goo = f.goo
                if (goo != null) drawPath(goo, Ink) else drawPath(cPath, Ink, style = stroke())
            }

            var done = f.w * total
            for (i in restPaths.indices) {
                val length = lengths[i]
                val v = min(length, done)
                done -= length
                if (v <= 0f) continue

                var path = restPaths[i]
                if (i == 0 && (abs(f.tip.x) > 0f || abs(f.tip.y) > 0f)) {
                    // Keep the first stroke attached to the moving end of the C.
                    val nodes = firstNodes.toMutableList()
                    nodes[0] = PathNode.MoveTo(133f + f.tip.x, 280f + f.tip.y)
                    nodes[1] = PathNode.CurveTo(
                        192f + f.tip.x, 280f + f.tip.y, 230f, 245f, 247f, 195f,
                    )
                    path = nodes.toPath()
                }
                val dash = PathEffect.dashPathEffect(floatArrayOf(v, length + 400f), 0f)
                drawPath(path, Ink, style = stroke(dash))
            }
        }
    }
        if (waiting > 0f) {
            val blink by rememberInfiniteTransition(label = "blink").animateFloat(
                0f, 3f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "blinkAt",
            )
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp)
                    .graphicsLayer { alpha = waiting; scaleX = 2f - waiting; scaleY = scaleX }
                    .blur(10.dp * (1f - waiting), BlurredEdgeTreatment.Unbounded),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                repeat(3) { i ->
                    Box(Modifier.size(7.dp).graphicsLayer { alpha = if (blink.toInt() == i) 1f else .25f }.background(Ink, CircleShape))
                }
            }
        }
    }
}
