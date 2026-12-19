package com.example.data

import com.example.domain.DefaultCatalog
import com.example.domain.ProjectionConfig
import com.example.domain.ProjectorSpec
import com.example.domain.SavedProjectSetup
import com.example.domain.ScreenPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PresetRepository(private val dao: ThrowMapDao) {

    val allProjectors: Flow<List<ProjectorSpec>> = dao.observeCustomProjectors().map { custom ->
        custom.map { it.toDomain() } + DefaultCatalog.defaultProjectors
    }

    val allScreens: Flow<List<ScreenPreset>> = dao.observeCustomScreens().map { custom ->
        custom.map { it.toDomain() } + DefaultCatalog.defaultScreens
    }

    val savedProjects: Flow<List<SavedProjectSetup>> = dao.observeSavedProjects().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun addCustomProjector(
        name: String,
        category: String,
        resWidth: Int,
        resHeight: Int,
        ansiLumens: Int,
        minThrowRatio: Double,
        maxThrowRatio: Double,
        vShiftPercent: Double,
        hShiftPercent: Double,
    ): ProjectorSpec {
        val id = dao.insertCustomProjector(
            CustomProjectorEntity(
                name = name.trim(),
                category = category.trim().ifEmpty { "Custom" },
                resWidth = resWidth,
                resHeight = resHeight,
                ansiLumens = ansiLumens,
                minThrowRatio = minThrowRatio,
                maxThrowRatio = maxThrowRatio,
                vShiftPercent = vShiftPercent,
                hShiftPercent = hShiftPercent,
            )
        )
        return ProjectorSpec(
            id = "custom_proj_$id",
            name = name.trim(),
            category = category.trim().ifEmpty { "Custom" },
            resWidth = resWidth,
            resHeight = resHeight,
            ansiLumens = ansiLumens,
            minThrowRatio = minThrowRatio,
            maxThrowRatio = maxThrowRatio,
            vShiftPercent = vShiftPercent,
            hShiftPercent = hShiftPercent,
            isBuiltIn = false,
        )
    }

    suspend fun deleteCustomProjector(specId: String) {
        val dbId = specId.removePrefix("custom_proj_").toLongOrNull() ?: return
        dao.deleteCustomProjector(dbId)
    }

    suspend fun addCustomScreen(
        name: String,
        widthMeters: Double,
        heightMeters: Double,
        screenGain: Double,
    ): ScreenPreset {
        val id = dao.insertCustomScreen(
            CustomScreenEntity(
                name = name.trim(),
                widthMeters = widthMeters,
                heightMeters = heightMeters,
                screenGain = screenGain,
            )
        )
        return ScreenPreset(
            id = "custom_screen_$id",
            name = name.trim(),
            widthMeters = widthMeters,
            heightMeters = heightMeters,
            screenGain = screenGain,
            isBuiltIn = false,
        )
    }

    suspend fun deleteCustomScreen(screenId: String) {
        val dbId = screenId.removePrefix("custom_screen_").toLongOrNull() ?: return
        dao.deleteCustomScreen(dbId)
    }

    suspend fun saveSetup(config: ProjectionConfig, setupName: String = config.projectName): Long {
        val encodedProjectorId = if (!config.projector.isGeneric && config.selectedLens != null) {
            "${config.projector.id}|${config.selectedLens.id}"
        } else {
            config.projector.id
        }
        val displayProjectorName = if (!config.projector.isGeneric && config.selectedLens != null) {
            "${config.projector.name} · ${config.selectedLens.model}"
        } else {
            config.projector.name
        }
        return dao.insertSavedProject(
            SavedProjectEntity(
                name = setupName.trim().ifEmpty { "Untitled Rig" },
                venue = config.venueName.trim(),
                notes = config.engineeringNotes.trim(),
                screenWidthMeters = config.screenWidthMeters,
                screenHeightMeters = config.screenHeightMeters,
                screenGain = config.screenGain,
                projectorId = encodedProjectorId,
                projectorName = displayProjectorName,
                orientationName = config.orientation.name,
                cols = config.cols,
                rows = config.rows,
                blendModeName = config.blendMode.name,
                targetHOverlapPercent = config.targetHOverlapPercent,
                targetVOverlapPercent = config.targetVOverlapPercent,
                activeThrowRatio = config.activeThrowRatio,
                useCustomThrowOverride = config.useCustomThrowOverride,
                customThrowInputModeName = config.customThrowInputMode.name,
                customThrowRatio = config.customThrowRatio,
                customThrowDistanceMeters = config.customThrowDistanceMeters,
                mountHeightMeters = config.mountHeightMeters,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteSavedSetup(id: Long) {
        dao.deleteSavedProject(id)
    }
}
