package com.example.calender.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.calender.data.model.CategoryTag
import com.example.calender.data.model.EnergyTag

val BrandBlue = Color(0xFF1A73E8)
val BrandBlueDark = Color(0xFF8AB4F8)
val SageTeal = Color(0xFF0F766E)
val SageTealDark = Color(0xFF5EEAD4)

val LightBg = Color(0xFFF8F9FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF1F3F4)
val LightOnSurface = Color(0xFF1F2328)
val LightOnSurfaceMuted = Color(0xFF5F6368)
val LightHairline = Color(0xFFE3E6EA)

val DarkBg = Color(0xFF121316)
val DarkSurface = Color(0xFF191B1F)
val DarkSurfaceVariant = Color(0xFF24272D)
val DarkOnSurface = Color(0xFFE8EAED)
val DarkOnSurfaceMuted = Color(0xFF9AA0A6)
val DarkHairline = Color(0xFF2D3138)

val WorkAccent = Color(0xFF1A73E8)
val PersonalAccent = Color(0xFFD96B27)
val HealthAccent = Color(0xFF188038)
val BillsAccent = Color(0xFF7E57C2)

val BufferStripe = Color(0xFF70757A)
val MilestoneGold = Color(0xFFB45309)

fun CategoryTag.accentColor(darkTheme: Boolean): Color = when (this) {
    CategoryTag.WORK -> if (darkTheme) Color(0xFF8AB4F8) else WorkAccent
    CategoryTag.PERSONAL -> if (darkTheme) Color(0xFFF49D6E) else PersonalAccent
    CategoryTag.HEALTH -> if (darkTheme) Color(0xFF81C995) else HealthAccent
    CategoryTag.BILLS -> if (darkTheme) Color(0xFFB39DDB) else BillsAccent
}

fun EnergyTag.badgeColor(darkTheme: Boolean): Color = when (this) {
    EnergyTag.HIGH_FOCUS -> if (darkTheme) Color(0xFF8AB4F8) else Color(0xFF1A73E8)
    EnergyTag.SOCIAL -> if (darkTheme) Color(0xFFF28B82) else Color(0xFFC5221F)
    EnergyTag.LOW_ENERGY -> if (darkTheme) Color(0xFF9AA0A6) else Color(0xFF5F6368)
    EnergyTag.NEUTRAL -> if (darkTheme) Color(0xFF9AA0A6) else Color(0xFF5F6368)
}
