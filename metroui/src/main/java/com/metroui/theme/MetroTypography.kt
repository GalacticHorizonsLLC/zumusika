package com.metroui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.metroui.R

/**
 * Open-source Selawik font family (Windows Phone / Metro type lineage).
 * Maps Light, SemiLight, Regular, SemiBold, and Bold weights directly to
 * the provided Selawik font files.
 */
val SelawikSemiLight = FontWeight(350)

val SelawikFontFamily = FontFamily(
    Font(resId = R.font.selawik_light, weight = FontWeight.Light),
    Font(resId = R.font.selawik_semilight, weight = SelawikSemiLight),
    Font(resId = R.font.selawik_regular, weight = FontWeight.Normal),
    Font(resId = R.font.selawik_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.selawik_bold, weight = FontWeight.Bold)
)

@Immutable
data class MetroTypography(
    val panoramaTitle: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = FontWeight.Light,
        fontSize = 72.sp,
        lineHeight = 76.sp,
        letterSpacing = (-1.6).sp
    ),
    val pageTitle: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = FontWeight.Light,
        fontSize = 46.sp,
        lineHeight = 50.sp,
        letterSpacing = (-1.0).sp
    ),
    val pivotHeader: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = FontWeight.Light,
        fontSize = 42.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.8).sp
    ),
    val panoramaSectionHeader: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = SelawikSemiLight,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    val eyebrow: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.8.sp
    ),
    val sectionHeader: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    val listTitle: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = SelawikSemiLight,
        fontSize = 23.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    val listSubtitle: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    val body: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    val tileCount: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = FontWeight.Light,
        fontSize = 36.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp
    ),
    val tileTitle: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 17.sp
    ),
    val button: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp
    ),
    val appBarLabel: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 15.sp
    ),
    val appBarMenuItem: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    /** Enforces Metro minimum 13sp legibility floor. */
    val caption: TextStyle = TextStyle(
        fontFamily = SelawikFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )
)
