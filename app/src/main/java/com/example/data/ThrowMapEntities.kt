package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.BlendMode
import com.example.domain.ProjectorOrientation
import com.example.domain.ProjectorSpec
import com.example.domain.SavedProjectSetup
import com.example.domain.ScreenPreset
import com.example.domain.ThrowInputMode

@Entity(tableName = "custom_projectors")
data class CustomProjectorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String,
    val resWidth: Int,
    val resHeight: Int,
    val ansiLumens: Int,
    val minThrowRatio: Double,
    val maxThrowRatio: Double,
    val vShiftPercent: Double,
    val hShiftPercent: Double,
) {
    fun toDomain(): ProjectorSpec = ProjectorSpec(
        id = "custom_proj_$id",
        name = name,
        category = category,
        resWidth = resWidth,
        resHeight = resHeight,
        ansiLumens = ansiLumens,
        minThrowRatio = minThrowRatio,
        maxThrowRatio = maxThrowRatio,
        vShiftPercent = vShiftPercent,
        hShiftPercent = hShiftPercent,
        isBuiltIn = false,
        weightKg = 0.0,
        estimatedCageWeightKg = 0.0,
        widthMm = 0.0,
        heightMm = 0.0,
        depthMm = 0.0,
        maxPowerWatts = 0,
        powerVoltageSpec = "--",
        ratedAmps208V = 0.0,
    )
}

@Entity(tableName = "custom_screens")
data class CustomScreenEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val widthMeters: Double,
    val heightMeters: Double,
    val screenGain: Double,
) {
    fun toDomain(): ScreenPreset = ScreenPreset(
        id = "custom_screen_$id",
        name = name,
        widthMeters = widthMeters,
        heightMeters = heightMeters,
        screenGain = screenGain,
        isBuiltIn = false,
    )
}

@Entity(tableName = "saved_projects")
data class SavedProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val venue: String,
    val notes: String,
    val screenWidthMeters: Double,
    val screenHeightMeters: Double,
    val screenGain: Double,
    val projectorId: String,
    val projectorName: String,
    val orientationName: String,
    val cols: Int,
    val rows: Int,
    val blendModeName: String,
    val targetHOverlapPercent: Double,
    val targetVOverlapPercent: Double,
    val activeThrowRatio: Double,
    val useCustomThrowOverride: Boolean,
    val customThrowInputModeName: String,
    val customThrowRatio: Double,
    val customThrowDistanceMeters: Double,
    val mountHeightMeters: Double,
    val updatedAtMillis: Long,
) {
    fun toDomain(): SavedProjectSetup = SavedProjectSetup(
        id = id,
        name = name,
        venue = venue,
        notes = notes,
        screenWidthMeters = screenWidthMeters,
        screenHeightMeters = screenHeightMeters,
        screenGain = screenGain,
        projectorId = projectorId,
        projectorName = projectorName,
        orientation = runCatching { ProjectorOrientation.valueOf(orientationName) }.getOrDefault(ProjectorOrientation.LANDSCAPE),
        cols = cols,
        rows = rows,
        blendMode = runCatching { BlendMode.valueOf(blendModeName) }.getOrDefault(BlendMode.AUTO_FIT),
        targetHOverlapPercent = targetHOverlapPercent,
        targetVOverlapPercent = targetVOverlapPercent,
        activeThrowRatio = activeThrowRatio,
        useCustomThrowOverride = useCustomThrowOverride,
        customThrowInputMode = runCatching { ThrowInputMode.valueOf(customThrowInputModeName) }.getOrDefault(ThrowInputMode.RATIO),
        customThrowRatio = customThrowRatio,
        customThrowDistanceMeters = customThrowDistanceMeters,
        mountHeightMeters = mountHeightMeters,
        updatedAtMillis = updatedAtMillis,
    )
}
