package com.example.pdf

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.FileProvider
import com.example.domain.MeasurementUnit
import com.example.domain.ProjectionConfig
import com.example.domain.ProjectionResult
import com.example.domain.StackingMode
import com.example.domain.UnitFormatter
import java.io.File
import java.util.Locale

data class PickedContact(
    val displayName: String?,
    val destination: String,
)

object PdfShareHelper {

    fun createEmailContactPickerIntent(): Intent =
        Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Email.CONTENT_URI).apply {
            type = ContactsContract.CommonDataKinds.Email.CONTENT_TYPE
        }

    fun createPhoneContactPickerIntent(): Intent =
        Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI).apply {
            type = ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE
        }

    fun readPickedContactEmail(context: Context, contactDataUri: Uri): PickedContact? {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Email.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Email.ADDRESS,
        )
        return try {
            context.contentResolver.query(contactDataUri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.DISPLAY_NAME_PRIMARY)
                val emailIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
                val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } else null
                val email = if (emailIdx >= 0) cursor.getString(emailIdx)?.trim()?.takeIf { it.isNotBlank() } else null
                email?.let { PickedContact(displayName = name, destination = it) }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun readPickedContactPhone(context: Context, contactDataUri: Uri): PickedContact? {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        return try {
            context.contentResolver.query(contactDataUri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val phoneIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } else null
                val phone = if (phoneIdx >= 0) cursor.getString(phoneIdx)?.trim()?.takeIf { it.isNotBlank() } else null
                phone?.let { PickedContact(displayName = name, destination = it) }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun buildShareSubject(config: ProjectionConfig): String {
        val projectTitle = config.projectName.ifBlank { "Projection Spec" }
        return "PJ Blend Engineering Spec: $projectTitle"
    }

    fun buildShareSummary(
        config: ProjectionConfig,
        result: ProjectionResult,
        unit: MeasurementUnit,
    ): String {
        val projectTitle = config.projectName.ifBlank { "Projection Spec" }
        val screenDims = "${UnitFormatter.formatLengthCompact(config.screenWidthMeters, unit)} × ${
            UnitFormatter.formatLengthCompact(config.screenHeightMeters, unit)
        }"
        val throwDist = UnitFormatter.formatLength(result.activeThrowMeters, unit, 2)
        val projectorLabel = if (config.projector.isGeneric) {
            "Custom ${config.projector.resWidth}×${config.projector.resHeight}"
        } else {
            config.projector.name
        }
        val blendSummary = if (result.hBlendSeams > 0) {
            " · Blend ${UnitFormatter.formatPercent(result.hBlendPercent)}"
        } else {
            ""
        }
        return buildString {
            appendLine("$projectTitle — PJ Blend Engineering PDF")
            appendLine("Screen: $screenDims · Canvas: ${result.compositeResWidth}×${result.compositeResHeight} px")
            appendLine("Array: ${config.cols}×${config.rows} (${result.totalProjectors}× $projectorLabel)$blendSummary")
            appendLine("Throw: $throwDist (${UnitFormatter.formatRatio(result.activeThrowRatio)}) · Luminance: ${String.format(Locale.US, "%.1f", result.luminanceFootLamberts)} fL")
            val loadText = if (result.hasCompleteRiggedWeight) UnitFormatter.formatWeight(result.totalArrayRiggedWeightKg, unit, 1) else "--"
            val powerText = if (result.hasPowerSpecs) UnitFormatter.formatPowerWithKw(result.totalArrayPowerWatts) else "--"
            append("Total Rigged Load: $loadText · Power: $powerText")
            if (config.stackingMode == StackingMode.SIDE_CONVERGE) {
                appendLine()
                val shiftNote = if (result.hasSideConvergeShiftEstimate) {
                    " · Est. H-Shift ±${UnitFormatter.formatLengthCompact(result.sideConvergeRequiredHShiftMeters, unit)}"
                } else {
                    ""
                }
                append("Side-by-Side Convergence: Horizontal rigging distances measure each pair's average lens position (midpoint)$shiftNote")
            }
        }
    }

    fun sharePdfWithSystemSheet(
        context: Context,
        pdfFile: File,
        config: ProjectionConfig,
        result: ProjectionResult,
        unit: MeasurementUnit,
    ): Boolean {
        val shareUri = getPdfShareUri(context, pdfFile)
        val subject = buildShareSubject(config)
        val summary = buildShareSummary(config, result, unit)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, summary)
            clipData = ClipData.newUri(context.contentResolver, subject, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return launchChooser(context, shareIntent, "Share PDF Specs")
    }

    fun sharePdfToEmailContact(
        context: Context,
        pdfFile: File,
        config: ProjectionConfig,
        result: ProjectionResult,
        unit: MeasurementUnit,
        contact: PickedContact,
    ): Boolean {
        val shareUri = getPdfShareUri(context, pdfFile)
        val subject = buildShareSubject(config)
        val summary = buildShareSummary(config, result, unit)
        val emailIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(contact.destination))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, summary)
            putExtra(Intent.EXTRA_STREAM, shareUri)
            clipData = ClipData.newUri(context.contentResolver, subject, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val recipientLabel = contact.displayName ?: contact.destination
        return launchChooser(context, emailIntent, "Email PDF to $recipientLabel")
    }

    fun sharePdfToPhoneContact(
        context: Context,
        pdfFile: File,
        config: ProjectionConfig,
        result: ProjectionResult,
        unit: MeasurementUnit,
        contact: PickedContact,
    ): Boolean {
        val shareUri = getPdfShareUri(context, pdfFile)
        val subject = buildShareSubject(config)
        val summary = buildShareSummary(config, result, unit)
        val messageIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra("address", contact.destination)
            putExtra("sms_body", summary)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, summary)
            putExtra(Intent.EXTRA_STREAM, shareUri)
            clipData = ClipData.newUri(context.contentResolver, subject, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val recipientLabel = contact.displayName ?: contact.destination
        return launchChooser(context, messageIntent, "Send PDF to $recipientLabel")
    }

    private fun getPdfShareUri(context: Context, pdfFile: File): Uri {
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, pdfFile)
    }

    private fun launchChooser(context: Context, targetIntent: Intent, chooserTitle: String): Boolean {
        return try {
            val chooser = Intent.createChooser(targetIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
