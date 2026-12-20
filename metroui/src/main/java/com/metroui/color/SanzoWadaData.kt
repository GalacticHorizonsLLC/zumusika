package com.metroui.color

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

@Immutable
data class SanzoColor(
    val index: Int,
    val group: Char,
    val name: String,
    val slug: String,
    val hex: String,
    val color: Color,
    val rgb: Triple<Int, Int, Int>,
    val cmyk: List<Int>,
    val combinationIds: List<Int>
) {
    val onColor: Color
        get() = if (color.luminance() > 0.45f) Color.Black else Color.White
}

enum class SanzoCombinationType {
    Duo, Trio, Quartet;
    companion object {
        fun fromSize(size: Int): SanzoCombinationType = when (size) {
            2 -> Duo
            3 -> Trio
            else -> Quartet
        }
    }
}

@Immutable
data class SanzoCombination(
    val id: Int,
    val type: SanzoCombinationType,
    val colors: List<SanzoColor>
)

/**
 * Complete 159-color, 348-combination catalog from Sanzo Wada's
 * "A Dictionary of Color Combinations" (via https://sanzo-wada.dmbk.io/).
 */
object SanzoWadaCatalog {
    val colors: List<SanzoColor> = listOf(
        SanzoColor(1, 'a', "Hermosa Pink", "hermosa-pink", "#ffb3f0", Color(0xFFFFB3F0L), Triple(255, 179, 240), listOf(0, 30, 6, 0), listOf(176, 227, 273)),
        SanzoColor(2, 'a', "Corinthian Pink", "corinthian-pink", "#ffa6d9", Color(0xFFFFA6D9L), Triple(255, 166, 217), listOf(0, 35, 15, 0), listOf(27, 43, 87, 97, 128, 169, 174, 206, 246, 254, 264, 342)),
        SanzoColor(3, 'a', "Cameo Pink", "cameo-pink", "#e6adcf", Color(0xFFE6ADCFL), Triple(230, 173, 207), listOf(10, 32, 19, 0), listOf(101, 105, 116, 120, 165, 231)),
        SanzoColor(4, 'a', "Fawn", "fawn", "#d1b0b3", Color(0xFFD1B0B3L), Triple(209, 176, 179), listOf(18, 31, 30, 0), listOf(18, 125, 308)),
        SanzoColor(5, 'a', "Light Brown Drab", "light-brown-drab", "#b08699", Color(0xFFB08699L), Triple(176, 134, 153), listOf(8, 30, 20, 25), listOf(35, 68, 185, 191, 223, 239, 244, 268, 285, 321)),
        SanzoColor(6, 'a', "Coral Red", "coral-red", "#ff7399", Color(0xFFFF7399L), Triple(255, 115, 153), listOf(0, 55, 40, 0), listOf(92, 123, 320, 332)),
        SanzoColor(7, 'a', "Fresh Color", "fresh-color", "#ff788c", Color(0xFFFF788CL), Triple(255, 120, 140), listOf(0, 53, 45, 0), listOf(240)),
        SanzoColor(8, 'a', "Grenadine Pink", "grenadine-pink", "#ff616b", Color(0xFFFF616BL), Triple(255, 97, 107), listOf(0, 62, 58, 0), listOf(6, 21, 112, 166, 193, 201, 230, 300, 315, 341)),
        SanzoColor(9, 'a', "Eosine Pink", "eosine-pink", "#ff5ec4", Color(0xFFFF5EC4L), Triple(255, 94, 196), listOf(0, 63, 23, 0), listOf(34, 59, 90, 108, 134, 153, 197, 242, 248, 276, 287, 314, 327, 336)),
        SanzoColor(10, 'a', "Spinel Red", "spinel-red", "#ff4dc9", Color(0xFFFF4DC9L), Triple(255, 77, 201), listOf(0, 70, 21, 0), listOf(14, 147, 165, 184, 195, 224, 277)),
        SanzoColor(11, 'a', "Old Rose", "old-rose", "#d94d99", Color(0xFFD94D99L), Triple(217, 77, 153), listOf(15, 70, 40, 0), listOf(55, 162, 260, 265)),
        SanzoColor(12, 'a', "Eugenia Red | A", "eugenia-red-a", "#ed3d66", Color(0xFFED3D66L), Triple(237, 61, 102), listOf(7, 76, 60, 0), listOf(284)),
        SanzoColor(13, 'a', "Eugenia Red | B", "eugenia-red-b", "#e62e73", Color(0xFFE62E73L), Triple(230, 46, 115), listOf(0, 80, 50, 10), listOf(17, 77, 252, 262, 270, 280, 282, 325)),
        SanzoColor(14, 'a', "Raw Sienna", "raw-sienna", "#b85e00", Color(0xFFB85E00L), Triple(184, 94, 0), listOf(18, 58, 100, 12), listOf(3, 13, 33, 70, 86, 130, 131, 182, 243, 247, 252, 255, 268, 269, 279, 293, 298, 319, 327)),
        SanzoColor(15, 'a', "Vinaceous Tawny", "vinaceous-tawny", "#c74300", Color(0xFFC74300L), Triple(199, 67, 0), listOf(17, 72, 100, 6), listOf(40, 85, 244)),
        SanzoColor(16, 'a', "Jasper Red", "jasper-red", "#fa2b00", Color(0xFFFA2B00L), Triple(250, 43, 0), listOf(2, 83, 100, 0), listOf(155, 194, 216, 219)),
        SanzoColor(17, 'a', "Spectrum Red", "spectrum-red", "#f20000", Color(0xFFF20000L), Triple(242, 0, 0), listOf(5, 100, 100, 0), listOf(257, 266, 301, 322)),
        SanzoColor(18, 'a', "Red Orange", "red-orange", "#e81900", Color(0xFFE81900L), Triple(232, 25, 0), listOf(9, 90, 100, 0), listOf(31, 164, 179, 241, 264)),
        SanzoColor(19, 'a', "Etruscan Red", "etruscan-red", "#c9303e", Color(0xFFC9303EL), Triple(201, 48, 62), listOf(16, 80, 74, 6), listOf(25, 47, 97, 137, 152, 185, 275)),
        SanzoColor(20, 'a', "Burnt Sienna", "burnt-sienna", "#a93400", Color(0xFFA93400L), Triple(169, 52, 0), listOf(22, 76, 100, 15), listOf(198, 242, 263, 285, 286, 297, 312, 333, 343)),
        SanzoColor(21, 'a', "Ochre Red", "ochre-red", "#a7374b", Color(0xFFA7374BL), Triple(167, 55, 75), listOf(18, 73, 63, 20), listOf(199, 283)),
        SanzoColor(22, 'a', "Scarlet", "scarlet", "#d50c42", Color(0xFFD50C42L), Triple(213, 12, 66), listOf(10, 95, 72, 7), listOf(136, 308, 332)),
        SanzoColor(23, 'a', "Carmine", "carmine", "#d60036", Color(0xFFD60036L), Triple(214, 0, 54), listOf(0, 100, 75, 16), listOf(39, 117, 122, 154, 225, 232, 307, 313)),
        SanzoColor(24, 'a', "Indian Lake", "indian-lake", "#cc1a97", Color(0xFFCC1A97L), Triple(204, 26, 151), listOf(12, 89, 35, 9), listOf(299, 331)),
        SanzoColor(25, 'a', "Rosolanc Purple", "rosolanc-purple", "#b319ab", Color(0xFFB319ABL), Triple(179, 25, 171), listOf(30, 90, 33, 0), listOf(48, 144, 170, 204, 277, 346)),
        SanzoColor(26, 'a', "Pomegranite Purple", "pomegranite-purple", "#b90078", Color(0xFFB90078L), Triple(185, 0, 120), listOf(23, 100, 50, 6), listOf(220, 271)),
        SanzoColor(27, 'a', "Hydrangea Red", "hydrangea-red", "#9e194d", Color(0xFF9E194DL), Triple(158, 25, 77), listOf(38, 90, 70, 0), listOf(142)),
        SanzoColor(28, 'a', "Brick Red", "brick-red", "#a32100", Color(0xFFA32100L), Triple(163, 33, 0), listOf(22, 84, 100, 18), listOf(37, 108, 246, 322, 328)),
        SanzoColor(29, 'a', "Carmine Red", "carmine-red", "#a10b2b", Color(0xFFA10B2BL), Triple(161, 11, 43), listOf(25, 95, 80, 16), listOf(35, 51, 104, 130, 181, 200, 221, 228, 233, 237, 245, 338)),
        SanzoColor(30, 'a', "Pompeian Red", "pompeian-red", "#a90636", Color(0xFFA90636L), Triple(169, 6, 54), listOf(18, 97, 74, 19), listOf(30, 71, 120, 212, 311, 324)),
        SanzoColor(31, 'a', "Red", "red", "#a10045", Color(0xFFA10045L), Triple(161, 0, 69), listOf(30, 100, 70, 10), listOf(251, 261)),
        SanzoColor(32, 'a', "Brown", "brown", "#6c2b11", Color(0xFF6C2B11L), Triple(108, 43, 17), listOf(35, 74, 90, 35), listOf(110, 121, 145, 161)),
        SanzoColor(33, 'a', "Hay's Russet", "hays-russet", "#681916", Color(0xFF681916L), Triple(104, 25, 22), listOf(37, 85, 87, 35), listOf(58, 82, 95, 152, 186, 231, 249, 304, 314, 336, 345)),
        SanzoColor(34, 'a', "Vandyke Red", "vandyke-red", "#740909", Color(0xFF740909L), Triple(116, 9, 9), listOf(32, 95, 95, 33), listOf(16, 133, 147, 316, 335)),
        SanzoColor(35, 'a', "Pansy Purple", "pansy-purple", "#6f0043", Color(0xFF6F0043L), Triple(111, 0, 67), listOf(34, 100, 60, 34), listOf(157, 273)),
        SanzoColor(36, 'a', "Pale Burnt Lake", "pale-burnt-lake", "#730f1f", Color(0xFF730F1FL), Triple(115, 15, 31), listOf(25, 90, 80, 40), listOf(124, 171, 177, 205, 217, 258, 269, 283)),
        SanzoColor(37, 'a', "Violet Red", "violet-red", "#3d0079", Color(0xFF3D0079L), Triple(61, 0, 121), listOf(75, 100, 50, 5), listOf(9)),
        SanzoColor(38, 'a', "Vistoris Lake", "vistoris-lake", "#5c2c45", Color(0xFF5C2C45L), Triple(92, 44, 69), listOf(40, 71, 55, 40), listOf(63, 91, 165, 226, 290, 337)),
        SanzoColor(39, 'b', "Sulpher Yellow", "sulpher-yellow", "#f5f5b8", Color(0xFFF5F5B8L), Triple(245, 245, 184), listOf(4, 4, 28, 0), listOf(52, 72, 80, 104, 132, 135, 151, 208, 246, 254, 270, 294, 296, 310, 315, 320, 321, 326)),
        SanzoColor(40, 'b', "Pale Lemon Yellow", "pale-lemon-yellow", "#fff59e", Color(0xFFFFF59EL), Triple(255, 245, 158), listOf(0, 4, 38, 0), listOf(3, 31, 60, 76, 99, 109, 111, 169, 185, 195, 203, 228, 241, 261, 272, 281, 290, 292, 336)),
        SanzoColor(41, 'b', "Naples Yellow", "naples-yellow", "#faed8f", Color(0xFFFAED8FL), Triple(250, 237, 143), listOf(2, 7, 44, 0), listOf(14, 115, 166, 193, 303, 325)),
        SanzoColor(42, 'b', "Ivory Buff", "ivory-buff", "#ebd999", Color(0xFFEBD999L), Triple(235, 217, 153), listOf(8, 15, 40, 0), listOf(11, 50, 94, 102, 126, 178, 184, 190, 209, 214, 235, 243, 262, 266, 301, 343)),
        SanzoColor(43, 'b', "Seashell Pink", "seashell-pink", "#ffcfc4", Color(0xFFFFCFC4L), Triple(255, 207, 196), listOf(0, 19, 23, 0), listOf(45, 84, 88, 113, 150, 176, 194, 276, 334)),
        SanzoColor(44, 'b', "Light Pinkish Cinnamon", "light-pinkish-cinnamon", "#ffbf99", Color(0xFFFFBF99L), Triple(255, 191, 153), listOf(0, 25, 40, 0), listOf(317)),
        SanzoColor(45, 'b', "Pinkish Cinnamon", "pinkish-cinnamon", "#f2ad78", Color(0xFFF2AD78L), Triple(242, 173, 120), listOf(5, 32, 53, 0), listOf(78, 161, 175, 232, 258, 263, 292, 305, 310)),
        SanzoColor(46, 'b', "Cinnamon Buff", "cinnamon-buff", "#ffbf6e", Color(0xFFFFBF6EL), Triple(255, 191, 110), listOf(0, 25, 57, 0), listOf(23, 127, 137, 180, 210, 234, 246, 323, 344)),
        SanzoColor(47, 'b', "Cream Yellow", "cream-yellow", "#ffb852", Color(0xFFFFB852L), Triple(255, 184, 82), listOf(0, 28, 68, 0), listOf(122, 192, 215, 226, 267, 278, 294, 295, 300, 302, 304, 311, 329, 342)),
        SanzoColor(48, 'b', "Golden Yellow", "golden-yellow", "#fa9442", Color(0xFFFA9442L), Triple(250, 148, 66), listOf(2, 42, 74, 0), listOf(26, 81, 132, 138, 140, 179, 206, 229, 309, 315)),
        SanzoColor(49, 'b', "Vinaceous Cinnamon", "vinaceous-cinnamon", "#f59994", Color(0xFFF59994L), Triple(245, 153, 148), listOf(4, 40, 42, 0), listOf(203, 205, 213, 256, 260, 279, 299)),
        SanzoColor(50, 'b', "Ochraceous Salmon", "ochraceous-salmon", "#d99e73", Color(0xFFD99E73L), Triple(217, 158, 115), listOf(15, 38, 55, 0), listOf(32, 71, 121, 186, 217, 220, 223, 238, 296, 339)),
        SanzoColor(51, 'b', "Isabella Color", "isabella-color", "#c3a55c", Color(0xFFC3A55CL), Triple(195, 165, 92), listOf(15, 28, 60, 10), listOf(4, 12, 241, 292)),
        SanzoColor(52, 'b', "Maple", "maple", "#c2975a", Color(0xFFC2975AL), Triple(194, 151, 90), listOf(5, 26, 56, 20), listOf(282)),
        SanzoColor(53, 'b', "Olive Buff", "olive-buff", "#bcd382", Color(0xFFBCD382L), Triple(188, 211, 130), listOf(16, 6, 42, 12), listOf(83, 175, 200, 330, 348)),
        SanzoColor(54, 'b', "Ecru", "ecru", "#c0b490", Color(0xFFC0B490L), Triple(192, 180, 144), listOf(20, 25, 40, 6), listOf(167, 249, 275, 279, 292, 302, 317, 327)),
        SanzoColor(55, 'b', "Yellow", "yellow", "#ffff00", Color(0xFFFFFF00L), Triple(255, 255, 0), listOf(0, 0, 100, 0), listOf(22, 62, 68, 154, 240, 251, 295, 313)),
        SanzoColor(56, 'b', "Lemon Yellow", "lemon-yellow", "#f2ff26", Color(0xFFF2FF26L), Triple(242, 255, 38), listOf(5, 0, 85, 0), listOf(45, 123, 138, 158, 168, 173, 189, 210, 253, 259, 289, 298, 306, 317, 333)),
        SanzoColor(57, 'b', "Apricot Yellow", "apricot-yellow", "#ffe600", Color(0xFFFFE600L), Triple(255, 230, 0), listOf(0, 10, 100, 0), listOf(107, 129, 163, 198, 213, 247, 265, 284, 305, 319)),
        SanzoColor(58, 'b', "Pyrite Yellow", "pyrite-yellow", "#c4bf33", Color(0xFFC4BF33L), Triple(196, 191, 51), listOf(23, 25, 80, 0), listOf(239, 250, 255, 287)),
        SanzoColor(59, 'b', "Olive Ocher", "olive-ocher", "#d1bd19", Color(0xFFD1BD19L), Triple(209, 189, 25), listOf(18, 26, 90, 0), listOf(66, 148, 149, 156, 157, 249, 278)),
        SanzoColor(60, 'b', "Yellow Ocher", "yellow-ocher", "#e0b81f", Color(0xFFE0B81FL), Triple(224, 184, 31), listOf(12, 28, 88, 0), listOf(42, 96, 118, 124, 126, 191, 222, 325)),
        SanzoColor(61, 'b', "Orange Yellow", "orange-yellow", "#ffab00", Color(0xFFFFAB00L), Triple(255, 171, 0), listOf(0, 33, 100, 0), listOf(114, 148, 153, 164, 170, 257, 286, 338)),
        SanzoColor(62, 'b', "Yellow Orange", "yellow-orange", "#ff8c00", Color(0xFFFF8C00L), Triple(255, 140, 0), listOf(0, 45, 100, 0), listOf(2, 53, 89, 151, 171, 209, 222, 235, 267, 288, 297, 312, 319, 335)),
        SanzoColor(63, 'b', "Apricot Orange", "apricot-orange", "#ff7340", Color(0xFFFF7340L), Triple(255, 115, 64), listOf(0, 55, 75, 0), listOf(211, 253, 309, 328)),
        SanzoColor(64, 'b', "Orange", "orange", "#ff5200", Color(0xFFFF5200L), Triple(255, 82, 0), listOf(0, 68, 100, 0), listOf(7, 46, 141, 144, 149, 256, 272)),
        SanzoColor(65, 'b', "Peach Red", "peach-red", "#ff3319", Color(0xFFFF3319L), Triple(255, 51, 25), listOf(0, 80, 90, 0), listOf(115, 250, 274, 285, 298, 303, 326, 340)),
        SanzoColor(66, 'b', "English Red", "english-red", "#de4500", Color(0xFFDE4500L), Triple(222, 69, 0), listOf(13, 73, 100, 0), listOf(1, 131, 190, 308, 339)),
        SanzoColor(67, 'b', "Cinnamon Rufous", "cinnamon-rufous", "#c2612c", Color(0xFFC2612CL), Triple(194, 97, 44), listOf(20, 60, 82, 5), listOf(8, 10, 103, 158, 172, 204, 206)),
        SanzoColor(68, 'b', "Orange Rufous", "orange-rufous", "#c05200", Color(0xFFC05200L), Triple(192, 82, 0), listOf(18, 65, 100, 8), listOf(91, 102, 222)),
        SanzoColor(69, 'b', "Sulphine Yellow", "sulphine-yellow", "#baa600", Color(0xFFBAA600L), Triple(186, 166, 0), listOf(24, 32, 100, 4), listOf(36, 65, 142, 160, 252)),
        SanzoColor(70, 'b', "Khaki", "khaki", "#b68400", Color(0xFFB68400L), Triple(182, 132, 0), listOf(24, 45, 100, 6), listOf(129, 146, 159, 236, 248)),
        SanzoColor(71, 'b', "Citron Yellow", "citron-yellow", "#a6d40d", Color(0xFFA6D40DL), Triple(166, 212, 13), listOf(35, 17, 95, 0), listOf(40, 87, 145, 150, 153, 196, 305, 323)),
        SanzoColor(72, 'b', "Citrine", "citrine", "#a3ad00", Color(0xFFA3AD00L), Triple(163, 173, 0), listOf(36, 32, 100, 0), listOf(59, 93, 132, 133, 262)),
        SanzoColor(73, 'b', "Buffy Citrine", "buffy-citrine", "#888d2a", Color(0xFF888D2AL), Triple(136, 141, 42), listOf(42, 40, 82, 8), listOf(100, 177, 233)),
        SanzoColor(74, 'b', "Dark Citrine", "dark-citrine", "#7e8743", Color(0xFF7E8743L), Triple(126, 135, 67), listOf(38, 34, 67, 20), listOf(10, 41, 274, 304)),
        SanzoColor(75, 'b', "Light Grayish Olive", "light-grayish-olive", "#76844e", Color(0xFF76844EL), Triple(118, 132, 78), listOf(43, 36, 62, 19), listOf(107, 184)),
        SanzoColor(76, 'b', "Krongbergs Green", "krongbergs-green", "#759243", Color(0xFF759243L), Triple(117, 146, 67), listOf(48, 35, 70, 12), listOf(29)),
        SanzoColor(77, 'b', "Olive", "olive", "#718600", Color(0xFF718600L), Triple(113, 134, 0), listOf(48, 38, 100, 15), listOf(96, 201, 254, 258, 277, 310, 334)),
        SanzoColor(78, 'b', "Orange Citrine", "orange-citrine", "#8c6510", Color(0xFF8C6510L), Triple(140, 101, 16), listOf(28, 48, 92, 24), listOf(212, 342)),
        SanzoColor(79, 'b', "Sudan Brown", "sudan-brown", "#9b5348", Color(0xFF9B5348L), Triple(155, 83, 72), listOf(25, 60, 65, 19), listOf(207, 214, 273)),
        SanzoColor(80, 'b', "Olive Green", "olive-green", "#58771e", Color(0xFF58771EL), Triple(88, 119, 30), listOf(56, 40, 85, 22), listOf(66, 243, 270, 297)),
        SanzoColor(81, 'b', "Light Brownish Olive", "light-brownish-olive", "#706934", Color(0xFF706934L), Triple(112, 105, 52), listOf(42, 46, 73, 24), listOf(199, 318)),
        SanzoColor(82, 'b', "Deep Grayish Olive", "deep-grayish-olive", "#505423", Color(0xFF505423L), Triple(80, 84, 35), listOf(50, 48, 78, 37), listOf(146, 343)),
        SanzoColor(83, 'b', "Pale Raw Umber", "pale-raw-umber", "#5e4017", Color(0xFF5E4017L), Triple(94, 64, 23), listOf(46, 63, 87, 32), listOf(26, 73, 160, 234, 296)),
        SanzoColor(84, 'b', "Sepia", "sepia", "#503d00", Color(0xFF503D00L), Triple(80, 61, 0), listOf(48, 60, 100, 40), listOf(24, 288)),
        SanzoColor(85, 'b', "Madder Brown", "madder-brown", "#651300", Color(0xFF651300L), Triple(101, 19, 0), listOf(36, 88, 100, 38), listOf(28, 79, 98, 173, 237, 275, 323)),
        SanzoColor(86, 'b', "Mars Brown Tobacco", "mars-brown-tobacco", "#522000", Color(0xFF522000L), Triple(82, 32, 0), listOf(39, 76, 100, 47), listOf(19)),
        SanzoColor(87, 'b', "Vandyke Brown", "vandyke-brown", "#362304", Color(0xFF362304L), Triple(54, 35, 4), listOf(56, 71, 97, 52), listOf(110, 113, 118, 182, 192, 328)),
        SanzoColor(88, 'c', "Turquoise Green", "turquoise-green", "#b5ffc2", Color(0xFFB5FFC2L), Triple(181, 255, 194), listOf(29, 0, 24, 0), listOf(36, 74, 147, 163, 173, 202, 223, 230, 263, 272, 285, 293, 300, 305, 317, 346)),
        SanzoColor(89, 'c', "Glaucous Green", "glaucous-green", "#b3e8c2", Color(0xFFB3E8C2L), Triple(179, 232, 194), listOf(30, 9, 24, 0), listOf(7, 150, 171, 207, 239, 260)),
        SanzoColor(90, 'c', "Dark Greenish Glaucous", "dark-greenish-glaucous", "#b3d9a3", Color(0xFFB3D9A3L), Triple(179, 217, 163), listOf(30, 15, 36, 0), listOf(264, 311)),
        SanzoColor(91, 'c', "Yellow Green", "yellow-green", "#a6ff47", Color(0xFFA6FF47L), Triple(166, 255, 71), listOf(35, 0, 72, 0), listOf(111, 141, 276, 326, 334)),
        SanzoColor(92, 'c', "Light Green Yellow", "light-green-yellow", "#bdf226", Color(0xFFBDF226L), Triple(189, 242, 38), listOf(26, 5, 85, 0), listOf(61, 289, 291, 311, 346)),
        SanzoColor(93, 'c', "Night Green", "night-green", "#7aff00", Color(0xFF7AFF00L), Triple(122, 255, 0), listOf(52, 0, 100, 0), listOf(19, 32, 158, 326)),
        SanzoColor(94, 'c', "Olive Yellow", "olive-yellow", "#99b333", Color(0xFF99B333L), Triple(153, 179, 51), listOf(40, 30, 80, 0), listOf(124, 211, 265, 347)),
        SanzoColor(95, 'c', "Artemesia Green", "artemesia-green", "#65a98f", Color(0xFF65A98FL), Triple(101, 169, 143), listOf(57, 28, 39, 8), listOf(293, 312)),
        SanzoColor(96, 'c', "Andover Green", "andover-green", "#5c8a73", Color(0xFF5C8A73L), Triple(92, 138, 115), listOf(60, 40, 50, 10), listOf(244, 346)),
        SanzoColor(97, 'c', "Rainette Green", "rainette-green", "#85b857", Color(0xFF85B857L), Triple(133, 184, 87), listOf(42, 20, 62, 10), listOf(73, 162, 188, 266, 301)),
        SanzoColor(98, 'c', "Chromium Green", "chromium-green", "#66ab56", Color(0xFF66AB56L), Triple(102, 171, 86), listOf(50, 16, 58, 20), listOf(105, 200, 219, 283)),
        SanzoColor(99, 'c', "Pistachio Green", "pistachio-green", "#56aa69", Color(0xFF56AA69L), Triple(86, 170, 105), listOf(64, 29, 56, 6), listOf(127, 137)),
        SanzoColor(100, 'c', "Sea Green", "sea-green", "#33ff7d", Color(0xFF33FF7DL), Triple(51, 255, 125), listOf(80, 0, 51, 0), listOf(17, 21, 58, 86, 133, 250, 260, 284, 291, 340, 347)),
        SanzoColor(101, 'c', "Benzol Green", "benzol-green", "#00d973", Color(0xFF00D973L), Triple(0, 217, 115), listOf(100, 15, 55, 0), listOf(15, 54, 92, 122, 155, 247, 266, 267, 281, 304, 306)),
        SanzoColor(102, 'c', "Light Porcelain Green", "light-porcelain-green", "#23c17c", Color(0xFF23C17CL), Triple(35, 193, 124), listOf(86, 22, 50, 3), listOf(44, 193, 328)),
        SanzoColor(103, 'c', "Green", "green", "#40c945", Color(0xFF40C945L), Triple(64, 201, 69), listOf(75, 21, 73, 0), listOf(198, 216, 293)),
        SanzoColor(104, 'c', "Dull Viridian Green", "dull-viridian-green", "#19cc33", Color(0xFF19CC33L), Triple(25, 204, 51), listOf(90, 20, 80, 0), listOf(136, 256, 306, 316)),
        SanzoColor(105, 'c', "Oil Green", "oil-green", "#6ea900", Color(0xFF6EA900L), Triple(110, 169, 0), listOf(53, 28, 100, 8), listOf(245, 299, 320)),
        SanzoColor(106, 'c', "Diamine Green", "diamine-green", "#1b8e13", Color(0xFF1B8E13L), Triple(27, 142, 19), listOf(87, 32, 91, 18), listOf(38, 146, 217, 242, 251, 313)),
        SanzoColor(107, 'c', "Cossack Green", "cossack-green", "#328e13", Color(0xFF328E13L), Triple(50, 142, 19), listOf(76, 32, 91, 18), listOf(5, 135, 262, 270, 278, 294, 319, 341, 348)),
        SanzoColor(108, 'c', "Lincoln Green", "lincoln-green", "#405416", Color(0xFF405416L), Triple(64, 84, 22), listOf(60, 48, 86, 37), listOf(70, 121, 203, 210, 280, 290)),
        SanzoColor(109, 'c', "Blackish Olive", "blackish-olive", "#324e2a", Color(0xFF324E2AL), Triple(50, 78, 42), listOf(56, 32, 63, 55), listOf(109, 318, 336)),
        SanzoColor(110, 'c', "Deep Slate Olive", "deep-slate-olive", "#172713", Color(0xFF172713L), Triple(23, 39, 19), listOf(76, 60, 80, 62), listOf(189, 229, 268, 303, 310, 321, 332, 341, 342, 348)),
        SanzoColor(111, 'd', "Nile Blue", "nile-blue", "#bfffe6", Color(0xFFBFFFE6L), Triple(191, 255, 230), listOf(25, 0, 10, 0), listOf(25, 250, 268, 302, 306, 330, 345)),
        SanzoColor(112, 'd', "Pale King's Blue", "pale-kings-blue", "#abf5ed", Color(0xFFABF5EDL), Triple(171, 245, 237), listOf(33, 4, 7, 0), listOf(16, 49, 72, 75, 167, 196, 213, 234, 287)),
        SanzoColor(113, 'd', "Light Glaucous Blue", "light-glaucous-blue", "#a6e6db", Color(0xFFA6E6DBL), Triple(166, 230, 219), listOf(35, 10, 14, 0), listOf(54, 93, 119, 152, 178, 204, 227, 320, 339, 341)),
        SanzoColor(114, 'd', "Salvia Blue", "salvia-blue", "#96bfe6", Color(0xFF96BFE6L), Triple(150, 191, 230), listOf(41, 25, 10, 0), listOf(29, 129, 135, 139, 142, 188, 209, 212, 237, 272, 294, 321, 330)),
        SanzoColor(115, 'd', "Cobalt Green", "cobalt-green", "#94ff94", Color(0xFF94FF94L), Triple(148, 255, 148), listOf(42, 0, 42, 0), listOf(156, 188, 201, 202, 230, 271, 281, 282, 290, 291, 308, 333)),
        SanzoColor(116, 'd', "Calamine BLue", "calamine-blue", "#80ffcc", Color(0xFF80FFCCL), Triple(128, 255, 204), listOf(50, 0, 20, 0), listOf(20, 41, 65, 159, 176, 255, 261, 287, 291, 300)),
        SanzoColor(117, 'd', "Venice Green", "venice-green", "#6bffb3", Color(0xFF6BFFB3L), Triple(107, 255, 179), listOf(58, 0, 30, 0), listOf(78, 128, 138, 189, 283, 345)),
        SanzoColor(118, 'd', "Cerulian Blue", "cerulian-blue", "#29bdad", Color(0xFF29BDADL), Triple(41, 189, 173), listOf(84, 26, 32, 0), listOf(1, 63, 99, 125, 148, 227, 240, 264)),
        SanzoColor(119, 'd', "Peacock Blue", "peacock-blue", "#00cf91", Color(0xFF00CF91L), Triple(0, 207, 145), listOf(100, 19, 43, 0), listOf(131, 286)),
        SanzoColor(120, 'd', "Green Blue", "green-blue", "#2dbc94", Color(0xFF2DBC94L), Triple(45, 188, 148), listOf(82, 24, 40, 3), listOf(12, 74, 79, 178, 208, 252, 259, 271, 330)),
        SanzoColor(121, 'd', "Olympic Blue", "olympic-blue", "#4f8fe6", Color(0xFF4F8FE6L), Triple(79, 143, 230), listOf(69, 44, 10, 0), listOf(44, 67, 157, 194, 231, 274, 324)),
        SanzoColor(122, 'd', "Blue", "blue", "#0d75ff", Color(0xFF0D75FFL), Triple(13, 117, 255), listOf(95, 54, 0, 0), listOf(49, 51, 88, 143, 154, 186, 191, 215, 257, 267, 295, 333)),
        SanzoColor(123, 'd', "Antwarp Blue", "antwarp-blue", "#008aa1", Color(0xFF008AA1L), Triple(0, 138, 161), listOf(100, 40, 30, 10), listOf(85, 106, 114, 140, 163, 172, 208, 244, 258, 281, 299, 302, 334)),
        SanzoColor(124, 'd', "Helvetia Blue", "helvetia-blue", "#0057ba", Color(0xFF0057BAL), Triple(0, 87, 186), listOf(100, 62, 19, 10), listOf(39, 48, 161, 187, 218, 259, 312, 347)),
        SanzoColor(125, 'd', "Dark Medici Blue", "dark-medici-blue", "#417777", Color(0xFF417777L), Triple(65, 119, 119), listOf(70, 45, 45, 15), listOf(160, 224, 241, 249)),
        SanzoColor(126, 'd', "Dusky Green", "dusky-green", "#00592e", Color(0xFF00592EL), Triple(0, 89, 46), listOf(100, 30, 64, 50), listOf(94, 219, 225, 278, 284, 318, 332, 338)),
        SanzoColor(127, 'd', "Deep Lyons Blue", "deep-lyons-blue", "#0024cc", Color(0xFF0024CCL), Triple(0, 36, 204), listOf(100, 85, 15, 6), listOf(22, 38, 101, 126, 179, 199, 236, 247, 314, 344)),
        SanzoColor(128, 'd', "Violet Blue", "violet-blue", "#202d85", Color(0xFF202D85L), Triple(32, 45, 133), listOf(85, 79, 38, 16), listOf(75, 83, 89, 98, 125, 233, 286, 289, 297, 309, 339)),
        SanzoColor(129, 'd', "Vandar Poel's Blue", "vandar-poels-blue", "#003e83", Color(0xFF003E83L), Triple(0, 62, 131), listOf(100, 73, 43, 10), listOf(5, 77, 151, 167, 168, 309, 343)),
        SanzoColor(130, 'd', "Dark Tyrian Blue", "dark-tyrian-blue", "#0d2b52", Color(0xFF0D2B52L), Triple(13, 43, 82), listOf(90, 66, 36, 50), listOf(2, 60, 67, 119, 141, 245, 279)),
        SanzoColor(131, 'd', "Dull Violet Black", "dull-violet-black", "#06004f", Color(0xFF06004FL), Triple(6, 0, 79), listOf(95, 100, 38, 50), listOf(95, 106, 145, 265, 277, 289, 295, 331)),
        SanzoColor(132, 'd', "Deep Indigo", "deep-indigo", "#000831", Color(0xFF000831L), Triple(0, 8, 49), listOf(100, 92, 52, 60), listOf(6, 28, 139, 155, 182, 211, 232)),
        SanzoColor(133, 'd', "Deep Slate Green", "deep-slate-green", "#0f261f", Color(0xFF0F261FL), Triple(15, 38, 31), listOf(80, 50, 60, 70), listOf(84, 149, 166, 271, 318, 325)),
        SanzoColor(134, 'e', "Grayish Lavender - A", "grayish-lavender-a", "#b8b8ff", Color(0xFFB8B8FFL), Triple(184, 184, 255), listOf(28, 28, 0, 0), listOf(8, 15, 159, 177, 218, 248, 307)),
        SanzoColor(135, 'e', "Grayish Lavender - B", "grayish-lavender-b", "#bfabcc", Color(0xFFBFABCCL), Triple(191, 171, 204), listOf(25, 33, 20, 0), listOf(47, 56, 174, 187, 235, 327, 329, 338)),
        SanzoColor(136, 'e', "Laelia Pink", "laelia-pink", "#cc85d1", Color(0xFFCC85D1L), Triple(204, 133, 209), listOf(20, 48, 18, 0), listOf(20, 254, 280, 337)),
        SanzoColor(137, 'e', "Lilac", "lilac", "#b875eb", Color(0xFFB875EBL), Triple(184, 117, 235), listOf(28, 54, 8, 0), listOf(143, 162, 282, 347)),
        SanzoColor(138, 'e', "Eupatorium Purple", "eupatorium-purple", "#bf36e0", Color(0xFFBF36E0L), Triple(191, 54, 224), listOf(25, 79, 12, 0), listOf(215, 315, 322)),
        SanzoColor(139, 'e', "Light Mauve", "light-mauve", "#9161f2", Color(0xFF9161F2L), Triple(145, 97, 242), listOf(43, 62, 5, 0), listOf(23, 80, 128, 134, 180, 274, 331)),
        SanzoColor(140, 'e', "Aconite Violet", "aconite-violet", "#9c52f2", Color(0xFF9C52F2L), Triple(156, 82, 242), listOf(39, 68, 5, 0), listOf(43, 64, 90, 187, 220, 257, 269, 301, 307, 324, 344)),
        SanzoColor(141, 'e', "Dull Blue Violet", "dull-blue-violet", "#6e66d4", Color(0xFF6E66D4L), Triple(110, 102, 212), listOf(57, 60, 17, 0), listOf(9, 100)),
        SanzoColor(142, 'e', "Dark Soft Violet", "dark-soft-violet", "#4d52de", Color(0xFF4D52DEL), Triple(77, 82, 222), listOf(70, 68, 13, 0), listOf(64, 127, 197)),
        SanzoColor(143, 'e', "Blue Violet", "blue-violet", "#4733ff", Color(0xFF4733FFL), Triple(71, 51, 255), listOf(72, 80, 0, 0), listOf(116, 175, 196, 322, 345)),
        SanzoColor(144, 'e', "Purple Drab", "purple-drab", "#754260", Color(0xFF754260L), Triple(117, 66, 96), listOf(38, 65, 49, 26), listOf(236)),
        SanzoColor(145, 'e', "Deep Violet / Plumbeous", "deep-violet-plumbeous", "#5c7287", Color(0xFF5C7287L), Triple(92, 114, 135), listOf(61, 52, 43, 7), listOf(183, 192, 218)),
        SanzoColor(146, 'e', "Veronia Purple", "veronia-purple", "#7e3075", Color(0xFF7E3075L), Triple(126, 48, 117), listOf(42, 78, 46, 15), listOf(13, 24, 168, 183)),
        SanzoColor(147, 'e', "Dark Slate Purple", "dark-slate-purple", "#53225c", Color(0xFF53225CL), Triple(83, 34, 92), listOf(64, 85, 60, 10), listOf(225, 248)),
        SanzoColor(148, 'e', "Taupe Brown", "taupe-brown", "#6b2e63", Color(0xFF6B2E63L), Triple(107, 46, 99), listOf(30, 70, 35, 40), listOf(57, 123, 174, 224, 275, 280, 288)),
        SanzoColor(149, 'e', "Violet Carmine", "violet-carmine", "#531745", Color(0xFF531745L), Triple(83, 23, 69), listOf(64, 90, 70, 10), listOf(337)),
        SanzoColor(150, 'e', "Violet", "violet", "#2619d1", Color(0xFF2619D1L), Triple(38, 25, 209), listOf(85, 90, 18, 0), listOf(42, 56, 130, 156, 164, 181, 205, 214, 226, 316, 331, 335)),
        SanzoColor(151, 'e', "Red Violet", "red-violet", "#3400a3", Color(0xFF3400A3L), Triple(52, 0, 163), listOf(76, 100, 25, 15), listOf(4, 37, 134, 136, 170, 172, 183, 316)),
        SanzoColor(152, 'e', "Cotinga Purple", "cotinga-purple", "#340059", Color(0xFF340059L), Triple(52, 0, 89), listOf(66, 100, 42, 40), listOf(61, 181, 238, 253, 307, 329, 348)),
        SanzoColor(153, 'e', "Dusky Madder Violet", "dusky-madder-violet", "#2d0060", Color(0xFF2D0060L), Triple(45, 0, 96), listOf(75, 100, 46, 30), listOf(18, 50, 53, 82, 103, 314)),
        SanzoColor(154, 'f', "White", "white", "#ffffff", Color(0xFFFFFFFFL), Triple(255, 255, 255), listOf(0, 0, 0, 0), listOf(55)),
        SanzoColor(155, 'f', "Neutral Gray", "neutral-gray", "#b5d1cc", Color(0xFFB5D1CCL), Triple(181, 209, 204), listOf(29, 18, 20, 0), listOf(34, 139, 180, 195, 197, 221, 228, 229, 273, 303, 324, 340)),
        SanzoColor(156, 'f', "Mineral Gray", "mineral-gray", "#9fc2b2", Color(0xFF9FC2B2L), Triple(159, 194, 178), listOf(33, 18, 25, 7), listOf(11, 30)),
        SanzoColor(157, 'f', "Warm Gray", "warm-gray", "#9cb29e", Color(0xFF9CB29EL), Triple(156, 178, 158), listOf(37, 28, 36, 3), listOf(69, 76, 81, 143, 169, 238, 259, 261)),
        SanzoColor(158, 'f', "Slate Color", "slate-color", "#1b3644", Color(0xFF1B3644L), Triple(27, 54, 68), listOf(85, 70, 62, 30), listOf(27, 33, 57, 140, 202, 243, 245, 251, 253, 263, 296, 329, 335)),
        SanzoColor(159, 'f', "Black", "black", "#000000", Color(0xFF000000L), Triple(0, 0, 0), listOf(20, 10, 15, 100), listOf(46, 52, 62, 69, 112, 117, 144, 190, 207, 216, 221, 242, 255, 256, 269, 276, 288, 298, 313, 323, 337, 340, 344))
    )

    val colorsBySlug: Map<String, SanzoColor> by lazy { colors.associateBy { it.slug } }
    val colorsByIndex: Map<Int, SanzoColor> by lazy { colors.associateBy { it.index } }

    val combinations: List<SanzoCombination> by lazy {
        val grouped = LinkedHashMap<Int, MutableList<SanzoColor>>(348)
        colors.forEach { swatch ->
            swatch.combinationIds.forEach { cid ->
                grouped.getOrPut(cid) { mutableListOf() }.add(swatch)
            }
        }
        grouped.entries
            .sortedBy { it.key }
            .map { (id, list) ->
                SanzoCombination(id = id, type = SanzoCombinationType.fromSize(list.size), colors = list)
            }
    }

    val combinationsById: Map<Int, SanzoCombination> by lazy { combinations.associateBy { it.id } }
}
