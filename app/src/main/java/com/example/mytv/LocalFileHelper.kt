package com.example.mytv

import android.os.Environment
import android.webkit.MimeTypeMap
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine


class LocalFileHelper {
	companion object {
		fun getLocalFolder(): String {
			return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS).path + "/myTV"
		}

		suspend fun deleteAllFile() = suspendCoroutine<Boolean> { conti ->
			getAllLocalFiles()?.forEach { it.deleteRecursively() }
			conti.resume(true)
		}

		fun getAllLocalFiles(): Array<out File>? {
			return File(getLocalFolder()).listFiles()
		}

		fun convertLocalFilesToDriveFiles(): List<DriveFile> {
			return getAllLocalFiles()?.map { convertLocalFileToDriveFile(it) } ?: listOf()
		}


		fun createFolder(folderName: String = "myTV"): Boolean {
			// Get the path to the public Downloads directory
			val downloadsDir =
				Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)

			// Create a new folder inside the Downloads directory
			val newFolder = File(downloadsDir, folderName)

			// Check if the folder already exists, if not, create it
			return if (!newFolder.exists()) {
				newFolder.mkdirs()
			} else {
				false // Folder already exists
			}
		}

		fun convertLocalFileToDriveFile(localFile: File): DriveFile {
			val mimeType = MimeTypeMap.getSingleton()
				.getMimeTypeFromExtension(localFile.extension)
				.toString()

			return DriveFile(
				"drive#file",
				mimeType,
				localFile.path,
				localFile.name
			)
		}
	}
}