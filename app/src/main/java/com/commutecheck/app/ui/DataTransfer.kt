package com.commutecheck.app.ui

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.commutecheck.app.R
import com.commutecheck.app.data.CommuteBackup
import com.commutecheck.app.data.PreferencesManager
import java.io.File

object DataTransfer {

    fun writeExport(activity: AppCompatActivity, destination: Uri) {
        val json = CommuteBackup.toJson(PreferencesManager(activity).snapshot())
        activity.contentResolver.openOutputStream(destination)?.use { stream ->
            stream.write(json.toByteArray(Charsets.UTF_8))
        } ?: run {
            Toast.makeText(activity, activity.getString(R.string.backup_write_failed), Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(activity, activity.getString(R.string.backup_saved), Toast.LENGTH_SHORT).show()
    }

    fun shareExport(activity: AppCompatActivity) {
        val dir = File(activity.cacheDir, "export").apply { mkdirs() }
        val file = File(dir, "commute-checker-backup.json")
        file.writeText(CommuteBackup.toJson(PreferencesManager(activity).snapshot()))
        val uri = FileProvider.getUriForFile(
            activity,
            "${activity.packageName}.fileprovider",
            file
        )
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("commute-checker-backup.json", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activity.startActivity(Intent.createChooser(send, activity.getString(R.string.share_backup)))
    }

    fun confirmImport(activity: AppCompatActivity, source: Uri, onImported: () -> Unit) {
        val json = activity.contentResolver.openInputStream(source)?.use { stream ->
            stream.readBytes().toString(Charsets.UTF_8)
        }
        if (json.isNullOrBlank()) {
            Toast.makeText(activity, activity.getString(R.string.backup_read_failed), Toast.LENGTH_LONG).show()
            return
        }
        val snapshot = CommuteBackup.fromJson(json).getOrElse { error ->
            Toast.makeText(
                activity,
                error.message ?: activity.getString(R.string.backup_read_failed),
                Toast.LENGTH_LONG
            ).show()
            return
        }
        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.import_backup))
            .setMessage(
                activity.getString(
                    R.string.import_backup_confirm,
                    snapshot.places.size,
                    snapshot.watches.size,
                    snapshot.routeHistory.size
                )
            )
            .setPositiveButton(activity.getString(R.string.import_backup)) { _, _ ->
                PreferencesManager(activity).applySnapshot(snapshot)
                Toast.makeText(activity, activity.getString(R.string.backup_imported), Toast.LENGTH_SHORT).show()
                onImported()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
